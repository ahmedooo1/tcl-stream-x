package fr.ahmad.tclstreamx.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import fr.ahmad.tclstreamx.ui.components.AppIcons
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import coil.request.ImageRequest
import fr.ahmad.tclstreamx.R
import fr.ahmad.tclstreamx.TclApp
import fr.ahmad.tclstreamx.data.db.ChannelEntity
import fr.ahmad.tclstreamx.data.db.ContentKind
import fr.ahmad.tclstreamx.data.db.StreamStatus
import fr.ahmad.tclstreamx.data.db.VodProgressEntity
import fr.ahmad.tclstreamx.data.xtream.XtreamRepository
import fr.ahmad.tclstreamx.player.PlayItem
import fr.ahmad.tclstreamx.player.PlaybackController
import fr.ahmad.tclstreamx.ui.components.AppIcon
import fr.ahmad.tclstreamx.ui.components.ChannelLogo
import fr.ahmad.tclstreamx.ui.components.Clock
import fr.ahmad.tclstreamx.ui.components.ProgressLine
import fr.ahmad.tclstreamx.ui.components.StatusDot
import fr.ahmad.tclstreamx.ui.components.TallyCard
import fr.ahmad.tclstreamx.ui.components.TallyRow
import fr.ahmad.tclstreamx.ui.nav.Navigator
import fr.ahmad.tclstreamx.ui.nav.Routes
import fr.ahmad.tclstreamx.ui.nav.SECTIONS
import fr.ahmad.tclstreamx.ui.nav.Section
import fr.ahmad.tclstreamx.ui.theme.LocalTallyType
import fr.ahmad.tclstreamx.ui.theme.Palette
import fr.ahmad.tclstreamx.ui.theme.isCompactWidth
import fr.ahmad.tclstreamx.ui.theme.isTv
import kotlinx.coroutines.delay
import java.io.IOException
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import fr.ahmad.tclstreamx.ui.components.restoreListFocus

/**
 * What the stage at the top of Home shows: the item the focus is on (or, on a phone, the featured
 * one). A wide picture fills the stage; a channel logo or a section icon sits in its own light.
 */
@Stable
private data class Spot(
    val key: String,
    val title: String,
    val meta: String?,
    val image: String?,
    /** True for a poster or a backdrop that can be cropped to fill the stage. */
    val picture: Boolean,
    val accent: Color,
    val icon: ImageVector? = null,
    /** Xtream movie or series reference whose summary and backdrop are fetched after a short dwell. */
    val detailsUrl: String? = null,
    val onPlay: () -> Unit,
)

@Stable
private class SpotState {
    var current by mutableStateOf<Spot?>(null)
}

