package com.bloo.bluelink.ui

import android.app.Activity
import android.app.HandoffActivityData
import android.app.HandoffActivityParams
import android.content.Intent
import android.os.PersistableBundle
import androidx.annotation.RequiresApi
import androidx.core.net.toUri

/** The first Android with Handoff: a session offered on the person's other devices and picked up there. */
internal const val HANDOFF_SDK = 37

/** The link to reopen, as it travels from one device's Bloo to the other's. */
internal const val EXTRA_HANDOFF_LINK = "com.bloo.bluelink.handoff.LINK"

/** Offers what is on screen to the person's other devices, or withdraws the offer. */
@RequiresApi(HANDOFF_SDK)
internal fun offerHandoff(activity: Activity, offer: Boolean) =
    activity.setHandoffEnabled(offer, HandoffActivityParams.Builder().build())

/**
 * The session at [link] (see [continueUri]) for the other device: the same activity there, or the link itself where that cannot start.
 * Without a link (the garage emptied since the offer) it is simply the app.
 */
@RequiresApi(HANDOFF_SDK)
internal fun handoffData(activity: Activity, link: String?): HandoffActivityData =
    HandoffActivityData.Builder(activity.componentName).apply {
        if (link != null) {
            setExtras(PersistableBundle().apply { putString(EXTRA_HANDOFF_LINK, link) })
            setFallbackUri(link.toUri())
        }
    }.build()

/** The place another device handed over, read back from the launch [intent]: a link like any other, so navigation only. */
internal fun handedOffLink(intent: Intent?): BlooLink? = parseBlooLink(intent?.getStringExtra(EXTRA_HANDOFF_LINK))
