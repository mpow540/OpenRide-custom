package dev.digitalducktape.openride.ui.search

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import dev.digitalducktape.openride.core.content.ContentCategory
import dev.digitalducktape.openride.core.content.ContentSource
import dev.digitalducktape.openride.core.content.ResolvedSource
import dev.digitalducktape.openride.core.search.LengthFilter
import dev.digitalducktape.openride.core.search.SearchKind
import dev.digitalducktape.openride.core.search.SearchResult
import dev.digitalducktape.openride.core.search.VideoType
import dev.digitalducktape.openride.ui.common.TimeFormat
import dev.digitalducktape.openride.ui.designsystem.OrColors
import dev.digitalducktape.openride.ui.designsystem.OrShapes
import dev.digitalducktape.openride.ui.designsystem.OrSize
import dev.digitalducktape.openride.ui.designsystem.OrSpacing
import dev.digitalducktape.openride.ui.designsystem.OrType
import dev.digitalducktape.openride.ui.designsystem.component.OrAccentButton
import dev.digitalducktape.openride.ui.designsystem.component.OrChip
import dev.digitalducktape.openride.ui.designsystem.component.OrEyebrow
import dev.digitalducktape.openride.ui.designsystem.component.OrOverlayBadge
import dev.digitalducktape.openride.ui.designsystem.component.OrSecondaryButton
import dev.digitalducktape.openride.ui.designsystem.component.OrSpinner
import dev.digitalducktape.openride.ui.designsystem.component.OrTextField
import dev.digitalducktape.openride.ui.designsystem.component.OrTopBar

private val PanelWidth = 360.dp

/** How results are laid out: big tiles, small tiles that fit more on screen, or a list. */
enum class ResultView(val label: String, val stored: String) {
    Large("Large", "LARGE"),
    Small("Small", "SMALL"),
    Rows("List", "LIST"),
    ;

    companion object {
        fun fromStored(value: String?): ResultView = entries.firstOrNull { it.stored == value } ?: Large
    }
}

private const val VIEW_PREFS = "youtube_search"
private const val VIEW_KEY = "result_view"

@Composable
fun YouTubeSearchRoute(
    viewModel: YouTubeSearchViewModel,
    onStartVideoRide: (videoId: String) -> Unit,
    onOpenSource: (sourceId: Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }
    var adding by remember { mutableStateOf<ResolvedSource?>(null) }
    var editingKey by remember { mutableStateOf(false) }
    // The rider's last layout choice, kept on the bike.
    val prefs = remember(context) { context.applicationContext.getSharedPreferences(VIEW_PREFS, android.content.Context.MODE_PRIVATE) }
    var view by remember { mutableStateOf(ResultView.fromStored(prefs.getString(VIEW_KEY, null))) }

    YouTubeSearchScreen(
        state = state,
        onQueryChange = viewModel::onQueryChange,
        onSubmit = { viewModel.submit() },
        onRecent = { viewModel.submit(it) },
        onRemoveRecent = viewModel::removeRecent,
        onClear = viewModel::clear,
        onKind = viewModel::selectKind,
        onLength = viewModel::selectLength,
        onSelect = viewModel::select,
        onStart = { video -> viewModel.startRide(video)?.let(onStartVideoRide) },
        onToggleSaved = viewModel::toggleSaved,
        onAddToMountainBike = viewModel::addToMountainBike,
        sourceFor = viewModel::sourceFor,
        onAdd = { adding = it },
        onEditKey = { editingKey = true },
        onBack = onBack,
        modifier = modifier,
        onSavedType = viewModel::selectSavedType,
        onSetSavedType = viewModel::setSavedType,
        onOpenSource = onOpenSource,
        view = view,
        onView = { view = it; prefs.edit().putString(VIEW_KEY, it.stored).apply() },
    )

    adding?.let { source ->
        AddSourceDialog(
            source = source,
            onAdd = { category -> viewModel.addSource(source, category); adding = null },
            onDismiss = { adding = null },
        )
    }
    if (editingKey) {
        ApiKeyDialog(
            hasKey = state.hasApiKey,
            onSave = { viewModel.setApiKey(it); editingKey = false },
            onRemove = { viewModel.setApiKey(null); editingKey = false },
            onDismiss = { editingKey = false },
        )
    }
}

/**
 * Search on the left (box, result type, and for videos the length), the grid of results or
 * the rider's saved videos under it, and the selected result's panel on the right with its
 * actions. Before a search, the rider's recent searches and saved videos.
 */
