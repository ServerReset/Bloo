package com.bloo.bluelink.wear

import com.bloo.bluelink.data.WatchSyncProtocol
import com.bloo.bluelink.data.installDownloadedApk
import com.bloo.bluelink.ioScope
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import com.bloo.bluelink.suspendRunCatching

/**
 * The manifest-declared Data Layer endpoint: receives the phone's pushes even when the app is closed. The work lives in [WearDataLayerSync].
 */
class WatchDataListenerService : WearableListenerService() {
    private val scope = ioScope()

    override fun onCreate() {
        super.onCreate()
        WearNotifier.stopPhoneBridging(this)
    }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        for (event in dataEvents) {
            if (event.type != DataEvent.TYPE_CHANGED) continue
            val map = DataMapItem.fromDataItem(event.dataItem).dataMap
            val path = event.dataItem.uri.path ?: continue
            when (path) {
                WatchSyncProtocol.PATH_SNAPSHOT -> {
                    val bytes = map.getByteArray("payload")
                    scope.launch { WearDataLayerSync.mirrorSnapshot(applicationContext, bytes) }
                }
                WatchSyncProtocol.PATH_COMMAND_RESULT ->
                    WearDataLayerSync.applyCommandResult(applicationContext, map.getByteArray("payload"))
                WatchSyncProtocol.PATH_WATCH_APK -> {
                    // A Play copy is updated by Play; a pushed GitHub APK has a different signing key and cannot replace it.
                    if (BuildConfig.PLAY_DISTRIBUTION) continue
                    val asset = map.getAsset("apk") ?: continue
                    scope.launch { installPushedApk(asset) }
                }
            }
        }
    }

    /**
     * Pull the APK asset off the Data Layer, write it, and launch the system installer via the shared
     * [installDownloadedApk], so unknown-sources handling matches every other install path.
     */
    @android.annotation.SuppressLint("WearRecents") // starting the installer from a Service
    private suspend fun installPushedApk(asset: com.google.android.gms.wearable.Asset) {
        val bytes = suspendRunCatching {
            com.google.android.gms.wearable.Wearable.getDataClient(applicationContext)
                .getFdForAsset(asset).await().inputStream.use { it.readBytes() }
        }.getOrNull() ?: return
        val file = WearDataLayerSync.writePushedApk(applicationContext, bytes) ?: return
        installDownloadedApk(applicationContext, file)
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        super.onMessageReceived(messageEvent)
        val phone = messageEvent.sourceNodeId
        when (messageEvent.path) {
            WatchSyncProtocol.PATH_CRED_OFFER -> scope.launch { WearCredentialSync.onOffer(applicationContext, phone) }
            WatchSyncProtocol.PATH_CRED_PAYLOAD ->
                scope.launch { WearCredentialSync.onPayload(applicationContext, phone, messageEvent.data) }
            // The user cancelled on the phone: clear the code so the watch isn't left showing it.
            WatchSyncProtocol.PATH_CRED_CANCEL -> WearCredentialSync.cancel()
            WatchSyncProtocol.PATH_ALERT -> WearNotifier.phoneAlert(applicationContext, messageEvent.data)
        }
    }
}
