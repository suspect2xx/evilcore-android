package com.evilcore.vpn.ui

import android.app.Activity
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.evilcore.vpn.data.SubscriptionManager
import com.evilcore.vpn.data.UrlImport
import com.evilcore.vpn.model.VpnServer
import com.evilcore.vpn.state.VpnState
import kotlinx.coroutines.delay

@Composable
fun EvilCoreApp(
    initialUrl: String,
    viewModel: MainViewModel,
    onConnect: (VpnServer) -> Unit,
    onDisconnect: () -> Unit,
    onScanQr: () -> Unit
) {
    val conn by VpnState.connection.collectAsState()
    val serversState by VpnState.servers.collectAsState()
    val settings by VpnState.settings.collectAsState()
    val logs by VpnState.logs.collectAsState()
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var subInput by remember { mutableStateOf(initialUrl) }

    LaunchedEffect(serversState.subUrl) {
        if (serversState.subUrl.isNotBlank() && serversState.subUrl != subInput) {
            subInput = serversState.subUrl
        }
    }

    fun pasteFromClipboard() {
        val cm = context.getSystemService(ClipboardManager::class.java)
        val text = cm?.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(context)
            ?.toString()
        val url = UrlImport.extract(text)
        if (url != null) {
            subInput = url
            viewModel.fetchSubscription(url) { tab = 0 }
        } else {
            VpnState.setError(AppLang.t("Буфер обмена не содержит ссылку.", "Clipboard does not contain a link."))
        }
    }

    fun shareLogs() {
        val body = VpnState.logs.value.joinToString("\n")
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "EvilCore VPN log")
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(
            Intent.createChooser(send, AppLang.t("Поделиться журналом", "Share log"))
        )
    }

    LaunchedEffect(serversState.reloadToken) {
        if (serversState.reloadToken > 0) {
            val url = serversState.subUrl
            if (url.isNotBlank()) viewModel.fetchSubscription(url) { tab = 0 }
            VpnState.updateServers { it.copy(reloadToken = 0) }
        }
    }

    LaunchedEffect(Unit) {
        if (serversState.reloadToken == 0 && initialUrl.isNotBlank() && serversState.servers.isEmpty()) {
            viewModel.fetchSubscription(initialUrl) { tab = 0 }
        }
    }

    LaunchedEffect(conn.connected, serversState.selectedServer?.id) {
        val srv = serversState.selectedServer ?: return@LaunchedEffect
        if (!conn.connected) return@LaunchedEffect
        delay(1500)
        val stats = SubscriptionManager.urlTest()
        if (stats != null) {
            VpnState.updateServers { it.copy(pings = it.pings + (srv.id to stats)) }
        }
    }

    val palette = if (settings.darkTheme) DarkPalette else LightPalette
    val activity = context as? Activity
    SideEffect {
        activity?.window?.let { window ->
            @Suppress("DEPRECATION")
            run {
                window.statusBarColor = palette.bg.toArgb()
                window.navigationBarColor = palette.bg.toArgb()
            }
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.isAppearanceLightStatusBars = !settings.darkTheme
            controller.isAppearanceLightNavigationBars = !settings.darkTheme
        }
    }
    CompositionLocalProvider(LocalPalette provides palette) {
        Surface(Modifier.fillMaxSize(), color = AppBg) {
            Scaffold(
                containerColor = AppBg,
                bottomBar = {
                    NavigationBar(containerColor = AppPanel, tonalElevation = 0.dp) {
                        val items = listOf(
                            Triple(0, AppLang.t("Доступ", "Access"), Icons.Outlined.Lock),
                            Triple(1, AppLang.t("Серверы", "Servers"), Icons.AutoMirrored.Outlined.List),
                            Triple(2, AppLang.t("Настройки", "Settings"), Icons.Outlined.Settings),
                            Triple(3, AppLang.t("Журнал", "Logs"), Icons.Outlined.Menu),
                            Triple(4, AppLang.t("Инфо", "About"), Icons.Outlined.Info)
                        )
                        items.forEach { (idx, label, icon) ->
                            NavigationBarItem(
                                selected = tab == idx,
                                onClick = { tab = idx },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label, fontSize = 10.sp, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = AppText,
                                    selectedTextColor = AppText,
                                    unselectedIconColor = AppTextMuted,
                                    unselectedTextColor = AppTextMuted,
                                    indicatorColor = AppSurface
                                )
                            )
                        }
                    }
                }
            ) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    SnowfallBackground(
                        modifier = Modifier.fillMaxSize(),
                        flakeCount = if (settings.performanceMode) 28 else 48
                    )
                    FestiveGarland(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 16.dp, end = 16.dp, top = 26.dp, bottom = 14.dp)
                    ) {
                    val tabContent: @Composable (Int) -> Unit = { activeTab ->
                        when (activeTab) {
                            0 -> HomeTab(
                                conn = conn,
                                servers = serversState,
                                onToggleConnect = {
                                    if (conn.connected || conn.connecting) {
                                        onDisconnect()
                                    } else {
                                        val srv = serversState.selectedServer ?: serversState.servers.firstOrNull()
                                        if (srv == null) {
                                            VpnState.setError(
                                                AppLang.t(
                                                    "Сначала добавьте подписку в настройках.",
                                                    "Add a subscription in Settings first."
                                                )
                                            )
                                        } else {
                                            onConnect(srv)
                                        }
                                    }
                                },
                                onOpenServers = { tab = 1 },
                                onAutoBest = {
                                    viewModel.autoBest { best ->
                                        tab = 0
                                        if (!conn.connected || serversState.selectedServer?.id != best.id) {
                                            onConnect(best)
                                        }
                                    }
                                }
                            )
                            1 -> ServersTab(
                                servers = serversState,
                                onPingAll = { viewModel.pingAll() },
                                onAutoBest = {
                                    viewModel.autoBest { best ->
                                        tab = 0
                                        if (!conn.connected || serversState.selectedServer?.id != best.id) {
                                            onConnect(best)
                                        }
                                    }
                                },
                                onSelect = { srv ->
                                    viewModel.selectServer(srv)
                                    if (conn.connected || conn.connecting) onConnect(srv) else tab = 0
                                }
                            )
                            2 -> SettingsTab(
                                settings = settings,
                                servers = serversState,
                                error = conn.error,
                                subInput = subInput,
                                loadingSub = viewModel.loadingSub,
                                onSubChange = { subInput = it },
                                onFetch = { viewModel.fetchSubscription(subInput) { tab = 0 } },
                                onRefresh = { viewModel.fetchSubscription(serversState.subUrl.ifBlank { subInput }) { tab = 0 } },
                                onPaste = { pasteFromClipboard() },
                                onScanQr = onScanQr,
                                onToggleHideUrl = viewModel::setHideSubUrl,
                                onToggleBypass = { b ->
                                    viewModel.setBypassEnabled(b)
                                    if (conn.connected) serversState.selectedServer?.let(onConnect)
                                },
                                onBypassListChange = viewModel::setBypassList,
                                onBypassAppsChange = { v ->
                                    viewModel.setBypassApps(v)
                                    if (conn.connected) serversState.selectedServer?.let(onConnect)
                                },
                                onDnsChange = viewModel::setDnsServer,
                                onToggleIpv6 = viewModel::setIpv6Enabled,
                                onToggleTheme = viewModel::setDarkTheme,
                                onSetLang = viewModel::setLanguage,
                                onSetPerfMode = viewModel::setPerformanceMode
                            )
                            3 -> LogsTab(
                                logs = logs,
                                onClear = viewModel::clearLogs,
                                onShare = { shareLogs() }
                            )
                            4 -> AboutTab()
                        }
                    }
                        if (settings.performanceMode) {
                            tabContent(tab)
                        } else {
                            AnimatedContent(targetState = tab, label = "tab_switch") { targetTab ->
                                tabContent(targetTab)
                            }
                        }
                    }
                }
            }
        }
    }
}
