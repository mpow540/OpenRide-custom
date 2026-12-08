package dev.digitalducktape.openride.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.digitalducktape.openride.core.content.ContentCategory
import dev.digitalducktape.openride.core.content.ContentSourceRepository
import dev.digitalducktape.openride.core.content.ContentSourceType
import dev.digitalducktape.openride.core.content.ResolvedSource
import dev.digitalducktape.openride.core.data.RecentSearch
import dev.digitalducktape.openride.core.data.RecentSearchDao
import dev.digitalducktape.openride.core.data.SavedVideo
import dev.digitalducktape.openride.core.data.SavedVideoDao
import dev.digitalducktape.openride.core.profile.ActiveProfileHolder
import dev.digitalducktape.openride.core.ride.RideSessionManager
import dev.digitalducktape.openride.core.search.LengthFilter
import dev.digitalducktape.openride.core.search.SearchException
import dev.digitalducktape.openride.core.search.SearchKeySettings
import dev.digitalducktape.openride.core.search.SearchKind
import dev.digitalducktape.openride.core.search.SearchResult
import dev.digitalducktape.openride.core.search.SearchRules
import dev.digitalducktape.openride.core.search.YouTubeSearchRepository
import dev.digitalducktape.openride.core.telemetry.RideEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Where a search stands. */
sealed interface SearchStatus {
    /** Nothing searched yet: the screen shows recent searches and saved videos. */
    data object Idle : SearchStatus
    data object Loading : SearchStatus
    data class Results(val results: List<SearchResult>) : SearchStatus
    data class Failed(val message: String) : SearchStatus
}

data class YouTubeSearchUiState(
    val query: String = "",
    val submittedQuery: String? = null,
    val kind: SearchKind = SearchKind.Videos,
    val length: LengthFilter = LengthFilter.Any,
    val status: SearchStatus = SearchStatus.Idle,
    val selectedId: String? = null,
    val recents: List<String> = emptyList(),
    val saved: List<SavedVideo> = emptyList(),
    /** YouTube ids already in the shared content sources, so "Add" can read "Added". */
    val sourceIds: Set<String> = emptySet(),
    val hasApiKey: Boolean = false,
) {
    val savedIds: Set<String> get() = saved.mapTo(HashSet()) { it.videoId }

    /** What the grid shows: the rider's saved videos on [SearchKind.Saved], else the search results. */
    val shown: List<SearchResult>
        get() = if (kind == SearchKind.Saved) saved.map { it.toResult() } else (status as? SearchStatus.Results)?.results.orEmpty()

    val selected: SearchResult? get() = shown.firstOrNull { it.id == selectedId }
}

internal fun SavedVideo.toResult() = SearchResult.VideoResult(
    id = videoId,
    title = title,
    thumbnailUrl = thumbnailUrl,
    channelName = channelName,
    channelId = channelId,
    durationSec = durationSec ?: 0,
    publishedText = null,
)

