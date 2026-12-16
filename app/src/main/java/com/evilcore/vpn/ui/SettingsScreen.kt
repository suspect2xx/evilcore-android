package com.evilcore.vpn.ui

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evilcore.vpn.data.InstalledAppInfo
import com.evilcore.vpn.data.SubscriptionManager
import com.evilcore.vpn.data.loadAppIconBitmap
import com.evilcore.vpn.data.loadInstalledApps
import com.evilcore.vpn.model.ServersState
import com.evilcore.vpn.model.SettingsState
import com.evilcore.vpn.service.EvilCoreVpnService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsTab(
    settings: SettingsState,
    servers: ServersState,
    error: String?,
    subInput: String,
    loadingSub: Boolean,
    onSubChange: (String) -> Unit,
    onFetch: () -> Unit,
    onRefresh: () -> Unit,
    onPaste: () -> Unit,
    onScanQr: () -> Unit,
    onToggleHideUrl: (Boolean) -> Unit,
    onToggleBypass: (Boolean) -> Unit,
    onBypassListChange: (String) -> Unit,
    onBypassAppsChange: (String) -> Unit,
    onDnsChange: (String) -> Unit,
    onToggleIpv6: (Boolean) -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onSetLang: (String) -> Unit,
    onSetPerfMode: (Boolean) -> Unit
) {
    var section by remember { mutableIntStateOf(0) }
    val sections = listOf(
        AppLang.t("Подписка", "Subscription"),
        AppLang.t("Сеть", "Network"),
        AppLang.t("Обход", "Bypass"),
        AppLang.t("Интерфейс", "Interface")
    )

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(AppLang.t("Настройки", "Settings"), color = AppText, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            sections.forEachIndexed { i, title ->
                val selected = section == i
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) AppText else AppPanel)
                        .border(1.dp, if (selected) AppText else AppBorder, RoundedCornerShape(10.dp))
                        .clickable { section = i }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(title, color = if (selected) AppBg else AppTextMuted, fontSize = 11.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        when (section) {
            0 -> SubscriptionSection(servers, subInput, loadingSub, error, onSubChange, onFetch, onRefresh, onPaste, onScanQr, onToggleHideUrl)
            1 -> NetworkSection(settings, onDnsChange, onToggleIpv6)
            2 -> BypassSection(settings, onToggleBypass, onBypassListChange, onBypassAppsChange)
            3 -> InterfaceSection(settings, onToggleTheme, onSetLang, onSetPerfMode)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SubscriptionSection(
    servers: ServersState,
    subInput: String,
    loadingSub: Boolean,
    error: String?,
    onSubChange: (String) -> Unit,
    onFetch: () -> Unit,
    onRefresh: () -> Unit,
    onPaste: () -> Unit,
    onScanQr: () -> Unit,
    onToggleHideUrl: (Boolean) -> Unit
) {
    SectionTitle(AppLang.t("ПОДПИСКА", "SUBSCRIPTION"))
    Spacer(Modifier.height(8.dp))
    CardBlock {
        Column(Modifier.padding(Ui.padCard)) {
            OutlinedTextField(
                value = subInput,
                onValueChange = onSubChange,
                singleLine = true,
                visualTransformation = if (servers.hideSubUrl) PasswordVisualTransformation() else VisualTransformation.None,
                placeholder = { Text("https://.../sub/...", color = AppTextMuted, fontSize = 12.sp) },
                modifier = Modifier.fillMaxWidth(),
                colors = settingsFieldColors(),
                shape = RoundedCornerShape(Ui.radiusS)
            )
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryActionButton(AppLang.t("Из буфера", "Clipboard"), onPaste, Modifier.weight(1f))
                SecondaryActionButton(AppLang.t("QR-код", "QR code"), onScanQr, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryActionButton(
                    text = if (loadingSub) AppLang.t("Загрузка...", "Loading...") else AppLang.t("Загрузить", "Load"),
                    onClick = onFetch,
                    modifier = Modifier.weight(1f),
                    enabled = !loadingSub
                )
                SecondaryActionButton(
                    text = AppLang.t("Обновить", "Refresh"),
                    onClick = onRefresh,
                    modifier = Modifier.weight(1f),
                    enabled = !loadingSub && (servers.subUrl.isNotBlank() || subInput.isNotBlank())
                )
            }
            Spacer(Modifier.height(10.dp))
            SettingSwitchRow(
                title = AppLang.t("Скрывать ссылку", "Hide URL"),
                checked = servers.hideSubUrl,
                onCheckedChange = onToggleHideUrl
            )

            servers.subUpdatedAtMs?.let { ts ->
                val fmt = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(ts))
                Spacer(Modifier.height(6.dp))
                Text(AppLang.format("Обновлено: %s", "Updated: %s", fmt), color = AppTextMuted, fontSize = 12.sp)
            }
            servers.userInfo?.let { info ->
                Spacer(Modifier.height(10.dp))
                val usedStr = formatBytes(info.usedBytes)
                val totalStr = if (info.totalBytes > 0) formatBytes(info.totalBytes) else "∞"
                val expStr = if (info.expireEpoch > 0) SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(info.expireEpoch * 1000L)) else "—"
                Text(
                    AppLang.format("Трафик: %s / %s · до %s", "Traffic: %s / %s · until %s", usedStr, totalStr, expStr),
                    color = AppTextMuted, fontSize = 12.sp
                )
            }
            error?.let {
                Spacer(Modifier.height(10.dp))
                ErrorCard(it)
            }
        }
    }
}

@Composable
private fun NetworkSection(
    settings: SettingsState,
    onDnsChange: (String) -> Unit,
    onToggleIpv6: (Boolean) -> Unit
) {
    SectionTitle(AppLang.t("СЕТЬ", "NETWORK"))
    Spacer(Modifier.height(8.dp))
    CardBlock {
        Column(Modifier.padding(Ui.padCard), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = settings.dnsServer,
                onValueChange = onDnsChange,
                singleLine = true,
                label = { Text(AppLang.t("DNS-сервер", "DNS server"), fontSize = 12.sp) },
                placeholder = { Text("1.1.1.1", color = AppTextMuted, fontSize = 12.sp) },
                modifier = Modifier.fillMaxWidth(),
                colors = settingsFieldColors(),
                shape = RoundedCornerShape(Ui.radiusS)
            )
            SettingSwitchRow(
                title = "IPv6",
                subtitle = AppLang.t("Включить IPv6-адрес в туннеле", "Enable IPv6 address in tunnel"),
                checked = settings.ipv6Enabled,
                onCheckedChange = onToggleIpv6
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BypassSection(
    settings: SettingsState,
    onToggleBypass: (Boolean) -> Unit,
    onBypassListChange: (String) -> Unit,
    onBypassAppsChange: (String) -> Unit
) {
    val context = LocalContext.current
    var showAppPicker by remember { mutableStateOf(false) }
    var showPresets by remember { mutableStateOf(false) }
    val selectedPkgs = remember(settings.bypassApps) { SubscriptionManager.parseBypassApps(settings.bypassApps) }
    val appLabels = remember { mutableStateMapOf<String, String>() }

    LaunchedEffect(selectedPkgs) {
        val missing = selectedPkgs.filter { !appLabels.containsKey(it) }
        if (missing.isNotEmpty()) {
            val pm = context.packageManager
            missing.forEach { pkg ->
                val label = runCatching {
                    val ai = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(ai).toString()
                }.getOrDefault(pkg)
                appLabels[pkg] = label
            }
        }
    }

    SectionTitle(AppLang.t("ОБХОД (BYPASS)", "BYPASS"))
    Spacer(Modifier.height(8.dp))
    CardBlock {
        Column(Modifier.padding(Ui.padCard)) {
            SettingSwitchRow(
                title = AppLang.t("Включить обход", "Enable bypass"),
                subtitle = AppLang.t("Домены/IP и приложения идут в обход VPN", "Domains/IPs and apps bypass VPN"),
                checked = settings.bypassEnabled,
                onCheckedChange = onToggleBypass
            )

            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = settings.bypassList,
                onValueChange = onBypassListChange,
                minLines = 4,
                maxLines = 8,
                label = { Text(AppLang.t("Домены / IP / CIDR (по одному в строке)", "Domains / IP / CIDR (one per line)"), fontSize = 12.sp) },
                modifier = Modifier.fillMaxWidth(),
                colors = settingsFieldColors(),
                shape = RoundedCornerShape(Ui.radiusS)
            )

            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(AppLang.t("Приложения для обхода", "Apps to bypass"), color = AppText, fontWeight = FontWeight.Medium)
                    Text(AppLang.format("Выбрано: %d", "Selected: %d", selectedPkgs.size), color = AppTextMuted, fontSize = 12.sp)
                }
                SecondaryActionButton(AppLang.t("Выбрать", "Select"), { showAppPicker = true }, Modifier.height(38.dp))
            }

            if (selectedPkgs.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    selectedPkgs.forEach { pkg ->
                        AppBypassChip(
                            packageName = pkg,
                            label = appLabels[pkg] ?: pkg,
                            onRemove = {
                                val next = selectedPkgs.filterNot { it == pkg }
                                onBypassAppsChange(next.joinToString("\n"))
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(AppLang.t("Готовые пресеты (необязательно)", "Ready presets (optional)"), color = AppText, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                    Text(AppLang.t("Можно не использовать — настройте всё вручную выше", "Optional — you can configure everything manually above"), color = AppTextMuted, fontSize = 11.sp)
                }
                SecondaryActionButton(
                    text = if (showPresets) AppLang.t("Скрыть", "Hide") else AppLang.t("Показать", "Show"),
                    onClick = { showPresets = !showPresets },
                    modifier = Modifier.height(34.dp)
                )
            }
            if (showPresets) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    PresetChip(AppLang.t("Банки РФ", "RU banks"), Modifier.weight(1f)) {
                        applyBypassPreset(settings.bypassList, settings.bypassApps, BANK_DOMAINS, BANK_APPS, onBypassListChange, onBypassAppsChange)
                    }
                    PresetChip(AppLang.t("Госуслуги", "Gov"), Modifier.weight(1f)) {
                        applyBypassPreset(settings.bypassList, settings.bypassApps, GOS_DOMAINS, GOS_APPS, onBypassListChange, onBypassAppsChange)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    PresetChip(AppLang.t("Маркетплейсы", "Markets"), Modifier.weight(1f)) {
                        applyBypassPreset(settings.bypassList, settings.bypassApps, MARKET_DOMAINS, MARKET_APPS, onBypassListChange, onBypassAppsChange)
                    }
                    PresetChip(AppLang.t("Очистить", "Clear"), Modifier.weight(1f)) {
                        onBypassListChange("")
                        onBypassAppsChange("")
                    }
                }
            }

            if (showAppPicker) {
                BypassAppPickerDialog(
                    initialSelected = selectedPkgs.toSet(),
                    onDismiss = { showAppPicker = false },
                    onConfirm = { picked ->
                        onBypassAppsChange(picked.joinToString("\n"))
                        showAppPicker = false
                    }
                )
            }
        }
    }
}

@Composable
private fun PresetChip(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(36.dp),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, AppBorderStrong),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = AppText),
        contentPadding = PaddingValues(horizontal = 8.dp)
    ) {
        Text(text, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun AppBypassChip(packageName: String, label: String, onRemove: () -> Unit) {
    val context = LocalContext.current
    val icon = remember(packageName) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(packageName) {
        if (icon.value == null) {
            icon.value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { loadAppIconBitmap(context, packageName, 28) }
        }
    }
    Surface(color = AppSurface, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, AppBorder)) {
        Row(Modifier.padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            val bmp = icon.value
            if (bmp != null) Image(bitmap = bmp, contentDescription = null, modifier = Modifier.size(20.dp))
            else Box(Modifier.size(20.dp).background(AppPanel, RoundedCornerShape(6.dp)))
            Spacer(Modifier.width(8.dp))
            Text(label, color = AppText, fontSize = 12.sp, maxLines = 1)
            Spacer(Modifier.width(4.dp))
            Text("×", color = AppTextMuted, fontSize = 16.sp, modifier = Modifier.clickable { onRemove() }.padding(horizontal = 6.dp))
        }
    }
}

private val BANK_APPS = listOf(
    "ru.sberbankmobile", "com.idamob.tinkoff.android", "ru.vtb24.mobilebanking.android",
    "ru.alfabank.mobile.android", "ru.raiffeisennews", "com.yandex.bank", "ru.mkb.mobile", "ru.sovcomcard.halva"
)
private val BANK_DOMAINS = listOf("sberbank.ru", "sber.ru", "tinkoff.ru", "tbank.ru", "vtb.ru", "alfabank.ru", "raiffeisen.ru")
private val GOS_APPS = listOf("ru.gosuslugi.auto", "ru.gosuslugi.goskey", "ru.nalog.rmr.client")
private val GOS_DOMAINS = listOf("gosuslugi.ru", "nalog.ru", "mos.ru")
private val MARKET_APPS = listOf("ru.ozon.app.android", "com.wildberries.ru", "ru.beru.android", "com.avito.android")
private val MARKET_DOMAINS = listOf("ozon.ru", "wildberries.ru", "market.yandex.ru", "avito.ru")

private fun applyBypassPreset(
    currentDomains: String,
    currentApps: String,
    domains: List<String>,
    apps: List<String>,
    onBypassListChange: (String) -> Unit,
    onBypassAppsChange: (String) -> Unit
) {
    val mergedDomains = (currentDomains.lines() + domains).map { it.trim() }.filter { it.isNotBlank() }.distinct()
    val mergedApps = (SubscriptionManager.parseBypassApps(currentApps) + apps).map { it.trim() }.filter { it.isNotBlank() }.distinct()
    onBypassListChange(mergedDomains.joinToString("\n"))
    onBypassAppsChange(mergedApps.joinToString("\n"))
}

@Composable
private fun InterfaceSection(
    settings: SettingsState,
    onToggleTheme: (Boolean) -> Unit,
    onSetLang: (String) -> Unit,
    onSetPerfMode: (Boolean) -> Unit
) {
    val context = LocalContext.current
    SectionTitle(AppLang.t("ИНТЕРФЕЙС", "INTERFACE"))
    Spacer(Modifier.height(8.dp))
    CardBlock {
        Column(Modifier.padding(Ui.padCard), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                Text(AppLang.t("Язык", "Language"), color = AppText, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LangButton("Русский", settings.lang != "en", Modifier.weight(1f)) { onSetLang("ru") }
                    LangButton("English", settings.lang == "en", Modifier.weight(1f)) { onSetLang("en") }
                }
            }

            SettingSwitchRow(
                title = AppLang.t("Тёмная тема", "Dark theme"),
                subtitle = AppLang.t("Тёмный фон и светлый текст", "Dark background and light text"),
                checked = settings.darkTheme,
                onCheckedChange = onToggleTheme
            )

            Column {
                Text(AppLang.t("Режим интерфейса", "UI mode"), color = AppText, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModeButton(AppLang.t("Оптимизация", "Performance"), settings.performanceMode, Modifier.weight(1f)) { onSetPerfMode(true) }
                    ModeButton(AppLang.t("Анимации", "Animations"), !settings.performanceMode, Modifier.weight(1f)) { onSetPerfMode(false) }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    if (settings.performanceMode) AppLang.t("Максимально быстро, меньше анимаций.", "Fastest UI, fewer animations.")
                    else AppLang.t("Плавные анимации переключения вкладок.", "Smooth tab transition animations."),
                    color = AppTextMuted, fontSize = 12.sp
                )
            }

            Column {
                Text(AppLang.t("Уведомления", "Notifications"), color = AppText, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                SecondaryActionButton(
                    text = AppLang.t("Настроить канал", "Channel settings"),
                    onClick = {
                        val intent = Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                            .putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, EvilCoreVpnService.CHANNEL_ID)
                        runCatching { context.startActivity(intent) }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    AppLang.t(
                        "Звук, важность и показ на экране блокировки задаются в системных настройках.",
                        "Sound, importance and lock-screen visibility are managed by the system settings."
                    ),
                    color = AppTextMuted,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun LangButton(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    if (selected) {
        Button(onClick = onClick, modifier = modifier.height(36.dp), shape = RoundedCornerShape(8.dp), colors = ButtonDefaults.buttonColors(containerColor = AppText, contentColor = AppBg)) {
            Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier.height(36.dp), shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, AppBorderStrong), colors = ButtonDefaults.outlinedButtonColors(contentColor = AppText)) {
            Text(text, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ModeButton(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    LangButton(text = text, selected = selected, modifier = modifier, onClick = onClick)
}

@Composable
private fun settingsFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = AppText,
    unfocusedTextColor = AppText,
    focusedContainerColor = AppPanel,
    unfocusedContainerColor = AppPanel,
    focusedBorderColor = AppBorderStrong,
    unfocusedBorderColor = AppBorder,
    focusedLabelColor = AppTextMuted,
    unfocusedLabelColor = AppTextMuted
)

@Composable
private fun BypassAppPickerDialog(
    initialSelected: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    val selected = remember { mutableStateMapOf<String, Boolean>().apply { initialSelected.forEach { put(it, true) } } }

    LaunchedEffect(Unit) {
        loading = true
        apps = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { loadInstalledApps(context) }
        loading = false
    }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = AppPanel,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, AppBorder),
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.88f)
        ) {
            Column(Modifier.fillMaxSize().padding(14.dp)) {
                Text(AppLang.t("Приложения для обхода VPN", "Apps to bypass VPN"), color = AppText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text(AppLang.t("Поиск (сбербанк, банк...)", "Search (bank, app...)"), color = AppTextMuted, fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = AppText,
                        unfocusedTextColor = AppText,
                        focusedContainerColor = AppPanel,
                        unfocusedContainerColor = AppPanel,
                        focusedBorderColor = AppBorderStrong,
                        unfocusedBorderColor = AppBorder
                    ),
                    shape = RoundedCornerShape(10.dp)
                )
                Spacer(Modifier.height(8.dp))
                if (loading) {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AppText, strokeWidth = 2.dp)
                    }
                } else {
                    val filtered = apps.filter {
                        val q = query.trim().lowercase()
                        q.isBlank() || it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
                    }
                    LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                        items(filtered, key = { it.packageName }) { app ->
                            val checked = selected[app.packageName] == true
                            Row(
                                Modifier.fillMaxWidth().clickable { selected[app.packageName] = !checked }.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val icon = remember(app.packageName) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
                                LaunchedEffect(app.packageName) {
                                    if (icon.value == null) icon.value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { loadAppIconBitmap(context, app.packageName, 28) }
                                }
                                val bmp = icon.value
                                if (bmp != null) Image(bitmap = bmp, contentDescription = null, modifier = Modifier.size(28.dp))
                                else Box(Modifier.size(28.dp).background(AppSurface, RoundedCornerShape(8.dp)))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(app.label, color = AppText, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(app.packageName, color = AppTextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { selected[app.packageName] = it },
                                    colors = CheckboxDefaults.colors(checkedColor = AppText, uncheckedColor = AppTextMuted, checkmarkColor = AppBg)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SecondaryActionButton(AppLang.t("Отмена", "Cancel"), onDismiss, Modifier.weight(1f))
                    PrimaryActionButton(AppLang.t("Готово", "Done"), {
                        val picked = selected.filterValues { it }.keys.sorted()
                        onConfirm(picked)
                    }, Modifier.weight(1f))
                }
            }
        }
    }
}
