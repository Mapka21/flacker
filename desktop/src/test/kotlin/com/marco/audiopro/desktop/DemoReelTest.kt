package com.marco.audiopro.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.marco.audiopro.core.AppGraph
import com.marco.audiopro.core.LocalApp
import com.marco.audiopro.core.UpdateState
import com.marco.audiopro.core.Updates
import com.marco.audiopro.ui.DesktopRoot
import com.marco.audiopro.ui.DspRoute
import com.marco.audiopro.ui.HomeRoute
import com.marco.audiopro.ui.LastFmRoute
import com.marco.audiopro.ui.MarcoRoot
import com.marco.audiopro.ui.PlayerRoute
import com.marco.audiopro.ui.openTab
import com.marco.audiopro.ui.theme.MarcoTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toOkioPath
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.Path
import org.jetbrains.skia.Surface
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import javax.swing.SwingUtilities

internal object DemoOwner : LifecycleOwner, ViewModelStoreOwner {
    override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    override val viewModelStore = ViewModelStore()
}

/**
 * Tomas para el video demo, con los datos reales (perfil "demo", copia del tuyo) y sin scrobblear.
 * Cada toma es una carpeta de cuadros JPEG a 30 fps y 1920×1080 con el cursor dibujado encima.
 * El reloj de las animaciones avanza 1/30 s por cuadro aunque dibujar tarde más: salen fluidas.
 *
 * MARCO_DEMO_DIR=<carpeta> [MARCO_DEMO_PROBE=1 sólo guarda una foto de cada pantalla, para ubicar botones]
 */
@OptIn(ExperimentalComposeUiApi::class)
class DemoReelTest {
    private val d = 1.5f // 1280×720 dp → 1920×1080 px

