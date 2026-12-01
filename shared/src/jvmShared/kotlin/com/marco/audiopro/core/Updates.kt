package com.marco.audiopro.core

import com.marco.audiopro.data.subsonic.SubsonicJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

/** Una versión publicada en GitHub (el release "latest" de Mapka21/flacker). */
data class AppRelease(
    /** "3.4" (sin la "v" del tag). */
    val version: String,
    val title: String,
    val notes: String,
    /** Archivo para el cel y para la PC; null si el release no lo trae. */
    val apkUrl: String?,
    val zipUrl: String?,
)

/** Lo que cada plataforma sabe hacer con una versión nueva. */
interface UpdateInstaller {
    /** El archivo del release que le toca a esta plataforma. */
    fun assetUrl(r: AppRelease): String?
    /**
     * Instala lo que ya se bajó en [file]. En la PC cierra Flacker, cambia los archivos y la vuelve a
     * abrir; en el cel abre el instalador de Android (que pide un toque para confirmar).
     */
    suspend fun install(file: File)
    /** Dónde guardar la descarga. */
    fun downloadTarget(): File
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data class Available(val release: AppRelease) : UpdateState
    data class Downloading(val release: AppRelease, val progress: Float) : UpdateState
    data class Installing(val release: AppRelease) : UpdateState
    data class Failed(val release: AppRelease, val message: String) : UpdateState
}

/**
 * Busca versiones nuevas de Flacker al abrir y cada 6 h, y las baja e instala con un toque.
 * Sin [installer] (pruebas, o la app corriendo desde Gradle) no hace nada.
 */
class Updates(
    private val http: OkHttpClient,
    private val currentVersion: String,
    private val installer: UpdateInstaller?,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    /** Versión que cerraste con la ✕: no vuelve a salir hasta que haya otra más nueva. */
    private var dismissed: String? = null

    /** -Dflacker.update.url=… apunta a otro "latest" (para probar sin publicar). */
    private val latestUrl = System.getProperty("flacker.update.url") ?: "https://api.github.com/repos/Mapka21/flacker/releases/latest"

    fun start() {
        if (installer == null) return
        scope.launch {
            delay(5_000) // que primero arranque lo demás
            while (true) {
                runCatching { check() }
                delay(6 * 60 * 60 * 1000L)
            }
        }
    }

    suspend fun check() {
        val r = fetchLatest() ?: return
        if (!isNewer(r.version, currentVersion) || r.version == dismissed || installer?.assetUrl(r) == null) return
        // No interrumpir una descarga en curso.
        if (_state.value is UpdateState.Idle || _state.value is UpdateState.Available) _state.value = UpdateState.Available(r)
    }

    fun dismiss() {
        (_state.value as? UpdateState.Available)?.let { dismissed = it.release.version }
        (_state.value as? UpdateState.Failed)?.let { dismissed = it.release.version }
        _state.value = UpdateState.Idle
    }

    fun install() {
        val inst = installer ?: return
        val r = when (val s = _state.value) {
            is UpdateState.Available -> s.release
            is UpdateState.Failed -> s.release
            else -> return
        }
        val url = inst.assetUrl(r) ?: return
        scope.launch {
            _state.value = UpdateState.Downloading(r, 0f)
            runCatching {
                val file = inst.downloadTarget()
                download(url, file) { p -> _state.value = UpdateState.Downloading(r, p) }
                _state.value = UpdateState.Installing(r)
                inst.install(file)
            }.onFailure { e ->
                _state.value = UpdateState.Failed(r, e.message ?: "No se pudo actualizar")
            }
        }
    }

    private suspend fun fetchLatest(): AppRelease? = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(latestUrl)
            .header("Accept", "application/vnd.github+json").header("User-Agent", "Flacker").build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) return@withContext null
            parseRelease(r.body?.string() ?: return@withContext null)
        }
    }

    private suspend fun download(url: String, to: File, progress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        to.parentFile?.mkdirs()
        val part = File(to.path + ".part")
        http.newCall(Request.Builder().url(url).header("User-Agent", "Flacker").build()).execute().use { r ->
            if (!r.isSuccessful) error("GitHub respondió ${r.code} al bajar la actualización")
            val body = r.body ?: error("Descarga vacía")
            val total = body.contentLength().takeIf { it > 0 }
            body.byteStream().use { input ->
                part.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var last = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total != null && done - last > 256 * 1024) { last = done; progress(done.toFloat() / total) }
                    }
                }
            }
            if (total != null && part.length() != total) error("La descarga quedó incompleta")
        }
        to.delete()
        if (!part.renameTo(to)) error("No se pudo guardar la actualización")
        progress(1f)
    }

    companion object {
        /** Lee el JSON de GitHub (releases/latest). */
        fun parseRelease(json: String): AppRelease? {
            val o = SubsonicJson.parseToJsonElement(json).jsonObject
            fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.content
            val tag = o.str("tag_name") ?: return null
            val assets = (o["assets"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
            fun asset(name: String) = assets.firstOrNull { it.str("name").equals(name, ignoreCase = true) }?.str("browser_download_url")
            return AppRelease(
                version = tag.removePrefix("v").removePrefix("V"),
                title = o.str("name")?.takeIf { it.isNotBlank() } ?: "Flacker ${tag.removePrefix("v")}",
                notes = o.str("body").orEmpty(),
                apkUrl = asset("Flacker.apk"),
                zipUrl = asset("Flacker-Windows.zip"),
            )
        }

        /** "3.4" > "3.3.9"; compara número por número (lo que no es número se ignora). */
        fun isNewer(remote: String, local: String): Boolean {
            fun parts(v: String) = v.split('.', '-', ' ').map { p -> p.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
            val a = parts(remote); val b = parts(local)
            for (i in 0 until maxOf(a.size, b.size)) {
                val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
                if (x != y) return x > y
            }
            return false
        }
    }
}
