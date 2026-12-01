package com.marco.audiopro

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.marco.audiopro.core.AppRelease
import com.marco.audiopro.core.UpdateInstaller
import java.io.File

/**
 * Actualizar Flacker en el cel: baja `Flacker.apk` y abre el instalador de Android, que sólo pide
 * confirmar ("Actualizar"). La primera vez Android pide permitir instalar apps desde Flacker.
 */
class AndroidUpdater(private val context: Context) : UpdateInstaller {
    override fun assetUrl(r: AppRelease) = r.apkUrl

    // En la carpeta que ya comparte el FileProvider de la app (cache/share).
    override fun downloadTarget() = File(context.cacheDir, "share/Flacker-update.apk")

    override suspend fun install(file: File) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            error("Activa \"Permitir de esta fuente\", regresa y toca Reintentar")
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.share", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