    @Test fun record() {
        val out = System.getenv("MARCO_DEMO_DIR")?.let(::File)
        assumeTrue("Sin carpeta de demo", out != null)
        out!!.mkdirs()
        val probe = System.getenv("MARCO_DEMO_PROBE") == "1"
        com.marco.audiopro.ui.components.SplashState.done = true
        System.setProperty("marco.profile", "demo")
        System.setProperty("flacker.noScrobble", "true")
        val graph = DesktopGraph()
        SingletonImageLoader.setSafe { ctx ->
            ImageLoader.Builder(ctx).components { add(OkHttpNetworkFetcherFactory(callFactory = { graph.http })) }
                .diskCache { DiskCache.Builder().directory(File(graph.dataDir, "covers").toOkioPath()).maxSizeBytes(500L * 1024 * 1024).build() }
                .build()
        }
        graph.player.setVolume(0f)

        // Lo que suena en todo el video: un disco con portada de color (MARCO_DEMO_ALBUM) o tu más escuchado.
        val wanted = System.getenv("MARCO_DEMO_ALBUM")
        val album = runBlocking {
            wanted?.let { q -> graph.api.search(q).album.firstOrNull { it.name.equals(q, ignoreCase = true) } ?: graph.api.search(q).album.firstOrNull() }
                ?: graph.api.albumList("frequent", 1).first()
        }
        val songs = runBlocking { graph.api.album(album.id).song }
        println("DEMO álbum: ${album.name} — ${album.artist} (${songs.size} canciones)")

        var nav: NavHostController? = null
        val rec = Recorder(out, (1280 * d).toInt(), (720 * d).toInt(), d) {
            nav = rememberNavController()
            CompositionLocalProvider(LocalApp provides graph) { MarcoTheme { DesktopRoot(nav!!, onMiniPlayer = {}) } }
        }
        fun go(block: NavHostController.() -> Unit) = rec.ui { nav!!.block() }
        rec.idle(4000) // primer cuadro: arma la navegación (y la app restaura su cola)
        graph.player.play(songs)

        // Calentar: que cada pantalla ya tenga sus datos y portadas (al volver, sólo se anima).
        for (r in listOf<NavHostController.() -> Unit>(
            { openTab(HomeRoute) }, { navigate(com.marco.audiopro.ui.LibraryRoute(0)) }, { navigate(com.marco.audiopro.ui.AlbumRoute(album.id)) },
            { navigate(PlayerRoute) }, { navigate(DspRoute) }, { navigate(LastFmRoute) }, { openTab(HomeRoute) },
        )) { go(r); rec.idle(5000) }
        // Last.fm lee hasta 20 páginas de scrobbles: que termine antes de grabar.
        go { navigate(LastFmRoute) }; rec.idle(25000)

        if (probe) {
            for ((name, r) in listOf<Pair<String, NavHostController.() -> Unit>>(
                "home" to { openTab(HomeRoute) }, "albums" to { navigate(com.marco.audiopro.ui.LibraryRoute(0)) },
                "album" to { navigate(com.marco.audiopro.ui.AlbumRoute(album.id)) }, "player" to { navigate(PlayerRoute) },
                "eq" to { navigate(DspRoute) }, "lastfm" to { navigate(LastFmRoute) },
                "genres" to { navigate(com.marco.audiopro.ui.GenresRoute) }, "liked" to { navigate(com.marco.audiopro.ui.LikedRoute) },
            )) { go(r); rec.idle(3500); rec.still(name) }
            go { navigate(DspRoute) }; rec.idle(1500); rec.clip("probe-scroll"); rec.scroll(560f, 420f, Spots.eqScroll, 600); rec.hold(800); rec.still("eq-scrolled")
            rec.close(); graph.shutdown(); return
        }

        // Poner el disco con clics de verdad (player.play desde aquí no le gana a la cola restaurada):
        // Álbumes → primera portada → Reproducir. Sin grabar.
        go { navigate(com.marco.audiopro.ui.LibraryRoute(0)) }; rec.idle(3000)
        rec.cursorAt(Spots.albumCard.x, Spots.albumCard.y); rec.click(); rec.idle(3000)
        rec.cursorAt(Spots.playBtn.x, Spots.playBtn.y); rec.click(); rec.idle(3000)
        // Last.fm encima (para regresar a ella con "atrás") y el EQ encima de Last.fm.
        go { navigate(LastFmRoute) }; rec.idle(30000)
        go { navigate(DspRoute) }; rec.idle(4000)

        // 6 (se graba primero). Mi Last.fm: los números cuentan y la racha entra.
        rec.cursorAt(900f, 600f)
        rec.clip("06-lastfm")
        go { popBackStack() }
        rec.move(560f, 300f, 1500); rec.hold(1300)
        rec.scroll(560f, 420f, 5f, 900); rec.hold(1500)

        // 1. Inicio: el vinilo sale de la funda y gira; el carrusel avanza con la rueda.
        go { navigate(DspRoute) }; rec.idle(800)
        rec.cursorAt(640f, 600f)
        rec.clip("01-home")
        go { openTab(HomeRoute) }
        rec.move(420f, 210f, 1300); rec.hold(1600)
        rec.move(Spots.carousel.x, Spots.carousel.y, 900)
        rec.scroll(Spots.carousel.x, Spots.carousel.y, 1f, 200); rec.hold(700)
        rec.scroll(Spots.carousel.x, Spots.carousel.y, 1f, 200); rec.hold(900)

        // 2. Menú de íconos → Álbumes → un disco (página nueva) → Reproducir.
        rec.clip("02-album")
        rec.move(Spots.railAlbums.x, Spots.railAlbums.y, 800); rec.hold(300); rec.click(); rec.hold(1100)
        rec.move(Spots.albumCard.x, Spots.albumCard.y, 800); rec.click(); rec.hold(1300)
        rec.move(Spots.playBtn.x, Spots.playBtn.y, 700); rec.click(); rec.hold(900)

        // 3. Agregar a playlist como Spotify: pasar por una canción → + → tus playlists (sin elegir ninguna).
        rec.clip("03-add")
        rec.move(Spots.trackRow.x, Spots.trackRow.y, 700); rec.hold(500)
        rec.move(Spots.trackPlus.x, Spots.trackPlus.y, 600); rec.hold(250); rec.click(); rec.hold(1800)
        rec.ui { nav!!.navigate(com.marco.audiopro.ui.GenresRoute) } // cierra el menú sin agregar nada
        rec.hold(200)

        // 4. Géneros: tarjetas de color y pestañas por familia.
        rec.clip("04-genres")
        rec.move(Spots.genreTile.x, Spots.genreTile.y, 900); rec.hold(900)
        rec.move(Spots.genreChip.x, Spots.genreChip.y, 800); rec.click(); rec.hold(1800)

        // 5. Ecualizador: arrastrar dos píldoras.
        rec.clip("05-eq")
        go { navigate(DspRoute) }
        rec.hold(800)
        rec.scroll(560f, 420f, Spots.eqScroll, 600)
        rec.drag(Spots.eqPillA.x, Spots.eqPillA.y, Spots.eqPillA.y - 60f, 900)
        rec.drag(Spots.eqPillB.x, Spots.eqPillB.y, Spots.eqPillB.y + 50f, 900)
        rec.hold(900)

        // 7. Te avisa y se actualiza sola.
        rec.clip("07-update")
        go { openTab(HomeRoute) }
        rec.hold(900)
        val st = Updates::class.java.getDeclaredField("_state").apply { isAccessible = true }.get(graph.updates) as MutableStateFlow<UpdateState>
        val rel = com.marco.audiopro.core.AppRelease("3.5", "v3.5 — Nuevo diseño, Amigos y más", "", null, null)
        st.value = UpdateState.Available(rel)
        rec.hold(700)
        rec.move(Spots.updateBtn.x, Spots.updateBtn.y, 900); rec.hold(400)
        for (i in 0..40) { rec.ui { st.value = UpdateState.Downloading(rel, i / 40f) }; rec.frames(1) }
        rec.hold(600)
        st.value = UpdateState.Idle
        rec.hold(400)

        // 8. Pantalla completa con visualizador.
        rec.clip("08-immersive")
        rec.cursorHidden = true
        com.marco.audiopro.ui.Immersive.on = true
        rec.hold(5000)
        com.marco.audiopro.ui.Immersive.on = false
        rec.close()

        // 9. El celular: la misma app.
        val phoneGraph: AppGraph = object : AppGraph by graph { override val isDesktop = false }
        var pnav: NavHostController? = null
        val pd = 2.5f
        val phone = Recorder(out, (412 * pd).toInt(), (892 * pd).toInt(), pd) {
            pnav = rememberNavController()
            CompositionLocalProvider(LocalApp provides phoneGraph) { MarcoTheme { MarcoRoot(pnav!!) } }
        }
        phone.cursorHidden = true
        phone.idle(8000)
        phone.ui { pnav!!.navigate(DspRoute) }; phone.idle(1000)
        phone.clip("09-phone")
        phone.ui { pnav!!.openTab(HomeRoute) }
        phone.hold(3000)
        phone.scroll(206f, 600f, 6f, 900)
        phone.hold(1200)
        phone.close()
        graph.shutdown()
    }

