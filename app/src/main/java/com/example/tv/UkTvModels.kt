package com.example.tv

import androidx.compose.runtime.Immutable

enum class ChannelCategory(val label: String) {
  ALL("All"),
  FREEVIEW("Freeview"),
  SKY("Sky"),
  ENTERTAINMENT("Entertainment"),
  SPORTS("Sports"),
  MOVIES("Movies"),
  NEWS("News"),
  DOCUMENTARIES("Docs"),
  KIDS("Kids"),
  MUSIC("Music"),
  REGIONAL("Regional"),
}

enum class ChannelSortMode(val label: String) {
  DEFAULT("Channel #"),
  NAME_ASC("A–Z"),
  NAME_DESC("Z–A"),
  LIVE_FIRST("On Now First"),
}

enum class ChannelPlatform(val label: String) {
  FREEVIEW("Freeview"),
  SKY("Sky"),
}

@Immutable
data class LiveProgramme(
  val title: String,
  val startMillis: Long,
  val endMillis: Long,
)

@Immutable
data class UkChannel(
  val id: String,
  val name: String,
  val searchTerm: String,
  val category: ChannelCategory,
  val platforms: Set<ChannelPlatform>,
  val freeviewNumber: Int? = null,
  val skyNumber: Int? = null,
  val accentColorHex: Long = 0xFF3B9EFF,
  val epgAliases: List<String> = listOf(name),
  val nowPlaying: LiveProgramme? = null,
  val nextUp: LiveProgramme? = null,
)

@Immutable
data class UkTvUiState(
  val channels: List<UkChannel> = emptyList(),
  val visibleChannels: List<UkChannel> = emptyList(),
  val selectedCategory: ChannelCategory = ChannelCategory.ALL,
  val sortMode: ChannelSortMode = ChannelSortMode.DEFAULT,
  val showSearchBar: Boolean = false,
  val searchQuery: String = "",
  val isLoadingEpg: Boolean = false,
  val epgMatchedCount: Int = 0,
  val epgStatusText: String = "UK Freeview & Sky Guide",
  val stremioInstalled: Boolean = true,
  val statusMessage: String? = null,
)
