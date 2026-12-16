package com.evilcore.vpn.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evilcore.vpn.model.ServersState
import com.evilcore.vpn.model.VpnServer

@Composable
fun ServersTab(
    servers: ServersState,
    onPingAll: () -> Unit,
    onAutoBest: () -> Unit,
    onSelect: (VpnServer) -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(AppLang.t("Серверы", "Servers"), color = AppText, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryActionButton(
                text = if (servers.pinging) AppLang.t("Проверка...", "Testing...") else AppLang.t("Пинг", "Ping"),
                onClick = onPingAll,
                modifier = Modifier.height(38.dp),
                enabled = !servers.pinging && servers.servers.isNotEmpty()
            )
            PrimaryActionButton(
                text = AppLang.t("Автовыбор", "Auto"),
                onClick = onAutoBest,
                modifier = Modifier.height(38.dp),
                enabled = servers.servers.isNotEmpty() && !servers.pinging
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    if (servers.servers.isEmpty()) {
        EmptyHintCard(
            title = AppLang.t("Нет серверов", "No servers"),
            text = AppLang.t("Загрузите подписку в настройках, чтобы увидеть список узлов.", "Load a subscription in settings to see nodes.")
        )
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(servers.servers, key = { it.id }) { srv ->
            val sel = servers.selectedServer?.id == srv.id
            val stats = servers.pings[srv.id]
            Surface(
                color = if (sel) AppSurface else AppPanel,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (sel) AppText else AppBorder),
                modifier = Modifier.fillMaxWidth().clickable { onSelect(srv) }
            ) {
                Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(srv.name, color = AppText, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${srv.host}:${srv.port} · ${srv.network.uppercase()}", color = AppTextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        pingDetail(stats)?.let { Text(it, color = AppTextMuted, fontSize = 10.sp) }
                    }
                    Text(
                        when {
                            servers.pinging && stats == null -> "..."
                            else -> pingLabel(stats)
                        },
                        color = AppText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