    /** Dónde están los botones (dp, en la ventana de 1280×720). Se ajustan con MARCO_DEMO_PROBE. */
    private object Spots {
        val railAlbums = Offset(50f, 266f)
        val albumCard = Offset(186f, 320f)
        val playBtn = Offset(216f, 390f)
        val trackRow = Offset(500f, 514f)
        val trackPlus = Offset(842f, 514f)
        val carousel = Offset(640f, 460f)
        val genreTile = Offset(768f, 340f)
        val genreChip = Offset(468f, 202f)
        const val eqScroll = 4f
        val eqPillA = Offset(248f, 580f)
        val eqPillB = Offset(474f, 580f)
        val updateBtn = Offset(800f, 106f)
    }
}

/**
 * Graba una escena de Compose cuadro por cuadro. Coordenadas en dp; el cursor (flecha grande con
 * anillo al hacer clic) se dibuja sobre cada cuadro.
 */
@OptIn(ExperimentalComposeUiApi::class)
internal class Recorder(private val root: File, val w: Int, val h: Int, private val density: Float, content: @Composable () -> Unit) {
    private val scene = ui {
        ImageComposeScene(w, h, Density(density)) {
            CompositionLocalProvider(LocalLifecycleOwner provides DemoOwner, LocalViewModelStoreOwner provides DemoOwner) { content() }
        }
    }
    private var t = System.nanoTime()
    private var dir: File? = null
    private var n = 0
    private var cx = w / 2f
    private var cy = h / 2f
    private var pressed = false
    private var clickAge = 99
    var cursorHidden = false

    fun <T> ui(block: () -> T): T {
        var r: Result<T>? = null
        SwingUtilities.invokeAndWait { r = runCatching(block) }
        return r!!.getOrThrow()
    }

    fun clip(name: String) {
        dir = File(root, name).apply { deleteRecursively(); mkdirs() }
        n = 0
    }

    fun cursorAt(x: Float, y: Float) { cx = x * density; cy = y * density; pointer(PointerEventType.Move) }

