package com.example.ai

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

interface CompanionBridge {
  fun getStatusSummaryJson(): JSONObject
  fun applyPromptFromCompanion(prompt: String): JSONObject
  fun switchDashboardFromCompanion(dashboardId: String): JSONObject
  fun togglePinFromCompanion(packageName: String): JSONObject
  fun updateAiSettingsFromCompanion(payload: JSONObject): JSONObject
}

/**
 * Lightweight, authenticated local Wi-Fi configuration server.
 * Disabled by default. Never exposes stored API keys or unauthenticated device controls.
 */
class CompanionServer(
  private val port: Int,
  private val vault: CredentialVault,
  private val bridge: CompanionBridge,
) {
  private val running = AtomicBoolean(false)
  private var serverSocket: ServerSocket? = null
  private var acceptJob: Job? = null
  private val validSessions = ConcurrentHashMap<String, Long>()

  fun isRunning(): Boolean = running.get()

  fun getOrCreatePairingPin(): String {
    val existing = vault.getSecret(CredentialVault.KEY_COMPANION_PIN)
    if (existing.isNotBlank()) return existing
    val fresh = vault.generatePin(6)
    vault.setSecret(CredentialVault.KEY_COMPANION_PIN, fresh)
    return fresh
  }

  fun regeneratePairingCredentials(): String {
    validSessions.clear()
    val fresh = vault.generatePin(6)
    vault.setSecret(CredentialVault.KEY_COMPANION_PIN, fresh)
    return fresh
  }

  fun start(scope: CoroutineScope): Boolean {
    if (running.get()) return true
    getOrCreatePairingPin()
    return try {
      val socket = ServerSocket(port)
      serverSocket = socket
      running.set(true)
      acceptJob =
        scope.launch(Dispatchers.IO) {
          while (running.get()) {
            try {
              val client = socket.accept()
              launch(Dispatchers.IO) { handleClient(client) }
            } catch (_: Exception) {
              if (!running.get()) break
            }
          }
        }
      true
    } catch (_: Exception) {
      running.set(false)
      false
    }
  }

  fun stop() {
    running.set(false)
    validSessions.clear()
    try {
      serverSocket?.close()
    } catch (_: Exception) {}
    serverSocket = null
    acceptJob?.cancel()
    acceptJob = null
  }

  fun getLocalIpAddress(): String {
    return try {
      val interfaces = NetworkInterface.getNetworkInterfaces()
      while (interfaces.hasMoreElements()) {
        val iface = interfaces.nextElement()
        if (!iface.isUp || iface.isLoopback) continue
        val addrs = iface.inetAddresses
        while (addrs.hasMoreElements()) {
          val addr = addrs.nextElement()
          if (addr is Inet4Address && !addr.isLoopbackAddress) {
            return addr.hostAddress ?: "127.0.0.1"
          }
        }
      }
      "127.0.0.1"
    } catch (_: Exception) {
      "127.0.0.1"
    }
  }

  fun generateQrBitmap(content: String, sizePx: Int = 260): ImageBitmap? {
    return try {
      val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
      val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
      for (x in 0 until sizePx) {
        for (y in 0 until sizePx) {
          bmp.setPixel(x, y, if (matrix[x, y]) 0xFF030916.toInt() else 0xFFF7FAFF.toInt())
        }
      }
      bmp.asImageBitmap()
    } catch (_: Exception) {
      null
    }
  }

  private fun handleClient(socket: Socket) {
    socket.use { s ->
      s.soTimeout = 5000
      val reader = BufferedReader(InputStreamReader(s.getInputStream()))
      val requestLine = reader.readLine() ?: return
      val parts = requestLine.split(" ")
      if (parts.size < 2) return
      val method = parts[0].uppercase()
      val path = parts[1].substringBefore("?")

      val headers = mutableMapOf<String, String>()
      var contentLength = 0
      while (true) {
        val line = reader.readLine() ?: break
        if (line.isEmpty()) break
        val idx = line.indexOf(':')
        if (idx > 0) {
          val k = line.substring(0, idx).trim().lowercase()
          val v = line.substring(idx + 1).trim()
          headers[k] = v
          if (k == "content-length") {
            contentLength = v.toIntOrNull()?.coerceIn(0, 32768) ?: 0
          }
        }
      }

      val body =
        if (contentLength > 0) {
          val buf = CharArray(contentLength)
          var readTotal = 0
          while (readTotal < contentLength) {
            val n = reader.read(buf, readTotal, contentLength - readTotal)
            if (n < 0) break
            readTotal += n
          }
          String(buf, 0, readTotal)
        } else {
          ""
        }

      val out = s.getOutputStream()
      if (method == "GET" && path == "/") {
        writeResponse(out, 200, "text/html; charset=utf-8", companionHtml())
        return
      }

      if (method == "POST" && path == "/api/auth") {
        val pin = try { JSONObject(body).optString("pin", "") } catch (_: Exception) { "" }
        val expected = getOrCreatePairingPin()
        if (
          pin.isNotBlank() &&
            MessageDigest.isEqual(pin.toByteArray(), expected.toByteArray())
        ) {
          val token = vault.generateToken(24)
          validSessions[token] = System.currentTimeMillis() + 6 * 3600_000L
          writeJson(out, 200, JSONObject().put("token", token))
        } else {
          writeJson(out, 401, JSONObject().put("error", "Invalid pairing PIN"))
        }
        return
      }

      // All API endpoints below strictly require a valid session bearer token
      val authHeader = headers["authorization"].orEmpty()
      val bearer = authHeader.removePrefix("Bearer ").trim()
      val expiry = validSessions[bearer]
      if (bearer.isEmpty() || expiry == null || expiry < System.currentTimeMillis()) {
        validSessions.remove(bearer)
        writeJson(out, 401, JSONObject().put("error", "Authentication required"))
        return
      }

      when {
        method == "GET" && path == "/api/status" -> {
          writeJson(out, 200, bridge.getStatusSummaryJson())
        }
        method == "POST" && path == "/api/ask" -> {
          val prompt = try { JSONObject(body).optString("prompt", "") } catch (_: Exception) { "" }
          if (prompt.isBlank()) {
            writeJson(out, 400, JSONObject().put("error", "Prompt required"))
          } else {
            writeJson(out, 200, bridge.applyPromptFromCompanion(prompt))
          }
        }
        method == "POST" && path == "/api/dashboard" -> {
          val id = try { JSONObject(body).optString("id", "") } catch (_: Exception) { "" }
          writeJson(out, 200, bridge.switchDashboardFromCompanion(id))
        }
        method == "POST" && path == "/api/pin" -> {
          val pkg = try { JSONObject(body).optString("packageName", "") } catch (_: Exception) { "" }
          writeJson(out, 200, bridge.togglePinFromCompanion(pkg))
        }
        method == "POST" && path == "/api/settings" -> {
          val json = try { JSONObject(body) } catch (_: Exception) { JSONObject() }
          writeJson(out, 200, bridge.updateAiSettingsFromCompanion(json))
        }
        else -> writeJson(out, 404, JSONObject().put("error", "Not found"))
      }
    }
  }

  private fun writeJson(out: java.io.OutputStream, status: Int, json: JSONObject) {
    writeResponse(out, status, "application/json; charset=utf-8", json.toString())
  }

  private fun writeResponse(
    out: java.io.OutputStream,
    status: Int,
    contentType: String,
    body: String,
  ) {
    val bytes = body.toByteArray(Charsets.UTF_8)
    val statusText =
      when (status) {
        200 -> "OK"
        400 -> "Bad Request"
        401 -> "Unauthorized"
        404 -> "Not Found"
        else -> "Error"
      }
    val headers =
      "HTTP/1.1 $status $statusText\r\n" +
        "Content-Type: $contentType\r\n" +
        "Content-Length: ${bytes.size}\r\n" +
        "Cache-Control: no-store\r\n" +
        "Connection: close\r\n\r\n"
    out.write(headers.toByteArray(Charsets.US_ASCII))
    out.write(bytes)
    out.flush()
  }

  private fun companionHtml(): String =
    """
    <!doctype html>
    <html>
    <head>
      <meta name="viewport" content="width=device-width,initial-scale=1"/>
      <title>Louis TV Companion</title>
      <style>
        body{margin:0;font-family:-apple-system,system-ui,sans-serif;background:#040B1A;color:#F7FAFF;padding:20px;max-width:680px;margin-inline:auto}
        .card{background:#0F2347;border:1px solid #2A4B8D;border-radius:16px;padding:18px;margin-bottom:16px}
        input,textarea,select,button{width:100%;box-sizing:border-box;padding:10px 12px;border-radius:10px;border:1px solid #35599C;background:#08142B;color:#fff;margin-top:8px;font-size:15px}
        button{background:#4BA3FF;color:#030916;font-weight:600;border:none;cursor:pointer}
        .row{display:flex;gap:8px;flex-wrap:wrap;margin-top:8px}.pill{flex:1 1 130px;background:#152F5E;color:#fff;border:1px solid #35599C}
        .hidden{display:none}
      </style>
    </head>
    <body>
      <h2>Louis TV Companion</h2>
      <div id="authCard" class="card">
        <div>Enter the 6-digit Pairing PIN shown on your TV:</div>
        <input id="pinInput" type="password" inputmode="numeric" placeholder="6-digit PIN"/>
        <button onclick="login()">Pair Device</button>
        <div id="authErr" style="color:#F87171;margin-top:8px"></div>
      </div>
      <div id="app" class="hidden">
        <div class="card">
          <strong>Ask Louis AI</strong>
          <textarea id="promptInput" rows="3" placeholder="e.g. Give me a cinematic black and gold theme"></textarea>
          <button onclick="sendPrompt()">Preview &amp; Apply on TV</button>
          <div id="promptRes" style="margin-top:8px;color:#93C5FD"></div>
        </div>
        <div class="card">
          <strong>Dashboards</strong>
          <div id="dashList" class="row"></div>
        </div>
        <div class="card">
          <strong>Pinned Favorites</strong>
          <div id="appsList" class="row"></div>
        </div>
        <div class="card">
          <strong>AI Provider &amp; Usage</strong>
          <div id="usageBox" style="color:#B3C5E5;margin:8px 0"></div>
          <select id="providerSel">
            <option value="openai">OpenAI / ChatGPT</option>
            <option value="gemini">Google Gemini</option>
            <option value="claude">Anthropic Claude</option>
            <option value="openrouter">OpenRouter</option>
            <option value="ollama">Local Ollama</option>
            <option value="custom_openai">Custom OpenAI</option>
            <option value="secure_backend">Secure Backend</option>
          </select>
          <input id="endpointInput" placeholder="Endpoint URL"/>
          <input id="modelInput" placeholder="Model name"/>
          <input id="apiKeyInput" type="password" placeholder="Optional new API key (leave blank to keep)"/>
          <textarea id="sysInstrInput" rows="2" placeholder="System instructions"></textarea>
          <button onclick="saveSettings()">Save AI Config</button>
          <div id="saveRes" style="margin-top:8px;color:#34D399"></div>
        </div>
      </div>
      <script>
        let token='';
        async function api(path,body){
          const r=await fetch(path,{method:body?'POST':'GET',headers:{'Content-Type':'application/json','Authorization':'Bearer '+token},body:body?JSON.stringify(body):undefined});
          return r.json();
        }
        async function login(){
          const pin=document.getElementById('pinInput').value;
          const r=await api('/api/auth',{pin});
          if(r.token){token=r.token;document.getElementById('authCard').classList.add('hidden');document.getElementById('app').classList.remove('hidden');load();}
          else document.getElementById('authErr').textContent=r.error||'Failed';
        }
        async function load(){
          const s=await api('/api/status');
          document.getElementById('usageBox').textContent='Theme: '+s.themeName+' | Requests: '+s.totalRequests+' | Daily tokens: '+s.dailyTokens;
          document.getElementById('providerSel').value=s.provider;
          document.getElementById('endpointInput').value=s.endpointUrl;
          document.getElementById('modelInput').value=s.modelName;
          document.getElementById('sysInstrInput').value=s.systemInstructions;
          const dl=document.getElementById('dashList');dl.innerHTML='';
          (s.dashboards||[]).forEach(d=>{const b=document.createElement('button');b.className='pill';b.textContent=d.name;b.onclick=()=>api('/api/dashboard',{id:d.id}).then(load);dl.appendChild(b);});
          const al=document.getElementById('appsList');al.innerHTML='';
          (s.apps||[]).forEach(a=>{const b=document.createElement('button');b.className='pill';b.textContent=(a.pinned?'★ ':'')+a.label;b.onclick=()=>api('/api/pin',{packageName:a.packageName}).then(load);al.appendChild(b);});
        }
        async function sendPrompt(){
          const p=document.getElementById('promptInput').value;
          const r=await api('/api/ask',{prompt:p});
          document.getElementById('promptRes').textContent=r.message||'Updated';load();
        }
        async function saveSettings(){
          const r=await api('/api/settings',{provider:document.getElementById('providerSel').value,endpointUrl:document.getElementById('endpointInput').value,modelName:document.getElementById('modelInput').value,apiKey:document.getElementById('apiKeyInput').value,systemInstructions:document.getElementById('sysInstrInput').value});
          document.getElementById('apiKeyInput').value='';
          document.getElementById('saveRes').textContent=r.message||'Saved';load();
        }
      </script>
    </body>
    </html>
    """.trimIndent()
}
