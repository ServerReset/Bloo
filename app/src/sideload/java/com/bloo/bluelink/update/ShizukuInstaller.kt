package com.bloo.bluelink.update

import android.content.IIntentReceiver
import android.content.IIntentSender
import android.content.Intent
import android.content.IntentSender
import android.content.pm.IPackageInstaller
import android.content.pm.IPackageInstallerSession
import android.content.pm.IPackageManager
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Process
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper

/**
 * Optional silent APK install via Shizuku: a real [PackageInstaller] session through the
 * [ShizukuBinderWrapper]-wrapped "package" binder, with the SDK wrappers built via reflected @hide
 * constructors (types from :hidden-api-stub; HiddenApiBypass lifts the non-SDK block first).
 *
 * Never crashes on a dead binder: callers fall back to the system installer on [Result.failure].
 */
object ShizukuInstaller : ShizukuInstall {

    /** Shizuku installed AND its service reachable (running + this app armed). */
    override fun isAvailable(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    /** Whether the user has already granted this app the Shizuku runtime permission. */
    override fun hasPermission(): Boolean = runCatching {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    /** Ask for the Shizuku runtime permission; the result arrives on the listener
     *  MainActivity registers. No-op if the binder is dead. */
    override fun requestPermission(requestCode: Int) {
        runCatching { Shizuku.requestPermission(requestCode) }
    }

    /**
     * On opting in: requests the Shizuku permission (which also lists Bloo in Shizuku's manager). With
     * no binder yet, a sticky binder-received listener requests once it arrives. False if Shizuku
     * isn't installed. Never throws.
     */
    override fun requestPermissionOnEnable(requestCode: Int): Boolean = runCatching {
        if (hasPermission()) return@runCatching true
        if (isAvailable()) {
            // Binder alive → prompt immediately.
            Shizuku.requestPermission(requestCode)
            return@runCatching true
        }
        // Binder not received yet. If the provider class is present at all, queue a
        // one-shot sticky listener so the prompt fires the moment the binder arrives.
        val listener = object : Shizuku.OnBinderReceivedListener {
            override fun onBinderReceived() {
                runCatching {
                    if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                        Shizuku.requestPermission(requestCode)
                    }
                }
                runCatching { Shizuku.removeBinderReceivedListener(this) }
            }
        }
        Shizuku.addBinderReceivedListenerSticky(listener)
        // We can't know synchronously whether Shizuku is installed-but-stopped vs
        // absent; the sticky listener simply never fires if it's absent. Report false
        // so the caller nudges the user to start Shizuku.
        false
    }.getOrDefault(false)

    /**
     * Install [apk] silently; blocking, so call off main. [callerPackageName] is the installer only
     * as root; under ADB (uid 2000) it must be "com.android.shell".
     */
    override fun installApk(apk: File, callerPackageName: String): Result<Unit> = runCatching {
        // Lift the runtime non-SDK block before reflecting into PackageInstaller; only needed here.
        // Only Android 9+ blocks non-SDK calls; below that there is nothing to lift.
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            runCatching { org.lsposed.hiddenapibypass.HiddenApiBypass.addHiddenApiExemptions("") }
        }
        require(apk.exists() && apk.length() > 0) { "APK missing or empty: ${apk.path}" }

        // Wrap the framework "package" service so the call runs in the privileged
        // Shizuku server, reach the hidden package installer, and wrap it too.
        val packageManager = IPackageManager.Stub.asInterface(
            ShizukuBinderWrapper(SystemServiceHelper.getSystemService("package")),
        )
        val installer = IPackageInstaller.Stub.asInterface(
            ShizukuBinderWrapper(packageManager.getPackageInstaller().asBinder()),
        )

        val isRoot = Shizuku.getUid() == 0
        val installerPackageName = if (isRoot) callerPackageName else "com.android.shell"
        val userId = if (isRoot) Process.myUserHandle().hashCode() else 0

        val pi = createPackageInstaller(installer, installerPackageName, null, userId)
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        // INSTALL_REPLACE_EXISTING (0x2) + INSTALL_ALLOW_TEST (0x4), the demo's flags -
        // replace-existing is what makes "update over the installed build" work.
        orInstallFlags(params, 0x00000002 or 0x00000004)

        // Any failure ABANDONS the session: close() alone doesn't, and orphans hit the per-uid cap.
        val sessionId = pi.createSession(params)
        var session: PackageInstaller.Session? = null
        try {
            val rawSession = IPackageInstallerSession.Stub.asInterface(
                ShizukuBinderWrapper(installer.openSession(sessionId).asBinder()),
            )
            session = createSession(rawSession)

            FileInputStream(apk).use { input ->
                session.openWrite("base.apk", 0, apk.length()).use { output ->
                    val buf = ByteArray(8192)
                    while (true) {
                        val len = input.read(buf)
                        if (len <= 0) break
                        output.write(buf, 0, len)
                    }
                    session.fsync(output)
                }
            }

            val result = arrayOfNulls<Intent>(1)
            val latch = CountDownLatch(1)
            val adaptor = object : IIntentSender.Stub() {
                override fun send(
                    code: Int, intent: Intent?, resolvedType: String?,
                    finishedReceiver: IIntentReceiver?, requiredPermission: String?, options: Bundle?,
                ): Int {
                    result[0] = intent
                    latch.countDown()
                    return 0
                }

                override fun send(
                    code: Int, intent: Intent?, resolvedType: String?, whitelistToken: IBinder?,
                    finishedReceiver: IIntentReceiver?, requiredPermission: String?, options: Bundle?,
                ) {
                    result[0] = intent
                    latch.countDown()
                }
            }
            val intentSender = IntentSender::class.java
                .getConstructor(IIntentSender::class.java)
                .newInstance(adaptor)
            session.commit(intentSender)
            // Bounded: if the server dies after commit, the result never arrives; timing out reaches the fallback.
            val delivered = latch.await(120, TimeUnit.SECONDS)
            if (!delivered) throw IllegalStateException("Shizuku install timed out awaiting commit result")

            val committed = result[0]
            val status = committed?.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
                ?: PackageInstaller.STATUS_FAILURE
            if (status != PackageInstaller.STATUS_SUCCESS) {
                val msg = committed?.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                throw IllegalStateException("Shizuku install failed: status=$status ${msg ?: ""}")
            }
        } catch (t: Throwable) {
            // Abandon the system-side session so a failed attempt doesn't dangle.
            runCatching { installer.abandonSession(sessionId) }
            throw t
        } finally {
            runCatching { session?.close() }
        }
    }