    /** Avanza el reloj sin guardar (cargas de red: deja pasar tiempo real también). */
    fun idle(ms: Long) {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) { step(false); Thread.sleep(15) }
    }

    fun frames(count: Int) = repeat(count) { step(true) }
    fun hold(ms: Long) = frames((ms * 30 / 1000).toInt())

    fun move(x: Float, y: Float, ms: Long) {
        val x0 = cx; val y0 = cy; val x1 = x * density; val y1 = y * density
        val count = (ms * 30 / 1000).toInt().coerceAtLeast(1)
        for (i in 1..count) {
            val p = ease(i / count.toFloat())
            cx = x0 + (x1 - x0) * p; cy = y0 + (y1 - y0) * p
            pointer(PointerEventType.Move)
            step(true)
        }
    }

    fun click() {
        pressed = true; pointer(PointerEventType.Press); frames(3)
        pressed = false; pointer(PointerEventType.Release); clickAge = 0
        frames(1)
    }

    fun drag(x: Float, y0: Float, y1: Float, ms: Long) {
        move(x, y0, 500)
        pressed = true; pointer(PointerEventType.Press); frames(2)
        val count = (ms * 30 / 1000).toInt()
        for (i in 1..count) {
            cy = (y0 + (y1 - y0) * ease(i / count.toFloat())) * density
            pointer(PointerEventType.Move); step(true)
        }
        pressed = false; pointer(PointerEventType.Release); frames(4)
    }

    fun scroll(x: Float, y: Float, notches: Float, ms: Long) {
        move(x, y, 400)
        val count = (ms * 30 / 1000).toInt()
        for (i in 1..count) {
            ui { scene.sendPointerEvent(PointerEventType.Scroll, Offset(cx, cy), scrollDelta = Offset(0f, notches / count)) }
            step(true)
        }
    }

    fun still(name: String) {
        val img = ui { scene.render(t) }
        File(root, "probe-$name.png").writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }

    fun close() = ui { scene.close() }

    private fun pointer(type: PointerEventType) {
        ui { scene.sendPointerEvent(type, Offset(cx, cy), buttons = if (pressed) androidx.compose.ui.input.pointer.PointerButtons(isPrimaryPressed = true) else androidx.compose.ui.input.pointer.PointerButtons()) }
    }

    private fun ease(p: Float) = if (p < 0.5f) 4 * p * p * p else 1 - Math.pow((-2.0 * p + 2), 3.0).toFloat() / 2

    private fun step(save: Boolean) {
        t += 33_333_333L
        val img = ui { scene.render(t) }
        if (!save) return
        val out = dir ?: return
        val surface = Surface.makeRasterN32Premul(w, h)
        val c = surface.canvas
        c.drawImage(img, 0f, 0f)
        if (!cursorHidden) drawCursor(c)
        clickAge++
        val data = surface.makeImageSnapshot().encodeToData(EncodedImageFormat.JPEG, 93)!!
        File(out, "%05d.jpg".format(++n)).writeBytes(data.bytes)
        surface.close()
    }

    /** Flecha de ~52 px a 1080p (blanca con borde negro y sombra) y un anillo que se abre al hacer clic. */
    private fun drawCursor(c: Canvas) {
        val s = h / 1080f * 2.2f
        if (clickAge < 12) {
            val p = clickAge / 12f
            c.drawCircle(cx, cy, (14 + 40 * p) * s / 2.2f * 1.6f, Paint().apply {
                color = org.jetbrains.skia.Color.makeARGB((180 * (1 - p)).toInt(), 255, 255, 255); mode = PaintMode.STROKE; strokeWidth = 4f * s / 2.2f
                isAntiAlias = true
            })
        }
        val scale = if (pressed) 0.88f else 1f
        val path = Path().apply {
            moveTo(0f, 0f); lineTo(0f, 17f); lineTo(4.2f, 13.2f); lineTo(7.2f, 20f); lineTo(10f, 18.8f); lineTo(7.1f, 12.2f); lineTo(12.6f, 12.2f); closePath()
        }
        c.save()
        c.translate(cx, cy)
        c.scale(s * scale, s * scale)
        c.save(); c.translate(0.8f, 1.4f)
        c.drawPath(path, Paint().apply { color = org.jetbrains.skia.Color.makeARGB(90, 0, 0, 0); isAntiAlias = true; maskFilter = org.jetbrains.skia.MaskFilter.makeBlur(org.jetbrains.skia.FilterBlurMode.NORMAL, 1.2f) })
        c.restore()
        c.drawPath(path, Paint().apply { color = org.jetbrains.skia.Color.WHITE; isAntiAlias = true })
        c.drawPath(path, Paint().apply { color = org.jetbrains.skia.Color.BLACK; mode = PaintMode.STROKE; strokeWidth = 1.1f; isAntiAlias = true; strokeJoin = org.jetbrains.skia.PaintStrokeJoin.ROUND })
        c.restore()
    }
}