@Composable
fun YouTubeSearchScreen(
    state: YouTubeSearchUiState,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onRecent: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClear: () -> Unit,
    onKind: (SearchKind) -> Unit,
    onLength: (LengthFilter) -> Unit,
    onSelect: (String?) -> Unit,
    onStart: (SearchResult.VideoResult) -> Unit,
    onToggleSaved: (SearchResult.VideoResult) -> Unit,
    onAddToMountainBike: (SearchResult.VideoResult) -> Unit = {},
    sourceFor: (SearchResult) -> ResolvedSource?,
    onAdd: (ResolvedSource) -> Unit,
    onEditKey: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSavedType: (VideoType?) -> Unit = {},
    onSetSavedType: (String, VideoType) -> Unit = { _, _ -> },
    onOpenSource: (Long) -> Unit = {},
    view: ResultView = ResultView.Large,
    onView: (ResultView) -> Unit = {},
) {
    // Before a search, Videos shows recent searches and saved videos; Channels and Playlists
    // show the ones already added.
    val landing = state.kind == SearchKind.Videos && state.status == SearchStatus.Idle
    Column(modifier = modifier.fillMaxSize().background(OrColors.Background)) {
        OrTopBar(
            title = "YouTube",
            actions = {
                OrSecondaryButton(text = if (state.hasApiKey) "YouTube key: on" else "YouTube key", onClick = onEditKey)
                OrSecondaryButton(text = "Done", onClick = onBack)
            },
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = OrSpacing.ScreenGutter, end = OrSpacing.ScreenGutter, bottom = OrSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(OrSpacing.lg),
        ) {
            Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(OrSpacing.md)) {
                Row(horizontalArrangement = Arrangement.spacedBy(OrSpacing.md)) {
                    OrTextField(
                        value = state.query,
                        onValueChange = onQueryChange,
                        placeholder = "Search YouTube",
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                        modifier = Modifier.weight(1f),
                    )
                    OrAccentButton(
                        text = "Search",
                        icon = Icons.Filled.Search,
                        onClick = onSubmit,
                        enabled = state.query.isNotBlank(),
                        modifier = Modifier.padding(top = OrSpacing.xs),
                    )
                    if (state.submittedQuery != null) {
                        OrSecondaryButton(text = "Clear", onClick = onClear, modifier = Modifier.padding(top = OrSpacing.xs))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(OrSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    SearchKind.entries.forEach { kind ->
                        OrChip(text = kind.label, selected = state.kind == kind, onClick = { onKind(kind) })
                    }
                    Spacer(Modifier.weight(1f))
                    if (!landing) {
                        ResultView.entries.forEach { option ->
                            OrChip(text = option.label, selected = view == option, onClick = { onView(option) })
                        }
                    }
                }
                if ((state.kind == SearchKind.Videos && !landing) || state.kind == SearchKind.Saved) {
                    Row(horizontalArrangement = Arrangement.spacedBy(OrSpacing.sm)) {
                        LengthFilter.entries.forEach { length ->
                            OrChip(text = length.label, selected = state.length == length, onClick = { onLength(length) })
                        }
                    }
                }
                if (state.kind == SearchKind.Saved) {
                    Row(horizontalArrangement = Arrangement.spacedBy(OrSpacing.sm)) {
                        OrChip(text = "All types", selected = state.savedType == null, onClick = { onSavedType(null) })
                        VideoType.entries.forEach { type ->
                            OrChip(text = type.label, selected = state.savedType == type, onClick = { onSavedType(type) })
                        }
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    when {
                        landing -> Landing(state, onRecent, onRemoveRecent, onShowSaved = { onKind(SearchKind.Saved) }, onSelectSaved = {
                            onKind(SearchKind.Saved)
                            onSelect(it)
                        })
                        state.kind == SearchKind.Saved && state.saved.isEmpty() ->
                            Notice("Nothing saved yet. Tap the heart on a video to save it here.")
                        state.kind == SearchKind.Saved && state.shown.isEmpty() ->
                            Notice("No saved videos match these filters.")
                        state.showingLibrary && state.shown.isEmpty() -> Notice(
                            if (state.kind == SearchKind.Channels) {
                                "Channels you add show up here. Search for one to add it."
                            } else {
                                "Playlists you add show up here. Search for one to add it."
                            },
                        )
                        state.showingLibrary -> ResultGrid(state, view, onSelect)
                        state.kind != SearchKind.Saved && state.status == SearchStatus.Loading ->
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { OrSpinner() }
                        state.kind != SearchKind.Saved && state.status is SearchStatus.Failed -> Column(
                            verticalArrangement = Arrangement.spacedBy(OrSpacing.md),
                        ) {
                            Text(text = state.status.message, style = OrType.Body, color = OrColors.Warning)
                            if (!state.hasApiKey) OrSecondaryButton(text = "Add a YouTube key", onClick = onEditKey)
                        }
                        state.shown.isEmpty() -> Notice("No results. Try other words or another length.")
                        else -> ResultGrid(state, view, onSelect)
                    }
                }
            }
            state.selected?.let { result ->
                PreviewPanel(
                    result = result,
                    saved = result.id in state.savedIds,
                    savedType = state.savedTypeOf(result.id),
                    source = sourceFor(result),
                    added = state.sourceOf(result),
                    onStart = onStart,
                    onToggleSaved = onToggleSaved,
                    onAddToMountainBike = onAddToMountainBike,
                    onSetSavedType = { type -> onSetSavedType(result.id, type) },
                    onOpenSource = onOpenSource,
                    onAdd = onAdd,
                    modifier = Modifier.width(PanelWidth).fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun Notice(text: String) {
    Text(text = text, style = OrType.Body, color = OrColors.OnSurfaceMuted, modifier = Modifier.padding(top = OrSpacing.sm))
}

/** Before a search: this rider's recent searches on the left, their saved videos on the right. */
@Composable
private fun Landing(
    state: YouTubeSearchUiState,
    onRecent: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onShowSaved: () -> Unit,
    onSelectSaved: (String) -> Unit,
) {
    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(OrSpacing.xl)) {
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            OrEyebrow(text = "Recent searches", modifier = Modifier.padding(bottom = OrSpacing.sm))
            if (state.recents.isEmpty()) {
                Notice("Your searches will show up here.")
            } else {
                LazyColumn {
                    items(state.recents, key = { it }) { query ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = OrSize.TouchMin + OrSpacing.sm)
                                .clickable(role = Role.Button, onClickLabel = "Search again") { onRecent(query) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = query,
                                style = OrType.Body,
                                color = OrColors.OnBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { onRemoveRecent(query) }, modifier = Modifier.size(OrSize.TouchMin)) {
                                Icon(Icons.Filled.Close, contentDescription = "Remove $query", tint = OrColors.OnSurfaceMuted)
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(OrColors.Divider))
                    }
                }
            }
        }
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = OrSpacing.sm)) {
                OrEyebrow(text = "Your saved videos", modifier = Modifier.weight(1f))
                if (state.saved.isNotEmpty()) {
                    Text(
                        text = "See all ${state.saved.size}",
                        style = OrType.Caption,
                        color = OrColors.Accent,
                        modifier = Modifier.clickable(role = Role.Button, onClick = onShowSaved),
                    )
                }
            }
            if (state.saved.isEmpty()) {
                Notice("Tap the heart on a video to save it.")
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(OrSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(OrSpacing.md),
                ) {
                    items(state.saved.map { it.toResult() }, key = { it.id }) { video ->
                        ResultCard(result = video, selected = false, onClick = { onSelectSaved(video.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultGrid(state: YouTubeSearchUiState, view: ResultView, onSelect: (String?) -> Unit) {
    if (view == ResultView.Rows) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(OrSpacing.sm)) {
            items(state.shown, key = { it::class.simpleName + it.id }) { result ->
                ResultRow(result = result, selected = result.id == state.selectedId, onClick = { onSelect(result.id) })
            }
        }
        return
    }
    val small = view == ResultView.Small
    LazyVerticalGrid(
        columns = GridCells.Fixed(if (small) 5 else 3),
        horizontalArrangement = Arrangement.spacedBy(if (small) OrSpacing.sm else OrSpacing.md),
        verticalArrangement = Arrangement.spacedBy(if (small) OrSpacing.sm else OrSpacing.md),
    ) {
        items(state.shown, key = { it::class.simpleName + it.id }) { result ->
            ResultCard(result = result, selected = result.id == state.selectedId, onClick = { onSelect(result.id) }, compact = small)
        }
    }
}

/** List view: a small picture on the left, the title and its line on the right. */
@Composable
private fun ResultRow(result: SearchResult, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(OrShapes.Small)
            .background(OrColors.Surface)
            .then(if (selected) Modifier.border(3.dp, OrColors.Accent, OrShapes.Small) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(OrSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(OrSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Thumbnail(result, modifier = Modifier.width(144.dp), showBadge = true)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title(result), style = OrType.Body, color = OrColors.OnBackground, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(text = subtitle(result), style = OrType.Caption, color = OrColors.OnSurfaceMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** One result: a 16:9 picture with its badge, then a two-line title and one line under it. */
@Composable
private fun ResultCard(result: SearchResult, selected: Boolean, onClick: () -> Unit, compact: Boolean = false) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(OrShapes.Small)
            .background(OrColors.Surface)
            .then(if (selected) Modifier.border(3.dp, OrColors.Accent, OrShapes.Small) else Modifier)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Thumbnail(result, modifier = Modifier.fillMaxWidth(), showBadge = !compact || result !is SearchResult.PlaylistResult)
        Column(modifier = Modifier.padding(horizontal = if (compact) OrSpacing.sm else OrSpacing.md, vertical = if (compact) OrSpacing.xs else OrSpacing.sm)) {
            Text(
                text = title(result),
                style = if (compact) OrType.Caption else OrType.Body,
                color = OrColors.OnBackground,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle(result),
                style = OrType.Caption,
                color = OrColors.OnSurfaceMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Thumbnail(result: SearchResult, modifier: Modifier = Modifier, showBadge: Boolean = true) {
    Box(modifier = modifier.aspectRatio(16f / 9f).clip(OrShapes.Small).background(OrColors.SurfaceRaised)) {
        val picture = when (result) {
            is SearchResult.VideoResult -> result.thumbnailUrl
            is SearchResult.ChannelResult -> result.thumbnailUrl
            is SearchResult.PlaylistResult -> result.thumbnailUrl
        }
        if (picture.isBlank() && result !is SearchResult.VideoResult) {
            // Added channels and playlists keep no picture: a disc with the first letter instead.
            Box(
                modifier = Modifier.align(Alignment.Center).fillMaxHeight(0.6f).aspectRatio(1f).clip(CircleShape).background(OrColors.Accent),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = title(result).trim().take(1).uppercase(),
                    style = OrType.ScreenTitle,
                    color = OrColors.OnAccent,
                )
            }
        } else when (result) {
            is SearchResult.ChannelResult -> AsyncImage(
                model = result.thumbnailUrl,
                contentDescription = result.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.align(Alignment.Center).fillMaxHeight(0.7f).aspectRatio(1f).clip(CircleShape),
            )
            else -> AsyncImage(
                model = (result as? SearchResult.VideoResult)?.thumbnailUrl ?: (result as SearchResult.PlaylistResult).thumbnailUrl,
                contentDescription = title(result),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        badge(result)?.takeIf { showBadge }?.let { text ->
            OrOverlayBadge(text = text, style = OrType.Caption, modifier = Modifier.align(Alignment.BottomEnd).padding(OrSpacing.sm))
        }
    }
}

private fun title(result: SearchResult) = when (result) {
    is SearchResult.VideoResult -> result.title
    is SearchResult.ChannelResult -> result.name
    is SearchResult.PlaylistResult -> result.title
}

private fun subtitle(result: SearchResult) = when (result) {
    is SearchResult.VideoResult -> listOfNotNull(result.channelName.ifEmpty { null }, result.publishedText).joinToString(" · ")
    is SearchResult.ChannelResult -> result.detail ?: "Channel"
    is SearchResult.PlaylistResult -> result.channelName ?: "Playlist"
}

private fun badge(result: SearchResult): String? = when (result) {
    is SearchResult.VideoResult -> result.durationSec.takeIf { it > 0 }?.let(TimeFormat::elapsed)
    is SearchResult.PlaylistResult -> result.videoCount?.let { "$it videos" } ?: "Playlist"
    is SearchResult.ChannelResult -> null
}

/** The selected result, with what can be done with it. All buttons share the panel's width. */
@Composable
private fun PreviewPanel(
    result: SearchResult,
    saved: Boolean,
    savedType: VideoType?,
    source: ResolvedSource?,
    added: ContentSource?,
    onStart: (SearchResult.VideoResult) -> Unit,
    onToggleSaved: (SearchResult.VideoResult) -> Unit,
    onSetSavedType: (VideoType) -> Unit,
    onOpenSource: (Long) -> Unit,
    onAdd: (ResolvedSource) -> Unit,
    modifier: Modifier = Modifier,
    onAddToMountainBike: (SearchResult.VideoResult) -> Unit = {},
) {
    // The details scroll and the buttons stay pinned under them, so Start ride is always on
    // screen, however many rows the Type picker adds once a video is saved.
    Column(
        modifier = modifier.clip(OrShapes.Medium).background(OrColors.Surface).padding(OrSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(OrSpacing.sm),
    ) {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(OrSpacing.sm),
        ) {
            Thumbnail(result, modifier = Modifier.fillMaxWidth())
            Text(
                text = title(result),
                style = OrType.Subtitle,
                color = OrColors.OnBackground,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = OrSpacing.xs),
            )
            Text(text = subtitle(result), style = OrType.Caption, color = OrColors.OnSurfaceMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (savedType != null) {
                // Saved videos start with a guessed type; two equal rows of two let the rider fix it.
                OrEyebrow(text = "Type", modifier = Modifier.padding(top = OrSpacing.sm))
                VideoType.entries.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(OrSpacing.sm)) {
                        pair.forEach { type ->
                            OrChip(
                                text = type.label,
                                selected = savedType == type,
                                onClick = { onSetSavedType(type) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
        if (result is SearchResult.VideoResult) {
            OrAccentButton(text = "Start ride", onClick = { onStart(result) }, modifier = Modifier.fillMaxWidth())
            OrSecondaryButton(
                text = if (saved) "Saved" else "Save",
                icon = if (saved) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                onClick = { onToggleSaved(result) },
                modifier = Modifier.fillMaxWidth(),
            )
            OrSecondaryButton(
                text = if (savedType == VideoType.MountainBike) "In Mountain bike" else "Add to Mountain bike",
                onClick = { onAddToMountainBike(result) },
                enabled = savedType != VideoType.MountainBike,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        val what = if (result is SearchResult.PlaylistResult) "playlist" else "channel"
        if (added != null) {
            // Already in the shared list: open its videos (the channel page Classes uses). The
            // main action for a channel or playlist; secondary under a video's Start ride.
            if (result is SearchResult.VideoResult) {
                OrSecondaryButton(text = "Open $what", onClick = { onOpenSource(added.id) }, modifier = Modifier.fillMaxWidth())
            } else {
                OrAccentButton(text = "Open $what", onClick = { onOpenSource(added.id) }, modifier = Modifier.fillMaxWidth())
            }
        } else if (source != null) {
            OrSecondaryButton(text = "Add $what", onClick = { onAdd(source) }, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Picks which list a new channel or playlist joins: Scenic rides or Spin classes. */
@Composable
private fun AddSourceDialog(source: ResolvedSource, onAdd: (ContentCategory) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OrColors.Surface,
        shape = OrShapes.Medium,
        title = { Text(text = "Add ${source.displayName}", style = OrType.Title, color = OrColors.OnBackground, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(OrSpacing.md)) {
                Text(text = "Everyone on the bike will see its videos in:", style = OrType.Body, color = OrColors.OnSurfaceMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(OrSpacing.md)) {
                    OrAccentButton(text = "Scenic rides", onClick = { onAdd(ContentCategory.Scenic) }, modifier = Modifier.weight(1f))
                    OrAccentButton(text = "Spin classes", onClick = { onAdd(ContentCategory.Workout) }, modifier = Modifier.weight(1f))
                }
                OrAccentButton(text = "Mountain bike", onClick = { onAdd(ContentCategory.MountainBike) }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { OrSecondaryButton(text = "Cancel", onClick = onDismiss) },
    )
}

/** The optional YouTube Data API key search falls back to. One for the whole bike. */
@Composable
private fun ApiKeyDialog(hasKey: Boolean, onSave: (String) -> Unit, onRemove: () -> Unit, onDismiss: () -> Unit) {
    var key by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OrColors.Surface,
        shape = OrShapes.Medium,
        title = { Text(text = "YouTube key", style = OrType.Title, color = OrColors.OnBackground) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(OrSpacing.md)) {
                Text(
                    text = "Search works without a key. If it ever stops working, a free YouTube Data API key from " +
                        "Google Cloud keeps it going (about 100 searches a day). It stays on this bike.",
                    style = OrType.Body,
                    color = OrColors.OnSurfaceMuted,
                )
                OrTextField(
                    value = key,
                    onValueChange = { key = it },
                    placeholder = if (hasKey) "Paste a new key to replace it" else "Paste your key",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { OrAccentButton(text = "Save", enabled = key.isNotBlank(), onClick = { onSave(key) }) },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(OrSpacing.sm)) {
                if (hasKey) OrSecondaryButton(text = "Remove key", onClick = onRemove)
                OrSecondaryButton(text = "Cancel", onClick = onDismiss)
            }
        },
    )
}
