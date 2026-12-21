package com.bloo.bluelink.data

import android.content.Context
import androidx.core.net.toUri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.withLock
import com.bloo.uicommon.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import com.bloo.bluelink.ioScope
import com.bloo.bluelink.rethrowIfCancellation
import kotlinx.coroutines.async
import com.bloo.bluelink.suspendRunCatching

private const val SyncRetryDelayMs = 1000L

// --- Drive main-to-main sync engine --

suspend fun SettingsStore.resetSyncStateForNewFile() {
    editRaw {
        it.remove(stringPreferencesKey(PrefKeys.SYNC_LAST_HASH))
        it.remove(booleanPreferencesKey(PrefKeys.SYNC_SYNCED_EVER))
        it.remove(stringPreferencesKey(PrefKeys.SYNC_LAST_MS))
        it.remove(stringPreferencesKey(PrefKeys.SYNC_DIRTY_KEYS))
        it.remove(booleanPreferencesKey(PrefKeys.SYNC_PULL_PRIMARY))
        it.remove(stringPreferencesKey(PrefKeys.SYNC_DEVICES_CACHE))
        it.remove(stringPreferencesKey(PrefKeys.SYNC_PRIMARY_CACHE))
        it.remove(stringPreferencesKey(PrefKeys.SYNC_PRIMARY_PENDING))
        it.remove(stringPreferencesKey(PrefKeys.SYNC_PENDING_REMOVED_DEVICE_IDS))
        // Drop the cached file id too - the new file has its own (or will mint one).
        it.remove(stringPreferencesKey(PrefKeys.SYNC_FILE_ID))
    }
}

/**
 * The last-modified time a Storage Access Framework document reports, in epoch millis, or null when
 * the URI is not a document URI, the provider returns nothing, or the query throws. Comparing in the
 * provider's clock keeps sync skew-safe and free of self-reimport.
 */
private fun SettingsStore.providerLastModifiedMs(parsed: android.net.Uri): Long? = runCatching {
    if (android.provider.DocumentsContract.isDocumentUri(context, parsed)) {
        context.contentResolver.query(
            parsed, arrayOf(android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED),
            null, null, null,
        )?.use { if (it.moveToFirst()) it.getLong(0).takeIf { ts -> ts > 0 } else null }
    } else null
}.getOrNull()

/**
 * A cheap "did another device write the file?" check for the foreground poll: one metadata query, no
 * download. The file's modified time is read in the PROVIDER's clock and compared with what this
 * device last wrote or read there, so our own uploads never look like a change. A provider that
 * reports no modified time is checked by content hash instead, at most every 30 seconds. False when
 * there is no sync file.
 */
suspend fun SettingsStore.syncFileChangedRemotely(): Boolean {
    // One read of the store for the whole check (this runs on every foreground poll tick), so the three facts also agree.
    val prefs = SettingsSnapshot.read(context)
    val uri = syncUri(prefs) ?: return false
    val parsed = uri.toUri()
    val modified = kotlinx.coroutines.withContext(Dispatchers.IO) { providerLastModifiedMs(parsed) }
    val now = android.os.SystemClock.elapsedRealtime()
    val due = modified == null && SyncPoll.contentPeekDue(now, lastContentPeekMs)
    if (due) lastContentPeekMs = now
    // The decision is SyncPoll.changed; the file is downloaded only with no modified time and a peek due.
    val remoteHash = suspend {
        kotlinx.coroutines.withContext(Dispatchers.IO) {
            suspendRunCatching { readDriveText(parsed) }.onFailure { rethrowUnlessTimeout(it) }.getOrNull()
        }?.substringAfter('\n', "")?.takeIf { it.isNotBlank() }?.let { SyncMerge.parseMeta(it)?.hash }
    }
    val hash = if (due) remoteHash() else null
    return SyncPoll.changed(modified, lastSyncMs(prefs), due, { hash }, syncLastHash(prefs))
}

