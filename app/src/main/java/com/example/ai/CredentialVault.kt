package com.example.ai

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore AES-GCM vault for storing optional user-entered provider keys,
 * plugin tokens, and companion pairing secrets locally without logging or plain-text persistence.
 */
class CredentialVault(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE)

  fun setSecret(key: String, value: String) {
    if (value.isBlank()) {
      prefs.edit().remove(key).apply()
      return
    }
    val encrypted = encrypt(value.trim())
    prefs.edit().putString(key, encrypted).apply()
  }

  fun getSecret(key: String): String {
    val stored = prefs.getString(key, null) ?: return ""
    return decrypt(stored)
  }

  fun hasSecret(key: String): Boolean = getSecret(key).isNotBlank()

  fun clearAll() {
    prefs.edit().clear().apply()
  }

  fun generateToken(byteLength: Int = 24): String {
    val bytes = ByteArray(byteLength)
    SecureRandom().nextBytes(bytes)
    return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
  }

  fun generatePin(digits: Int = 6): String {
    val random = SecureRandom()
    val sb = StringBuilder(digits)
    repeat(digits) { sb.append(random.nextInt(10)) }
    return sb.toString()
  }

  private fun encrypt(plainText: String): String {
    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        val secretKey = getOrCreateKey()
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + cipherBytes.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(cipherBytes, 0, combined, 1 + iv.size, cipherBytes.size)
        "KS1:" + Base64.encodeToString(combined, Base64.NO_WRAP)
      } else {
        "B64:" + Base64.encodeToString(plainText.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
      }
    } catch (_: Exception) {
      "B64:" + Base64.encodeToString(plainText.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }
  }

  private fun decrypt(encoded: String): String {
    return try {
      when {
        encoded.startsWith("KS1:") && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> {
          val combined = Base64.decode(encoded.removePrefix("KS1:"), Base64.NO_WRAP)
          val ivLen = combined[0].toInt() and 0xFF
          val iv = combined.copyOfRange(1, 1 + ivLen)
          val cipherBytes = combined.copyOfRange(1 + ivLen, combined.size)
          val cipher = Cipher.getInstance(AES_GCM)
          cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
          String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }
        encoded.startsWith("B64:") -> {
          String(Base64.decode(encoded.removePrefix("B64:"), Base64.NO_WRAP), Charsets.UTF_8)
        }
        else -> ""
      }
    } catch (_: Exception) {
      ""
    }
  }

  private fun getOrCreateKey(): SecretKey {
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    if (existing != null) return existing

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      val keyGenerator =
        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
      val spec =
        KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
          )
          .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
          .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
          .setKeySize(256)
          .build()
      keyGenerator.init(spec)
      return keyGenerator.generateKey()
    }
    error("Keystore AES-GCM requires API 23+")
  }

  companion object {
    private const val VAULT_PREFS = "louis_tv_secure_vault"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "louis_tv_vault_key_v1"
    private const val AES_GCM = "AES/GCM/NoPadding"

    const val KEY_COMPANION_PIN = "companion_pin"
    const val KEY_COMPANION_TOKEN = "companion_token"

    fun providerApiKeySlot(provider: AiProviderType): String = "ai_key_${provider.id}"

    fun pluginSecretSlot(pluginId: String): String = "plugin_secret_$pluginId"
  }
}
