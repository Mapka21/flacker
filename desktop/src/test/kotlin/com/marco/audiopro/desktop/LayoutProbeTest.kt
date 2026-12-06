package com.marco.audiopro.desktop

import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.marco.audiopro.core.LocalApp
import com.marco.audiopro.ui.DesktopRoot
import com.marco.audiopro.ui.HomeRoute
import com.marco.audiopro.ui.openTab
import com.marco.audiopro.ui.theme.MarcoTheme
import okio.Path.Companion.toOkioPath
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Fotos de la app de PC con tus datos (perfil "demo", sin scrobblear) en varios tamaños de ventana,
 * para revisar el diseño: MARCO_PROBE_DIR=<carpeta>. Tamaños en dp: 1280×720 y 1080×1860 (monitor vertical).
 */
class LayoutProbeTest {
    @Test fun probe() {
        val out = System.getenv("MARCO_PROBE_DIR")?.let(::File)
        assumeTrue("Sin carpeta", out != null)
        out!!.mkdirs()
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
        val albumId = kotlinx.coroutines.runBlocking { graph.api.albumList("newest", 1).first().id }
        for ((w, h) in listOf(1280 to 720, 1080 to 1860)) {
            var nav: NavHostController? = null
            val rec = Recorder(out, w, h, 1f) {
                nav = rememberNavController()
                CompositionLocalProvider(LocalApp provides graph) { MarcoTheme { DesktopRoot(nav!!, onMiniPlayer = {}) } }
            }
            rec.cursorHidden = true
            rec.idle(3000)
            if (w == 1280) { // que suene algo (clic real): Álbumes → primera portada → Reproducir
                rec.ui { nav!!.navigate(com.marco.audiopro.ui.LibraryRoute(0)) }; rec.idle(3000)
                rec.cursorAt(350f, 320f); rec.click(); rec.idle(3000)
                rec.cursorAt(360f, 348f); rec.click(); rec.idle(2000)
            }
            for ((name, go) in listOf<Pair<String, NavHostController.() -> Unit>>(
                "home" to { openTab(HomeRoute) },
                "genres" to { navigate(com.marco.audiopro.ui.GenresRoute) },
                "library" to { navigate(com.marco.audiopro.ui.LibraryRoute(0)) },
                "artists" to { navigate(com.marco.audiopro.ui.LibraryRoute(1)) },
                "album" to { navigate(com.marco.audiopro.ui.AlbumRoute(albumId)) },
                "recap" to { navigate(com.marco.audiopro.ui.RecapRoute) },
            )) {
                rec.ui { nav!!.go() }
                rec.idle(6000)
                rec.still("$name-$w")
            }
            if (System.getenv("MARCO_PROBE_SHARE") != null) { // el botón "Compartir" del resumen (arriba a la derecha)
                rec.cursorAt(w - 100f, 97f); rec.click(); rec.idle(8000); rec.still("recap-share-$w")
            }
            if (w < 1240) { // la barra de íconos abierta al dejar el mouse encima
                rec.cursorAt(36f, 300f); rec.idle(1500); rec.still("rail-open-$w")
            }
            rec.close()
        }
        graph.shutdown()
    }
}
