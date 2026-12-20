package com.bloo.bluelink.update

import android.content.Context
import android.os.Build
import com.bloo.bluelink.BuildConfig

/**
 * How THIS copy gets its updates, decided from how it was INSTALLED, not how it was built: Play can
 * adopt a sideloaded copy (same package and key), which must then stop updating itself, as Play requires.
 * [fromPlayStore] picks the update path; [canSelfInstall] says what this build can do about it.
 */
internal object UpdateRuntime {
    /** The Play Store's own package: what the package manager reports as the installer for a Play install. */
    private const val PLAY_STORE_PACKAGE = "com.android.vending"

    /** Bloo's Play Store listing: resolves for testers on either track and stays right in production. */
    const val PLAY_LISTING_URL = "https://play.google.com/store/apps/details?id=com.bloo.bluelink"

    /**
     * Where someone who has NOT joined the testing yet signs up: the testers' Google Group. Being in it is
     * what puts an account on the tester list; the listing above only resolves for accounts that are.
     */
    const val JOIN_TESTING_URL = "https://groups.google.com/g/bloo-testing"

    @Volatile
    private var fromPlay: Boolean? = null

    /**
     * Whether Google Play installed this copy. Read once from the package manager and cached -- it
     * cannot change while the process lives, because installing replaces the process.
     */
    fun fromPlayStore(context: Context): Boolean = fromPlay ?: synchronized(this) {
        fromPlay ?: detect(context).also { fromPlay = it }
    }

    private fun detect(context: Context): Boolean = runCatching {
        val pm = context.packageManager
        val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(context.packageName).installingPackageName
        } else {
            // The only spelling below API 30, where getInstallSourceInfo (above) does not exist.
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(context.packageName)
        }
        installer == PLAY_STORE_PACKAGE
    }.getOrDefault(false)

    /**
     * Whether this BUILD carries its own installer. False for the Play artifact, which by design has
     * no REQUEST_INSTALL_PACKAGES and no installer code to reach it with -- see
     * src/sideload/AndroidManifest.xml.
     */
    val canSelfInstall: Boolean get() = !BuildConfig.PLAY_DISTRIBUTION

    /**
     * THE decision every update surface asks: does this copy update from the GitHub release? Not if Play
     * installed it ([fromPlayStore]), and only if the build has an installer ([canSelfInstall]).
     */
    fun usesGitHub(context: Context): Boolean = canSelfInstall && !fromPlayStore(context)
}
