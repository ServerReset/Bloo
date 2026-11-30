package com.bloo.bluelink.data

/** Pure decisions for the foreground sync poll: has another device changed the file, and when to look again. */
object SyncPoll {
    /** How often the app asks whether the file changed while it is on screen. */
    const val POLL_INTERVAL_MS = 10_000L

    /** The least time between content downloads for a provider that reports no modified time. */
    const val CONTENT_PEEK_MIN_INTERVAL_MS = 30_000L

    /** Whether the file changed by its modified time (provider clock); null when unreported, so the caller uses the hash. */
    fun changedByModifiedTime(providerModifiedMs: Long?, lastSyncMs: Long): Boolean? =
        providerModifiedMs?.let { it > lastSyncMs }

    /** Whether enough time has passed to download the file again for a hash check. */
    fun contentPeekDue(nowMs: Long, lastPeekMs: Long): Boolean =
        nowMs - lastPeekMs >= CONTENT_PEEK_MIN_INTERVAL_MS

    /** Whether the file's content hash differs from the last synced one; a file with no hash is not a visible change. */
    fun changedByHash(remoteHash: String?, lastSyncedHash: String?): Boolean =
        remoteHash != null && remoteHash != lastSyncedHash

    /** The ordering the poll checks in: the cheap metadata test first, then the hash only when it must. */
    fun changed(
        providerModifiedMs: Long?,
        lastSyncMs: Long,
        peekDue: Boolean,
        remoteHash: () -> String?,
        lastSyncedHash: String?,
    ): Boolean {
        changedByModifiedTime(providerModifiedMs, lastSyncMs)?.let { return it }
        if (!peekDue) return false
        return changedByHash(remoteHash(), lastSyncedHash)
    }

    /**
     * Whether a pass that found the file changed should write it. Not when it has nothing of its own to say: our upload
     * bumps the modified time, so unconditional uploads would feed a write every poll.
     */
    fun shouldUpload(
        dirtyKeys: Collection<String>,
        registryChanged: Boolean,
        primaryChanged: Boolean,
        fullAdopt: Boolean,
        fileAlreadyCarriesUs: Boolean,
    ): Boolean =
        dirtyKeys.isNotEmpty() || registryChanged || primaryChanged || fullAdopt || !fileAlreadyCarriesUs
}