/** When [syncFileChangedRemotely] last downloaded the file to compare hashes (providers with no modified time). */
private var lastContentPeekMs = 0L

/**
 * Writes the sync body to the Drive file and reads it back: read-write-truncate, flushed to disk before the descriptor closes (a plain
 * "wt" stream can close before the provider has the bytes), then verified against what was written. Throws when the write did not land.
 */
private suspend fun SettingsStore.writeDriveFile(parsed: android.net.Uri, body: String) {
    withDriveRetry {
        kotlinx.coroutines.withTimeout(DRIVE_IO_TIMEOUT_MS) {
            context.contentResolver.openFileDescriptor(parsed, "rwt")?.use { pfd ->
                val out = java.io.FileOutputStream(pfd.fileDescriptor)
                out.write(body.toByteArray())
                out.flush()
                pfd.fileDescriptor.sync()
            } ?: error("Couldn't open the Drive file for writing")
            val verify = context.readUriText(parsed)
            if (verify != body) error("Upload didn't verify: the Drive file doesn't match what was written")
        }
    }
}

/**
 * Whether the shared device registry has a real change to write: this device's own entry changed beyond its last-seen stamp, its heartbeat
 * has fallen due, or another device's entry changed. Pure, so it is easy to read and to test.
 */
internal fun registryChangedSince(
    remoteDevices: List<SyncMerge.SyncDevice>,
    outcomeDevices: List<SyncMerge.SyncDevice>,
    self: SyncMerge.SyncDevice,
    now: Long,
): Boolean {
    val remoteSelf = remoteDevices.firstOrNull { it.id == self.id }
    val selfChanged = remoteSelf == null || remoteSelf.copy(lastSeenMs = self.lastSeenMs) != self
    val heartbeatDue = remoteSelf == null || now - remoteSelf.lastSeenMs >= REGISTRY_HEARTBEAT_MS
    val othersChanged = outcomeDevices.filterNot { it.id == self.id } != remoteDevices.filterNot { it.id == self.id }
    return selfChanged || heartbeatDue || othersChanged
}

/**
 * Reads the sync file from Drive, with the timeout and retry. Returns the text (null when the read failed) and the message for a failed read.
 * Closes its stream: readText() alone leaks a descriptor to the provider on every pass.
 */
private suspend fun SettingsStore.readDriveFile(parsed: android.net.Uri): Pair<String?, String?> {
    var error: String? = null
    val content = suspendRunCatching {
        withDriveRetry { readDriveText(parsed) }
    }.onFailure {
        rethrowUnlessTimeout(it)
        error = if (it is TimeoutCancellationException) "Timed out reading the Drive file" else it.message ?: "Couldn't read the Drive file"
    }.getOrNull()
    return content to error
}

/** After a verified upload only: records this pass's content as what the file now holds. */
private suspend fun SettingsStore.recordUploadedPass(
    parsed: android.net.Uri,
    now: Long,
    uploadedDirtyKeys: Set<String>,
    localHash: String,
    outcomeDevices: List<SyncMerge.SyncDevice>,
    primaryToWrite: String?,
    pendingPrimary: String?,
    pendingRemovedIds: Set<String>,
) {
    // Keep lastSyncMs current too: it's the fallback gate for a file an older client wrote without `_hash`.
    val uploadedModifiedMs = providerLastModifiedMs(parsed)
    setLastSyncMs(uploadedModifiedMs ?: now)
    // Clear only the keys this body carried: an edit made after the snapshot must stay dirty.
    clearDirtyKeys(uploadedDirtyKeys)
    // Self-write guard: the next pass reads this hash back and its gate is a no-op.
    setSyncLastHash(localHash)
    setSyncSyncedEver(true)
    // Cache the registry + primary for offline Settings display.
    setSyncedDevicesCache(outcomeDevices)
    setSyncPrimaryCache(primaryToWrite)
    if (pendingPrimary != null) setSyncPrimaryPending(null)
    // A removed device is only gone once the upload that wrote a registry without it has landed.
    if (pendingRemovedIds.isNotEmpty()) {
        setSyncPendingRemovedDeviceIds(syncPendingRemovedDeviceIds() - pendingRemovedIds)
    }
}

