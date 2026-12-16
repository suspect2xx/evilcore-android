package com.evilcore.vpn

import com.evilcore.vpn.data.SubscriptionCache
import com.evilcore.vpn.data.SubscriptionManager
import com.evilcore.vpn.data.UrlImport
import com.evilcore.vpn.model.SubUserInfo
import com.evilcore.vpn.model.VpnServer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionAndCacheTest {

    @Test
    fun urlImportExtractsCleanUrls() {
        assertEquals(
            "https://example.com/sub?token=abc",
            UrlImport.extract("Subscribe: https://example.com/sub?token=abc.")
        )
        assertEquals(
            "https://example.com/sub?a=1",
            UrlImport.extract("https%3A%2F%2Fexample.com%2Fsub%3Fa%3D1")
        )
        assertNull(UrlImport.extract("not a url"))
    }

    @Test
    fun subscriptionCacheRoundTripPreservesXhttpFields() {
        val servers = listOf(
            VpnServer(
                id = "1.2.3.4:443:11111111:xhttp",
                name = "XHTTP Node",
                host = "1.2.3.4",
                port = 443,
                uuid = "11111111-1111-1111-1111-111111111111",
                network = "xhttp",
                security = "reality",
                serverName = "example.com",
                publicKey = "pubkey",
                shortId = "abcd",
                fingerprint = "chrome",
                wsPath = "/xhttp",
                wsHost = "cdn.example.com",
                xhttpMode = "packet-up",
                xhttpExtra = """{"noSSEHeader":true}"""
            )
        )
        val encoded = SubscriptionCache.encodeServers(servers)
        val decoded = SubscriptionCache.decodeServers(encoded)
        assertEquals(1, decoded.size)
        assertEquals("xhttp", decoded[0].network)
        assertEquals("packet-up", decoded[0].xhttpMode)
        assertEquals("cdn.example.com", decoded[0].wsHost)
        assertEquals("""{"noSSEHeader":true}""", decoded[0].xhttpExtra)

        val info = SubUserInfo(usedBytes = 1024L, totalBytes = 4096L, expireEpoch = 1900000000L)
        val decodedInfo = SubscriptionCache.decodeUserInfo(SubscriptionCache.encodeUserInfo(info))
        assertEquals(info, decodedInfo)
    }

    @Test
    fun parseBypassEntriesSplitsDomainsAndCidrs() {
        val raw = """
            # comment
            .ru, vk.com
            192.168.0.0/16; 10.0.0.1
            2001:db8::/32
            .ru
        """.trimIndent()
        val (domains, cidrs) = SubscriptionManager.parseBypassEntries(raw)
        assertEquals(listOf(".ru", "vk.com"), domains)
        assertEquals(listOf("192.168.0.0/16", "10.0.0.1", "2001:db8::/32"), cidrs)
    }

    @Test
    fun parseBypassAppsDeduplicatesAndIgnoresComments() {
        val apps = SubscriptionManager.parseBypassApps("# bank\nru.sberbankmobile, com.avito.android\nru.sberbankmobile")
        assertEquals(listOf("ru.sberbankmobile", "com.avito.android"), apps)
    }

    @Test
    fun buildXrayConfigGeneratesValidXhttpAndBypassRules() {
        val srv = VpnServer(
            id = "test",
            name = "Test",
            host = "vpn.example.com",
            port = 443,
            uuid = "11111111-1111-1111-1111-111111111111",
            network = "xhttp",
            security = "reality",
            serverName = "sni.example.com",
            publicKey = "pubkey",
            shortId = "1234",
            fingerprint = "chrome",
            wsPath = "/split",
            wsHost = "cdn.example.com",
            xhttpMode = "auto"
        )
        val cfg = JSONObject(
            SubscriptionManager.buildXrayConfig(
                srv,
                SubscriptionManager.VpnConfigOptions(
                    bypassEnabled = true,
                    bypassList = ".ru\n10.20.0.0/16",
                    dnsServer = "1.1.1.1",
                    ipv6Enabled = false
                )
            )
        )
        val proxy = cfg.getJSONArray("outbounds").getJSONObject(0)
        val stream = proxy.getJSONObject("streamSettings")
        assertEquals("xhttp", stream.getString("network"))
        assertEquals("reality", stream.getString("security"))
        val xhttp = stream.getJSONObject("xhttpSettings")
        assertEquals("/split", xhttp.getString("path"))
        assertEquals("auto", xhttp.getString("mode"))
        assertEquals("cdn.example.com", xhttp.getString("host"))
        assertNotNull(cfg.optJSONObject("stats"))
        assertEquals("UseIPv4", cfg.getJSONObject("dns").getString("queryStrategy"))
        assertTrue(cfg.getJSONObject("routing").getJSONArray("rules").length() >= 3)
    }
}
