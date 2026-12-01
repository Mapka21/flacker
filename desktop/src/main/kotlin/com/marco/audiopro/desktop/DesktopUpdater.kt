package com.marco.audiopro.desktop

import com.marco.audiopro.core.AppRelease
import com.marco.audiopro.core.UpdateInstaller
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipInputStream

/**
 * Actualizar Flacker en Windows: baja `Flacker-Windows.zip`, lo descomprime aparte y deja un
 * script que espera a que Flacker se cierre, copia la versión nueva encima de la carpeta donde está
 * instalada y la vuelve a abrir. Todo en la carpeta del usuario: no pide permisos de administrador.
 *
 * @param installDir carpeta con Flacker.exe (la de la app instalada).
 * @param exit cierra la app (guarda ajustes y sale) para que se puedan cambiar los archivos.
 */
class DesktopUpdater(private val installDir: File, private val exit: () -> Unit) : UpdateInstaller {
    private val work = File(System.getProperty("java.io.tmpdir"), "flacker-update")

    override fun assetUrl(r: AppRelease) = r.zipUrl
    override fun downloadTarget() = File(work, "Flacker-Windows.zip")

    override suspend fun install(file: File) {
        val fresh = withContext(Dispatchers.IO) { unpack(file, File(work, "nuevo")) }
        val script = writeScript(fresh, installDir, ProcessHandle.current().pid(), File(work, "actualizar.ps1"))
        ProcessBuilder(
            "powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-WindowStyle", "Hidden", "-File", script.path,
        ).redirectErrorStream(true).redirectOutput(File(work, "actualizar.log")).start()
        exit()
    }

    companion object {
        /**
         * La carpeta de la app instalada: la de Flacker.exe que la abrió (jpackage la deja en
         * `jpackage.app-path`). null si corre desde Gradle o las pruebas: ahí no hay qué actualizar.
         */
        fun installedDir(): File? = System.getProperty("jpackage.app-path")?.let(::File)?.parentFile
            ?.takeIf { File(it, "Flacker.exe").isFile }

        /** Descomprime [zip] en [dest] (vacía) y regresa la carpeta que trae Flacker.exe. */
        fun unpack(zip: File, dest: File): File {
            dest.deleteRecursively()
            dest.mkdirs()
            val root = dest.canonicalFile
            ZipInputStream(zip.inputStream().buffered()).use { z ->
                while (true) {
                    val e = z.nextEntry ?: break
                    val out = File(dest, e.name).canonicalFile
                    // Nada de rutas que se salgan de la carpeta ("../").
                    require(out.path.startsWith(root.path + File.separator)) { "Ruta inválida en el zip: ${e.name}" }
                    if (e.isDirectory) out.mkdirs() else { out.parentFile.mkdirs(); out.outputStream().use { z.copyTo(it) } }
                }
            }
            return dest.walkTopDown().firstOrNull { it.isFile && it.name.equals("Flacker.exe", ignoreCase = true) }?.parentFile
                ?: error("El zip no trae Flacker.exe")
        }

        /**
         * Script de PowerShell: espera a que el proceso [pid] termine, copia [from] sobre [to]
         * (borra lo que ya no venga, menos los .ico del acceso directo) y abre Flacker otra vez.
         */
        fun writeScript(from: File, to: File, pid: Long, script: File): File {
            fun q(f: File) = "'" + f.path.replace("'", "''") + "'"
            script.parentFile.mkdirs()
            // Con BOM: así PowerShell 5 lo lee como UTF-8 (rutas con acentos).
            script.writeText(
                "﻿" + """
                ${'$'}ErrorActionPreference = 'Continue'
                try { Wait-Process -Id $pid -Timeout 90 -ErrorAction Stop } catch {}
                Start-Sleep -Milliseconds 800
                robocopy ${q(from)} ${q(to)} /MIR /XF *.ico /R:10 /W:1 /NFL /NDL /NJH /NJS
                if (${'$'}LASTEXITCODE -ge 8) { "robocopy fallo: ${'$'}LASTEXITCODE" }
                Start-Process -FilePath ${q(File(to, "Flacker.exe"))}
                """.trimIndent(),
                Charsets.UTF_8,
            )
            return script
        }
    }
}
