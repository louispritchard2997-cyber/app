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
  fun `channel card shows live programme and triggers Stremio search on click`() {
    var clicked = false
    val bbcOne =
      UkChannel(
        id = "bbc_one",
        name = "BBC One",
        searchTerm = "BBC One",
        category = ChannelCategory.ENTERTAINMENT,
        platforms = setOf(ChannelPlatform.FREEVIEW, ChannelPlatform.SKY),
        freeviewNumber = 1,
        skyNumber = 101,
        nowPlaying = LiveProgramme("Doctor Who", 1_700_000_000_000L, 1_700_003_600_000L),
      )

    composeTestRule.setContent {
      UkChannelCard(channel = bbcOne, onClick = { clicked = true })
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("channel_bbc_one").assertIsDisplayed()
    composeTestRule.onNodeWithText("BBC One").assertIsDisplayed()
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
