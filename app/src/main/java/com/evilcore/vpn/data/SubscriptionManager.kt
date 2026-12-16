package com.evilcore.vpn.data

import android.net.Uri
import android.util.Base64
import com.evilcore.vpn.model.DEFAULT_BYPASS_LIST
import com.evilcore.vpn.model.PingStats
import com.evilcore.vpn.model.SubUserInfo
import com.evilcore.vpn.model.TrafficTotals
import com.evilcore.vpn.model.VpnServer
import com.evilcore.vpn.ui.AppLang
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NoRouteToHostException
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLSocketFactory

data class SubFetchResult(
    val servers: List<VpnServer>,
    val userInfo: SubUserInfo?
)

object SubscriptionManager {

    const val TEST_SOCKS_PORT = 18080

    private const val TEST_URL_HOST = "www.gstatic.com"
    private const val TEST_URL_PORT = 443
    private const val TEST_URL_PATH = "/generate_204"

    suspend fun fetch(rawUrl: String): SubFetchResult = withContext(Dispatchers.IO) {
        val conn = (URL(rawUrl.trim()).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 15000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "EvilCore-Android/1.2 (Xray)")
            setRequestProperty("Accept", "application/json, text/plain, */*")
        }
        try {
            val code = conn.responseCode
            if (code >= 400) {
                throw IllegalStateException(
                    AppLang.t("Сервер вернул HTTP $code", "Server returned HTTP $code")
                )
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
            val userInfo = parseUserInfo(conn.getHeaderField("subscription-userinfo"))
            val servers = parsePayload(body)
            if (servers.isEmpty()) {
                throw IllegalStateException(
                    AppLang.t(
                        "В подписке не найдено ни одного VLESS-сервера",
                        "No VLESS servers found in the subscription"
                    )
                )
            }
            SubFetchResult(servers, userInfo)
        } finally {
            conn.disconnect()
        }
    }

    private fun parseUserInfo(header: String?): SubUserInfo? {
        if (header.isNullOrBlank()) return null
        val map = mutableMapOf<String, Long>()
        header.split(";").forEach { part ->
            val kv = part.trim().split("=")
            if (kv.size == 2) {
                kv[1].trim().toLongOrNull()?.let { map[kv[0].trim().lowercase()] = it }
            }
        }
        if (map.isEmpty()) return null
        val used = (map["upload"] ?: 0L) + (map["download"] ?: 0L)
        return SubUserInfo(
            usedBytes = used,
            totalBytes = map["total"] ?: 0L,
            expireEpoch = map["expire"] ?: 0L
        )
    }

