package com.example.tv

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class UkTvViewModel(
  application: Application,
) : AndroidViewModel(application) {
  internal var epgRepository = UkEpgRepository()
  internal var stremioLauncher = StremioLauncher(application)

  private val baseChannels = UkChannelCatalog.allChannels

  private val _uiState =
    MutableStateFlow(
      UkTvUiState(
        channels = baseChannels,
        visibleChannels = applyFilterAndSort(baseChannels, ChannelCategory.ALL, ChannelSortMode.DEFAULT, ""),
        stremioInstalled = stremioLauncher.isStremioInstalled(),
      )
    )
  val uiState: StateFlow<UkTvUiState> = _uiState.asStateFlow()

  init {
    refreshLiveGuide(force = false)
  }

  fun refreshStremioStatus() {
    _uiState.update { it.copy(stremioInstalled = stremioLauncher.isStremioInstalled()) }
  }

  fun refreshLiveGuide(force: Boolean = true) {
    if (_uiState.value.isLoadingEpg) return
    _uiState.update {
      it.copy(
        isLoadingEpg = true,
        epgStatusText = "Fetching live UK TV titles...",
      )
    }
    viewModelScope.launch(Dispatchers.IO) {
      val schedules = epgRepository.fetchLiveSchedules(baseChannels, forceRefresh = force)
      val enriched =
        baseChannels.map { channel ->
          val schedule = schedules[channel.id]
          if (schedule != null) {
            channel.copy(nowPlaying = schedule.nowPlaying, nextUp = schedule.nextUp)
          } else {
            channel
          }
        }
      val matched = enriched.count { it.nowPlaying != null }
      val status =
        if (matched > 0) "Live UK TV · $matched/${baseChannels.size} channels with live titles"
        else "UK Freeview & Sky · Offline/EPG unavailable"

      _uiState.update { state ->
        state.copy(
          isLoadingEpg = false,
          channels = enriched,
          visibleChannels =
            applyFilterAndSort(
              enriched,
              state.selectedCategory,
              state.sortMode,
              state.searchQuery,
            ),
          epgMatchedCount = matched,
          epgStatusText = status,
        )
      }
    }
  }

  fun selectCategory(category: ChannelCategory) {
    _uiState.update { state ->
      state.copy(
        selectedCategory = category,
        visibleChannels =
          applyFilterAndSort(
            state.channels,
            category,
            state.sortMode,
            state.searchQuery,
          ),
      )
    }
  }

  fun cycleSortMode() {
    val modes = ChannelSortMode.entries
    val current = _uiState.value.sortMode
    val next = modes[(modes.indexOf(current) + 1) % modes.size]
    setSortMode(next)
  }

  fun setSortMode(mode: ChannelSortMode) {
    _uiState.update { state ->
      state.copy(
        sortMode = mode,
        visibleChannels =
          applyFilterAndSort(
            state.channels,
            state.selectedCategory,
            mode,
            state.searchQuery,
          ),
      )
    }
  }

  fun toggleSearchBar(show: Boolean? = null) {
    _uiState.update { state ->
      val nextShow = show ?: !state.showSearchBar
      val nextQuery = if (nextShow) state.searchQuery else ""
      state.copy(
        showSearchBar = nextShow,
        searchQuery = nextQuery,
        visibleChannels =
          applyFilterAndSort(
            state.channels,
            state.selectedCategory,
            state.sortMode,
            nextQuery,
          ),
      )
    }
  }

  fun setSearchQuery(query: String) {
    _uiState.update { state ->
      state.copy(
        searchQuery = query,
        visibleChannels =
          applyFilterAndSort(
            state.channels,
            state.selectedCategory,
            state.sortMode,
            query,
          ),
      )
    }
  }

  fun openChannelInStremio(channel: UkChannel) {
    if (!stremioLauncher.openSearchInStremio(channel.searchTerm)) {
      _uiState.update {
        it.copy(
          stremioInstalled = false,
          statusMessage = "Stremio is not installed — install Stremio to watch ${channel.name}",
        )
      }
    }
  }

  fun clearStatusMessage() {
    _uiState.update { it.copy(statusMessage = null) }
  }

  internal fun applyFilterAndSort(
    channels: List<UkChannel>,
    category: ChannelCategory,
    sortMode: ChannelSortMode,
    query: String,
  ): List<UkChannel> {
    val locale = Locale.UK
    val trimmed = query.trim().lowercase(locale)

    val filtered =
      channels.filter { ch ->
        val matchesCategory =
          when (category) {
            ChannelCategory.ALL -> true
            ChannelCategory.FREEVIEW -> ChannelPlatform.FREEVIEW in ch.platforms
            ChannelCategory.SKY -> ChannelPlatform.SKY in ch.platforms
            else -> ch.category == category
          }
        val matchesQuery =
          trimmed.isEmpty() ||
            ch.name.lowercase(locale).contains(trimmed) ||
            ch.nowPlaying?.title?.lowercase(locale)?.contains(trimmed) == true ||
            ch.nextUp?.title?.lowercase(locale)?.contains(trimmed) == true ||
            ch.freeviewNumber?.toString() == trimmed ||
            ch.skyNumber?.toString() == trimmed
        matchesCategory && matchesQuery
      }

    return when (sortMode) {
      ChannelSortMode.DEFAULT ->
        filtered.sortedWith(
          compareBy<UkChannel> { it.freeviewNumber ?: (10_000 + (it.skyNumber ?: 9_999)) }
            .thenBy { it.name.lowercase(locale) }
        )
      ChannelSortMode.NAME_ASC -> filtered.sortedBy { it.name.lowercase(locale) }
      ChannelSortMode.NAME_DESC -> filtered.sortedByDescending { it.name.lowercase(locale) }
      ChannelSortMode.LIVE_FIRST ->
        filtered.sortedWith(
          compareByDescending<UkChannel> { it.nowPlaying != null }
            .thenBy { it.freeviewNumber ?: (10_000 + (it.skyNumber ?: 9_999)) }
        )
    }
  }
}
