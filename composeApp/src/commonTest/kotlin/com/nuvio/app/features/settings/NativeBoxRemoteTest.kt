package com.nuvio.app.features.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NativeBoxRemoteTest {
    @Test
    fun acceptsTrustedHttpsShape() {
        assertEquals("https://box.example.test/abcdefgh23", boxRemoteBase(" https://box.example.test/abcdefgh23/ "))
        assertEquals("https://192.168.1.2:8443/abcdefgh23", boxRemoteBase("https://192.168.1.2:8443/abcdefgh23"))
    }

    @Test
    fun rejectsUnsafeOrMalformedAddresses() {
        listOf(
            "http://box.example.test/abcdefgh23",
            "https://user@box.example.test/abcdefgh23",
            "https://box.example.test/abcdefgh23?key=other",
            "https://box.example.test/abcdefgh23#fragment",
            "https://box.example.test/abcdefgh23/api",
            "https://box.example.test/short",
            "https://box.example.test:65536/abcdefgh23",
            "https://box.example.test:0/abcdefgh23",
            "https://box.example.test/abc%2Fdefgh23",
        ).forEach { assertNull(boxRemoteBase(it), it) }
    }
}