/**
 * The import half of a pass: decides whether the file's settings should come in (the change gate, or the first sync after an update), and imports them
 * as a full adopt or a protected merge. Returns whether anything was imported. The gate, not a flag, is what stops a file re-importing itself.
 */
private suspend fun SettingsStore.importRemoteSettings(
    remoteJson: String?,
    remoteHasContent: Boolean,
    remoteHash: String?,
    remoteTs: Long,
    pullPrimary: Boolean,
): Boolean {
    // Nothing to import without content: the same answer the gate below gives, read once here for the calls that need a String.
    val json = remoteJson ?: return false
    val syncedEver = syncSyncedEver()
    // Change gate: the content hash (skew-immune, no ping-pong); modified time only for a file without one.
    val gatePassed = if (remoteHash != null) remoteHash != syncLastHash() else remoteTs > lastSyncMs()
    val fullAdopt = pullPrimary || !syncedEver
    val shouldImport = remoteHasContent && (pullPrimary || !syncedEver || gatePassed)
    var imported = false
    if (shouldImport) {
        imported = if (fullAdopt) {
            adoptSettingsJson(json)
        } else {
            mergeSettingsJson(json, protect = dirtyKeys())
        }
        if (imported) {
            AppLog.log(if (fullAdopt) "Drive sync: adopted settings from file" else "Drive sync: imported newer settings")
            // Record what we took so the next pass's gate is a no-op.
            if (remoteHash != null) setSyncLastHash(remoteHash)
            setSyncSyncedEver(true)
        }
    }
    return imported
}

/** The end of a pass: the error is persisted so a background worker's failure still shows in Settings. */
private suspend fun SettingsStore.finishSyncPass(
    error: String?,
    imported: Boolean,
    uploaded: Boolean,
    now: Long,
    outcomeDevices: List<SyncMerge.SyncDevice>,
    primaryToWrite: String?,
): SettingsStore.MainToMainSyncOutcome {
    setLastSyncError(error)
    return SettingsStore.MainToMainSyncOutcome(
        ran = true, imported = imported, uploaded = uploaded, syncedAtMs = if (uploaded) now else lastSyncMs(),
        error = error, devices = outcomeDevices, primaryDeviceId = primaryToWrite, selfDeviceId = syncDeviceId(),
    )
}

/**
 * One full bidirectional Drive-sync pass: download the file at [syncUri], import it when it changed,
 * then upload our settings when there is something to say.
 */
