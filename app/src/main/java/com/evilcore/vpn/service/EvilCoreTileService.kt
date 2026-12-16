package com.evilcore.vpn.service

import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.evilcore.vpn.MainActivity
import com.evilcore.vpn.data.SettingsRepository
import com.evilcore.vpn.data.SubscriptionManager
import com.evilcore.vpn.state.VpnState
import com.evilcore.vpn.ui.AppLang

class EvilCoreTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        ensureStateLoaded()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        ensureStateLoaded()
        val conn = VpnState.connection.value
        val servers = VpnState.servers.value
        val settings = VpnState.settings.value
        if (conn.connected || conn.connecting) {
            runCatching {
                startService(
                    Intent(this, EvilCoreVpnService::class.java).setAction(EvilCoreVpnService.ACTION_STOP)
                )
            }.onFailure {
                stopService(Intent(this, EvilCoreVpnService::class.java))
            }
        } else {
            val srv = servers.selectedServer ?: servers.servers.firstOrNull()
            if (srv == null || VpnService.prepare(this) != null) {
                openApp()
                return
            }
            val cfg = runCatching {
                SubscriptionManager.buildXrayConfig(
                    srv,
                    SubscriptionManager.VpnConfigOptions(
                        bypassEnabled = settings.bypassEnabled,
                        bypassList = settings.bypassList,
                        dnsServer = settings.dnsServer,
                        ipv6Enabled = settings.ipv6Enabled
                    )
                )
            }.getOrNull()
            if (cfg == null) {
                openApp()
                return
            }
            val bypassApps = if (settings.bypassEnabled) settings.bypassApps else ""
            if (isLocked) {
                unlockAndRun { startTunnel(cfg, srv.name, bypassApps, settings.dnsServer, settings.ipv6Enabled) }
            } else {
                startTunnel(cfg, srv.name, bypassApps, settings.dnsServer, settings.ipv6Enabled)
            }
        }
        updateTile()
    }

    private fun ensureStateLoaded() {
        if (VpnState.servers.value.servers.isNotEmpty()) return
        SettingsRepository(this).loadIntoState()
    }

    private fun startTunnel(
        config: String,
        serverName: String,
        bypassApps: String,
        dns: String,
        ipv6: Boolean
    ) {
        ContextCompat.startForegroundService(
            this,
            Intent(this, EvilCoreVpnService::class.java).apply {
                action = EvilCoreVpnService.ACTION_START
                putExtra(EvilCoreVpnService.EXTRA_CONFIG, config)
                putExtra(EvilCoreVpnService.EXTRA_SERVER_NAME, serverName)
                putExtra(EvilCoreVpnService.EXTRA_BYPASS_APPS, bypassApps)
                putExtra(EvilCoreVpnService.EXTRA_DNS, dns)
                putExtra(EvilCoreVpnService.EXTRA_IPV6, ipv6)
            }
        )
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val conn = VpnState.connection.value
        val servers = VpnState.servers.value
        tile.state = if (conn.connected) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "EvilCore"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                conn.connected -> servers.selectedServer?.name ?: AppLang.t("Подключено", "Connected")
                conn.connecting -> AppLang.t("Подключение...", "Connecting...")
                else -> AppLang.t("Выключено", "Off")
            }
        }
        tile.updateTile()
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