/**
 * Home, in two layers. On top, a stage: the focused title in large, its summary, and its picture
 * filling the screen behind. Below, rows: continue watching, the sections, then what the user's
 * own sources hold (newest films and series, best rated), and the channels people come back to.
 * On a TV the stage stays in place while the rows scroll under it.
 */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(navigator: Navigator, playback: PlaybackController, live: LiveViewModel) {
    val context = LocalContext.current
    val c = (context.applicationContext as TclApp).container
    val type = LocalTallyType.current
    val compact = isCompactWidth()
    val tv = isTv()
    val dao = c.db.channels()
    // Kept between visits: coming back to Home shows its rows at once instead of loading them again.
    val home = remember { HomeData.of(c) }
    val recent by home.recent.collectAsState()
    val favorites by home.favorites.collectAsState()
    val news by home.news.collectAsState()
    val sports by home.sports.collectAsState()
    val resume by home.resume.collectAsState()
    val newMovies by home.newMovies.collectAsState()
    val newSeries by home.newSeries.collectAsState()
    val topMovies by home.topMovies.collectAsState()
    val liveCount by home.liveCount.collectAsState()
    val movieCount by home.movieCount.collectAsState()
    val seriesCount by home.seriesCount.collectAsState()
    val playlists by live.playlists.collectAsState()
    val settings by c.settings.settings.collectAsState(initial = null)
    val lastChannel by home.lastChannel.collectAsState()
    val spot = remember { SpotState() }
    val firstItem = remember { FocusRequester() }
    var askExit by remember { mutableStateOf(false) }
    // Back on Home asks before leaving the app (a panel open on Home closes first: its own
    // back handler is registered later and wins).
    BackHandler { askExit = true }
    fun searchFor(q: String) {
        SearchRequest.pending.value = q
        navigator.go(Routes.SEARCH)
    }
    val voice = rememberVoice { text -> searchFor(text) }
    // Up from the first row goes to the search bar, not to the side rail (which is closer on screen).
    val searchFocus = remember { FocusRequester() }
    // Down from the search bar goes back to the rows (to the card last focused), not to the side rail.
    val rowsFocus = remember { FocusRequester() }
    if (askExit) ExitDialog(onStay = { askExit = false })

    var series by remember { mutableStateOf<ChannelEntity?>(null) }
    fun play(ch: ChannelEntity) {
        // A series of an account is not playable itself: its seasons and episodes open instead.
        if (XtreamRepository.isSeries(ch.url)) {
            series = ch
            return
        }
        playback.play(PlayItem.fromChannel(ch, null))
        navigator.openPlayer()
    }
    fun resumeVod(r: VodProgressEntity) {
        playback.play(PlayItem(key = r.key, title = r.title, urls = listOf(r.uri), isLive = false, poster = r.poster))
        navigator.openPlayer()
    }

    // Labels for the spots, resolved once per composition of Home (not on every focus move).
    val liveTag = stringResource(R.string.home_live_tag)
    val resumeTag = stringResource(R.string.home_resume)
    val movieTag = stringResource(R.string.nav_movies)
    val seriesTag = stringResource(R.string.nav_series)
    val groupNames = (newMovies + newSeries + topMovies + recent + favorites + news + sports).associate { it.groupTitle to groupLabel(it.groupTitle) }
    fun channelSpot(ch: ChannelEntity): Spot {
        val group = groupNames[ch.groupTitle]?.takeIf { it.isNotBlank() }
        return when (ch.kind) {
            ContentKind.MOVIE, ContentKind.SERIES -> Spot(
                key = ch.channelKey,
                title = ch.name,
                meta = listOfNotNull(
                    if (ch.kind == ContentKind.MOVIE) movieTag else seriesTag,
                    ch.rating.takeIf { it > 0 }?.let { "★ %.1f".format(Locale.ROOT, it) },
                    ch.addedAt.takeIf { it > 0 }?.let { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it * 1000)) },
                    group,
                ).joinToString("  ·  "),
                image = ch.logo,
                picture = true,
                accent = if (ch.kind == ContentKind.MOVIE) Palette.Ember else Palette.Violet,
                detailsUrl = ch.url,
                onPlay = { play(ch) },
            )
            else -> Spot(
                key = ch.channelKey,
                title = ch.name,
                meta = listOfNotNull(liveTag, group).joinToString("  ·  "),
                image = ch.logo,
                picture = false,
                accent = Palette.Tally,
                onPlay = { play(ch) },
            )
        }
    }
    fun resumeSpot(r: VodProgressEntity) = Spot(
        key = "resume:" + r.key,
        title = r.title,
        meta = resumeTag + "  ·  " + (r.positionMs * 100 / r.durationMs.coerceAtLeast(1)) + " %",
        image = r.poster,
        picture = true,
        accent = Palette.Tally,
        onPlay = { resumeVod(r) },
    )

    val tiles = SECTIONS.filter { it.route != Routes.HOME }
    val subtitles = tiles.associate { s ->
        s.route to when (s.route) {
            Routes.LIVE -> stringResource(R.string.home_tile_channels, liveCount)
            Routes.MOVIES -> if (movieCount > 0) stringResource(R.string.home_tile_titles, movieCount) else stringResource(R.string.home_tile_public)
            Routes.SERIES -> if (seriesCount > 0) stringResource(R.string.home_tile_titles, seriesCount) else stringResource(R.string.home_tile_public)
            Routes.SPORTS -> stringResource(R.string.home_tile_matches)
            Routes.ANIMATION -> stringResource(R.string.home_tile_public)
            Routes.LOCAL -> stringResource(R.string.home_tile_local)
            Routes.SEARCH -> stringResource(R.string.home_tile_search)
            Routes.PLAYLISTS -> stringResource(R.string.home_tile_playlists, playlists.size)
            else -> stringResource(R.string.home_tile_settings)
        }
    }
    val sectionNames = tiles.associate { it.route to stringResource(it.label) }
    fun sectionSpot(s: Section) = Spot(
        key = "section:" + s.route,
        title = sectionNames.getValue(s.route),
        meta = subtitles[s.route],
        image = null,
        picture = false,
        accent = accentOf(s.route),
        icon = s.icon,
        onPlay = { navigator.go(s.route) },
    )

    // Before any focus (and on a phone, where touch never focuses), the stage shows the most
    // relevant item: what was being watched, else the newest title, else the last channel.
    val featured: Spot? = resume.firstOrNull()?.let(::resumeSpot)
        ?: newMovies.firstOrNull { it.logo != null }?.let(::channelSpot)
        ?: newSeries.firstOrNull { it.logo != null }?.let(::channelSpot)
        ?: lastChannel?.let(::channelSpot)
        ?: recent.firstOrNull()?.let(::channelSpot)

    val posterWidth: Dp = if (compact) 108.dp else 118.dp
    val wideWidth: Dp = if (compact) 200.dp else 236.dp
    val tileWidth: Dp = if (compact) 160.dp else 186.dp

    // Rows in order; the first item of the first row takes the focus on a TV.
    // A source can list the same title twice (one entry per category): lists keyed by title must
    // hold each key once, or Compose stops the app ("Key ... was already used").
    fun List<ChannelEntity>.once() = distinctBy { it.channelKey }
    val rows = buildList<HomeRow> {
        if (lastChannel != null || resume.isNotEmpty()) add(HomeRow.Continue)
        add(HomeRow.Sections)
        if (newMovies.isNotEmpty()) add(HomeRow.Posters(R.string.home_new_movies, newMovies.once()))
        if (newSeries.isNotEmpty()) add(HomeRow.Posters(R.string.home_new_series, newSeries.once()))
        if (topMovies.isNotEmpty()) add(HomeRow.Posters(R.string.home_top_rated, topMovies.once()))
        if (recent.isNotEmpty()) add(HomeRow.Channels(R.string.home_recent, recent.once()))
        if (favorites.isNotEmpty()) add(HomeRow.Channels(R.string.home_favorites, favorites.once()))
        if (news.isNotEmpty()) add(HomeRow.Channels(R.string.home_news, news.once()))
        if (sports.isNotEmpty()) add(HomeRow.Channels(R.string.home_free_sports, sports.once()))
    }
    val resumeOnce = resume.distinctBy { it.key }

    // Remote only: on a phone, requesting focus would scroll rows and crop the first cards.
    // The first frame can come before the cards are attached (cold start while the catalog installs):
    // retry for a moment instead of leaving the focus on the rail.
    LaunchedEffect(tv) {
        if (!tv) return@LaunchedEffect
        repeat(30) {
            withFrameNanos { }
            if (runCatching { firstItem.requestFocus() }.isSuccess) return@LaunchedEffect
            delay(50)
        }
    }

    fun LazyListScope.rowItems(inner: BringIntoViewSpec?) {
        rows.forEachIndexed { rowIndex, row ->
            val first = rowIndex == 0
            fun Modifier.firstFocus(i: Int) = if (first && i == 0) focusRequester(firstItem) else this
            when (row) {
                HomeRow.Continue -> item(key = "continue") {
                    RowShelf(stringResource(R.string.home_continue), inner) {
                        lastChannel?.let { ch ->
                            item(key = "live:" + ch.channelKey) {
                                LiveResumeCard(ch, Modifier.width(wideWidth).firstFocus(0), onFocus = { spot.current = channelSpot(ch) }) { play(ch) }
                            }
                        }
                        itemsIndexed(resumeOnce, key = { _, r -> r.key }) { i, r ->
                            val index = i + if (lastChannel != null) 1 else 0
                            ResumeCard(
                                r, Modifier.width(wideWidth).firstFocus(index),
                                onFocus = { spot.current = resumeSpot(r) },
                                onLongClick = { forgetResume(c, r.key) },
                            ) { resumeVod(r) }
                        }
                    }
                }
                HomeRow.Sections -> item(key = "sections") {
                    RowShelf(stringResource(R.string.home_sections), inner) {
                        itemsIndexed(tiles, key = { _, s -> s.route }) { i, s ->
                            SectionCard(
                                s, sectionNames.getValue(s.route), subtitles.getValue(s.route),
                                Modifier.width(tileWidth).firstFocus(i),
                                onFocus = { spot.current = sectionSpot(s) },
                            ) { navigator.go(s.route) }
                        }
                    }
                }
                is HomeRow.Posters -> item(key = "posters:" + row.title) {
                    RowShelf(stringResource(row.title), inner) {
                        itemsIndexed(row.list, key = { _, ch -> ch.channelKey }) { i, ch ->
                            PosterCard(
                                ch, Modifier.width(posterWidth).firstFocus(i),
                                onFocus = { spot.current = channelSpot(ch) },
                                onLongClick = { toggleFavorite(context, c, ch.channelKey) },
                            ) { play(ch) }
                        }
                    }
                }
                is HomeRow.Channels -> item(key = "channels:" + row.title) {
                    RowShelf(stringResource(row.title), inner) {
                        itemsIndexed(row.list, key = { _, ch -> ch.channelKey }) { i, ch ->
                            ChannelTile(ch, Modifier.width(tileWidth).firstFocus(i), onFocus = { spot.current = channelSpot(ch) }) { play(ch) }
                        }
                    }
                }
            }
        }
    }

    val noFocus = remember { SpotState() }
    // Facts that change after the spot was taken (counts once the library is loaded) are read again.
    val refresh: (Spot) -> Spot = { s -> tiles.firstOrNull { "section:" + it.route == s.key }?.let(::sectionSpot) ?: s }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val stageHeight = if (compact) 300.dp else (maxHeight * 0.44f).coerceIn(200.dp, 300.dp)
        // TV: the picture of the focused item stays behind everything while the rows scroll.
        if (!compact) StageBackdrop(spot, featured, Modifier.fillMaxWidth().height(stageHeight + 90.dp))
        if (compact) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Phone: touch never moves a focus, so the stage shows the featured item and
                // scrolls with the page; without one, only the header.
                item(key = "stage") {
                    if (featured == null) {
                        HomeHeader(compact = true, Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), onSearch = ::searchFor, voice = voice, searchFocus = searchFocus, rowsFocus = rowsFocus)
                    } else {
                        Box(Modifier.fillMaxWidth().height(stageHeight)) {
                            StageBackdrop(noFocus, featured, Modifier.fillMaxSize())
                            HomeHeader(compact = true, Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), onSearch = ::searchFor, voice = voice, searchFocus = searchFocus, rowsFocus = rowsFocus)
                            StageInfo(noFocus, featured, compact = true, refresh, Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 16.dp))
                        }
                    }
                }
                item(key = "update") { Box(Modifier.padding(horizontal = 16.dp)) { UpdateRow(compactBanner = true) } }
                rowItems(null)
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                HomeHeader(compact = false, Modifier.padding(start = 36.dp, end = 40.dp, top = 20.dp), onSearch = ::searchFor, voice = voice, searchFocus = searchFocus, rowsFocus = rowsFocus)
                UpdateRow(compactBanner = true)
                StageInfo(spot, featured, compact = false, refresh, Modifier.fillMaxWidth().height(stageHeight - 70.dp).padding(start = 36.dp, end = 40.dp))
                // The focused row always comes to the top of the list, under the stage, instead
                // of stopping half cut; inside a row, scrolling keeps its usual behaviour.
                val rowsDefault = LocalBringIntoViewSpec.current
                val density = LocalDensity.current
                val toTop = remember(density) { RowToTop(with(density) { 40.dp.toPx() }) }
                CompositionLocalProvider(LocalBringIntoViewSpec provides toTop) {
                    LazyColumn(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .focusRequester(rowsFocus)
                            .focusProperties { exit = { dir -> if (dir == androidx.compose.ui.focus.FocusDirection.Up) searchFocus else FocusRequester.Default } }
                            .restoreListFocus(),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 400.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        rowItems(rowsDefault)
                    }
                }
            }
        }
        series?.let { show ->
            SeriesPanel(show, Modifier.align(Alignment.CenterEnd), onClose = { series = null }) { item ->
                playback.play(item)
                navigator.openPlayer()
            }
        }
    }
}

