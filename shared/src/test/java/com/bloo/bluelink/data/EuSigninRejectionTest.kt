package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What a Europe sign-in that came back without a code says (GitHub issue #11), read from where it redirected. */
class EuSigninRejectionTest {
    private val kia = EuApi(Brand.KIA_EU)

    @Test
    fun `the server's invalid-credentials error says the details are wrong`() {
        val m = kia.signinRejection("https://oneapp.kia.com/redirect?error=access_denied&error_description=Invalid+credentials&state=ccsp", 12)
        assertTrue("wrong" in m && "Kia" in m, m)
    }

    @Test
    fun `any other server error is passed on`() {
        val m = kia.signinRejection("https://oneapp.kia.com/redirect?error=server_error&error_description=Account+locked", 12)
        assertTrue("Account locked" in m, m)
    }

    @Test
    fun `a consent page asks for the official app first`() {
        assertTrue("consent" in kia.signinRejection("https://idpconnect-eu.kia.com/web/v1/user/authorization?x=1", 12))
    }

    @Test
    fun `a firewall landing at authorize is blocked, not wrong credentials`() {
        assertTrue(authorizeBlocked("https://idpconnect-eu.kia.com/error?status=400", ""))
        assertTrue(authorizeBlocked("https://idpconnect-eu.kia.com/auth/api/v2/user/oauth2/authorize", "You are abusing this service"))
        assertFalse(authorizeBlocked("https://idpconnect-eu.kia.com/auth/api/v2/user/oauth2/authorize?client_id=x", "login form"))
    }

    @Test
    fun `back to the login page hints at long passwords only when the password is long`() {
        val back = "https://idpconnect-eu.kia.com/auth/api/v2/user/oauth2/authorize?client_id=x"
        assertTrue("20 characters" in kia.signinRejection(back, 24))
        assertFalse("20 characters" in kia.signinRejection(back, 12))
    }
}