    private fun decodeSubscriptionPayload(body: String): String? {
        var compact = body.filterNot { it.isWhitespace() }
        if (compact.startsWith("data:", ignoreCase = true)) {
            compact = compact.substringAfter(',', compact)
        }
        if (compact.isEmpty()) return null
        val normalized = compact
            .replace('-', '+')
            .replace('_', '/')
            .trimEnd('=')
        if (normalized.isEmpty() || normalized.length % 4 == 1) return null
        val padded = normalized + "=".repeat((4 - normalized.length % 4) % 4)
        return runCatching {
            String(Base64.decode(padded, Base64.DEFAULT), Charsets.UTF_8)
                .removePrefix("\uFEFF")
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun parsePayload(body: String): List<VpnServer> {
        val trimmed = body.trim().removePrefix("\uFEFF")
        val out = mutableListOf<VpnServer>()

        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            runCatching {
                val configs = if (trimmed.startsWith("[")) {
                    JSONArray(trimmed)
                } else {
                    JSONArray().put(JSONObject(trimmed))
                }
                for (i in 0 until configs.length()) {
                    val cfg = configs.optJSONObject(i) ?: continue
                    val baseName = cfg.optString("remarks")
                        .ifBlank { cfg.optJSONObject("meta")?.optString("serverDescription") ?: "" }
                    val outbounds = cfg.optJSONArray("outbounds") ?: continue
                    for (j in 0 until outbounds.length()) {
                        val ob = outbounds.optJSONObject(j) ?: continue
                        if (ob.optString("protocol") != "vless") continue
                        val vnext = ob.optJSONObject("settings")?.optJSONArray("vnext")?.optJSONObject(0) ?: continue
                        val user = vnext.optJSONArray("users")?.optJSONObject(0) ?: continue
                        val host = vnext.optString("address")
                        if (host.isBlank()) continue
                        val port = vnext.optInt("port", 443)
                        val ss = ob.optJSONObject("streamSettings") ?: JSONObject()
                        val netType = ss.optString("network", "tcp")
                        val secType = ss.optString("security", "none")
                        val userUuid = user.optString("id")
                        val rs = ss.optJSONObject("realitySettings")
                        val ts = ss.optJSONObject("tlsSettings")
                        val ws = ss.optJSONObject("wsSettings")
                        val xhttp = ss.optJSONObject("xhttpSettings")
                        val tag = ob.optString("tag")
                        val label = if (tag.isNotBlank() && !tag.startsWith("h1-auto-")) {
                            tag
                        } else {
                            "${if (baseName.isNotBlank()) "$baseName · " else ""}$host (${netType.uppercase()})"
                        }
                        val extraRaw = xhttp?.opt("extra")?.let {
                            when (it) {
                                is JSONObject -> it.toString()
                                is String -> it
                                else -> ""
                            }
                        } ?: ""
                        val wsHost = ws?.optJSONObject("headers")?.optString("Host")?.ifBlank { null }
                            ?: ws?.optString("host")?.ifBlank { null }
                            ?: xhttp?.optString("host")
                            ?: ""
                        out.add(
                            VpnServer(
                                id = "$host:$port:${userUuid.take(8)}:$netType",
                                name = label,
                                host = host,
                                port = port,
                                uuid = userUuid,
                                network = netType,
                                security = secType,
                                serverName = rs?.optString("serverName")
                                    ?: ts?.optString("serverName")
                                    ?: host,
                                publicKey = rs?.optString("publicKey") ?: "",
                                shortId = rs?.optString("shortId") ?: "",
                                fingerprint = rs?.optString("fingerprint")
                                    ?: ts?.optString("fingerprint")
                                    ?: "firefox",
                                serviceName = ss.optJSONObject("grpcSettings")?.optString("serviceName") ?: "",
                                wsPath = xhttp?.optString("path")?.ifBlank { null }
                                    ?: ws?.optString("path")?.ifBlank { null }
                                    ?: "/",
                                wsHost = wsHost,
                                xhttpMode = xhttp?.optString("mode")?.ifBlank { null } ?: "auto",
                                xhttpExtra = extraRaw,
                                flow = user.optString("flow")
                            )
                        )
                    }
                }
            }
            if (out.isNotEmpty()) return dedupe(out)
        }

        val text = if (trimmed.contains("vless://")) {
            trimmed
        } else {
            decodeSubscriptionPayload(trimmed) ?: trimmed
        }

        text.lines().forEach { line ->
            val clean = line.trim()
            if (clean.startsWith("vless://")) {
                parseVlessUri(clean)?.let { out.add(it) }
            }
        }
        return dedupe(out)
    }

    private fun isSupported(server: VpnServer): Boolean = server.network in setOf("tcp", "grpc", "ws", "xhttp")

    private fun dedupe(servers: List<VpnServer>): List<VpnServer> =
        servers
            .filter(::isSupported)
            .distinctBy { "${it.host}:${it.port}:${it.uuid}:${it.network}" }

    private fun parseVlessUri(raw: String): VpnServer? {
        val uri = Uri.parse(raw)
        val host = uri.host ?: return null
        val port = if (uri.port > 0) uri.port else 443
        val uuid = uri.userInfo?.takeIf { it.isNotBlank() } ?: return null
        val netType = uri.getQueryParameter("type")?.ifBlank { null } ?: "tcp"
        val secType = uri.getQueryParameter("security")?.ifBlank { null } ?: "none"
        val name = uri.fragment?.takeIf { it.isNotBlank() } ?: "$host:$port"
        return VpnServer(
            id = "$host:$port:${uuid.take(8)}:$netType",
            name = name,
            host = host,
            port = port,
            uuid = uuid,
            network = netType,
            security = secType,
            serverName = uri.getQueryParameter("sni")?.ifBlank { null } ?: host,
            publicKey = uri.getQueryParameter("pbk") ?: "",
            shortId = uri.getQueryParameter("sid") ?: "",
            fingerprint = uri.getQueryParameter("fp")?.ifBlank { null } ?: "firefox",
            serviceName = uri.getQueryParameter("serviceName") ?: "",
            wsPath = uri.getQueryParameter("path")?.ifBlank { null } ?: "/",
            wsHost = uri.getQueryParameter("host") ?: "",
            xhttpMode = uri.getQueryParameter("mode")?.ifBlank { null } ?: "auto",
            xhttpExtra = uri.getQueryParameter("extra") ?: "",
            flow = uri.getQueryParameter("flow") ?: ""
        )
    }

    suspend fun tcpPing(host: String, port: Int, timeoutMs: Int = 3500): Int? = withContext(Dispatchers.IO) {
        runCatching {
            val addrs = InetAddress.getAllByName(host)
            val target = addrs.firstOrNull { it is Inet4Address } ?: addrs.firstOrNull() ?: return@withContext null
            val t0 = System.nanoTime()
            Socket().use { sock ->
                sock.connect(InetSocketAddress(target, port), timeoutMs)
            }
            ((System.nanoTime() - t0) / 1_000_000L).toInt().coerceAtLeast(1)
        }.getOrNull()
    }

    suspend fun tcpProbe(
        host: String,
        port: Int,
        samples: Int = 3,
        timeoutMs: Int = 2500
    ): PingStats? = withContext(Dispatchers.IO) {
        val addrs = runCatching { InetAddress.getAllByName(host) }.getOrNull() ?: return@withContext null
        val target = addrs.firstOrNull { it is Inet4Address } ?: addrs.firstOrNull() ?: return@withContext null
        val times = mutableListOf<Int>()
        var failures = 0
        repeat(samples) {
            val ms = runCatching {
                val t0 = System.nanoTime()
                Socket().use { sock -> sock.connect(InetSocketAddress(target, port), timeoutMs) }
                ((System.nanoTime() - t0) / 1_000_000L).toInt().coerceAtLeast(1)
            }.getOrNull()
            if (ms != null) times.add(ms) else failures++
        }
        if (times.isEmpty()) {
            PingStats(latencyMs = 0, jitterMs = 0, lossPercent = 100)
        } else {
            PingStats(
                latencyMs = times.min(),
                jitterMs = (times.max() - times.min()).coerceAtLeast(0),
                lossPercent = failures * 100 / samples
            )
        }
    }

    suspend fun urlTest(samples: Int = 3): PingStats? = withContext(Dispatchers.IO) {
        val times = mutableListOf<Int>()
        var failures = 0
        repeat(samples) {
            val ms = runCatching {
                val t0 = System.nanoTime()
                socksHttpGet(TEST_URL_HOST, TEST_URL_PORT, TEST_URL_PATH, timeoutMs = 6000)
                ((System.nanoTime() - t0) / 1_000_000L).toInt().coerceAtLeast(1)
            }.getOrNull()
            if (ms != null) times.add(ms) else failures++
        }
        if (times.isEmpty()) {
            null
        } else {
            PingStats(
                latencyMs = times.min(),
                jitterMs = (times.max() - times.min()).coerceAtLeast(0),
                lossPercent = failures * 100 / samples,
                tunnel = true
            )
        }
    }

    suspend fun fetchTrafficTotals(): TrafficTotals? = null

    private fun socksHttpGet(host: String, port: Int, path: String, timeoutMs: Int) {
        val socket = Socket()
        try {
            socket.connect(InetSocketAddress("127.0.0.1", TEST_SOCKS_PORT), timeoutMs)
            socket.soTimeout = timeoutMs
            val out = socket.getOutputStream()
            val input = socket.getInputStream()

            out.write(byteArrayOf(0x05, 0x01, 0x00))
            out.flush()
            val greeting = ByteArray(2)
            readFully(input, greeting)
            if (greeting[0] != 0x05.toByte() || greeting[1] != 0x00.toByte()) {
                throw IOException("SOCKS handshake failed")
            }

            val hostBytes = host.toByteArray(Charsets.US_ASCII)
            val request = ByteArrayOutputStream().apply {
                write(byteArrayOf(0x05, 0x01, 0x00, 0x03, hostBytes.size.toByte()))
                write(hostBytes)
                write((port shr 8) and 0xFF)
                write(port and 0xFF)
            }.toByteArray()
            out.write(request)
            out.flush()

            val head = ByteArray(4)
            readFully(input, head)
            if (head[1] != 0x00.toByte()) throw IOException("SOCKS connect failed")
            when (head[3].toInt()) {
                0x01 -> readFully(input, ByteArray(4 + 2))
                0x04 -> readFully(input, ByteArray(16 + 2))
                0x03 -> {
                    val len = ByteArray(1)
                    readFully(input, len)
                    readFully(input, ByteArray((len[0].toInt() and 0xFF) + 2))
                }
                else -> throw IOException("Unknown SOCKS address type")
            }

            val ssl = ((SSLSocketFactory.getDefault() as SSLSocketFactory).createSocket(socket, host, port, true) as javax.net.ssl.SSLSocket).apply {
                soTimeout = timeoutMs
                startHandshake()
            }
            val http = "GET $path HTTP/1.1\r\nHost: $host\r\nUser-Agent: EvilCore-Android/1.0\r\nAccept: */*\r\nConnection: close\r\n\r\n"
            ssl.outputStream.write(http.toByteArray(Charsets.US_ASCII))
            ssl.outputStream.flush()
            val statusLine = ssl.inputStream.bufferedReader(Charsets.US_ASCII).readLine() ?: ""
            if (!statusLine.contains(" 204") && !statusLine.contains(" 200")) {
                throw IOException("Unexpected HTTP status: $statusLine")
            }
            runCatching { ssl.close() }
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun readFully(input: java.io.InputStream, buffer: ByteArray) {
        var offset = 0
        while (offset < buffer.size) {
            val read = input.read(buffer, offset, buffer.size - offset)
            if (read < 0) throw IOException("Unexpected end of stream")
            offset += read
        }
    }

    data class VpnConfigOptions(
        val bypassEnabled: Boolean = true,
        val bypassList: String = DEFAULT_BYPASS_LIST,
        val dnsServer: String = "1.1.1.1",
        val ipv6Enabled: Boolean = true
    )

    fun buildXrayConfig(srv: VpnServer, opts: VpnConfigOptions): String {
        val user = JSONObject().apply {
            put("id", srv.uuid)
            put("encryption", "none")
            if (srv.flow.isNotBlank()) put("flow", srv.flow)
        }
        val vnext = JSONObject().apply {
            put("address", srv.host)
            put("port", srv.port)
            put("users", JSONArray().put(user))
        }
        val streamSettings = JSONObject().apply {
            put("network", srv.network)
            put("security", srv.security)
            when (srv.security) {
                "reality" -> put("realitySettings", JSONObject().apply {
                    put("serverName", srv.serverName)
                    put("fingerprint", srv.fingerprint)
                    put("publicKey", srv.publicKey)
                    put("shortId", srv.shortId)
                })
                "tls" -> put("tlsSettings", JSONObject().apply {
                    put("serverName", srv.serverName)
                    put("fingerprint", srv.fingerprint)
                })
            }
            when (srv.network) {
                "grpc" -> put("grpcSettings", JSONObject().apply {
                    put("serviceName", srv.serviceName)
                })
                "ws" -> put("wsSettings", JSONObject().apply {
                    put("path", srv.wsPath.ifBlank { "/" })
                    if (srv.wsHost.isNotBlank()) {
                        put("headers", JSONObject().put("Host", srv.wsHost))
                    }
                })
                "xhttp" -> put("xhttpSettings", JSONObject().apply {
                    put("path", srv.wsPath.ifBlank { "/" })
                    put("mode", srv.xhttpMode.ifBlank { "auto" })
                    if (srv.wsHost.isNotBlank()) put("host", srv.wsHost)
                    if (srv.xhttpExtra.isNotBlank()) {
                        runCatching { JSONObject(srv.xhttpExtra) }
                            .onSuccess { put("extra", it) }
                    }
                })
            }
        }
        val outbound = JSONObject().apply {
            put("tag", "proxy")
            put("protocol", "vless")
            put("settings", JSONObject().put("vnext", JSONArray().put(vnext)))
            put("streamSettings", streamSettings)
        }

        val dnsServers = JSONArray()
        val routingRules = JSONArray().apply {
            put(JSONObject().apply {
                put("type", "field")
                put("ip", JSONArray(listOf(
                    "10.0.0.0/8",
                    "172.16.0.0/12",
                    "192.168.0.0/16",
                    "127.0.0.0/8",
                    "169.254.0.0/16",
                    "fc00::/7",
                    "fe80::/10",
                    "::1/128"
                )))
                put("outboundTag", "direct")
            })
        }

        val dnsServer = opts.dnsServer.trim().ifBlank { "1.1.1.1" }
        dnsServers.put(dnsServer)

        if (opts.bypassEnabled) {
            val (domains, ipCidrs) = parseBypassEntries(opts.bypassList)
            val xrayDomains = domains.mapNotNull { raw ->
                val clean = raw.trim().trimStart('.')
                if (clean.isEmpty()) null else "domain:$clean"
            }
            if (xrayDomains.isNotEmpty()) {
                val domArr = JSONArray(xrayDomains)
                dnsServers.put(JSONObject().apply {
                    put("address", "localhost")
                    put("domains", domArr)
                })
                routingRules.put(JSONObject().apply {
                    put("type", "field")
                    put("domain", domArr)
                    put("outboundTag", "direct")
                })
            }
            if (ipCidrs.isNotEmpty()) {
                routingRules.put(JSONObject().apply {
                    put("type", "field")
                    put("ip", JSONArray(ipCidrs))
                    put("outboundTag", "direct")
                })
            }
        }

        val root = JSONObject().apply {
            put("log", JSONObject().put("loglevel", "warning"))
            put("stats", JSONObject())
            put("policy", JSONObject().apply {
                put("levels", JSONObject().put("0", JSONObject().apply {
                    put("statsUserUplink", true)
                    put("statsUserDownlink", true)
                }))
                put("system", JSONObject().apply {
                    put("statsOutboundUplink", true)
                    put("statsOutboundDownlink", true)
                })
            })
            put("dns", JSONObject().apply {
                put("servers", dnsServers)
                put("queryStrategy", if (opts.ipv6Enabled) "UseIP" else "UseIPv4")
            })
            put("inbounds", JSONArray().apply {
                put(JSONObject().apply {
                    put("tag", "tun-in")
                    put("protocol", "tun")
                    put("settings", JSONObject().apply {
                        put("name", "tun0")
                        put("mtu", 1500)
                    })
                    put("sniffing", JSONObject().apply {
                        put("enabled", true)
                        put("destOverride", JSONArray(listOf("http", "tls", "quic")))
                    })
                })
                put(JSONObject().apply {
                    put("tag", "url-test-in")
                    put("protocol", "socks")
                    put("listen", "127.0.0.1")
                    put("port", TEST_SOCKS_PORT)
                    put("settings", JSONObject().apply {
                        put("auth", "noauth")
                        put("udp", true)
                    })
                })
            })
            put("outbounds", JSONArray().apply {
                put(outbound)
                put(JSONObject().put("tag", "direct").put("protocol", "freedom"))
                put(JSONObject().put("tag", "block").put("protocol", "blackhole"))
            })
            put("routing", JSONObject().apply {
                put("domainStrategy", "IPIfNonMatch")
                put("rules", routingRules)
            })
        }
        return root.toString(2)
    }

    fun parseBypassEntries(raw: String): Pair<List<String>, List<String>> {
        val domains = mutableListOf<String>()
        val ipCidrs = mutableListOf<String>()
        raw.lineSequence()
            .flatMap { it.split(',', ';').asSequence() }
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .forEach { entry ->
                if (looksLikeIpOrCidr(entry)) ipCidrs.add(entry) else domains.add(entry)
            }
        return domains.distinct() to ipCidrs.distinct()
    }

    fun parseBypassApps(raw: String): List<String> =
        raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .flatMap { it.split(',', ';', ' ').asSequence() }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()

    private fun looksLikeIpOrCidr(value: String): Boolean {
        val host = value.substringBefore('/').trim()
        return host.matches(Regex("""\d{1,3}(\.\d{1,3}){3}""")) || host.contains(':')
    }

    suspend fun diagnoseServer(srv: VpnServer): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val addrs = try {
                InetAddress.getAllByName(srv.host)
            } catch (e: UnknownHostException) {
                throw IllegalStateException(
                    AppLang.format("DNS: не удалось разрешить хост %s", "DNS: failed to resolve host %s", srv.host),
                    e
                )
            }
            val target = addrs.firstOrNull { it is Inet4Address } ?: addrs.first()
            val t0 = System.nanoTime()
            try {
                Socket().use { sock ->
                    sock.connect(InetSocketAddress(target, srv.port), 4000)
                    if (srv.security == "tls") {
                        val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
                        val ssl = (factory.createSocket(sock, srv.serverName.ifBlank { srv.host }, srv.port, true) as javax.net.ssl.SSLSocket)
                        ssl.soTimeout = 4000
                        try {
                            ssl.startHandshake()
                        } finally {
                            runCatching { ssl.close() }
                        }
                    }
                }
            } catch (e: SocketTimeoutException) {
                throw IllegalStateException(
                    AppLang.format("Таймаут: %s:%d не отвечает (проверьте сеть/маршрут)", "Timeout: %s:%d did not respond (check network/route)", srv.host, srv.port),
                    e
                )
            } catch (e: SSLHandshakeException) {
                throw IllegalStateException(
                    AppLang.format("TLS: ошибка рукопожатия с %s (%s)", "TLS: handshake failed with %s (%s)", srv.serverName.ifBlank { srv.host }, e.message ?: "handshake"),
                    e
                )
            } catch (e: SSLException) {
                throw IllegalStateException(
                    AppLang.format("TLS: ошибка соединения (%s)", "TLS: connection error (%s)", e.message ?: "ssl"),
                    e
                )
            } catch (e: ConnectException) {
                throw IllegalStateException(
                    AppLang.format("Маршрут/соединение: не удалось подключиться к %s:%d (%s)", "Route/connection: cannot connect to %s:%d (%s)", srv.host, srv.port, e.message ?: "connect"),
                    e
                )
            } catch (e: NoRouteToHostException) {
                throw IllegalStateException(
                    AppLang.format("Маршрут: нет маршрута до %s:%d", "Route: no route to host %s:%d", srv.host, srv.port),
                    e
                )
            } catch (e: IOException) {
                throw IllegalStateException(
                    AppLang.format("Сеть: ошибка подключения к %s:%d (%s)", "Network: connection error to %s:%d (%s)", srv.host, srv.port, e.message ?: "io"),
                    e
                )
            }
            val ms = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1)
            AppLang.format("Проверка пройдена: %s (%d мс)", "Check passed: %s (%d ms)", target.hostAddress ?: srv.host, ms)
        }
    }
}