private sealed interface HomeRow {
    data object Continue : HomeRow
    data object Sections : HomeRow
    data class Posters(val title: Int, val list: List<ChannelEntity>) : HomeRow
    data class Channels(val title: Int, val list: List<ChannelEntity>) : HomeRow
}

@Composable
private fun HomeHeader(compact: Boolean, modifier: Modifier, onSearch: (String) -> Unit, voice: Voice, searchFocus: FocusRequester, rowsFocus: FocusRequester) {
    val type = LocalTallyType.current
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.logo_mark), contentDescription = null, modifier = Modifier.size(if (compact) 34.dp else 38.dp))
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.app_name), style = type.title, maxLines = 1)
        Spacer(Modifier.width(if (compact) 12.dp else 28.dp))
        // Search within reach: one press up from the first row on a TV.
        SearchBar(compact, onSearch, voice, searchFocus, rowsFocus)
        Spacer(Modifier.weight(1f))
        Clock()
    }
}

/**
 * A search bar that opens in place: pressed, it widens into a text field (the TV keyboard opens);
 * the microphone next to it searches by voice. The words go to the search screen.
 */
@Composable
private fun SearchBar(compact: Boolean, onSubmit: (String) -> Unit, voice: Voice, searchFocus: FocusRequester, rowsFocus: FocusRequester) {
    val toRows = Modifier.focusProperties { down = rowsFocus }
    val type = LocalTallyType.current
    var open by remember { mutableStateOf(false) }
    val h = if (compact) 40.dp else 46.dp
    val width by androidx.compose.animation.core.animateDpAsState(
        if (open) (if (compact) 230.dp else 560.dp) else (if (compact) 44.dp else 300.dp),
        animationSpec = tween(180),
        label = "search",
    )
    val shape = RoundedCornerShape(h / 2)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(width).height(h)) {
            if (!open) {
                val v = voice.state
                // While listening the bar shows the words as they come; after a failure, why.
                val label = when {
                    v.listening -> v.partial.ifBlank { stringResource(R.string.voice_listening) }
                    v.message != null -> v.message!!
                    else -> stringResource(R.string.home_search)
                }
                TallyRow(onClick = { open = true }, modifier = Modifier.fillMaxSize().focusRequester(searchFocus).then(toRows)) {
                    Row(Modifier.align(Alignment.CenterStart).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(AppIcons.Search, Palette.TextDim, size = 20.dp)
                        if (!compact) {
                            Spacer(Modifier.width(12.dp))
                            Text(
                                label,
                                style = type.title.copy(color = if (v.listening) Palette.Text else if (v.message != null) Palette.Caution else Palette.TextDim),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            } else {
                val focus = remember { FocusRequester() }
                var text by remember { mutableStateOf("") }
                var hadFocus by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
                fun done() {
                    open = false
                    if (text.isNotBlank()) onSubmit(text.trim())
                }
                androidx.compose.foundation.text.BasicTextField(
                    value = text,
                    onValueChange = { text = it.take(200) },
                    singleLine = true,
                    textStyle = type.body.copy(color = Palette.Text),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(Palette.Tally),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { done() }, onDone = { done() }),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (text.isEmpty()) Text(stringResource(R.string.voice_prompt), style = type.body.copy(color = Palette.TextFaint), maxLines = 1)
                            inner()
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Palette.Raised, shape)
                        .border(2.dp, Palette.Tally, shape)
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                        .focusRequester(focus)
                        .then(toRows)
                        .onFocusChanged {
                            if (it.isFocused) hadFocus = true
                            else if (hadFocus && open) done()
                        },
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        VoiceButton(voice, h, toRows)
    }
}

/**
 * The stage picture. It follows the focus after a short dwell, so holding a direction key does
 * not load every poster it passes; pictures cross-fade, colours ease.
 */
@Composable
private fun StageBackdrop(state: SpotState, featured: Spot?, modifier: Modifier) {
    val target = state.current ?: featured
    var shown by remember { mutableStateOf(target) }
    var wide by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(target?.key) {
        delay(if (shown == null) 0L else 260L)
        shown = target
    }
    // A panel's wide picture (16:9) is better than a cropped poster; fetched after a longer dwell.
    val c = (LocalContext.current.applicationContext as TclApp).container
    LaunchedEffect(shown?.key) {
        wide = null
        val url = shown?.detailsUrl ?: return@LaunchedEffect
        delay(500)
        wide = runCatching { stageDetails(c, url)?.backdrop }.getOrNull()
    }
    val s = shown
    val accent by animateColorAsState(s?.accent ?: Palette.Tally, animationSpec = tween(400), label = "stageAccent")
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val context = LocalContext.current
    Box(modifier) {
        // A light of the item's colour from the far corner, under the picture.
        Box(
            Modifier.fillMaxSize().drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(accent.copy(alpha = 0.30f), Color.Transparent),
                        center = Offset(if (rtl) size.width * 0.15f else size.width * 0.85f, size.height * 0.25f),
                        radius = size.maxDimension * 0.55f,
                    )
                )
            }
        )
        val image = wide ?: s?.image
        if (s != null && image != null && s.picture) {
            val request = remember(image) {
                ImageRequest.Builder(context).data(image).crossfade(350).size(1280, 720).build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.align(Alignment.TopEnd).fillMaxWidth(0.68f).fillMaxHeight(),
            )
        } else if (s != null && image != null) {
            // A channel logo is never stretched: it sits large in the light.
            ChannelLogo(
                image, s.title,
                Modifier.align(Alignment.CenterEnd).padding(end = 90.dp, bottom = 40.dp).size(width = 260.dp, height = 150.dp),
            )
        } else if (s?.icon != null) {
            AppIcon(s.icon, accent.copy(alpha = 0.22f), size = 240.dp, modifier = Modifier.align(Alignment.CenterEnd).offset(x = if (rtl) (-40).dp else 40.dp))
        }
        // Legibility of the text side and a soft landing into the rows.
        val side = listOf(Palette.Ink, Palette.Ink.copy(alpha = 0.85f), Color.Transparent)
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(if (rtl) side.reversed() else side, startX = 0f)))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Palette.Ink.copy(alpha = 0.6f), Palette.Ink))))
    }
}

