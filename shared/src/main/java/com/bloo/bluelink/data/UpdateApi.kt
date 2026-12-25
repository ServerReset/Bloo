package com.bloo.bluelink.data

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import com.bloo.bluelink.suspendRunCatching

data class WorkflowRun(
    val runNumber: Int,
    val htmlUrl: String,
    val displayTitle: String? = null,
    val phoneApkUrl: String? = null,
    /** The release's changelog (see android.yml's "Publish build" step), shown as patch notes. */
    val releaseNotes: String? = null,
    /** The same release's watch APK URL, offered to a paired watch; null when the release has none. */
    val watchApkUrl: String? = null,
)

/** The one user-facing build label, from the CI run number (BuildConfig.BUILD_RUN_NUMBER). */
fun buildLabel(runNumber: Int, branch: String = ""): String {
    val base = if (runNumber <= 0) "dev build" else "build $runNumber"
    val b = branch.trim()
    // No "· branch" suffix for the mainline (DEFAULT_BRANCH too), matching the update tile.
    return if (b.isEmpty() || b == "main" || b == "master" || b == UpdateApi.DEFAULT_BRANCH) base else "$base · $b"
}

/**
 * Checks GitHub for the latest build. BuildConfig.BUILD_RUN_NUMBER (baked in at CI build time) says
 * which one is currently installed.
 */
object UpdateApi {
    private const val OWNER = "ServerReset"
    private const val REPO = "Bloo"
    private const val PHONE_ASSET_NAME = "Bloo.apk"
    private const val WATCH_ASSET_NAME = "Bloo-watch.apk"

    /** [PHONE_ASSET_NAME] with one device type's native code only, gzipped: about a third of the download. Made by .github/phone-apk.sh. */
    private fun slimAssetName(abi: String) = "Bloo-$abi.apk$GZIP_SUFFIX"
    private const val GZIP_SUFFIX = ".gz"

    /** The branch new builds land on - see UpdateChecker. */
    const val DEFAULT_BRANCH = "claude/great-faraday-QuX3x"

    /** The GitHub Releases page, a manual fallback to the in-app checker. */
    const val RELEASES_URL = "https://github.com/$OWNER/$REPO/releases"

    private val json = BlooLenientJson

    // Short timeouts: an update check should fail fast.
    private val client: OkHttpClient = ApiHttp.shortTimeoutClient()

    /** One file attached to a GitHub Release, matched by [name]. */
    @Serializable
    private data class ReleaseAsset(
        val name: String = "",
        @SerialName("browser_download_url") val browserDownloadUrl: String = "",
        /** "uploaded" once the file is complete; anything else (e.g. "starter") is a half-finished upload. */
        val state: String = "",
        val size: Long = 0,
    ) {
        /** A finished, non-empty file: the only kind an update may point at. */
        val ready: Boolean get() = state == "uploaded" && size > 0 && browserDownloadUrl.isNotBlank()
    }

    /** The fields read from GitHub's Release API response. */
    @Serializable
    private data class ReleaseResponse(
        @SerialName("tag_name") val tagName: String = "",
        @SerialName("html_url") val htmlUrl: String = "",
        val name: String? = null,
        val body: String? = null,
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        val assets: List<ReleaseAsset> = emptyList(),
    )

