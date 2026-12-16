package com.evilcore.vpn

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import com.evilcore.vpn.data.SettingsRepository
import com.evilcore.vpn.data.SubscriptionManager
import com.evilcore.vpn.data.UrlImport
import com.evilcore.vpn.model.VpnServer
import com.evilcore.vpn.service.EvilCoreVpnService
import com.evilcore.vpn.state.VpnState
import com.evilcore.vpn.ui.AppLang
import com.evilcore.vpn.ui.EvilCoreApp
import com.evilcore.vpn.ui.MainViewModel
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.runBlocking
import java.util.concurrent.atomic.AtomicInteger

class MainActivity : ComponentActivity() {

    private val repo by lazy { SettingsRepository(this) }
    private val viewModel: MainViewModel by viewModels()

    private var pendingConnectServer: VpnServer? = null
    private val connectLock = Any()
    private val connectGeneration = AtomicInteger(0)
    private var tunnelRequested = false

    private val vpnPermLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            pendingConnectServer?.let { startVpnService(it) }
        }
        pendingConnectServer = null
    }

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    private val scanLauncher = registerForActivityResult(ScanContract()) { result ->
        result.contents?.let { applyImportedUrl(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val savedUrl = repo.loadIntoState()
        EvilCoreVpnService.ensureNotificationChannel(this)

        val incoming = extractIncoming(intent)
        if (incoming != null) {
            repo.saveSubUrl(incoming)
            VpnState.updateServers { it.copy(subUrl = incoming, reloadToken = it.reloadToken + 1) }
            VpnState.clearError()
            VpnState.log("[EvilCore] Получена ссылка подписки из внешнего приложения.")
        }

        val initialUrl = incoming ?: savedUrl

        setContent {
            EvilCoreApp(
                initialUrl = initialUrl,
                viewModel = viewModel,
                onConnect = { srv -> connectWithPermission(srv) },
                onDisconnect = { stopVpnService() },
                onScanQr = { launchQrScanner() }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        extractIncoming(intent)?.let { url ->
            repo.saveSubUrl(url)
            VpnState.updateServers { it.copy(subUrl = url, reloadToken = it.reloadToken + 1) }
            VpnState.clearError()
            VpnState.log("[EvilCore] Получена ссылка подписки из внешнего приложения.")
        }
    }

    private fun extractDeepLink(intent: Intent?): String? {
        val data = intent?.data ?: return null
        if (data.scheme != "evilcore") return null
        val q = data.getQueryParameter("url")
        if (!q.isNullOrBlank() && q.startsWith("http")) return q.trim()
        val full = data.toString()
        val prefix = "evilcore://add/"
        if (full.startsWith(prefix, ignoreCase = true)) {
            val tail = full.substring(prefix.length).trim()
            if (tail.startsWith("http")) return tail
        }
        val rawPath = data.path?.trimStart('/') ?: return null
        return rawPath.takeIf { it.startsWith("http") }
    }

    private fun extractIncoming(intent: Intent?): String? {
        if (intent == null) return null
        extractDeepLink(intent)?.let { return it }
        val raw = when (intent.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_VIEW -> intent.dataString
            else -> null
        }
        return UrlImport.extract(raw)
    }

    private fun applyImportedUrl(raw: String) {
        val url = UrlImport.extract(raw) ?: return
        repo.saveSubUrl(url)
        VpnState.updateServers { it.copy(subUrl = url, reloadToken = it.reloadToken + 1) }
        VpnState.clearError()
        VpnState.log("[EvilCore] Импортирована ссылка подписки.")
    }

    private fun launchQrScanner() {
        val options = ScanOptions().apply {
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setPrompt(AppLang.t("Наведите камеру на QR-код", "Point the camera at the QR code"))
            setBeepEnabled(false)
            setOrientationLocked(false)
        }
        scanLauncher.launch(options)
    }

    private fun connectWithPermission(srv: VpnServer) {
        val prep = VpnService.prepare(this)
        if (prep != null) {
            pendingConnectServer = srv
            vpnPermLauncher.launch(prep)
        } else {
            startVpnService(srv)
        }
    }

    private fun startVpnService(srv: VpnServer) {
        val generation = connectGeneration.incrementAndGet()
        VpnState.updateConnection {
            it.copy(
                connecting = true,
                checking = true,
                error = null,
                upBytesPerSec = 0,
                downBytesPerSec = 0,
                sessionUpBytes = 0,
                sessionDownBytes = 0
            )
        }
        viewModel.selectServer(srv)
        Thread {
            try {
                val diag = runBlocking { SubscriptionManager.diagnoseServer(srv) }
                if (generation != connectGeneration.get()) return@Thread
                diag.onSuccess { msg ->
                    VpnState.log("[EvilCore] $msg")
                    val settings = VpnState.settings.value
                    val cfg = try {
                        SubscriptionManager.buildXrayConfig(
                            srv,
                            SubscriptionManager.VpnConfigOptions(
                                bypassEnabled = settings.bypassEnabled,
                                bypassList = settings.bypassList,
                                dnsServer = settings.dnsServer,
                                ipv6Enabled = settings.ipv6Enabled
                            )
                        )
                    } catch (t: Throwable) {
                        if (generation != connectGeneration.get()) return@Thread
                        VpnState.updateConnection { it.copy(error = t.message, connecting = false, checking = false) }
                        return@Thread
                    }
                    val intent = Intent(this, EvilCoreVpnService::class.java).apply {
                        action = EvilCoreVpnService.ACTION_START
                        putExtra(EvilCoreVpnService.EXTRA_CONFIG, cfg)
                        putExtra(EvilCoreVpnService.EXTRA_SERVER_NAME, srv.name)
                        putExtra(
                            EvilCoreVpnService.EXTRA_BYPASS_APPS,
                            if (settings.bypassEnabled) settings.bypassApps else ""
                        )
                        putExtra(EvilCoreVpnService.EXTRA_DNS, settings.dnsServer)
                        putExtra(EvilCoreVpnService.EXTRA_IPV6, settings.ipv6Enabled)
                    }
                    synchronized(connectLock) {
                        if (generation != connectGeneration.get()) return@Thread
                        VpnState.updateConnection { it.copy(checking = false) }
                        tunnelRequested = true
                        ContextCompat.startForegroundService(this, intent)
                    }
                }.onFailure { e ->
                    if (generation != connectGeneration.get()) return@Thread
                    val msg = e.message ?: AppLang.t("Проверка ноды не прошла", "Node check failed")
                    VpnState.log("[EvilCore] $msg")
                    VpnState.updateConnection { it.copy(error = msg, connecting = false, checking = false) }
                }
            } catch (t: Throwable) {
                if (generation != connectGeneration.get()) return@Thread
                val msg = t.message ?: AppLang.t("Ошибка подключения", "Connection error")
                VpnState.log("[EvilCore] $msg")
                VpnState.updateConnection { it.copy(error = msg, connecting = false, checking = false) }
            }
        }.start()
    }

    private fun stopVpnService() {
        val stopIntent = Intent(this, EvilCoreVpnService::class.java).apply {
            action = EvilCoreVpnService.ACTION_STOP
        }
        synchronized(connectLock) {
            connectGeneration.incrementAndGet()
            val conn = VpnState.connection.value
            val hasTunnel = tunnelRequested || conn.connected || conn.connecting
            tunnelRequested = false
            VpnState.updateConnection { it.copy(connecting = false, checking = false) }
            if (hasTunnel) runCatching { startService(stopIntent) }
        }
    }
}