/** Title, facts and summary of the focused item, in the reading side of the stage. */
@Composable
private fun StageInfo(state: SpotState, featured: Spot?, compact: Boolean, refresh: (Spot) -> Spot, modifier: Modifier) {
    val type = LocalTallyType.current
    val c = (LocalContext.current.applicationContext as TclApp).container
    val s = (state.current ?: featured)?.let(refresh)
    var plot by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(s?.key) {
        plot = null
        val url = s?.detailsUrl ?: return@LaunchedEffect
        delay(500)
        plot = runCatching { stageDetails(c, url)?.plot }.getOrNull()
    }
    Column(modifier, verticalArrangement = Arrangement.Bottom) {
        if (s == null) return@Column
        Column(Modifier.widthIn(max = 560.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // With a summary the title keeps one line, so title, details and summary always fit the stage.
            Text(s.title, style = if (compact) type.headline else type.display, maxLines = if (plot.isNullOrBlank()) 2 else 1, overflow = TextOverflow.Ellipsis)
            s.meta?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = type.label.copy(color = s.accent), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            plot?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = type.bodySmall.copy(color = Palette.Text), maxLines = if (compact) 3 else 2, overflow = TextOverflow.Ellipsis)
            }
            if (compact) {
                // Touch: the stage itself is a button.
                TallyRow(onClick = s.onPlay, modifier = Modifier.padding(top = 4.dp).width(170.dp).height(44.dp)) {
                    Text("▶  " + stringResource(R.string.vod_play), style = type.title, modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 14.dp))
                }
            }
        }
    }
}