suspend fun SettingsStore.performMainToMainSync(
    /** The watch connected to THIS phone right now, if any: it is published in the registry, attached to this phone. */
    connectedWatchId: String? = null,
    connectedWatchName: String? = null,
): SettingsStore.MainToMainSyncOutcome = mainToMainSyncMutex.withLock {
    // The mutex keeps the periodic worker and the on-refresh collector from racing on the same file.
    val uri = syncUri() ?: return@withLock SettingsStore.MainToMainSyncOutcome(ran = false, imported = false, uploaded = false, syncedAtMs = lastSyncMs())
    if (syncWifiOnly()) {
        val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val wifi = cm.getNetworkCapabilities(cm.activeNetwork)
            ?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true
        if (!wifi) {
            AppLog.log("⚠ Drive sync: skipped (Wi-Fi only, on cellular)")
            return@withLock SettingsStore.MainToMainSyncOutcome(ran = false, imported = false, uploaded = false, syncedAtMs = lastSyncMs())
        }
    }
    val parsed = uri.toUri()
    // An install that synced before syncedEver existed must not full-adopt its own file and lose unsent edits.
    if (!syncSyncedEver() && lastSyncMs() > 0L) setSyncSyncedEver(true)
    val fileModifiedMs = providerLastModifiedMs(parsed)
    val (remoteContent, downloadError) = readDriveFile(parsed)
    val remoteJson = remoteContent?.substringAfter('\n', "")?.takeIf { it.isNotBlank() }
    val remoteTs = fileModifiedMs ?: (remoteContent?.substringBefore('\n')?.toLongOrNull() ?: 0L)
    // Drive-only metadata (hash, primary, registry); absent in an old-client or marker file.
    val remoteMeta = remoteJson?.let { SyncMerge.parseMeta(it) }
    val remoteHash = remoteMeta?.hash
    val remoteHasContent = remoteJson != null && SyncMerge.parseBackup(remoteJson) != null
    // File id: the remote's wins so every device converges, else the cache, else a fresh one.
    val cachedFileId = syncFileId()
    val resolvedFileId = remoteMeta?.fileId ?: cachedFileId ?: java.util.UUID.randomUUID().toString()
    if (resolvedFileId != cachedFileId) setSyncFileId(resolvedFileId)

    val pullPrimary = syncPullPrimary()
    val syncedEver = syncSyncedEver()
    val fullAdopt = pullPrimary || !syncedEver
    val imported = importRemoteSettings(remoteJson, remoteHasContent, remoteHash, remoteTs, pullPrimary)
    // Cleared only after a clean download, so a failed pass retries the pull.
    if (pullPrimary && downloadError == null) setSyncPullPrimary(false)

    val now = System.currentTimeMillis()
    var uploadError: String? = null
    val uploaded: Boolean
    // Filter devices queued for removal once, so the outcome, merge and upload body all agree.
    val pendingRemovedIds = syncPendingRemovedDeviceIds()
    val remoteDevices = (remoteMeta?.devices ?: emptyList()).filterNot { it.id in pendingRemovedIds }
    // Best-available registry for the outcome even if the upload half doesn't run.
    var outcomeDevices: List<SyncMerge.SyncDevice> = remoteDevices
    // Precedence: an un-uploaded local designation, then the file, then the cached copy.
    val pendingPrimary = syncPrimaryPending()
    val primaryToWrite: String? = pendingPrimary ?: remoteMeta?.primaryDeviceId ?: syncPrimaryDeviceId()
    // The whole upload block, bookkeeping included, needs a clean download.
    if (downloadError != null) {
        uploaded = false
    } else {
        val uploadedDirtyKeys = dirtyKeys()
        val self = selfSyncDevice(now)
        // This phone's watch, its "last seen" kept within the heartbeat so it isn't a change every poll.
        val watchEntry = connectedWatchId?.takeIf { it.isNotBlank() }?.let { id ->
            val wid = "watch:$id"
            val prior = remoteDevices.firstOrNull { it.id == wid }
            SyncMerge.SyncDevice(
                id = wid, name = connectedWatchName.orEmpty(), kind = SyncMerge.KIND_WATCH, hostId = self.id,
                lastSeenMs = if (prior != null && now - prior.lastSeenMs < REGISTRY_HEARTBEAT_MS) prior.lastSeenMs else now,
            )
        }
        val registry = remoteDevices.filterNot { it.isWatch && it.hostId == self.id && it.id != watchEntry?.id } + listOfNotNull(watchEntry)
        outcomeDevices = SyncMerge.mergeDevices(registry, self, now)
        // Upload only with something of our own to say: each upload looks like a remote change to the
        // next poll, so an unconditional one rewrites the file forever. Self's "seen now" alone isn't a change.
        val registryChanged = registryChangedSince(remoteDevices, outcomeDevices, self, now)
        val primaryChanged = primaryToWrite != remoteMeta?.primaryDeviceId
        val fileAlreadyCarriesUs = remoteHasContent && remoteHash != null && remoteHash == syncLastHash()
        val nothingToUpload = !SyncPoll.shouldUpload(
            dirtyKeys = uploadedDirtyKeys,
            registryChanged = registryChanged,
            primaryChanged = primaryChanged,
            fullAdopt = fullAdopt,
            fileAlreadyCarriesUs = fileAlreadyCarriesUs,
        )
        // A file this version can't read (a plain backup, or a newer format) is never overwritten.
        val remoteUnrecognised = remoteJson != null && !remoteHasContent
        if (remoteUnrecognised) {
            uploaded = false
            uploadError = "The Drive file isn't a Bloo sync file this version can read, so it was left as it is."
            AppLog.log("⚠ Drive sync: remote file not recognised; not overwriting it")
        } else if (nothingToUpload) {
            uploaded = false
            // Record the revision seen so the next poll is a no-op; with no modified time, the check is the sync.
            setLastSyncMs(fileModifiedMs ?: now)
        } else {
            // One snapshot for both hash and body, so the file's `_hash` matches its own content.
            val prefsSnapshot = SettingsSnapshot.read(context)
            val prefsMap: Map<String, Any> = prefsSnapshot.toNameMap()
            val photos = SyncPhotos.encode(prefsSnapshot).mapValues { it.value.content }
            // One set for both hash and body (see portableContentHash).
            val carriedTombstones = remoteJson?.let { SyncMerge.parseRemoved(it) } ?: emptySet()
            val localHash = SyncMerge.portableContentHash(prefsMap, uploadedDirtyKeys, photos, priorRemoved = carriedTombstones)
            val driveBody = SyncMerge.buildExportForMainToMain(
                prefs = prefsMap,
                dirtyKeys = uploadedDirtyKeys,
                photos = photos,
                hash = localHash,
                primaryDeviceId = primaryToWrite,
                selfDevice = self,
                knownDevices = registry,
                nowMs = now,
                fileId = resolvedFileId,
                // Carry the remote file's OWN tombstones forward.
                priorRemoved = carriedTombstones,
            )
            val body = "$now\n$driveBody"
            // Re-read just before writing: if another phone wrote meanwhile, don't drop its update; merge it next pass.
            val fileChangedMidPass = context.readUriText(parsed) != remoteContent
            if (fileChangedMidPass) {
                AppLog.log("Drive sync: the file changed during this pass; not overwriting it, the next pass merges the newer copy")
                uploadError = "The Drive file changed during sync; it will retry."
            }
            uploaded = !fileChangedMidPass && runCatching {
                writeDriveFile(parsed, body)
                AppLog.log("Drive sync: uploaded settings to ${parsed.lastPathSegment}")
                true
            }.onFailure {
                uploadError = if (it is TimeoutCancellationException) "Timed out writing the Drive file" else it.message ?: "Couldn't write the Drive file"
                AppLog.log("⚠ Drive sync: upload failed: ${it.message}")
            }.getOrElse { false }
            if (uploaded) recordUploadedPass(parsed, now, uploadedDirtyKeys, localHash, outcomeDevices, primaryToWrite, pendingPrimary, pendingRemovedIds)
        }
    }
    val error = uploadError ?: downloadError?.takeIf { remoteContent == null }
    return finishSyncPass(error, imported, uploaded, now, outcomeDevices, primaryToWrite)
}

