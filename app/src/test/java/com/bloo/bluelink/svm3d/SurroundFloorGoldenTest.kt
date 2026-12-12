package com.bloo.bluelink.svm3d

import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Pins the floor stitch's whole output on a synthetic frame set, so a buffer/layout rewrite can
 * prove it draws the same pixels instead of trusting a comment. The fixture is small (n = 96) and
 * built from the real calibration with hand-filled crops: no bitmaps, no ONNX models.
 */
class SurroundFloorGoldenTest {
    private val n = 96

    private fun frames(): List<Fisheye> = SvmCalibration.ALL.mapIndexed { i, cam ->
        val w = SvmCalibration.FRAME_WIDTH
        val h = SvmCalibration.FRAME_HEIGHT
        val rgb = IntArray(w * h) { k ->
            val x = k % w
            val y = k / w
            val border = x < 4 || y < 4 || x >= w - 4 || y >= h - 4
            if (border) {
                0x101010
            } else {
                ((((x * 3 + i * 40) and 0xFF)) shl 16) or
                    (((y * 4 + i * 20) and 0xFF) shl 8) or
                    ((x + y + i * 60) and 0xFF)
            }
        }
        Fisheye(cam, w, h, rgb)
    }

    private fun crops(): List<Crop> = SvmCalibration.ALL.map { cam ->
        val view = CropView(cam, cam.yaw, Math.toRadians(-25.0), n = 32)
        Crop(view, emptyList()).apply {
            for (i in 0 until n) for (j in 0 until n) {
                val k = i * n + j
                valid[k] = true
                t[k] = 18f + (i + j) % 7
                floorT[k] = 40f
                rgb[3 * k] = (60 + i).toByte()
                rgb[3 * k + 1] = (120 + j).toByte()
                rgb[3 * k + 2] = 200.toByte()
            }
        }
    }

    private fun digest(a: IntArray): String {
        val bytes = ByteArray(a.size * 4)
        for (i in a.indices) {
            val v = a[i]
            bytes[4 * i] = (v ushr 24).toByte()
            bytes[4 * i + 1] = (v ushr 16).toByte()
            bytes[4 * i + 2] = (v ushr 8).toByte()
            bytes[4 * i + 3] = v.toByte()
        }
        return MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }

    @Test
    fun theStitchedFloorIsUnchanged() {
        val seen = BooleanArray(n * n)
        val photo = IntArray(n * n)
        val out = SurroundFloor.stitchFloor(frames(), crops(), seen, photo, n = n)
        // One assertion, so a capture run reports all three hashes at once.
        val summary = "floor=${digest(out)}\n" +
            "seen=${digest(IntArray(n * n) { if (seen[it]) 1 else 0 })}\n" +
            "photo=${digest(photo)}"
        assertEquals(GOLDEN, summary)
    }

    companion object {
        // Captured from the implementation before the buffer rewrite; must not change after it.
        private val GOLDEN = "floor=dcf2c44a22044e0d2c2aff41472eae0b7b38c8f0e10e9322dd411a2ad88cb001\n" +
            "seen=d5c1800e631b937b0eb09ce636c851e8e8298e1b07d0a390e6580f454e084acb\n" +
            "photo=1a83c70564b9da8ae6c4ad31051a61747a486ba6b0a803f9a43dceede2a9b6c1"
    }
}
