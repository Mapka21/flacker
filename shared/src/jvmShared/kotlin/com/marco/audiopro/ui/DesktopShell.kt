package com.marco.audiopro.ui

import com.marco.audiopro.ui.components.textInput
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import com.marco.audiopro.data.CustomCovers
import com.marco.audiopro.ui.components.NewPlaylistFlow
import com.marco.audiopro.ui.components.volumeWheel
import com.marco.audiopro.ui.theme.Fonts
import kotlinx.coroutines.flow.MutableSharedFlow
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MoreHoriz
import com.marco.audiopro.ui.components.AppMenu
import com.marco.audiopro.ui.components.AppMenuItem
import com.marco.audiopro.ui.components.Tip
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.marco.audiopro.core.LocalApp
import com.marco.audiopro.player.RepeatMode
import com.marco.audiopro.ui.components.AmbientBackground
import com.marco.audiopro.ui.components.ConnectToast
import com.marco.audiopro.ui.components.CoverArt
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.automirrored.filled.LastPage
import androidx.compose.material.icons.automirrored.filled.ViewSidebar
import androidx.compose.ui.unit.DpOffset
import com.marco.audiopro.ui.components.SongMenu
import com.marco.audiopro.ui.components.onRightClick
import androidx.compose.material.icons.filled.UnfoldMore
import com.marco.audiopro.ui.components.ConnectGreen
import com.marco.audiopro.ui.components.DevicesButton
import com.marco.audiopro.ui.components.RemoteBadge
import com.marco.audiopro.ui.components.FlackerLogo
import com.marco.audiopro.ui.components.LyricsPane
import com.marco.audiopro.ui.components.SegmentedControl
import com.marco.audiopro.ui.screens.SeekBar
import com.marco.audiopro.ui.components.LikeButton
import com.marco.audiopro.ui.components.Load
import com.marco.audiopro.ui.components.RemotePlaybackBanner
import com.marco.audiopro.ui.components.bouncyClick
import com.marco.audiopro.ui.components.formatDuration
import com.marco.audiopro.ui.components.formatMs
import com.marco.audiopro.ui.components.glass
import com.marco.audiopro.ui.components.PlayPauseIcon
import com.marco.audiopro.ui.components.hoverHighlight
import com.marco.audiopro.ui.components.rememberLoad
import com.marco.audiopro.ui.screens.AppleBar
import com.marco.audiopro.ui.theme.Display
import com.marco.audiopro.ui.theme.Hifi
import com.marco.audiopro.ui.theme.Mono
import kotlin.math.roundToInt

/** Paneles flotantes de la PC: vidrio oscuro con esquinas grandes. */
private val PanelShape = RoundedCornerShape(26.dp)
private fun Modifier.panel() = this.glass(PanelShape, Color.Black.copy(alpha = 0.30f))

/**
 * Cáscara de PC: barra lateral | contenido | Reproduciendo + A continuación, todo en paneles
 * de vidrio flotando sobre el fondo vivo. En ventanas angostas la columna derecha se vuelve
 * una píldora flotante.
 * @param onMiniPlayer si no es null, aparece el botón para pasar al miniplayer (iPod).
 */
@Composable
fun DesktopRoot(nav: NavHostController = rememberNavController(), onMiniPlayer: (() -> Unit)? = null) =
    MarcoGate { DesktopShell(nav, onMiniPlayer) }

/**
 * Atrás/adelante que llegan de fuera de Compose: los botones laterales del mouse (los lee la
 * ventana con AWT) y Alt+←/→. `true` = adelante.
 */
object DesktopHistory {
    val events = MutableSharedFlow<Boolean>(extraBufferCapacity = 8)
}

