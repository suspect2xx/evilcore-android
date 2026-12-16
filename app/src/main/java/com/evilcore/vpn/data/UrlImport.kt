package com.evilcore.vpn.data

import java.net.URI
import java.net.URLDecoder

object UrlImport {
    private val httpRegex = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE)

    fun extract(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val decoded = runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
        val match = httpRegex.find(raw) ?: httpRegex.find(decoded)
        val value = match?.value?.trim()?.trimEnd('.', ',', ')', ']', '}', ';') ?: return null
        return value.takeIf { runCatching { URI(it).host != null }.getOrDefault(false) }
    }
}
