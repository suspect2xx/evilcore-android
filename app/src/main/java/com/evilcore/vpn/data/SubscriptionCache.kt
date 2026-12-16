package com.evilcore.vpn.data

import com.evilcore.vpn.model.SubUserInfo
import com.evilcore.vpn.model.VpnServer

import org.json.JSONArray
import org.json.JSONObject

object SubscriptionCache {
    fun encodeServers(servers: List<VpnServer>): String {
        val arr = JSONArray()
        servers.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("host", s.host)
                put("port", s.port)
                put("uuid", s.uuid)
                put("network", s.network)
                put("security", s.security)
                put("serverName", s.serverName)
                put("publicKey", s.publicKey)
                put("shortId", s.shortId)
                put("fingerprint", s.fingerprint)
                put("serviceName", s.serviceName)
                put("wsPath", s.wsPath)
                put("wsHost", s.wsHost)
                put("xhttpMode", s.xhttpMode)
                put("xhttpExtra", s.xhttpExtra)
                put("flow", s.flow)
            })
        }
        return arr.toString()
    }

    fun decodeServers(raw: String?): List<VpnServer> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val host = o.optString("host")
                val uuid = o.optString("uuid")
                if (host.isBlank() || uuid.isBlank()) return@mapNotNull null
                VpnServer(
                    id = o.optString("id").ifBlank { "$host:${o.optInt("port")}" },
                    name = o.optString("name").ifBlank { host },
                    host = host,
                    port = o.optInt("port", 443),
                    uuid = uuid,
                    network = o.optString("network", "tcp"),
                    security = o.optString("security", "none"),
                    serverName = o.optString("serverName", host),
                    publicKey = o.optString("publicKey"),
                    shortId = o.optString("shortId"),
                    fingerprint = o.optString("fingerprint", "firefox"),
                    serviceName = o.optString("serviceName"),
                    wsPath = o.optString("wsPath", "/"),
                    wsHost = o.optString("wsHost"),
                    xhttpMode = o.optString("xhttpMode", "auto"),
                    xhttpExtra = o.optString("xhttpExtra"),
                    flow = o.optString("flow")
                )
            }.filter { it.network in setOf("tcp", "grpc", "ws", "xhttp") }
        }.getOrDefault(emptyList())
    }

    fun encodeUserInfo(info: SubUserInfo?): String {
        if (info == null) return ""
        return JSONObject().apply {
            put("usedBytes", info.usedBytes)
            put("totalBytes", info.totalBytes)
            put("expireEpoch", info.expireEpoch)
        }.toString()
    }

    fun decodeUserInfo(raw: String?): SubUserInfo? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val o = JSONObject(raw)
            SubUserInfo(
                usedBytes = o.optLong("usedBytes", 0L),
                totalBytes = o.optLong("totalBytes", 0L),
                expireEpoch = o.optLong("expireEpoch", 0L)
            )
        }.getOrNull()
    }
}