@Composable
private fun DesktopShell(nav: NavHostController, onMiniPlayer: (() -> Unit)?) {
    val c = LocalApp.current
    val entry by nav.currentBackStackEntryAsState()
    val dest = entry?.destination
    val playback by c.player.state.collectAsState()
    val onPlayer = dest.isIn(PlayerRoute::class)
    // El reproductor completo ocupa toda la ventana: sin barra lateral ni columna derecha,
    // para no repetir la misma información dos veces.
    // Sin resorte: un resorte se pasa de 0 y un padding negativo tumba la app.
    val pad by animateDpAsState(if (onPlayer) 0.dp else 14.dp, tween(260), label = "pad")
    val intensity by animateFloatAsState(if (onPlayer) 1f else 0.75f, tween(500), label = "bg")
    var rightTab by remember { mutableStateOf(0) }
    val search = remember { mutableStateOf("") }

    // Historial tipo navegador: atrás guarda la página para poder ir "adelante" otra vez.
    val forward = remember { mutableStateListOf<Any>() }
    var historyNav by remember { mutableStateOf(false) }
    LaunchedEffect(entry?.id) { if (!historyNav) forward.clear(); historyNav = false }
    val goBack: () -> Unit = {
        val current = entry
        if (nav.previousBackStackEntry != null && current != null) {
            historyNav = true
            current.routeObject()?.let { forward.add(it) }
            nav.popBackStack()
        }
    }
    val goForward: () -> Unit = {
        forward.removeLastOrNull()?.let { historyNav = true; nav.navigate(it) }
    }
    val back by rememberUpdatedState(goBack)
    val fwd by rememberUpdatedState(goForward)
    LaunchedEffect(Unit) { DesktopHistory.events.collect { if (it) fwd() else back() } }

    // Panel derecho escondido = sólo el mini reproductor flotante (en cualquier ancho; se recuerda).
    var rightHidden by remember { mutableStateOf(c.settings.getString("right_hidden") == "1") }
    fun setRightHidden(v: Boolean) { rightHidden = v; c.settings.putString("right_hidden", if (v) "1" else "0") }

    // Sin red, la pantalla de error ofrece ir directo a tus descargas.
    CompositionLocalProvider(
        LocalSearchQuery provides search,
        com.marco.audiopro.ui.components.LocalOpenOffline provides { nav.openTab(DownloadsRoute) },
    ) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Angosta (p. ej. un monitor vertical): el menú se vuelve una tira de íconos para que la
        // columna de Reproduciendo siga cabiendo.
        val rail = maxWidth < 1240.dp
        val wide = maxWidth >= 1000.dp
        if (!Immersive.on) AmbientBackground(playback.current?.coverArt, intensity = intensity)
        // Con barra de título propia, la tira de arriba (botones de ventana) hace de margen superior.
        val chrome = WindowChrome.controls != null
        Column(Modifier.fillMaxSize()) {
        WindowTitleStrip()
        val p = pad.coerceAtLeast(0.dp)
        Row(Modifier.weight(1f).fillMaxWidth().padding(start = p, end = p, bottom = p, top = if (chrome) 0.dp else p)) {
            AnimatedVisibility(
                !onPlayer,
                // Sin recortar: abierta sobre el contenido, la barra se sale de su lugar.
                enter = expandHorizontally(tween(280), clip = false) + fadeIn(),
                exit = shrinkHorizontally(clip = false) + fadeOut(),
                modifier = Modifier.zIndex(2f),
            ) { Row { SidebarSlot(rail, nav, entry, dest); Spacer(Modifier.width(14.dp)) } }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                AnimatedVisibility(!onPlayer, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Column {
                        TopBar(nav, onMiniPlayer, search, dest.isIn(SearchRoute::class), goBack, goForward, canBack = nav.previousBackStackEntry != null, canForward = forward.isNotEmpty())
                        Spacer(Modifier.height(12.dp))
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth().then(if (onPlayer) Modifier else Modifier.panel())) { AppNavHost(nav, Modifier.fillMaxSize()) }
            }
            AnimatedVisibility(
                wide && !rightHidden && playback.current != null && !onPlayer,
                enter = expandHorizontally(tween(280)) + fadeIn(),
                exit = shrinkHorizontally() + fadeOut(),
            ) { Row { Spacer(Modifier.width(14.dp)); RightColumn(nav, rightTab, { rightTab = it }) { setRightHidden(true) } } }
        }
        }
        AnimatedVisibility(
            (!wide || rightHidden) && playback.current != null && !onPlayer,
            enter = slideInVertically(spring(dampingRatio = 0.75f, stiffness = 300f)) { it * 2 } + fadeIn(),
            exit = slideOutVertically { it * 2 } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 30.dp, bottom = 30.dp),
        ) { PillPlayer(nav, onShowPanel = if (wide) ({ setRightHidden(false) }) else null) }
        ConnectToast(Modifier.align(Alignment.BottomCenter).padding(bottom = 34.dp))
        com.marco.audiopro.ui.components.TransfersPill(Modifier.align(Alignment.BottomCenter).padding(bottom = 90.dp))
        com.marco.audiopro.ui.components.UpdateBanner(Modifier.align(Alignment.TopCenter).padding(top = 74.dp))
        com.marco.audiopro.ui.components.IncomingShareDialog()
        com.marco.audiopro.ui.components.PairRequestDialog()
        // Pantalla completa (efectos mezclados + letra) encima de todo.
        androidx.compose.animation.AnimatedVisibility(Immersive.on, enter = fadeIn(tween(500)), exit = fadeOut(tween(300))) {
            ImmersiveScreen { Immersive.on = false }
        }
    }
    }
}

// ------------------------------------------------------------------ barra lateral

private fun NavHostController.openLibrary(tab: Int) = navigate(LibraryRoute(tab)) {
    popUpTo(graph.findStartDestination().id)
    launchSingleTop = true
}

/** 0 = textos del menú a la vista; con la barra en íconos se desvanecen. */
private val LocalSidebarLabels = androidx.compose.runtime.compositionLocalOf { 1f }

/**
 * Lugar de la barra lateral. En modo íconos ocupa 72 dp y, al dejar el mouse encima un momento,
 * se abre completa por encima del contenido (sin moverlo) y se cierra al salir.
 */
