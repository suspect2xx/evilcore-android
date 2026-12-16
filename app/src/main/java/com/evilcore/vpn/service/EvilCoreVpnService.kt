package com.evilcore.vpn.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.service.quicksettings.TileService
import android.system.OsConstants
import com.evilcore.vpn.MainActivity
import com.evilcore.vpn.R
import com.evilcore.vpn.data.SubscriptionManager
import com.evilcore.vpn.model.TrafficTotals
import com.evilcore.vpn.state.VpnState
import com.evilcore.vpn.ui.AppLang
import com.evilcore.vpn.ui.formatBytes
import com.evilcore.vpn.ui.formatSpeed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import libv2ray.CoreCallbackHandler
import libv2ray.CoreController
import libv2ray.Libv2ray
import libv2ray.ProcessFinder
import java.net.InetSocketAddress
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class EvilCoreVpnService : VpnService() {

    companion object {
        const val ACTION_START = "com.evilcore.vpn.START"
        const val ACTION_STOP = "com.evilcore.vpn.STOP"
        const val ACTION_RECONNECT = "com.evilcore.vpn.RECONNECT"
        const val EXTRA_CONFIG = "config"
        const val EXTRA_SERVER_NAME = "server_name"
        const val EXTRA_BYPASS_APPS = "bypass_apps"
        const val EXTRA_DNS = "dns_server"
        const val EXTRA_IPV6 = "ipv6_enabled"
        const val CHANNEL_ID = "evilcore_vpn"
        private const val NOTIF_ID = 101

        fun ensureNotificationChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "EvilCore VPN", NotificationManager.IMPORTANCE_LOW).apply {
                        description = AppLang.t(
                            "Состояние туннеля, скорость и управление подключением",
                            "Tunnel status, speed and connection controls"
                        )
                        setShowBadge(false)
                    }
                )
            }
        }
    }

    private var coreController: CoreController? = null
    private var tunFd: ParcelFileDescriptor? = null
    private val startLock = Any()
    private val runGeneration = AtomicInteger(0)
    private val isRunning = AtomicBoolean(false)
    private val engineExecutor = Executors.newSingleThreadExecutor()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var statsJob: Job? = null

    @Volatile private var lastConfig: String? = null
    @Volatile private var lastServerName: String = "EvilCore"
    @Volatile private var lastBypassRaw: String = ""
    @Volatile private var lastDns: String = "1.1.1.1"
    @Volatile private var lastIpv6: Boolean = true
    @Volatile private var bypassApps: Set<String> = emptySet()

    override fun onCreate() {
        super.onCreate()
        AppLang.code = getSharedPreferences("evilcore_prefs", Context.MODE_PRIVATE)
            .getString("lang", "ru") ?: "ru"
        Libv2ray.initCoreEnv(filesDir.absolutePath, "")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopVpn(stopService = true)
                return START_NOT_STICKY
            }
            ACTION_RECONNECT -> {
                val config = lastConfig ?: return START_NOT_STICKY
                startEngine(config, lastServerName, lastBypassRaw, lastDns, lastIpv6)
                return START_STICKY
            }
        }

        val configJson = intent?.getStringExtra(EXTRA_CONFIG) ?: return START_NOT_STICKY
        val srvName = intent.getStringExtra(EXTRA_SERVER_NAME) ?: "EvilCore"
        val bypassRaw = intent.getStringExtra(EXTRA_BYPASS_APPS) ?: ""
        val dns = intent.getStringExtra(EXTRA_DNS) ?: "1.1.1.1"
        val ipv6 = intent.getBooleanExtra(EXTRA_IPV6, true)

        lastConfig = configJson
        lastServerName = srvName
        lastBypassRaw = bypassRaw
        lastDns = dns
        lastIpv6 = ipv6
        startEngine(configJson, srvName, bypassRaw, dns, ipv6)
        return START_STICKY
    }

    private fun startEngine(
        configJson: String,
        srvName: String,
        bypassRaw: String,
        dns: String,
        ipv6: Boolean
    ) {
        bypassApps = SubscriptionManager.parseBypassApps(bypassRaw).toSet()
        val generation = runGeneration.incrementAndGet()
        isRunning.set(true)
        statsJob?.cancel()
        statsJob = null
        startForegroundCompat(
            buildNotification(
                text = AppLang.t("Подключение к $srvName...", "Connecting to $srvName..."),
                serverName = srvName
            )
        )

        engineExecutor.execute {
            try {
                synchronized(startLock) {
                    if (generation != runGeneration.get()) return@execute
                    runCatching { coreController?.stopLoop() }
                    runCatching { tunFd?.close() }
                    coreController = null
                    tunFd = null

                    val pfd = establishTun(dns, ipv6)
                    if (generation != runGeneration.get()) {
                        runCatching { pfd.close() }
                        return@execute
                    }
                    tunFd = pfd

                    val controller = Libv2ray.newCoreController(object : CoreCallbackHandler {
                        override fun onEmitStatus(p0: Long, p1: String?): Long {
                            if (!p1.isNullOrBlank()) VpnState.log("[xray] $p1")
                            return 0L
                        }
                        override fun startup(): Long = 0L
                        override fun shutdown(): Long = 0L
                    })
                    controller.registerProcessFinder(ProcessFinder { network, srcIP, srcPort, destIP, destPort ->
                        findConnectionUid(network, srcIP, srcPort, destIP, destPort)
                    })

                    if (generation != runGeneration.get()) {
                        runCatching { pfd.close() }
                        tunFd = null
                        return@execute
                    }

                    controller.startLoop(configJson, pfd.fd)
                    if (generation != runGeneration.get()) {
                        runCatching { controller.stopLoop() }
                        runCatching { pfd.close() }
                        tunFd = null
                        return@execute
                    }
                    coreController = controller

                    val connectedAt = System.currentTimeMillis()
                    VpnState.updateConnection {
                        it.copy(
                            connected = true,
                            connecting = false,
                            connectedAtMs = connectedAt,
                            error = null,
                            upBytesPerSec = 0,
                            downBytesPerSec = 0,
                            sessionUpBytes = 0,
                            sessionDownBytes = 0
                        )
                    }
                    VpnState.log("[EvilCore] VPN подключен ($srvName).")
                    requestTileUpdate()
                    startForegroundCompat(
                        buildNotification(
                            text = AppLang.t("Подключено к $srvName", "Connected to $srvName"),
                            serverName = srvName,
                            connectedAt = connectedAt
                        )
                    )
                    startStatsLoop(srvName, connectedAt)
                }
            } catch (t: Throwable) {
                if (generation != runGeneration.get()) return@execute
                VpnState.log("[EvilCore] Ошибка старта: ${t.message}")
                VpnState.updateConnection {
                    it.copy(
                        connected = false,
                        connecting = false,
                        connectedAtMs = null,
                        error = t.message ?: AppLang.t("Ошибка запуска туннеля", "Tunnel start error")
                    )
                }
                stopVpn(stopService = true)
            }
        }
    }

    private fun establishTun(dns: String, ipv6: Boolean): ParcelFileDescriptor {
        val builder = Builder()
            .setSession("EvilCore")
            .setMtu(1500)
            .addAddress("172.19.0.1", 30)
            .addRoute("0.0.0.0", 0)
            .addDnsServer(dns.trim().ifBlank { "1.1.1.1" })

        if (ipv6) {
            builder.addAddress("fdfe:dcba:9876::1", 126)
            builder.addRoute("::", 0)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false)
        }

        runCatching { builder.addDisallowedApplication(packageName) }
        var bypassed = 0
        for (pkg in bypassApps) {
            runCatching {
                builder.addDisallowedApplication(pkg)
                bypassed++
            }.onFailure { e ->
                VpnState.log("[EvilCore] Не удалось исключить $pkg: ${e.message}")
            }
        }
        if (bypassed > 0) {
            VpnState.log("[EvilCore] Исключено приложений: $bypassed")
        }

        return builder.establish() ?: throw IllegalStateException(
            AppLang.t("Не удалось создать TUN-интерфейс", "Failed to create TUN interface")
        )
    }

    private fun findConnectionUid(
        network: String?,
        srcIP: String?,
        srcPort: Long,
        destIP: String?,
        destPort: Long
    ): Long {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || srcIP.isNullOrBlank() || destIP.isNullOrBlank()) {
            return -1L
        }
        val proto = when (network?.lowercase()) {
            "tcp" -> OsConstants.IPPROTO_TCP
            "udp" -> OsConstants.IPPROTO_UDP
            else -> return -1L
        }
        val cm = getSystemService(ConnectivityManager::class.java) ?: return -1L
        return runCatching {
            cm.getConnectionOwnerUid(
                proto,
                InetSocketAddress(srcIP, srcPort.toInt()),
                InetSocketAddress(destIP, destPort.toInt())
            ).toLong()
        }.getOrDefault(-1L)
    }

    private fun stopVpn(stopService: Boolean = true) {
        runGeneration.incrementAndGet()
        statsJob?.cancel()
        statsJob = null
        val wasRunning = isRunning.getAndSet(false)
        lastConfig = null

        engineExecutor.execute {
            synchronized(startLock) {
                runCatching { coreController?.stopLoop() }
                runCatching { tunFd?.close() }
                coreController = null
                tunFd = null
            }
        }

        if (wasRunning) {
            VpnState.updateConnection {
                it.copy(
                    connected = false,
                    connecting = false,
                    connectedAtMs = null,
                    upBytesPerSec = 0,
                    downBytesPerSec = 0,
                    sessionUpBytes = 0,
                    sessionDownBytes = 0
                )
            }
            VpnState.log("[EvilCore] VPN отключён.")
            requestTileUpdate()
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        if (stopService) stopSelf()
    }

    private fun requestTileUpdate() {
        runCatching {
            TileService.requestListeningState(
                this,
                ComponentName(this, EvilCoreTileService::class.java)
            )
        }
    }

    override fun onDestroy() {
        stopVpn(stopService = false)
        serviceScope.cancel()
        engineExecutor.shutdownNow()
        super.onDestroy()
    }

    override fun onRevoke() {
        stopVpn(stopService = true)
        super.onRevoke()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun buildNotification(
        text: String,
        serverName: String = "EvilCore",
        connectedAt: Long? = null
    ): Notification {
        ensureNotificationChannel(this)
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, EvilCoreVpnService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val reconnectIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, EvilCoreVpnService::class.java).setAction(ACTION_RECONNECT),
            PendingIntent.FLAG_IMMUTABLE
        )
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("EvilCore · $serverName")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_stat_evilcore)
            .setContentIntent(openIntent)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(
                    null,
                    AppLang.t("Переподключить", "Reconnect"),
                    reconnectIntent
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    null,
                    AppLang.t("Отключить", "Disconnect"),
                    stopIntent
                ).build()
            )
        if (connectedAt != null) {
            builder.setWhen(connectedAt).setUsesChronometer(true).setShowWhen(true)
        } else {
            builder.setShowWhen(false)
        }
        return builder.build()
    }

    private fun startStatsLoop(serverName: String, connectedAt: Long) {
        statsJob?.cancel()
        statsJob = serviceScope.launch {
            var sessionUp = 0L
            var sessionDown = 0L
            var prevAt = System.currentTimeMillis()
            var tick = 0
            while (isActive) {
                delay(1000)
                val raw = runCatching { coreController?.queryAllOutboundTrafficStats() }.getOrNull().orEmpty()
                val (upDelta, downDelta) = parseXrayStats(raw)
                val now = System.currentTimeMillis()
                val elapsed = (now - prevAt).coerceAtLeast(1L)
                prevAt = now
                sessionUp += upDelta
                sessionDown += downDelta
                val upSpeed = ((upDelta * 1000L) / elapsed).coerceAtLeast(0L)
                val downSpeed = ((downDelta * 1000L) / elapsed).coerceAtLeast(0L)
                val totals = TrafficTotals(sessionUp, sessionDown)

                VpnState.updateConnection {
                    it.copy(
                        upBytesPerSec = upSpeed,
                        downBytesPerSec = downSpeed,
                        sessionUpBytes = sessionUp,
                        sessionDownBytes = sessionDown
                    )
                }
                if (tick++ % 2 == 0) {
                    updateTrafficNotification(serverName, connectedAt, totals, upSpeed, downSpeed)
                }
            }
        }
    }

    private fun parseXrayStats(raw: String): Pair<Long, Long> {
        if (raw.isBlank()) return 0L to 0L
        var up = 0L
        var down = 0L
        raw.split(';').forEach { entry ->
            val parts = entry.split(',')
            if (parts.size == 3) {
                val tag = parts[0]
                val dir = parts[1]
                val value = parts[2].toLongOrNull() ?: 0L
                if (tag == "proxy") {
                    if (dir == "uplink") up += value
                    else if (dir == "downlink") down += value
                }
            }
        }
        return up to down
    }

    private fun updateTrafficNotification(
        serverName: String,
        connectedAt: Long,
        totals: TrafficTotals,
        upSpeed: Long,
        downSpeed: Long
    ) {
        val text = buildString {
            append("↓ ")
            append(formatSpeed(downSpeed))
            append(" · ↑ ")
            append(formatSpeed(upSpeed))
            append(AppLang.t(" · сессия ", " · session "))
            append(formatBytes(totals.upload + totals.download))
        }
        runCatching {
            getSystemService(NotificationManager::class.java)?.notify(
                NOTIF_ID,
                buildNotification(text = text, serverName = serverName, connectedAt = connectedAt)
            )
        }
    }
}