/** A non-destructive end-to-end self-test of the Drive round-trip, for Settings' "Test sync". */
suspend fun SettingsStore.testSyncRoundTrip(): SettingsStore.SyncTestResult {
    val uri = syncUri() ?: return SettingsStore.SyncTestResult(false, "Drive sync isn't set up yet.")
    val parsed = uri.toUri()
    // 1. Confirm we still hold a persisted read+write grant for this file.
    val granted = suspendRunCatching {
        context.contentResolver.persistedUriPermissions.any {
            it.uri.toString() == uri && it.isReadPermission && it.isWritePermission
        }
    }.getOrDefault(false)
    if (!granted) return SettingsStore.SyncTestResult(false, "Lost access to the Drive file. Set up sync again.")
    // Serialized with real syncs so the read-then-write-back can't interleave with one.
    return mainToMainSyncMutex.withLock {
        // 2. Read current bytes (an empty/new file reads as "" or null).
        val current = suspendRunCatching {
            withDriveRetry { readDriveText(parsed) }
        }.getOrElse { e ->
            rethrowUnlessTimeout(e)
            val why = if (e is TimeoutCancellationException) "timed out reading" else (e.message ?: "couldn't read")
            return@withLock SettingsStore.SyncTestResult(false, "Couldn't read the Drive file ($why).")
        }
        // Write the SAME bytes back so user content is unchanged; only a genuinely empty file gets
        // a throwaway marker (overwritten by the next real sync's upload).
        val payload = current?.takeIf { it.isNotEmpty() } ?: "bloo-sync-test"
        // 3. Truncate-write + 4. verify, exactly as performMainToMainSync does.
        val verified = suspendRunCatching {
            withDriveRetry {
                kotlinx.coroutines.withTimeout(DRIVE_IO_TIMEOUT_MS) {
                    context.contentResolver.openOutputStream(parsed, "wt")?.use { it.write(payload.toByteArray()) }
                        ?: error("couldn't open for writing")
                    val readBack = context.readUriText(parsed)
                    readBack == payload
                }
            }
        }.getOrElse { e ->
            val why = if (e is TimeoutCancellationException) "timed out writing" else (e.message ?: "write failed")
            return@withLock SettingsStore.SyncTestResult(false, "Couldn't write the Drive file ($why).")
        }
        if (verified) {
            SettingsStore.SyncTestResult(true, "Drive sync is working: read, wrote and verified the file successfully.")
        } else {
            SettingsStore.SyncTestResult(false, "The write didn't verify: the provider may be dropping or truncating writes.")
        }
    }
}

