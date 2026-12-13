package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.tv.ChannelCategory
import com.example.tv.ChannelPlatform
import com.example.tv.ChannelSortMode
import com.example.tv.LiveProgramme
import com.example.tv.StremioLauncher
import com.example.tv.UkChannel
import com.example.tv.UkChannelCatalog
import com.example.tv.UkEpgRepository
import com.example.tv.UkTvViewModel
import com.example.ui.ClickToTypeSearchField
import com.example.ui.UkChannelCard
import java.io.ByteArrayInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `app name is TV APP`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("TV APP", appName)
  }

  @Test
  fun `catalog covers UK Freeview, Sky Sports, Sky Cinema, News, Kids, and Regional channels`() {
    val channels = UkChannelCatalog.allChannels
    assertTrue(channels.size >= 100)
    assertTrue(channels.any { it.name == "BBC One" && ChannelPlatform.FREEVIEW in it.platforms })
    assertTrue(channels.any { it.name == "Sky Sports Main Event" && it.skyNumber == 401 })
    assertTrue(channels.any { it.name == "Sky Cinema Premiere" && it.skyNumber == 301 })
    assertTrue(channels.any { it.name == "BBC News" && it.category == ChannelCategory.NEWS })
    assertTrue(channels.any { it.name == "CBBC" && it.category == ChannelCategory.KIDS })
    assertTrue(channels.any { it.name == "STV" && it.category == ChannelCategory.REGIONAL })
  }

  @Test
  fun `stremio launcher opens Stremio with encoded search query`() {
    val appContext = ApplicationProvider.getApplicationContext<Application>()
    val shadowPm = shadowOf(appContext.packageManager)
    shadowPm.installPackage(PackageInfo().apply { packageName = "com.stremio.one" })

    val launcher = StremioLauncher(appContext)
    assertTrue(launcher.isStremioInstalled())

    val launched = launcher.openSearchInStremio("Sky Sports Premier League")
    assertTrue(launched)

    val intent = shadowOf(appContext).nextStartedActivity
    assertNotNull(intent)
    assertEquals(Intent.ACTION_VIEW, intent.action)
    assertEquals("com.stremio.one", intent.`package`)
    assertEquals("stremio:///search?search=Sky%20Sports%20Premier%20League", intent.dataString)
  }

  @Test
  fun `epg repository parses XMLTV Now and Next programmes accurately`() {
    val nowMs = 1_700_000_000_000L
    val fmt = SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US)
    val nowStart = fmt.format(Date(nowMs - 10 * 60_000L))
    val nowEnd = fmt.format(Date(nowMs + 20 * 60_000L))
    val nextEnd = fmt.format(Date(nowMs + 50 * 60_000L))

    val xml =
      """
      <?xml version="1.0" encoding="UTF-8"?>
      <tv>
        <channel id="bbc1.uk">
          <display-name>BBC One HD</display-name>
        </channel>
        <programme start="$nowStart" stop="$nowEnd" channel="bbc1.uk">
          <title>BBC News at Ten</title>
        </programme>
        <programme start="$nowEnd" stop="$nextEnd" channel="bbc1.uk">
          <title>Match of the Day</title>
        </programme>
      </tv>
      """
        .trimIndent()

    val repo = UkEpgRepository()
    val schedules =
      repo.parseXmltvStream(
        ByteArrayInputStream(xml.toByteArray()),
        UkChannelCatalog.allChannels,
        nowMs,
      )

    val bbcSchedule = schedules["bbc_one"]
    assertNotNull(bbcSchedule)
    assertEquals("BBC News at Ten", bbcSchedule!!.nowPlaying?.title)
    assertEquals("Match of the Day", bbcSchedule.nextUp?.title)
  }

  @Test
  fun `epg repository parses Sky linear services and schedule JSON accurately`() {
    val repo = UkEpgRepository()
    val servicesJson =
      """
      {
        "services": [
          {"sid": "9999", "t": "BBC One Lon", "c": "801"},
          {"sid": "2002", "t": "BBC One Lon", "c": "101"},
          {"sid": "2003", "t": "ITV1 +1", "c": "203"},
          {"sid": "4010", "t": "SkySp MainEv", "c": "401"},
          {"sid": "1621", "t": "Ch 4", "c": "104"}
        ]
      }
      """
        .trimIndent()

    val sidMap = repo.parseSkyServicesJson(servicesJson, UkChannelCatalog.allChannels)
    assertEquals("bbc_one", sidMap["2002"])
    assertEquals("sky_sports_main_event", sidMap["4010"])
    assertEquals("channel_4", sidMap["1621"])
    assertTrue(!sidMap.containsKey("9999"))
    assertTrue(!sidMap.containsKey("2003"))

    val nowMs = 1_700_000_000_000L
    val nowSec = nowMs / 1000L
    val scheduleJson =
      """
      {
        "schedule": [
          {
            "sid": "4010",
            "events": [
              {"st": ${nowSec - 1800}, "d": 3600, "t": "Super Sunday: Arsenal vs Chelsea"},
              {"st": ${nowSec + 1800}, "d": 3600, "t": "Sky Sports News Live"}
            ]
          }
        ]
      }
      """
        .trimIndent()

    val parsed = repo.parseSkyScheduleJson(scheduleJson, sidMap, nowMs)
    val skySports = parsed["sky_sports_main_event"]
    assertNotNull(skySports)
    assertEquals("Super Sunday: Arsenal vs Chelsea", skySports!!.nowPlaying?.title)
    assertEquals("Sky Sports News Live", skySports.nextUp?.title)
  }

  @Test
  fun `viewModel filters by category, search query, channel number, and sort mode`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = UkTvViewModel(app)

    vm.selectCategory(ChannelCategory.SPORTS)
    assertTrue(vm.uiState.value.visibleChannels.all { it.category == ChannelCategory.SPORTS })
    assertTrue(vm.uiState.value.visibleChannels.any { it.name == "Sky Sports F1" })

    vm.selectCategory(ChannelCategory.ALL)
    vm.setSearchQuery("401")
    assertTrue(vm.uiState.value.visibleChannels.any { it.name == "Sky Sports Main Event" })

    vm.setSearchQuery("")
    vm.setSortMode(ChannelSortMode.NAME_ASC)
    val names = vm.uiState.value.visibleChannels.map { it.name.lowercase(Locale.UK) }
    assertEquals(names.sorted(), names)
  }

  @Test
  fun `channel card shows live Now and Next titles and triggers Stremio search on click`() {
    var clicked = false
    val nowMs = System.currentTimeMillis()
    val bbcOne =
      UkChannel(
        id = "bbc_one",
        name = "BBC One",
        searchTerm = "BBC One",
        category = ChannelCategory.ENTERTAINMENT,
        platforms = setOf(ChannelPlatform.FREEVIEW, ChannelPlatform.SKY),
        freeviewNumber = 1,
        skyNumber = 101,
        nowPlaying = LiveProgramme("Doctor Who", nowMs - 600_000L, nowMs + 1_800_000L),
        nextUp = LiveProgramme("BBC News at Ten", nowMs + 1_800_000L, nowMs + 3_600_000L),
      )

    composeTestRule.setContent {
      UkChannelCard(channel = bbcOne, onClick = { clicked = true })
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("channel_bbc_one").assertIsDisplayed()
    composeTestRule.onNodeWithText("BBC One").assertIsDisplayed()
    composeTestRule.onNodeWithText("Doctor Who", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("BBC News at Ten", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("channel_bbc_one").performClick()
    assertTrue(clicked)
  }

  @Test
  fun `click to type search field stays non-editable until clicked`() {
    composeTestRule.setContent {
      ClickToTypeSearchField(
        value = "",
        onValueChange = {},
        modifier = Modifier.testTag("search_field"),
      )
    }

    composeTestRule.waitForIdle()
    val isEditable = SemanticsMatcher.keyIsDefined(SemanticsActions.SetText)
    composeTestRule.onNodeWithTag("search_field").assert(!isEditable)
    composeTestRule.onNodeWithTag("search_field").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("search_field").assert(isEditable)
  }
}
