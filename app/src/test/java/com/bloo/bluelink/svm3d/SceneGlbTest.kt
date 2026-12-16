package com.bloo.bluelink.svm3d

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/** The 3D scene written as a GLB: a well-formed binary glTF with the nodes the viewer expects. */
class SceneGlbTest {
    private fun scene(walls: List<Wall> = emptyList()) = SurroundScene(
        groundSize = 2, groundExtent = 2.0, ground = IntArray(4) { 0xFF000000.toInt() },
        walls = walls, vehicles = emptyList(),
    )

    private fun jsonOf(glb: ByteArray): JsonObject {
        val buf = ByteBuffer.wrap(glb).order(ByteOrder.LITTLE_ENDIAN)
        repeat(3) { buf.int }
        val jsonLen = buf.int
        buf.int
        val jsonBytes = ByteArray(jsonLen).also { buf.get(it) }
        return Json.parseToJsonElement(jsonBytes.toString(Charsets.UTF_8)).jsonObject
    }

    @Test fun `the written GLB is a well-formed glTF binary`() {
        val glb = SceneGlb.write(scene(), groundImage = byteArrayOf(1, 2, 3, 4))
        val buf = ByteBuffer.wrap(glb).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0x46546C67, buf.int, "glTF magic")
        assertEquals(2, buf.int, "version")
        assertEquals(glb.size, buf.int, "total length is the whole array")
        val jsonLen = buf.int
        assertEquals(0x4E4F534A, buf.int, "JSON chunk")
        assertEquals(0, jsonLen % 4, "the JSON chunk is 4-aligned")
        val jsonBytes = ByteArray(jsonLen).also { buf.get(it) }
        val json = Json.parseToJsonElement(jsonBytes.toString(Charsets.UTF_8)).jsonObject
        val binLen = buf.int
        assertEquals(0x004E4942, buf.int, "BIN chunk")
        // The declared buffer is the binary chunk that follows it, and nothing trails it.
        assertEquals(json["buffers"]!!.jsonArray[0].jsonObject["byteLength"]!!.jsonPrimitive.int, binLen)
        assertEquals(glb.size, 12 + 8 + jsonLen + 8 + binLen)
        assertEquals("2.0", json["asset"]!!.jsonObject["version"]!!.jsonPrimitive.content)
    }

    @Test fun `the floor is always there, and a wall run adds the walls node`() {
        val wall = Wall(doubleArrayOf(0.0, 0.5), doubleArrayOf(0.0, 0.5), doubleArrayOf(0.4, 0.5), 0xFF00FF00.toInt())
        val names = jsonOf(SceneGlb.write(scene(listOf(wall)), groundImage = byteArrayOf(1)))["nodes"]!!.jsonArray
            .map { it.jsonObject["name"]!!.jsonPrimitive.content }
        assertEquals(listOf("floor", "walls"), names)
    }
}