/**
 * Reads the Drive file, waiting at most [DRIVE_IO_TIMEOUT_MS]. withTimeout can't interrupt a blocking read, so the read runs apart and
 * is awaited. Writes don't go this way: an abandoned write could land after a retry's.
 */
private suspend fun SettingsStore.readDriveText(parsed: android.net.Uri): String? {
    val read = driveReads.async { context.readUriText(parsed) }
    try {
        return kotlinx.coroutines.withTimeout(DRIVE_IO_TIMEOUT_MS) { read.await() }
    } finally {
        read.cancel()
    }
}

/** Where [readDriveText]'s reads run, apart from their callers, so a hung read never holds one up. */
private val driveReads = ioScope()

/** In a catch-all around a Drive read: our own timeout is a failure to report, but the caller being cancelled is not. */
internal fun rethrowUnlessTimeout(e: Throwable) {
    if (e is CancellationException && e !is TimeoutCancellationException) throw e
}

/**
 * Runs [block] once, and if it throws, once more after a short delay, absorbing a momentary Drive blip.
 */
private suspend fun <T> SettingsStore.withDriveRetry(block: suspend () -> T): T = driveRetry(block)

/** [withDriveRetry]'s body, readable without a store so the retry rules are pinned by a plain test. */
internal suspend fun <T> driveRetry(block: suspend () -> T): T = try {
    block()
} catch (e: CancellationException) {
    if (e is TimeoutCancellationException) {
        kotlinx.coroutines.delay(SyncRetryDelayMs)
        block()
    } else {
        throw e
    }
} catch (e: Exception) {
    // A cancelled caller stays cancelled: only a real failure is retried.
    rethrowIfCancellation(e)
    kotlinx.coroutines.delay(SyncRetryDelayMs)
    block()
}

/** How long this device may go without rewriting its "last seen" in the shared registry (kept under the "Active now" window). */
internal const val REGISTRY_HEARTBEAT_MS = 5L * 60 * 1000
