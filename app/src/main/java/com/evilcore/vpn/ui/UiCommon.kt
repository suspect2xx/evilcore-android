package com.evilcore.vpn.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import com.evilcore.vpn.data.SubscriptionManager
import com.evilcore.vpn.model.PingStats
import com.evilcore.vpn.model.VpnServer
import com.evilcore.vpn.state.VpnState
import java.util.Locale

private val BYTE_UNITS = arrayOf("KB", "MB", "GB", "TB")

fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    var value = bytes / 1024.0
    var unit = 0
    while (value >= 1024.0 && unit < BYTE_UNITS.lastIndex) {
        value /= 1024.0
        unit++
    }
    val pattern = if (value >= 100.0) "%.0f %s" else "%.1f %s"
    return String.format(Locale.US, pattern, value, BYTE_UNITS[unit])
}

fun formatSpeed(bytesPerSec: Long): String = "${formatBytes(bytesPerSec)}/s"

val PowerIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Power",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(13f, 3f)
            lineTo(11f, 3f)
            lineTo(11f, 13f)
            lineTo(13f, 13f)
            close()
            moveTo(17.83f, 5.17f)
            lineTo(16.41f, 6.59f)
            curveTo(17.99f, 7.86f, 19f, 9.81f, 19f, 12f)
            curveTo(19f, 15.87f, 15.87f, 19f, 12f, 19f)
            curveTo(8.13f, 19f, 5f, 15.87f, 5f, 12f)
            curveTo(5f, 9.81f, 6.01f, 7.86f, 7.58f, 6.59f)
            lineTo(6.17f, 5.17f)
            curveTo(4.23f, 6.82f, 3f, 9.26f, 3f, 12f)
            curveTo(3f, 16.97f, 7.03f, 21f, 12f, 21f)
            curveTo(16.97f, 21f, 21f, 16.97f, 21f, 12f)
            curveTo(21f, 9.26f, 19.77f, 6.82f, 17.83f, 5.17f)
            close()
        }
    }.build()
}


suspend fun probeServer(srv: VpnServer): PingStats? {
    val conn = VpnState.connection.value
    val servers = VpnState.servers.value
    return if (conn.connected && servers.selectedServer?.id == srv.id) {
        SubscriptionManager.urlTest() ?: SubscriptionManager.tcpProbe(srv.host, srv.port)
    } else {
        SubscriptionManager.tcpProbe(srv.host, srv.port)
    }
}

fun pingLabel(stats: PingStats?): String {
    if (stats == null) return "—"
    if (stats.lossPercent >= 100) return AppLang.t("нет ответа", "timeout")
    return "${stats.latencyMs} ms"
}

fun pingDetail(stats: PingStats?): String? {
    if (stats == null || stats.lossPercent >= 100) return null
    val parts = mutableListOf<String>()
    if (stats.jitterMs > 0) parts.add("±${stats.jitterMs} ms")
    if (stats.lossPercent > 0) parts.add("${stats.lossPercent}% ${AppLang.t("потерь", "loss")}")
    if (stats.tunnel) parts.add("URL")
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}
