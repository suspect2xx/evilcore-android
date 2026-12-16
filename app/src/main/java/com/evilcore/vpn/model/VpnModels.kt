package com.evilcore.vpn.model

data class VpnServer(
    val id: String,
    val name: String,
    val host: String,
    val port: Int,
    val uuid: String,
    val network: String,
    val security: String,
    val serverName: String,
    val publicKey: String,
    val shortId: String,
    val fingerprint: String,
    val serviceName: String = "",
    val wsPath: String = "/",
    val wsHost: String = "",
    val xhttpMode: String = "auto",
    val xhttpExtra: String = "",
    val flow: String = ""
)

data class SubUserInfo(
    val usedBytes: Long,
    val totalBytes: Long,
    val expireEpoch: Long
)

data class PingStats(
    val latencyMs: Int,
    val jitterMs: Int = 0,
    val lossPercent: Int = 0,
    val tunnel: Boolean = false
)

data class TrafficTotals(
    val upload: Long,
    val download: Long
)

data class ConnectionState(
    val connected: Boolean = false,
    val connecting: Boolean = false,
    val connectedAtMs: Long? = null,
    val checking: Boolean = false,
    val error: String? = null,
    val upBytesPerSec: Long = 0,
    val downBytesPerSec: Long = 0,
    val sessionUpBytes: Long = 0,
    val sessionDownBytes: Long = 0
)

data class ServersState(
    val subUrl: String = "",
    val hideSubUrl: Boolean = false,
    val reloadToken: Int = 0,
    val servers: List<VpnServer> = emptyList(),
    val selectedServer: VpnServer? = null,
    val pings: Map<String, PingStats> = emptyMap(),
    val pinging: Boolean = false,
    val userInfo: SubUserInfo? = null,
    val subUpdatedAtMs: Long? = null
)

data class SettingsState(
    val bypassEnabled: Boolean = true,
    val bypassList: String = DEFAULT_BYPASS_LIST,
    val bypassApps: String = "",
    val dnsServer: String = "1.1.1.1",
    val ipv6Enabled: Boolean = true,
    val darkTheme: Boolean = true,
    val lang: String = "ru",
    val performanceMode: Boolean = true
)

const val DEFAULT_BYPASS_LIST = ".ru\n.su\n.xn--p1ai\nvk.com\nyandex.net\nmail.ru\ngosuslugi.ru"
const val MAX_LOG_LINES = 200