@Composable
private fun SidebarSlot(rail: Boolean, nav: NavHostController, entry: NavBackStackEntry?, dest: NavDestination?) {
    var hovered by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(hovered, rail) {
        if (rail && hovered) { kotlinx.coroutines.delay(160); open = true } else open = false
    }
    val collapse by animateFloatAsState(if (rail && !open) 1f else 0f, spring(dampingRatio = 0.86f, stiffness = 520f), label = "rail")
    val full = 236.dp
    val narrow = 72.dp
    val overlay = rail && collapse < 0.999f
    Box(Modifier.width(if (rail) narrow else full).fillMaxHeight()) {
        Box(
            Modifier.wrapContentWidth(Alignment.Start, unbounded = true)
                .width(narrow + (full - narrow) * (1f - collapse)).fillMaxHeight()
                .then(if (overlay) Modifier.shadow(30.dp * (1f - collapse), PanelShape) else Modifier)
                .pointerInput(rail) {
                    awaitPointerEventScope {
                        while (true) {
                            val e = awaitPointerEvent()
                            when (e.type) {
                                PointerEventType.Enter -> hovered = true
                                PointerEventType.Exit -> hovered = false
                            }
                        }
                    }
                },
        ) {
            CompositionLocalProvider(LocalSidebarLabels provides 1f - collapse) {
                Sidebar(nav, entry, dest, solid = overlay)
            }
        }
    }
}

@Composable
private fun Sidebar(nav: NavHostController, entry: NavBackStackEntry?, dest: NavDestination?, solid: Boolean = false) {
    val c = LocalApp.current
    val libTab = if (dest.isIn(LibraryRoute::class)) runCatching { entry?.toRoute<LibraryRoute>()?.tab }.getOrNull() else null
    val lists by c.playlists.lists.collectAsState()
    LaunchedEffect(Unit) { runCatching { c.playlists.refresh() } }
    var creating by remember { mutableStateOf(false) }
    if (creating) NewPlaylistFlow(nav) { creating = false }

    val sections = listOf(
        "Explorar" to listOf(
            SidebarLink(Icons.Default.Home, "Inicio", dest.isIn(HomeRoute::class)) { nav.openTab(HomeRoute) },
            SidebarLink(Icons.Default.Explore, "Descubrir", dest.isIn(DiscoverRoute::class)) { nav.openTab(DiscoverRoute) },
            SidebarLink(Icons.Default.Radio, "Radio", dest.isIn(RadioRoute::class)) { nav.openTab(RadioRoute()) },
        ),
        "Biblioteca" to listOf(
            SidebarLink(Icons.Default.Album, "Álbumes", libTab == 0) { nav.openLibrary(0) },
            SidebarLink(Icons.Default.Person, "Artistas", libTab == 1) { nav.openLibrary(1) },
            SidebarLink(Icons.Default.Category, "Géneros", dest.isIn(GenresRoute::class) || dest.isIn(GenreRoute::class)) { nav.openTab(GenresRoute) },
            SidebarLink(Icons.Default.MusicNote, "Canciones", libTab == 2) { nav.openLibrary(2) },
        ),
        "Mi música" to buildList {
            add(SidebarLink(Icons.Default.Favorite, "Me gusta", dest.isIn(LikedRoute::class)) { nav.openTab(LikedRoute) })
            add(SidebarLink(Icons.Default.LibraryMusic, "Playlists", libTab == 3) { nav.openLibrary(3) })
            if (c.downloads != null) {
                add(SidebarLink(Icons.Default.DownloadForOffline, "Descargas", dest.isIn(DownloadsRoute::class)) { nav.openTab(DownloadsRoute) })
            }
        },
    )

    val labels = LocalSidebarLabels.current
    Column(
        Modifier.fillMaxSize()
            // Abierta encima del contenido: más sólida para que se lea.
            .then(if (solid) Modifier.glass(PanelShape, Color.Black.copy(alpha = 0.82f)) else Modifier.panel())
            .clip(PanelShape).padding(vertical = 22.dp),
    ) {
        // El logo también sirve para arrastrar la ventana.
        FlackerLogo(Modifier.padding(start = 20.dp, end = 22.dp, bottom = 8.dp).windowDragArea(), textAlpha = labels)
        LazyColumn(Modifier.weight(1f)) {
            item { SidebarNavigation(sections) }
            item {
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel("Tus playlists", Modifier.weight(1f))
                    Tip("Nueva playlist") {
                        Box(
                            Modifier.padding(end = 18.dp).size(26.dp).clip(CircleShape).background(Hifi.Glass)
                                .bouncyClick { creating = true },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Default.Add, "Nueva playlist", tint = Hifi.TextDim, modifier = Modifier.size(16.dp)) }
                    }
                }
            }
            items(lists, key = { it.id }) { p ->
                val sel = dest.isIn(PlaylistRoute::class) && runCatching { entry?.toRoute<PlaylistRoute>()?.id }.getOrNull() == p.id
                Row(
                    Modifier.padding(horizontal = 10.dp, vertical = 1.dp).fillMaxWidth().hoverHighlight(sel)
                        .bouncyClick { nav.openPlaylist(p.id) }.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CoverArt(p.coverArt, Modifier.size(28.dp), size = 120, corner = 6.dp, customKey = CustomCovers.playlist(p.id))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        p.name, fontSize = 13.sp, color = if (sel) Hifi.Text else Hifi.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.graphicsLayer { alpha = labels },
                    )
                }
            }
        }
    }
}

