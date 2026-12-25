package com.bloo.bluelink.data

import com.sun.net.httpserver.HttpServer
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetSocketAddress
import java.util.zip.GZIPOutputStream
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** The updater's download, plain and gzipped, whole and cut short. */
class UpdateDownloadTest {
    private val apk = "PK".toByteArray() + ByteArray(300_000) { (it / 7).toByte() }
    private val packed = ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { it.write(apk) } }.toByteArray()
    private val dir = kotlin.io.path.createTempDirectory("update").toFile()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        fun serve(path: String, body: ByteArray, claimed: Int = body.size) = createContext(path) { x ->
            x.sendResponseHeaders(200, claimed.toLong())
            runCatching { x.responseBody.use { it.write(body) } }
            x.close()
        }
        serve("/Bloo.apk", apk)
        serve("/Bloo-arm64-v8a.apk.gz", packed)
        serve("/cut/Bloo-arm64-v8a.apk.gz", packed.copyOf(packed.size / 2), packed.size)
        serve("/portal/Bloo.apk", "<html>".toByteArray())
        start()
    }

    @AfterTest fun stop() { server.stop(0); dir.deleteRecursively() }

    private fun fetch(path: String, progress: MutableList<Float> = mutableListOf()): Pair<Boolean, File> {
        val out = File(dir, "Bloo.apk")
        return runBlocking { UpdateApi.downloadApk("http://127.0.0.1:${server.address.port}$path", out) { progress += it } } to out
    }

    @Test fun `both forms leave the same apk`() {
        for (path in listOf("/Bloo.apk", "/Bloo-arm64-v8a.apk.gz")) {
            val progress = mutableListOf<Float>()
            val (ok, file) = fetch(path, progress)
            assertTrue(ok, path)
            assertContentEquals(apk, file.readBytes(), path)
            assertEquals(1f, progress.last(), path)
            assertTrue(progress.zipWithNext().all { (a, b) -> b >= a }, "progress never goes back")
        }
    }

    @Test fun `a cut download or a sign-in page is never staged`() {
        assertFalse(fetch("/cut/Bloo-arm64-v8a.apk.gz").first)
        val (ok, file) = fetch("/portal/Bloo.apk")
        assertFalse(ok)
        assertFalse(file.exists())
    }
}
