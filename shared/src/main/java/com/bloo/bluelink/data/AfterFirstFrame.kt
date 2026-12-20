package com.bloo.bluelink.data

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.view.Choreographer

/**
 * Runs [block] on the main thread just after the next frame is drawn (a frame callback, then the
 * next main-loop turn), unless the activity has gone: start-up work the first frame does not need.
 * The one copy both apps' main activities share.
 */
fun Activity.afterFirstFrame(block: () -> Unit) {
    val activity = this
    Choreographer.getInstance().postFrameCallback {
        Handler(Looper.getMainLooper()).post { if (!activity.isDestroyed) block() }
    }
}