private val SidebarHeadingHeight = 30.dp
private val SidebarRowHeight = 36.dp
private val SidebarItemShape = RoundedCornerShape(12.dp)

private data class SidebarLink(val icon: ImageVector, val label: String, val selected: Boolean, val onClick: () -> Unit)

@Composable
private fun SidebarNavigation(sections: List<Pair<String, List<SidebarLink>>>) {
    val density = LocalDensity.current
    val selectedGroup = sections.indexOfFirst { (_, links) -> links.any { it.selected } }
    val selectedOffset = sections.getOrNull(selectedGroup)?.let { (_, links) ->
        val previousRows = sections.take(selectedGroup).sumOf { it.second.size }
        val selectedRow = previousRows + links.indexOfFirst { it.selected }
        with(density) {
            (SidebarHeadingHeight.roundToPx() * (selectedGroup + 1) + SidebarRowHeight.roundToPx() * selectedRow).toFloat()
        }
    }
    val indicatorY = remember { Animatable(selectedOffset ?: 0f) }
    LaunchedEffect(selectedOffset) {
        if (selectedOffset != null) indicatorY.animateTo(selectedOffset, spring(dampingRatio = 0.88f, stiffness = 440f))
    }
    val indicatorAlpha by animateFloatAsState(if (selectedOffset == null) 0f else 1f, tween(140), label = "sidebarIndicator")

    Box(Modifier.fillMaxWidth()) {
        Box(
            Modifier.offset { IntOffset(0, indicatorY.value.roundToInt()) }
                .fillMaxWidth().height(SidebarRowHeight)
                .padding(horizontal = 10.dp, vertical = 1.dp)
                .graphicsLayer { alpha = indicatorAlpha }
                .glass(SidebarItemShape, Hifi.Accent.copy(alpha = 0.16f)),
        )
        Column {
            sections.forEach { (title, links) ->
                SectionLabel(title)
                links.forEach { SidebarItem(it) }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    val labels = LocalSidebarLabels.current
    Box(modifier.height(SidebarHeadingHeight).padding(start = 24.dp), contentAlignment = Alignment.CenterStart) {
        Text(
            text,
            style = Mono.copy(color = Hifi.OnArt, fontSize = 11.5.sp, letterSpacing = 0.4.sp),
            modifier = Modifier.semantics { heading() }.graphicsLayer { alpha = labels },
        )
        // En íconos: una rayita en lugar del título de la sección.
        if (labels < 1f) Box(
            Modifier.padding(start = 4.dp).width(16.dp).height(2.dp).graphicsLayer { alpha = 1f - labels }
                .clip(RoundedCornerShape(1.dp)).background(Hifi.OnArt.copy(alpha = 0.5f)),
        )
    }
}

@Composable
private fun SidebarItem(link: SidebarLink) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    val color by animateColorAsState(if (link.selected) Hifi.Accent else if (hovered) Hifi.Text else Hifi.OnArt, tween(160), label = "side")
    val bg by animateColorAsState(
        if (hovered && !link.selected) Hifi.Glass else Color.Transparent, tween(160), label = "sideBg",
    )
    Row(
        Modifier.fillMaxWidth().height(SidebarRowHeight)
            .padding(horizontal = 10.dp, vertical = 1.dp)
            .clip(SidebarItemShape)
            .background(bg)
            .hoverable(hover)
            .semantics { selected = link.selected }
            .bouncyClick(onClick = link.onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(link.icon, link.label, tint = color, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(13.dp))
        Text(
            link.label, color = if (link.selected || hovered) Hifi.Text else Hifi.OnArt, fontSize = 14.sp,
            fontWeight = if (link.selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1, softWrap = false,
            modifier = LocalSidebarLabels.current.let { a -> Modifier.graphicsLayer { alpha = a } },
        )
    }
}

// ------------------------------------------------------------------ barra superior

@Composable
private fun TopBar(
    nav: NavHostController, onMiniPlayer: (() -> Unit)?, query: MutableState<String>, onSearch: Boolean,
    onBack: () -> Unit, onForward: () -> Unit, canBack: Boolean, canForward: Boolean,
) {
    val c = LocalApp.current
    val playing = c.player.state.collectAsState().value.current != null
    val visualOn = c.settings.prefs.collectAsState().value.visualMode
    val mini = onMiniPlayer != null && playing
    var visual by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxWidth().height(50.dp)) {
        // Cada botón redondo ocupa 44 + 10 de aire. Si no caben todos junto a un buscador decente,
        // los secundarios se van al menú "Más" (antes se encimaban con la ventana angosta).
        val slot = 54.dp
        val arrows = 44.dp * 2 + 8.dp + 12.dp
        val all = (if (mini) 5 else 4) + 1
        val compact = maxWidth - arrows - slot * all < 300.dp
        val searchW = (maxWidth - arrows - slot * (if (compact) 3 else all) - 24.dp).coerceIn(140.dp, 440.dp)
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            RoundGlass(Icons.AutoMirrored.Filled.ArrowBack, "Atrás", enabled = canBack, onClick = onBack)
            Spacer(Modifier.width(8.dp))
            RoundGlass(Icons.AutoMirrored.Filled.ArrowForward, "Adelante", enabled = canForward, onClick = onForward)
            Spacer(Modifier.width(12.dp))
            SearchField(nav, query, onSearch, Modifier.width(searchW))
            Spacer(Modifier.weight(1f).fillMaxHeight().windowDragArea())
            if (!compact) {
                RoundGlass(Icons.Default.Shuffle, "Aleatorio de toda tu música") { com.marco.audiopro.ui.components.LibraryShuffle.start(c) }
                Spacer(Modifier.width(10.dp))
                RoundGlass(Icons.Default.AutoAwesome, "Modo visual", tint = if (visualOn) Hifi.Accent else Hifi.OnArt) { visual = true }
                Spacer(Modifier.width(10.dp))
                RoundGlass(Icons.Default.Fullscreen, "Pantalla completa (F11)") { Immersive.on = true }
                Spacer(Modifier.width(10.dp))
            }
            Tip("Conectar a un dispositivo") { Box(Modifier.glass(CircleShape, Color.Black.copy(alpha = 0.36f))) { DevicesButton() } }
            if (!compact && mini) {
                Spacer(Modifier.width(10.dp))
                RoundGlass(Icons.Default.PictureInPictureAlt, "Miniplayer iPod", onClick = onMiniPlayer!!)
            }
            if (compact) {
                Spacer(Modifier.width(10.dp))
                Box {
                    RoundGlass(Icons.Default.MoreHoriz, "Más") { more = true }
                    AppMenu(more, { more = false }, offset = DpOffset((-180).dp, 6.dp)) {
                        AppMenuItem("Aleatorio de toda tu música", Icons.Default.Shuffle) { more = false; com.marco.audiopro.ui.components.LibraryShuffle.start(c) }
                        AppMenuItem("Modo visual…", Icons.Default.AutoAwesome, iconTint = if (visualOn) Hifi.Accent else null) { more = false; visual = true }
                        AppMenuItem("Pantalla completa", Icons.Default.Fullscreen, shortcut = "F11") { more = false; Immersive.on = true }
                        if (mini) AppMenuItem("Miniplayer iPod", Icons.Default.PictureInPictureAlt) { more = false; onMiniPlayer!!() }
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Tip("Tu perfil, herramientas y ajustes") { com.marco.audiopro.ui.screens.ProfileMenuButton(nav) }
        }
    }
    if (visual) com.marco.audiopro.ui.components.VisualModeDialog { visual = false }
}

/** La única barra de búsqueda (como Spotify): escribir aquí muestra los resultados al centro. */
@Composable
private fun SearchField(nav: NavHostController, query: MutableState<String>, onSearch: Boolean, modifier: Modifier = Modifier) {
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val border by animateColorAsState(if (focused) Color.White.copy(alpha = 0.35f) else Color.Transparent, label = "sf")
    Row(
        modifier.height(44.dp).glass(RoundedCornerShape(50), Color.Black.copy(alpha = if (focused) 0.50f else 0.38f))
            .border(1.dp, border, RoundedCornerShape(50)).padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Search, null, tint = if (focused) Hifi.Text else Hifi.TextDim, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.value.isEmpty()) Text("¿Qué quieres escuchar?", color = Hifi.TextDim, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(
                query.value,
                { q ->
                    query.value = q
                    if (q.isNotBlank() && !onSearch) nav.navigate(SearchRoute) { launchSingleTop = true }
                },
                singleLine = true,
                textStyle = TextStyle(color = Hifi.Text, fontSize = 14.sp, fontFamily = Fonts.inter),
                cursorBrush = SolidColor(Hifi.Accent),
                modifier = Modifier.fillMaxWidth().textInput()
                    .onFocusChanged {
                        focused = it.isFocused
                        if (it.isFocused && !onSearch) nav.navigate(SearchRoute) { launchSingleTop = true }
                    }
                    .onPreviewKeyEvent {
                        if (it.type == KeyEventType.KeyDown && it.key == Key.Escape) { query.value = ""; focus.clearFocus(); true } else false
                    },
            )
        }
        if (query.value.isNotEmpty()) {
            Box(Modifier.size(30.dp).clip(CircleShape).bouncyClick { query.value = "" }, contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Close, "Borrar", tint = Hifi.TextDim, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** Botón redondo de vidrio de la barra de arriba, con su nombre al pasar el mouse. */
@Composable
private fun RoundGlass(icon: ImageVector, desc: String, enabled: Boolean = true, tint: Color = Hifi.OnArt, onClick: () -> Unit) {
    Tip(desc) {
        Box(
            Modifier.size(44.dp).glass(CircleShape, Color.Black.copy(alpha = 0.36f)).bouncyClick(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, desc, tint = if (enabled) tint else tint.copy(alpha = 0.3f), modifier = Modifier.size(20.dp)) }
    }
}

// ------------------------------------------------------------------ columna derecha

@Composable
private fun RightColumn(nav: NavHostController, tab: Int, onTab: (Int) -> Unit, onHide: () -> Unit) {
    val c = LocalApp.current
    val song = c.player.state.collectAsState().value.current
    // Encogido = mini reproductor arriba y más espacio para la cola o la letra (se recuerda).
    var collapsed by remember { mutableStateOf(c.settings.getString("np_collapsed") == "1") }
    fun setCollapsed(v: Boolean) { collapsed = v; c.settings.putString("np_collapsed", if (v) "1" else "0") }
    Column(Modifier.width(340.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        RemotePlaybackBanner()
        AnimatedContent(collapsed, transitionSpec = { (fadeIn() + expandVertically()) togetherWith (fadeOut() + shrinkVertically()) }, label = "np") { small ->
            if (small) CompactNowPlaying(nav, onHide) { setCollapsed(false) }
            else NowPlayingCard(nav, lyricsOn = tab == 1, onCollapse = { setCollapsed(true) }, onHide = onHide) { onTab(if (tab == 1) 0 else 1) }
        }
        // Abajo: la cola o la letra (como la barra lateral de Apple Music en Mac).
        Column(Modifier.weight(1f).fillMaxWidth().panel().padding(top = 12.dp)) {
            SegmentedControl(listOf("A continuación", "Letra"), tab, onTab, Modifier.padding(horizontal = 12.dp).fillMaxWidth())
            AnimatedContent(tab, Modifier.weight(1f), transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "right") { t ->
                if (t == 1 && song != null) LyricsPane(song, Modifier.fillMaxSize(), fontSize = 20.sp, horizontalPadding = 18)
                else UpNextList()
            }
        }
    }
}

@Composable
private fun NowPlayingCard(nav: NavHostController, lyricsOn: Boolean, onCollapse: () -> Unit, onHide: () -> Unit, onLyrics: () -> Unit) {
    val c = LocalApp.current
    val player = c.player
    val st by player.state.collectAsState()
    val song = st.current ?: return
    val tint by rememberCoverTint(song.coverArt, Color.Black, 0.55f)
    var menu by remember { mutableStateOf<DpOffset?>(null) }

    Box(Modifier.onRightClick { menu = it }) {
    SongMenu(song, menu != null, { menu = null }, nav, offset = menu ?: DpOffset.Zero)
    Column(Modifier.fillMaxWidth().volumeWheel().glass(PanelShape, tint.copy(alpha = 0.55f)).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                if (st.remoteName != null) RemoteBadge(st.remoteName)
                else Text("REPRODUCIENDO", style = Mono.copy(color = Hifi.OnArt.copy(alpha = 0.6f), fontSize = 10.sp, letterSpacing = 0.9.sp))
            }
            Tip("Encoger") { Icon(Icons.Default.UnfoldLess, "Encoger", tint = Hifi.OnArt, modifier = Modifier.size(18.dp).bouncyClick(onClick = onCollapse)) }
            Spacer(Modifier.width(12.dp))
            Tip("Esconder el panel") { Icon(Icons.AutoMirrored.Filled.LastPage, "Esconder el panel", tint = Hifi.OnArt, modifier = Modifier.size(18.dp).bouncyClick(onClick = onHide)) }
            Spacer(Modifier.width(12.dp))
            Tip("Reproductor completo") { Icon(Icons.Default.OpenInFull, "Reproductor completo", tint = Hifi.OnArt, modifier = Modifier.size(16.dp).bouncyClick { nav.openPlayer() }) }
        }
        Spacer(Modifier.height(12.dp))
        // Al cambiar de canción la portada nueva entra creciendo y la vieja se desvanece.
        AnimatedContent(
            song.coverArt,
            transitionSpec = { (fadeIn(tween(420)) + scaleIn(tween(420), initialScale = 0.92f)) togetherWith fadeOut(tween(220)) },
            label = "npCover",
        ) { art ->
            CoverArt(
                art,
                Modifier.fillMaxWidth().aspectRatio(1f).shadow(26.dp, RoundedCornerShape(18.dp)).bouncyClick { nav.openPlayer() },
                size = 800, corner = 18.dp,
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(
                song, Modifier.weight(1f),
                transitionSpec = { (fadeIn(tween(320, 120)) + slideInVertically(tween(320, 120)) { it / 3 }) togetherWith fadeOut(tween(160)) },
                contentKey = { it.id }, label = "npTitle",
            ) { s ->
                Column {
                    Text(s.title, style = Display.copy(fontSize = 19.sp, color = Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        s.artist ?: "", fontSize = 14.sp, color = Hifi.OnArt, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.bouncyClick { s.artistId?.let(nav::openArtist) },
                    )
                }
            }
            LikeButton(song, size = 22.dp)
        }
        Spacer(Modifier.height(8.dp))
        SeekBar(st.durationMs, compact = true)
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            SmallToggle(Icons.Default.Shuffle, st.shuffle) { player.toggleShuffle() }
            Icon(Icons.Default.SkipPrevious, "Anterior", tint = Color.White, modifier = Modifier.size(34.dp).bouncyClick { player.previous() })
            Box(Modifier.size(56.dp).shadow(14.dp, CircleShape).clip(CircleShape).background(Color.White).bouncyClick { player.toggle() }, contentAlignment = Alignment.Center) {
                if (st.isBuffering) CircularProgressIndicator(Modifier.size(24.dp), color = Color.Black, strokeWidth = 2.dp)
                else PlayPauseIcon(st.isPlaying, Color.Black, 30.dp)
            }
            Icon(Icons.Default.SkipNext, "Siguiente", tint = Color.White, modifier = Modifier.size(34.dp).bouncyClick { player.next() })
            SmallToggle(if (st.repeat == RepeatMode.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat, st.repeat != RepeatMode.OFF) { player.cycleRepeat() }
        }
        player.volume?.let { flow ->
            val vol by flow.collectAsState()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.VolumeDown, null, tint = Hifi.OnArt, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                AppleBar(vol, onChange = { player.setVolume(it) }, onCommit = { player.setVolume(it) }, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.VolumeUp, null, tint = Hifi.OnArt, modifier = Modifier.size(16.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Tip("Letra") {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(if (lyricsOn) Color.White.copy(alpha = 0.22f) else Color.Transparent)
                        .bouncyClick(onClick = onLyrics),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Default.Lyrics, "Letra", tint = if (lyricsOn) Color.White else Hifi.OnArt, modifier = Modifier.size(20.dp)) }
            }
            Tip("Ecualizador") { IconButton(onClick = { nav.openTab(DspRoute) }) { Icon(Icons.Default.Equalizer, "Ecualizador", tint = Hifi.OnArt, modifier = Modifier.size(20.dp)) } }
            Tip("Compartir en historias") { com.marco.audiopro.ui.components.ShareStoryButton(song, size = 19) }
            Tip("Conectar a un dispositivo") { DevicesButton(size = 20) }
        }
    }
}
}

/** "Reproduciendo" encogido: portada, título, controles y la barrita de avance. */
@Composable
private fun CompactNowPlaying(nav: NavHostController, onHide: () -> Unit, onExpand: () -> Unit) {
    val c = LocalApp.current
    val player = c.player
    val st by player.state.collectAsState()
    val song = st.current ?: return
    val pos by rememberPlaybackPosition(400)
    val frac = if (st.durationMs > 0) (pos.toFloat() / st.durationMs).coerceIn(0f, 1f) else 0f
    val tint by rememberCoverTint(song.coverArt, Color.Black, 0.55f)
    var menu by remember { mutableStateOf<DpOffset?>(null) }
    Box(Modifier.onRightClick { menu = it }) {
    SongMenu(song, menu != null, { menu = null }, nav, offset = menu ?: DpOffset.Zero)
    Column(Modifier.fillMaxWidth().volumeWheel().glass(PanelShape, tint.copy(alpha = 0.55f)).padding(12.dp)) {
        if (st.remoteName != null) { RemoteBadge(st.remoteName); Spacer(Modifier.height(8.dp)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            CoverArt(song.coverArt, Modifier.size(54.dp).shadow(10.dp, RoundedCornerShape(10.dp)).bouncyClick { nav.openPlayer() }, size = 200, corner = 10.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(song.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.artist ?: "", fontSize = 12.sp, color = Hifi.OnArt, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Tip("Agrandar") { Icon(Icons.Default.UnfoldMore, "Agrandar", tint = Hifi.OnArt, modifier = Modifier.size(18.dp).bouncyClick(onClick = onExpand)) }
            Spacer(Modifier.width(10.dp))
            Tip("Esconder el panel") { Icon(Icons.AutoMirrored.Filled.LastPage, "Esconder el panel", tint = Hifi.OnArt, modifier = Modifier.size(18.dp).bouncyClick(onClick = onHide)) }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f))) {
                Box(Modifier.fillMaxWidth(frac).fillMaxHeight().background(Color.White.copy(alpha = 0.9f)))
            }
            Spacer(Modifier.width(12.dp))
            Icon(Icons.Default.SkipPrevious, "Anterior", tint = Color.White, modifier = Modifier.size(26.dp).bouncyClick { player.previous() })
            Spacer(Modifier.width(6.dp))
            Box(Modifier.size(38.dp).clip(CircleShape).background(Color.White).bouncyClick { player.toggle() }, contentAlignment = Alignment.Center) {
                PlayPauseIcon(st.isPlaying, Color.Black, 22.dp)
            }
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Default.SkipNext, "Siguiente", tint = Color.White, modifier = Modifier.size(26.dp).bouncyClick { player.next() })
        }
    }
}
}

@Composable
private fun SmallToggle(icon: ImageVector, on: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (on) Color.White.copy(alpha = 0.22f) else Color.Transparent, label = "st")
    Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(bg).bouncyClick(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = if (on) Color.White else Hifi.OnArt.copy(alpha = 0.55f), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun UpNextList() {
    val player = LocalApp.current.player
    val st by player.state.collectAsState()
    val next = st.queue.withIndex().drop(st.currentIndex + 1).take(40)
    Column(Modifier.fillMaxSize()) {
        if (next.isEmpty()) {
            Text("Es la última de la cola. Prueba \"Iniciar radio\" en cualquier canción.", color = Hifi.TextFaint, fontSize = 12.sp, modifier = Modifier.padding(18.dp))
        }
        LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
            items(next, key = { (i, s) -> "$i-${s.id}" }) { (i, s) ->
                Row(
                    Modifier.padding(horizontal = 6.dp).fillMaxWidth().hoverHighlight().bouncyClick { player.skipToIndex(i) }.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CoverArt(s.coverArt, Modifier.size(40.dp), size = 120, corner = 8.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(s.artist ?: "", fontSize = 11.sp, color = Hifi.TextDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(formatDuration(s.duration), style = Mono.copy(color = Hifi.TextFaint, fontSize = 10.sp))
                }
            }
        }
    }
}

// ------------------------------------------------------------------ píldora flotante (ventana angosta)

@Composable
private fun PillPlayer(nav: NavHostController, onShowPanel: (() -> Unit)?) {
    val player = LocalApp.current.player
    val st by player.state.collectAsState()
    val song = st.current ?: return
    val pos by rememberPlaybackPosition(500)
    val frac = if (st.durationMs > 0) (pos.toFloat() / st.durationMs).coerceIn(0f, 1f) else 0f
    val tint by rememberCoverTint(song.coverArt, Color.Black, 0.55f)
    // La portada gira como disco mientras suena; en pausa se queda quieta (y no gasta CPU animando).
    val spin = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val animating = com.marco.audiopro.ui.components.rememberAnimating()
    LaunchedEffect(st.isPlaying) {
        var last = 0L
        if (st.isPlaying) com.marco.audiopro.ui.components.animationFrames(animating) { t ->
            if (last != 0L) spin.floatValue = (spin.floatValue + ((t - last) / 1e9f).coerceAtMost(0.1f) * 30f) % 360f
            last = t
        }
    }
    val angle = spin.floatValue

    var menu by remember { mutableStateOf<DpOffset?>(null) }
    Box(Modifier.onRightClick { menu = it }) {
    SongMenu(song, menu != null, { menu = null }, nav, offset = menu ?: DpOffset.Zero)
    Column(
        Modifier.width(if (onShowPanel != null) 440.dp else 400.dp).volumeWheel().shadow(26.dp, RoundedCornerShape(50)).glass(RoundedCornerShape(50), tint.copy(alpha = 0.75f))
            .bouncyClick { nav.openPlayer() },
    ) {
        Row(Modifier.padding(start = 10.dp, end = 12.dp, top = 9.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            CoverArt(song.coverArt, Modifier.size(46.dp).graphicsLayer { rotationZ = angle }, size = 200, corner = 23.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(song.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(st.remoteName?.let { "▶ En $it" } ?: song.artist ?: "", fontSize = 12.sp, color = if (st.remoteName != null) ConnectGreen else Hifi.OnArt, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Default.SkipPrevious, "Anterior", tint = Color.White, modifier = Modifier.size(26.dp).bouncyClick { player.previous() })
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White).bouncyClick { player.toggle() }, contentAlignment = Alignment.Center) {
                PlayPauseIcon(st.isPlaying, Color.Black, 24.dp)
            }
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Default.SkipNext, "Siguiente", tint = Color.White, modifier = Modifier.size(26.dp).bouncyClick { player.next() })
            if (onShowPanel != null) {
                Spacer(Modifier.width(10.dp))
                Tip("Mostrar el panel") { Icon(Icons.AutoMirrored.Filled.ViewSidebar, "Mostrar el panel", tint = Hifi.OnArt, modifier = Modifier.size(22.dp).bouncyClick(onClick = onShowPanel)) }
            }
        }
        Box(Modifier.padding(horizontal = 30.dp).padding(bottom = 8.dp).fillMaxWidth().height(2.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.15f))) {
            Box(Modifier.fillMaxWidth(frac).fillMaxHeight().background(Hifi.Accent))
        }
    }
}
}
