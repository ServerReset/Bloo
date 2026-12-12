package com.bloo.bluelink.svm3d

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Proves the parallel crop cutting is the sequential one, in the same order: `makeCrops` is an
 * expensive per-frame loop with no other test, and it now runs frames on several cores.
 */
class SurroundBuilderCropsTest {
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

    private fun signature(crops: List<Crop>): String = crops.joinToString("\n") { c ->
        "${c.camera.name}:${c.n}:${c.rgb.contentHashCode()}:${c.valid.count { it }}:${c.floorT.contentHashCode()}"
    }

    @Test
    fun parallelCropsAreTheSequentialOnesInOrder() {
        // Fresh frames per run: each Fisheye's mask is lazy, and both runs should see the same work.
        assertEquals(
            signature(SurroundBuilder.makeCropsSequential(frames())),
            signature(SurroundBuilder.makeCrops(frames())),
        )
    }
}