private class StageDetails(val plot: String?, val backdrop: String?)

private suspend fun stageDetails(c: fr.ahmad.tclstreamx.AppContainer, url: String): StageDetails? = try {
    if (XtreamRepository.isSeries(url)) c.xtream.seriesInfo(url).let { StageDetails(it.plot, it.backdrop) }
    else c.xtream.movieInfo(url)?.let { StageDetails(it.plot, it.backdrop) }
} catch (e: IOException) {
    null
}

/** Each section has its own light. */
private fun accentOf(route: String): Color = when (route) {
    Routes.LIVE -> Palette.Tally
    Routes.MOVIES -> Palette.Ember
    Routes.SERIES -> Palette.Violet
    Routes.SPORTS -> Palette.Signal
    Routes.ANIMATION -> Palette.Cyan
    Routes.LOCAL -> Palette.Caution
    Routes.SEARCH -> Palette.Rose
    else -> Palette.TextDim
}

/** Title over one horizontal row of cards; the row remembers its focused card. */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
private fun RowShelf(title: String, inner: BringIntoViewSpec?, content: LazyListScope.() -> Unit) {
    val compact = isCompactWidth()
    val side = if (compact) 16.dp else 36.dp
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = LocalTallyType.current.title, modifier = Modifier.padding(horizontal = side))
        val row = @Composable {
            LazyRow(
                Modifier.fillMaxWidth().restoreListFocus(),
                contentPadding = PaddingValues(horizontal = side, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
        if (inner != null) CompositionLocalProvider(LocalBringIntoViewSpec provides inner) { row() } else row()
    }
}

/**
 * Brings the focused card's row to the top of the list: the card goes [above] px below the top,
 * which leaves room for the row title.
 */
@OptIn(ExperimentalFoundationApi::class)
private class RowToTop(private val above: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = offset - above
}

@Composable
private fun SectionCard(section: Section, label: String, subtitle: String, modifier: Modifier, onFocus: () -> Unit, onClick: () -> Unit) {
    val type = LocalTallyType.current
    val accent = accentOf(section.route)
    TallyCard(onClick = onClick, onFocus = onFocus, modifier = modifier.height(92.dp)) { focused ->
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(accent.copy(alpha = if (focused) 0.34f else 0.18f), Color.Transparent))))
        AppIcon(section.icon, accent.copy(alpha = if (focused) 0.30f else 0.12f), size = 74.dp, modifier = Modifier.align(Alignment.BottomEnd).offset(x = 14.dp, y = 16.dp))
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            AppIcon(section.icon, accent, size = 22.dp)
            Column {
                Text(label, style = type.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = type.mono.copy(color = if (focused) Palette.Text else Palette.TextDim), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Portrait poster (2:3) of a film or a series. */
@Composable
private fun PosterCard(ch: ChannelEntity, modifier: Modifier, onFocus: () -> Unit, onLongClick: () -> Unit, onClick: () -> Unit) {
    val type = LocalTallyType.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TallyCard(onClick = onClick, onFocus = onFocus, onLongClick = onLongClick, modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f)) {
            Box(Modifier.fillMaxSize().background(Palette.Raised)) {
                Text(initialsOf(ch.name), style = type.numeral.copy(color = Palette.TextFaint), modifier = Modifier.align(Alignment.Center))
                if (ch.logo != null) {
                    AsyncImage(model = ch.logo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                if (ch.rating > 0) {
                    Text(
                        "★ %.1f".format(Locale.ROOT, ch.rating),
                        style = type.mono.copy(color = Palette.Text),
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp).background(Palette.Ink.copy(alpha = 0.7f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Text(ch.name, style = type.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The last live channel, first in "continue watching". */
@Composable
private fun LiveResumeCard(ch: ChannelEntity, modifier: Modifier, onFocus: () -> Unit, onClick: () -> Unit) {
    val type = LocalTallyType.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TallyCard(onClick = onClick, onFocus = onFocus, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Palette.Tally.copy(alpha = 0.30f), Palette.Graphite))))
            ChannelLogo(ch.logo, ch.name, Modifier.align(Alignment.Center).fillMaxWidth(0.55f).fillMaxHeight(0.55f))
            Row(
                Modifier.align(Alignment.TopStart).padding(8.dp).background(Palette.Tally, RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(Palette.Ink))
                Spacer(Modifier.width(5.dp))
                Text(stringResource(R.string.home_live_tag), style = type.mono.copy(color = Palette.Ink))
            }
        }
        Text(ch.name, style = type.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ResumeCard(r: VodProgressEntity, modifier: Modifier, onFocus: () -> Unit, onLongClick: () -> Unit, onClick: () -> Unit) {
    val type = LocalTallyType.current
    // Long press (remote: hold OK): remove from "continue watching".
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TallyCard(onClick = onClick, onFocus = onFocus, onLongClick = onLongClick, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
            Box(Modifier.fillMaxSize().background(Palette.Raised)) {
                if (r.poster != null) {
                    AsyncImage(model = r.poster, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                ProgressLine(r.positionMs.toFloat() / r.durationMs.coerceAtLeast(1), Modifier.align(Alignment.BottomCenter).fillMaxWidth())
            }
        }
        Text(r.title, style = type.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun ChannelTile(ch: ChannelEntity, modifier: Modifier = Modifier, onFocus: (() -> Unit)? = null, onClick: () -> Unit) {
    val type = LocalTallyType.current
    TallyCard(onClick = onClick, onFocus = onFocus, modifier = modifier) { focused ->
        Column {
            Box(Modifier.fillMaxWidth().height(92.dp)) {
                ChannelLogo(ch.logo, ch.name, Modifier.fillMaxSize().padding(14.dp))
                StatusDot(StreamStatus.of(ch.status), Modifier.align(Alignment.TopEnd).padding(8.dp))
            }
            Text(
                ch.name,
                style = type.body.copy(color = if (focused) Palette.Text else Palette.TextDim),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
}
