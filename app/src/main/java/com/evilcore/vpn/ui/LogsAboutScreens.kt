package com.evilcore.vpn.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evilcore.vpn.BuildConfig

@Composable
fun AboutTab() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Text(AppLang.t("О программе", "About"), color = AppText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(14.dp))

        Surface(
            color = AppPanel,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, AppBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("EvilCore VPN", color = AppText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(
                    AppLang.t("Приложение VPN-сервиса EvilCoreVPN", "App from the EvilCoreVPN service"),
                    color = AppTextMuted,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    AppLang.format("Версия: %s (%d)", "Version: %s (%d)", BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                    color = AppText,
                    fontSize = 13.sp
                )
                Text(
                    AppLang.t("Главный кодер: @LoadLibraly", "Main coder: @LoadLibraly"),
                    color = AppText,
                    fontSize = 13.sp
                )
                Text(
                    "Package: ${BuildConfig.APPLICATION_ID}",
                    color = AppTextMuted,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Text(AppLang.t("ТЕХНОЛОГИИ", "TECH"), color = AppTextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Surface(
            color = AppPanel,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, AppBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Xray-core / AndroidLibXrayLite", color = AppText, fontSize = 13.sp)
                Text("Android VPN (VpnService) + Jetpack Compose", color = AppTextMuted, fontSize = 12.sp)
                Text(AppLang.t("Протокол: VLESS (Reality/TLS, TCP/WS/gRPC/XHTTP)", "Protocol: VLESS (Reality/TLS, TCP/WS/gRPC/XHTTP)"), color = AppTextMuted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
fun LogsTab(logs: List<String>, onClear: () -> Unit, onShare: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(AppLang.t("Журнал", "Logs"), color = AppText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onClear,
                border = BorderStroke(1.dp, AppBorderStrong),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AppText)
            ) {
                Text(AppLang.t("Очистить", "Clear"), fontSize = 12.sp)
            }
            Button(
                onClick = onShare,
                colors = ButtonDefaults.buttonColors(containerColor = AppText, contentColor = AppBg)
            ) {
                Text(AppLang.t("Поделиться", "Share"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Surface(
        color = AppPanel,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, AppBorder),
        modifier = Modifier.fillMaxSize()
    ) {
        val visible = logs.takeLast(300)
        LazyColumn(Modifier.padding(12.dp)) {
            itemsIndexed(visible, key = { idx: Int, line: String -> "${idx}_${line.hashCode()}_${line.length}" }) { _, line ->
                Text(line, color = AppTextMuted, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
        }
    }
}
