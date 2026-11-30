package com.bloo.bluelink.update

import android.content.Context
import com.bloo.bluelink.data.AppLog
import java.io.File

/**
 * Housekeeping for the update download cache.
 *
 * The staged APK (`cacheDir/apk/Bloo.apk`, plus any stray `.tmp`) is only read in the session that
 * downloaded it, so it is cleared on every start. Best-effort.
 */
object UpdateCleanup {
    /** The one directory every staged update file lives in ([BlooApplication], [UpdateApi]). */
    private fun apkDir(context: Context): File = File(context.cacheDir, "apk")

    /** The staged update APK's path, named once for the downloader, installer and crash reporter. */
    fun stagedApkFile(context: Context): File = File(apkDir(context), "Bloo.apk")

    /** Delete every staged update download; nothing depends on it surviving a restart. */
    fun clearStagedDownloads(context: Context) {
        val dir = apkDir(context.applicationContext)
        if (!dir.exists()) return
        runCatching {
            val files = dir.listFiles().orEmpty()
            if (files.isEmpty()) return
            var freed = 0L
            files.forEach { f ->
                val len = f.length()
                if (f.delete()) freed += len
            }
            if (freed > 0) AppLog.log("Update cleanup: removed ${freed / 1024}KB of staged downloads.")
        }.onFailure { AppLog.log("Update cleanup failed: ${it.javaClass.simpleName}") }
    }
}
