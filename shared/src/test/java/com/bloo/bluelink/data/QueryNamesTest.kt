package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * [queryNames]: the parameter names of a sign-in redirect URL for the log, values stripped —
 * a redirect can carry a one-time code, and the log line is exactly what a person pastes into
 * a bug report. Pins the stripping and the empty-query wording.
 */
class QueryNamesTest {

    @Test fun namesOnlyNeverValues() {
        assertEquals("code,state", queryNames("https://idp.example/auth?code=abc123&state=xyz"))
        assertEquals("code", queryNames("https://idp.example/auth?code=a=b=c"))
        assertEquals("code", queryNames("https://idp.example/auth?code=abc#frag"))
    }

    @Test fun valuelessAndEmptySegments() {
        assertEquals("flag,code", queryNames("https://x/auth?flag&code=abc"))
        assertEquals("a,b", queryNames("https://x/auth?a=1&&b=2&"))
    }

    @Test fun noQueryAtAllSaysSo() {
        assertEquals("no query", queryNames("https://x/auth"))
        assertEquals("no query", queryNames("https://x/auth?"))
        assertEquals("no query", queryNames(""))
    }
}
