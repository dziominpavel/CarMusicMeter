package com.example.carmusicmeter.versioncheck

import android.content.Intent
import android.net.Uri

/**
 * Куда вести пользователя после верной суммы. Это не удаление пакета:
 * либо системный просмотр APK, либо экран разрешения установки.
 */
data class InstallStep(
    val action: String,
    val data: String,
    val mime: String?,
    val grantRead: Boolean,
) {
    val removesPackage: Boolean
        get() = action.contains("UNINSTALL") || action.contains("DELETE") || data.contains("uninstall")

    fun toIntent(): Intent {
        val intent = Intent(action)
        if (mime != null) {
            intent.setDataAndType(Uri.parse(data), mime)
        } else {
            intent.data = Uri.parse(data)
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (grantRead) intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return intent
    }
}

fun chooseInstallStep(canInstall: Boolean, packageName: String, contentUri: String): InstallStep {
    if (!canInstall) {
        return InstallStep(
            action = "android.settings.MANAGE_UNKNOWN_APP_SOURCES",
            data = "package:$packageName",
            mime = null,
            grantRead = false,
        )
    }
    return InstallStep(
        action = "android.intent.action.VIEW",
        data = contentUri,
        mime = "application/vnd.android.package-archive",
        grantRead = true,
    )
}