    // --- Reflected @hide constructors (framework types from :hidden-api-stub) --------

    private fun createPackageInstaller(
        installer: IPackageInstaller,
        installerPackageName: String,
        installerAttributionTag: String?,
        userId: Int,
    ): PackageInstaller {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PackageInstaller::class.java.getConstructor(
                IPackageInstaller::class.java, String::class.java, String::class.java, Int::class.javaPrimitiveType,
            ).newInstance(installer, installerPackageName, installerAttributionTag, userId) as PackageInstaller
        } else {
            PackageInstaller::class.java.getConstructor(
                IPackageInstaller::class.java, String::class.java, Int::class.javaPrimitiveType,
            ).newInstance(installer, installerPackageName, userId) as PackageInstaller
        }
    }

    private fun createSession(session: IPackageInstallerSession): PackageInstaller.Session {
        return PackageInstaller.Session::class.java
            .getConstructor(IPackageInstallerSession::class.java)
            .newInstance(session) as PackageInstaller.Session
    }

    /** OR [extra] into the SessionParams' hidden installFlags field, resolving the
     *  reflected Field once for the read-modify-write. */
    @Suppress("DiscouragedPrivateApi") // installFlags is the documented-by-observation hidden
    // field Shizuku silent install needs; there is no public API for it, and this whole path
    // is optional and runtime-gated behind Shizuku being present.
    private fun orInstallFlags(params: PackageInstaller.SessionParams, extra: Int) {
        val field = PackageInstaller.SessionParams::class.java.getDeclaredField("installFlags")
        field.setInt(params, field.getInt(params) or extra)
    }

    private var permissionListener: Shizuku.OnRequestPermissionResultListener? = null

    override fun registerPermissionResultListener(onResult: (requestCode: Int, grantResult: Int) -> Unit) {
        runCatching {
            val listener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
                onResult(requestCode, grantResult)
            }
            permissionListener = listener
            Shizuku.addRequestPermissionResultListener(listener)
        }
    }

    override fun unregisterPermissionResultListener() {
        runCatching { permissionListener?.let { Shizuku.removeRequestPermissionResultListener(it) } }
        permissionListener = null
    }
}