    /** The latest published build release, or null on any failure. Takes no branch: releases are not branch-scoped. */
    suspend fun fetchLatestSuccessfulRun(): WorkflowRun? = withContext(Dispatchers.IO) {
        suspendRunCatching {
            val url = "https://api.github.com/repos/$OWNER/$REPO/releases"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("per_page", "10")
                .build()
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .get()
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                latestRunFrom(resp.body.string())
            }
        }.getOrNull()
    }

    /** The newest finished build in a releases list: published, a "build-N" tag, a fully uploaded phone APK, highest N. */
    internal fun latestRunFrom(body: String, abi: String = android.os.Build.SUPPORTED_ABIS?.firstOrNull().orEmpty()): WorkflowRun? {
        val releases = json.decodeFromString(ListSerializer(ReleaseResponse.serializer()), body)
        // Skips "vN" releases, drafts, prereleases and still-uploading APKs. Highest N, since overlapping runs publish out of order.
        val release = releases.filter { r ->
            !r.draft && !r.prerelease && r.tagName.startsWith("build-") &&
                r.assets.any { it.name == PHONE_ASSET_NAME && it.ready }
        }.maxByOrNull { it.tagName.removePrefix("build-").toIntOrNull() ?: -1 } ?: return null
        val runNumber = release.tagName.removePrefix("build-").toIntOrNull() ?: return null
        if (release.htmlUrl.isBlank()) return null
        return WorkflowRun(
            runNumber = runNumber,
            htmlUrl = release.htmlUrl,
            displayTitle = release.name,
            // The small file for this device when the release has one, else the full APK (a Chromebook, an older release).
            phoneApkUrl = listOf(slimAssetName(abi), PHONE_ASSET_NAME)
                .firstNotNullOfOrNull { name -> release.assets.firstOrNull { it.name == name && it.ready }?.browserDownloadUrl },
            releaseNotes = extractChangelog(release.body),
            watchApkUrl = release.assets.firstOrNull { it.name == WATCH_ASSET_NAME && it.ready }?.browserDownloadUrl,
        )
    }

    // Only the changelog after this marker: the tile shows install steps on its own.
    private const val CHANGELOG_MARKER = "### What's changed"

    private fun extractChangelog(body: String?): String? {
        if (body.isNullOrBlank()) return null
        val marker = body.indexOf(CHANGELOG_MARKER)
        val notes = if (marker >= 0) body.substring(marker + CHANGELOG_MARKER.length) else body
        return notes
            .lineSequence()
            .dropWhile { it.isBlank() || it.trim() == "## What's Changed" }
            .filterNot { it.trim().startsWith("**Full Changelog**") }
            .joinToString("\n")
            .trim()
            .takeIf { it.isNotBlank() }
    }

    // A whole APK over a slow connection needs more than the metadata client's read timeout.
    private val downloadClient: OkHttpClient = client.newBuilder()
        .readTimeout(5, TimeUnit.MINUTES)
        .build()

    /** Streams [url] to [destination] with 0-1 progress (when Content-Length is known); true only once fully written. */
    suspend fun downloadApk(url: String, destination: File, onProgress: (Float) -> Unit): Boolean =
        withContext(Dispatchers.IO) {
            suspendRunCatching {
                val request = Request.Builder().url(url).get().build()
                downloadClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) return@use false
                    val responseBody = resp.body
                    val total = responseBody.contentLength()
                    destination.parentFile?.mkdirs()
                    // Temp file first, so a failed download never leaves a truncated APK in place.
                    val tmp = File(destination.parentFile, "${destination.name}.tmp")
                    // Counted as received, before any unpacking, so progress and the length check speak of the download.
                    val received = CountingStream(responseBody.byteStream())
                    val apk = if (url.endsWith(GZIP_SUFFIX)) java.util.zip.GZIPInputStream(received, 64 * 1024) else received
                    apk.use { input ->
                        tmp.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                if (total > 0) onProgress((received.count.toFloat() / total).coerceIn(0f, 1f))
                            }
                        }
                    }
                    // A 200 that isn't the APK (captive portal) or a short read must not be staged: check "PK" and length.
                    val complete = (total <= 0 || received.count == total) &&
                        tmp.inputStream().use { it.read() == 'P'.code && it.read() == 'K'.code }
                    if (!complete) {
                        tmp.delete()
                        return@use false
                    }
                    tmp.renameTo(destination)
                }
            }.getOrDefault(false)
        }
}

/** Counts the bytes read through it. */
private class CountingStream(input: java.io.InputStream) : java.io.FilterInputStream(input) {
    var count = 0L
        private set

    override fun read(): Int = super.read().also { if (it >= 0) count++ }

    override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also { if (it > 0) count += it }
}

/** Hand a downloaded APK to the installer via a FileProvider content:// URI; returns whether it launched. */
fun installDownloadedApk(context: Context, apk: File): Boolean = runCatching {
    if (!context.packageManager.canRequestPackageInstalls()) {
        val settingsIntent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            "package:${context.packageName}".toUri(),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(settingsIntent)
        // False: only the settings page opened, so callers show their "allow, then tap again" hint.
        return@runCatching false
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
    true
}.getOrDefault(false)

/** The pure update-check predicates; callers keep their own storage and result mapping. */
object UpdateGate {
    /** Skip the check for an unstamped build, or (unless [force]) a recent check or an active snooze. */
    fun shouldSkipCheck(
        buildRunNumber: Int,
        force: Boolean,
        now: Long,
        lastCheckedAt: Long,
        snoozeUntil: Long,
        minIntervalMs: Long,
    ): Boolean {
        if (buildRunNumber <= 0) return true
        if (force) return false

        if (withinWindow(now, lastCheckedAt, minIntervalMs)) return true

        // A snooze further out than anyone can set (clock change) is ignored.
        if (now < snoozeUntil && snoozeUntil - now <= UPDATE_SNOOZE_MS) return true

        return false
    }

    /** Whether [run] is strictly newer than the installed [buildRunNumber]. */
    fun isNewer(run: WorkflowRun, buildRunNumber: Int): Boolean = run.runNumber > buildRunNumber
}
