package dev.digitalducktape.openride.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.digitalducktape.openride.core.content.ContentCategory
import dev.digitalducktape.openride.core.content.ContentSource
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
import dev.digitalducktape.openride.core.search.VideoType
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
    /** The shared content sources, so "Add" can read "Added" and Channels/Playlists can list them. */
    val sources: List<ContentSource> = emptyList(),
    /** Each added channel's and playlist's picture, by YouTube id, once it has been found. */
    val sourcePictures: Map<String, String> = emptyMap(),
    /** The Saved list's type filter; null shows every type. */
    val savedType: VideoType? = null,
    val hasApiKey: Boolean = false,
) {
    val savedIds: Set<String> get() = saved.mapTo(HashSet()) { it.videoId }

    val sourceIds: Set<String> get() = sources.mapTo(HashSet()) { it.youtubeId }

    /** Channels and Playlists with nothing searched show the rider's own added ones. */
    val showingLibrary: Boolean
        get() = submittedQuery == null && (kind == SearchKind.Channels || kind == SearchKind.Playlists)

    /**
     * What the grid shows: the rider's saved videos (filtered by length and type) on
     * [SearchKind.Saved], the added channels or playlists when nothing is searched, else the
     * search results.
     */
    val shown: List<SearchResult>
        get() = when {
            kind == SearchKind.Saved -> saved
                .filter { savedType == null || VideoType.fromStored(it.type) == savedType }
                .filter { length == LengthFilter.Any || (it.durationSec != null && length.matches(it.durationSec)) }
                .map { it.toResult() }
            showingLibrary -> sources
                .filter { !it.hidden && it.sourceType == if (kind == SearchKind.Channels) ContentSourceType.CHANNEL else ContentSourceType.PLAYLIST }
                .map {
                    if (it.sourceType == ContentSourceType.CHANNEL) {
                        SearchResult.ChannelResult(it.youtubeId, it.displayName, sourcePictures[it.youtubeId].orEmpty(), categoryLabel(it.category))
                    } else {
                        SearchResult.PlaylistResult(it.youtubeId, it.displayName, sourcePictures[it.youtubeId].orEmpty(), categoryLabel(it.category), null)
                    }
                }
            else -> (status as? SearchStatus.Results)?.results.orEmpty()
        }

    /** The added source behind a result, if it has been added. */
    fun sourceOf(result: SearchResult): ContentSource? = sources.firstOrNull { it.youtubeId == when (result) {
        is SearchResult.VideoResult -> result.channelId
        else -> result.id
    } }

    fun savedTypeOf(videoId: String): VideoType? = saved.firstOrNull { it.videoId == videoId }?.let { VideoType.fromStored(it.type) }

    val selected: SearchResult? get() = shown.firstOrNull { it.id == selectedId }
}

internal fun categoryLabel(category: ContentCategory) = when (category) {
    ContentCategory.Scenic -> "In Scenic rides"
    ContentCategory.MountainBike -> "In Mountain bike"
    else -> "In Spin classes"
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
    private val sourcePictures: dev.digitalducktape.openride.core.content.SourcePictures? = null,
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
            .onEach { sources ->
                _uiState.update { it.copy(sources = sources) }
                sourcePictures?.let { pictures -> viewModelScope.launch { pictures.ensure(sources) } }
            }
            .launchIn(viewModelScope)
        sourcePictures?.pictures
            ?.onEach { pictures -> _uiState.update { it.copy(sourcePictures = pictures) } }
            ?.launchIn(viewModelScope)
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
        if (_uiState.value.kind != SearchKind.Saved) run()
    }

    /** The Saved list's type filter; null for every type. */
    fun selectSavedType(type: VideoType?) = _uiState.update { it.copy(savedType = type, selectedId = null) }

    /** Changes a saved video's type (it starts as a guess). */
    fun setSavedType(videoId: String, type: VideoType) {
        val profileId = activeProfileHolder.activeProfileId.value ?: return
        viewModelScope.launch { savedVideoDao.setType(profileId, videoId, type.stored) }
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

    /** Adds one video to the shared Mountain bike list (saved under this rider, shown to everyone). */
    fun addToMountainBike(video: SearchResult.VideoResult) {
        val profileId = activeProfileHolder.activeProfileId.value ?: return
        viewModelScope.launch {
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
                    type = VideoType.MountainBike.stored,
                ),
            )
            _messages.tryEmit("Added to Mountain bike")
        }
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
                        type = guessType(video).stored,
                    ),
                )
            }
        }
    }

    /**
     * A first guess at a saved video's type: Scenic or Spin class from its channel's list when
     * the channel has been added, otherwise Spin class. The rider can change it.
     */
    private fun guessType(video: SearchResult.VideoResult): VideoType {
        val source = _uiState.value.sources.firstOrNull { it.youtubeId == video.channelId } ?: return VideoType.Spin
        return when (source.category) {
            ContentCategory.Scenic -> VideoType.Scenic
            ContentCategory.MountainBike -> VideoType.MountainBike
            else -> VideoType.Spin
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
            val where = when (category) {
                ContentCategory.Scenic -> "Scenic rides"
                ContentCategory.MountainBike -> "Mountain bike"
                else -> "Spin classes"
            }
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
