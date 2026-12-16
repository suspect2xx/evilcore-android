package com.evilcore.vpn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evilcore.vpn.model.ConnectionState
import com.evilcore.vpn.model.ServersState
import com.evilcore.vpn.model.SubUserInfo
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeTab(
    conn: ConnectionState,
    servers: ServersState,
    onToggleConnect: () -> Unit,
    onOpenServers: () -> Unit,
    onAutoBest: () -> Unit
) {
    var elapsed by remember { mutableStateOf("00:00:00") }
    LaunchedEffect(conn.connected, conn.connectedAtMs) {
        while (conn.connected && conn.connectedAtMs != null) {
            val sec = ((System.currentTimeMillis() - conn.connectedAtMs) / 1000L).coerceAtLeast(0L)
            elapsed = String.format(Locale.US, "%02d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60)
            delay(1000)
        }
        elapsed = "00:00:00"
    }
    val selected = servers.selectedServer
    val selectedPing = selected?.let { servers.pings[it.id] }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("EVILCORE", color = AppText, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
        Text(AppLang.t("VPN-КЛИЕНТ", "VPN CLIENT"), color = AppTextMuted, fontSize = 10.sp, letterSpacing = 2.sp)

        Spacer(Modifier.weight(1f))
        Text(
            text = when {
                conn.connecting -> AppLang.t("ПОДКЛЮЧЕНИЕ", "CONNECTING")
                conn.connected -> AppLang.t("ЗАЩИЩЕНО", "PROTECTED")
                else -> AppLang.t("НЕ ПОДКЛЮЧЕНО", "DISCONNECTED")
            },
            color = AppTextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(elapsed, color = AppText, fontFamily = FontFamily.Monospace, fontSize = 30.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(24.dp))

        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.size(196.dp).border(1.dp, if (conn.connected || conn.connecting) AppBorderStrong else AppBorder, CircleShape))
            Box(
                modifier = Modifier
                    .size(168.dp)
                    .clip(CircleShape)
                    .background(if (conn.connected) AppSurface else AppText)
                    .border(1.dp, if (conn.connected) AppBorderStrong else AppText, CircleShape)
                    .clickable { onToggleConnect() },
                contentAlignment = Alignment.Center
            ) {
                if (conn.connecting) {
                    CircularProgressIndicator(modifier = Modifier.size(44.dp), color = AppBg, strokeWidth = 3.dp)
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(PowerIcon, contentDescription = null, tint = if (conn.connected) AppText else AppBg, modifier = Modifier.size(52.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (conn.connected) AppLang.t("ОТКЛЮЧИТЬ", "DISCONNECT") else AppLang.t("ПОДКЛЮЧИТЬ", "CONNECT"),
                            color = if (conn.connected) AppText else AppBg,
                            fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            if (conn.connected) AppLang.t("Нажмите, чтобы разорвать соединение", "Tap to disconnect")
            else AppLang.t("Нажмите, чтобы установить соединение", "Tap to connect"),
            color = AppTextMuted, fontSize = 11.sp
        )

        Spacer(Modifier.weight(1f))

        if (servers.userInfo != null || conn.connected) {
            HomeTrafficCard(info = servers.userInfo, conn = conn)
            Spacer(Modifier.height(10.dp))
        }

        CardBlock(onClick = onOpenServers) {
            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(selected?.name ?: AppLang.t("Сервер не выбран", "No server selected"), color = AppText, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        selected?.let { "${it.host}:${it.port} · ${it.network.uppercase()}" } ?: AppLang.t("Нажмите, чтобы выбрать сервер", "Tap to choose a server"),
                        color = AppTextMuted, fontSize = 12.sp
                    )
                    pingDetail(selectedPing)?.let { Text(it, color = AppTextMuted, fontSize = 10.sp) }
                }
                Text(pingLabel(selectedPing), color = AppText, fontFamily = FontFamily.Monospace, fontSize = 12.sp, modifier = Modifier.padding(start = 10.dp))
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryActionButton(text = AppLang.t("Серверы", "Servers"), onClick = onOpenServers, modifier = Modifier.weight(1f))
            PrimaryActionButton(
                text = if (servers.pinging) AppLang.t("Пинг...", "Pinging...") else AppLang.t("Автовыбор", "Auto"),
                onClick = onAutoBest,
                modifier = Modifier.weight(1f),
                enabled = servers.servers.isNotEmpty() && !servers.pinging
            )
        }

        conn.error?.let { err ->
            Spacer(Modifier.height(10.dp))
            ErrorCard(err)
        }
    }
}

@Composable
private fun HomeTrafficCard(info: SubUserInfo?, conn: ConnectionState) {
    CardBlock {
        Column(Modifier.padding(14.dp)) {
            if (info != null) {
                val total = info.totalBytes
                val used = info.usedBytes
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(AppLang.t("Трафик", "Traffic"), color = AppTextMuted, fontSize = 11.sp)
                    Text(
                        if (total > 0) "${formatBytes(used)} / ${formatBytes(total)}" else formatBytes(used),
                        color = AppText,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                if (total > 0) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (used.toFloat() / total).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                        color = AppText,
                        trackColor = AppSurface
                    )
                }
                if (info.expireEpoch > 0) {
                    val date = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
                        .format(Date(info.expireEpoch * 1000L))
                    val daysLeft = ((info.expireEpoch * 1000L - System.currentTimeMillis()) / 86_400_000L)
                        .coerceAtLeast(0L)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        AppLang.format("До %s · %d дн.", "Until %s · %d d.", date, daysLeft),
                        color = AppTextMuted,
                        fontSize = 11.sp
                    )
                }
            }
            if (conn.connected) {
                if (info != null) Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "↓ ${formatSpeed(conn.downBytesPerSec)}",
                        color = AppText,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "↑ ${formatSpeed(conn.upBytesPerSec)}",
                        color = AppText,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    AppLang.format(
                        "Сессия: ↓ %s · ↑ %s",
                        "Session: ↓ %s · ↑ %s",
                        formatBytes(conn.sessionDownBytes),
                        formatBytes(conn.sessionUpBytes)
                    ),
                    color = AppTextMuted,
                    fontSize = 11.sp
                )
            }
        }
    }
}