/**
 * The YouTube screen: search, the active rider's saved videos and recent searches (each rider
 * has their own), adding a result's channel or playlist to the shared content sources, and
 * starting a ride on a video.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class YouTubeSearchViewModel(
    private val searchRepository: YouTubeSearchRepository,
    private val savedVideoDao: SavedVideoDao,
    private val recentSearchDao: RecentSearchDao,
    private val sourceRepository: ContentSourceRepository,
    private val rideSessionManager: RideSessionManager,
    private val activeProfileHolder: ActiveProfileHolder,
    private val keySettings: SearchKeySettings,
    private val routeLoaded: () -> Boolean = { false },
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val _uiState = MutableStateFlow(YouTubeSearchUiState())
    val uiState: StateFlow<YouTubeSearchUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** Short notices for the rider ("Added to Spin classes"). */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var searchJob: Job? = null

    init {
        activeProfileHolder.activeProfileId
            .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else savedVideoDao.observe(id) }
            .onEach { saved -> _uiState.update { it.copy(saved = saved) } }
            .launchIn(viewModelScope)
        activeProfileHolder.activeProfileId
            .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else recentSearchDao.observe(id, SearchRules.RECENT_LIMIT) }
            .onEach { recents -> _uiState.update { it.copy(recents = recents.map(RecentSearch::query)) } }
            .launchIn(viewModelScope)
        sourceRepository.observeAll()
            .onEach { sources -> _uiState.update { it.copy(sourceIds = sources.mapTo(HashSet()) { s -> s.youtubeId }) } }
            .launchIn(viewModelScope)
        keySettings.apiKey
            .onEach { key -> _uiState.update { it.copy(hasApiKey = !key.isNullOrBlank()) } }
            .launchIn(viewModelScope)
    }

    fun onQueryChange(text: String) = _uiState.update { it.copy(query = text) }

    /** Runs a search for [text] (the box's text by default) and remembers it for this rider. */
    fun submit(text: String = _uiState.value.query) {
        val query = text.trim()
        if (query.isEmpty()) return
        val kind = _uiState.value.kind.takeIf { it != SearchKind.Saved } ?: SearchKind.Videos
        _uiState.update { it.copy(query = query, submittedQuery = query, kind = kind) }
        activeProfileHolder.activeProfileId.value?.let { profileId ->
            viewModelScope.launch {
                recentSearchDao.upsert(RecentSearch(profileId, query, now()))
                recentSearchDao.trim(profileId, SearchRules.RECENT_LIMIT)
            }
        }
        run()
    }

    fun selectKind(kind: SearchKind) {
        _uiState.update { it.copy(kind = kind, selectedId = null) }
        if (kind != SearchKind.Saved) run()
    }

    fun selectLength(length: LengthFilter) {
        _uiState.update { it.copy(length = length, selectedId = null) }
        run()
    }

    fun select(id: String?) = _uiState.update { it.copy(selectedId = id) }

    /** Back to recent searches and saved videos. */
    fun clear() {
        searchJob?.cancel()
        _uiState.update { it.copy(query = "", submittedQuery = null, status = SearchStatus.Idle, selectedId = null) }
    }

    fun removeRecent(query: String) {
        val profileId = activeProfileHolder.activeProfileId.value ?: return
        viewModelScope.launch { recentSearchDao.delete(profileId, query) }
    }

    fun toggleSaved(video: SearchResult.VideoResult) {
        val profileId = activeProfileHolder.activeProfileId.value ?: return
        val saved = video.id in _uiState.value.savedIds
        viewModelScope.launch {
            if (saved) {
                savedVideoDao.delete(profileId, video.id)
            } else {
                savedVideoDao.upsert(
                    SavedVideo(
                        profileId = profileId,
                        videoId = video.id,
                        title = video.title,
                        thumbnailUrl = video.thumbnailUrl,
                        channelName = video.channelName,
                        channelId = video.channelId,
                        durationSec = video.durationSec.takeIf { it > 0 },
                        savedEpochMs = now(),
                    ),
                )
            }
        }
    }

    /** The source a result would add: a video's channel, a channel, or a playlist. */
    fun sourceFor(result: SearchResult): ResolvedSource? = when (result) {
        is SearchResult.VideoResult -> result.channelId?.let { ResolvedSource(ContentSourceType.CHANNEL, it, result.channelName) }
        is SearchResult.ChannelResult -> ResolvedSource(ContentSourceType.CHANNEL, result.id, result.name)
        is SearchResult.PlaylistResult -> ResolvedSource(ContentSourceType.PLAYLIST, result.id, result.title)
    }

    fun addSource(source: ResolvedSource, category: ContentCategory) {
        viewModelScope.launch {
            sourceRepository.add(source, category)
            val where = if (category == ContentCategory.Scenic) "Scenic rides" else "Spin classes"
            _messages.tryEmit("${source.displayName} added to $where")
        }
    }

    /** Starts a ride on [video]; returns its id to open the ride screen, or null if no rider is active. */
    fun startRide(video: SearchResult.VideoResult): String? {
        val profileId = activeProfileHolder.activeProfileId.value ?: return null
        rideSessionManager.start(profileId, video.id, entry = RideEntry.CLASSES, route = routeLoaded())
        return video.id
    }

    fun setApiKey(key: String?) = keySettings.set(key)

    private fun run() {
        val state = _uiState.value
        val query = state.submittedQuery ?: return
        if (state.kind == SearchKind.Saved) return
        searchJob?.cancel()
        _uiState.update { it.copy(status = SearchStatus.Loading, selectedId = null) }
        searchJob = viewModelScope.launch {
            val status = try {
                SearchStatus.Results(searchRepository.search(query, state.kind, state.length))
            } catch (e: SearchException) {
                SearchStatus.Failed(e.message ?: "Search isn't working right now. Try again.")
            }
            _uiState.update { it.copy(status = status, selectedId = (status as? SearchStatus.Results)?.results?.firstOrNull()?.id) }
        }
    }
}
