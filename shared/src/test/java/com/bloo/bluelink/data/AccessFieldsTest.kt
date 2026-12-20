package com.bloo.bluelink.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * [accessFields] decides what enrolment detail may reach the log: access/subscription words
 * only, never anything identifying the car or the person, short values only. A regression here
 * is a privacy leak into a shareable report, so the exclusions are pinned as firmly as the inclusions.
 */
class AccessFieldsTest {

    private fun fields(json: String) = accessFields(Json.parseToJsonElement(json).jsonObject)

    @Test fun accessAndSubscriptionFieldsAreListed() {
        assertEquals(
            listOf("subscriptionStatus=ACTIVE", "planType=Premium", "serviceEnabled=true"),
            fields("""{"subscriptionStatus":"ACTIVE","planType":"Premium","serviceEnabled":true}"""),
        )
    }

    @Test fun identifyingKeysAreNeverListedEvenWhenTheySoundLikeAccess() {
        val out = fields(
            """{"vin":"KMJ123456789","regId":"r-1","nickName":"Daisy","ownerName":"Daisy P","accessToken":"s3cret-token-value","email":"a@b.co","phone":"555-0100","address":"1 Main St","ownerId":"42","enrollDate":"20240101"}""",
        )
        assertTrue(out.isEmpty(), "no identifying field may reach the log, was $out")
    }

    @Test fun ordinaryFieldsAndLongOrAtSignValuesAreLeftOut() {
        assertTrue(fields("""{"color":"blue","modelYear":2023,"nickName":"Daisy"}""").isEmpty())
        // 24 characters is listed, 25 is not.
        assertEquals(
            listOf("subscriptionStatus=123456789012345678901234"),
            fields("""{"subscriptionStatus":"123456789012345678901234"}"""),
        )
        assertTrue(fields("""{"subscriptionStatus":"1234567890123456789012345"}""").isEmpty())
        // A value carrying an '@' looks like an address, whatever the key.
        assertTrue(fields("""{"remoteContact":"a@b.co"}""").isEmpty())
    }

    @Test fun nestedObjectsAreReadOneLevelDownUnderAccessKeysOnly() {
        assertEquals(
            listOf("packageDetails.displayCategory=Remote"),
            fields("""{"packageDetails":{"displayCategory":"Remote","vin":"V123"}}"""),
        )
        assertTrue(fields("""{"details":{"subscriptionStatus":"ACTIVE"}}""").isEmpty())
        // Two levels down is not entered, even under an access key.
        assertTrue(fields("""{"packageDetails":{"category":{"plan":"Gold"}}}""").isEmpty())
    }

    @Test fun packageListsAreReadWithTheirIndexesUpToSix() {
        assertEquals(
            listOf("packageDetails[0].displayCategory=Remote", "packageDetails[1].displayCategory=Safety"),
            fields("""{"packageDetails":[{"displayCategory":"Remote"},{"displayCategory":"Safety"}]}"""),
        )
        val seven = (0 until 7).joinToString(",") { """{"displayCategory":"P$it"}""" }
        val out = fields("""{"packageDetails":[$seven]}""")
        assertEquals(6, out.size)
        assertEquals("packageDetails[5].displayCategory=P5", out.last())
    }
}
