package com.marco.audiopro.desktop

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * La actualización de Windows de punta a punta, en carpetas temporales: descomprime el zip del
 * release, corre el script de PowerShell y revisa que la carpeta "instalada" quede con la versión
 * nueva, sin lo viejo y con el .ico del acceso directo.
 */
class DesktopUpdaterTest {
    @Test fun reemplazaLaInstalacionYConservaElIcono() {
        val tmp = Files.createTempDirectory("flacker-upd-test").toFile()
        try {
            // Un .exe que no abre ventana y termina solo, para que el "volver a abrir" no moleste.
            val exe = File(System.getenv("WINDIR") ?: "C:\\Windows", "System32\\rundll32.exe").readBytes()
            val zip = File(tmp, "Flacker-Windows.zip")
            ZipOutputStream(zip.outputStream()).use { z ->
                z.putNextEntry(ZipEntry("Flacker/Flacker.exe")); z.write(exe); z.closeEntry()
                z.putNextEntry(ZipEntry("Flacker/app/nuevo.jar")); z.write("nuevo".toByteArray()); z.closeEntry()
            }
            val install = File(tmp, "Programas con acento ó/Flacker").apply { mkdirs() }
            File(install, "Flacker.exe").writeText("viejo")
            File(install, "app").mkdirs(); File(install, "app/viejo.jar").writeText("viejo")
            File(install, "Flacker-3.3.ico").writeText("icono")

            val fresh = DesktopUpdater.unpack(zip, File(tmp, "nuevo"))
            assertEquals("Flacker", fresh.name)
            // Un proceso que ya terminó: el script no tiene que esperar.
            val gone = ProcessBuilder("cmd", "/c", "exit").start().also { it.waitFor() }.pid()
            val script = DesktopUpdater.writeScript(fresh, install, gone, File(tmp, "actualizar.ps1"))
            val p = ProcessBuilder("powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", script.path)
                .redirectErrorStream(true).start()
            val out = p.inputStream.bufferedReader().readText()
            assertTrue("El script tardó demasiado: $out", p.waitFor(90, TimeUnit.SECONDS))

            assertArrayEquals(exe, File(install, "Flacker.exe").readBytes())
            assertEquals("nuevo", File(install, "app/nuevo.jar").readText())
            assertFalse(File(install, "app/viejo.jar").exists())
            assertEquals("icono", File(install, "Flacker-3.3.ico").readText())
        } finally {
            Thread.sleep(1500) // que termine el rundll32 que se abrió
            tmp.deleteRecursively()
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun rechazaRutasQueSeSalenDeLaCarpeta() {
        val tmp = Files.createTempDirectory("flacker-upd-test").toFile()
        try {
            val zip = File(tmp, "malo.zip")
            ZipOutputStream(zip.outputStream()).use { z -> z.putNextEntry(ZipEntry("../fuera.txt")); z.write(1); z.closeEntry() }
            DesktopUpdater.unpack(zip, File(tmp, "nuevo"))
        } finally { tmp.deleteRecursively() }
    }
}
