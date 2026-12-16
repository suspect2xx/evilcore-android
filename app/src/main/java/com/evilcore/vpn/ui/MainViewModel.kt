package com.evilcore.vpn.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.evilcore.vpn.data.SettingsRepository
import com.evilcore.vpn.data.SubscriptionManager
import com.evilcore.vpn.data.UrlImport
import com.evilcore.vpn.model.VpnServer
import com.evilcore.vpn.state.VpnState
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = SettingsRepository(application)

    var loadingSub by mutableStateOf(false)
        private set

    fun fetchSubscription(rawUrl: String, onLoaded: () -> Unit = {}) {
        val clean = UrlImport.extract(rawUrl) ?: rawUrl.trim()
        if (clean.isBlank()) {
            VpnState.setError(AppLang.t("Введите ссылку подписки.", "Enter a subscription URL."))
            return
        }
        viewModelScope.launch {
            loadingSub = true
            VpnState.clearError()
            try {
                val res = SubscriptionManager.fetch(clean)
                repo.saveSubUrl(clean)
                val now = System.currentTimeMillis()
                repo.saveSubUpdatedAt(now)
                val selectedId = VpnState.servers.value.selectedServer?.id
                val selected = res.servers.firstOrNull { it.id == selectedId } ?: res.servers.firstOrNull()
                VpnState.updateServers {
                    it.copy(
                        subUrl = clean,
                        servers = res.servers,
                        selectedServer = selected,
                        userInfo = res.userInfo,
                        subUpdatedAtMs = now
                    )
                }
                repo.cacheServers(res.servers, res.userInfo)
                selected?.let { repo.saveSelectedServer(it.id) }
                VpnState.log("[EvilCore] Загружена подписка: ${res.servers.size} узл.")
                onLoaded()
                pingAll(res.servers)
            } catch (t: Throwable) {
                VpnState.setError(t.message ?: AppLang.t("Ошибка загрузки", "Load error"))
            } finally {
                loadingSub = false
            }
        }
    }

    fun pingAll(servers: List<VpnServer> = VpnState.servers.value.servers) {
        if (servers.isEmpty() || VpnState.servers.value.pinging) return
        viewModelScope.launch {
            VpnState.updateServers { it.copy(pinging = true) }
            val sem = Semaphore(8)
            val results = servers.map { s -> async { sem.withPermit { s to probeServer(s) } } }.awaitAll()
            val map = results.mapNotNull { (s, st) -> st?.let { s.id to it } }.toMap()
            VpnState.updateServers { it.copy(pings = it.pings + map, pinging = false) }
        }
    }

    fun autoBest(onBestSelected: (VpnServer) -> Unit) {
        val servers = VpnState.servers.value.servers
        if (servers.isEmpty() || VpnState.servers.value.pinging) return
        viewModelScope.launch {
            VpnState.updateServers { it.copy(pinging = true) }
            val sem = Semaphore(8)
            val results = servers.map { s -> async { sem.withPermit { s to probeServer(s) } } }.awaitAll()
            val map = results.mapNotNull { (s, st) -> st?.let { s.id to it } }.toMap()
            val best = results
                .mapNotNull { (s, st) -> st?.takeIf { it.lossPercent < 100 }?.let { s to it.latencyMs } }
                .minByOrNull { it.second }?.first
            VpnState.updateServers {
                it.copy(
                    pings = it.pings + map,
                    pinging = false,
                    selectedServer = best ?: it.selectedServer
                )
            }
            if (best != null) {
                repo.saveSelectedServer(best.id)
                onBestSelected(best)
            }
        }
    }

    fun selectServer(srv: VpnServer) {
        VpnState.updateServers { it.copy(selectedServer = srv) }
        repo.saveSelectedServer(srv.id)
    }

    fun setHideSubUrl(hidden: Boolean) {
        repo.saveHideSubUrl(hidden)
        VpnState.updateServers { it.copy(hideSubUrl = hidden) }
    }

    fun setBypassEnabled(enabled: Boolean) {
        repo.saveBypassEnabled(enabled)
        VpnState.updateSettings { it.copy(bypassEnabled = enabled) }
    }

    fun setBypassList(value: String) {
        repo.saveBypassList(value)
        VpnState.updateSettings { it.copy(bypassList = value) }
    }

    fun setBypassApps(value: String) {
        repo.saveBypassApps(value)
        VpnState.updateSettings { it.copy(bypassApps = value) }
    }

    fun setDnsServer(value: String) {
        repo.saveDns(value)
        VpnState.updateSettings { it.copy(dnsServer = value) }
    }

    fun setIpv6Enabled(enabled: Boolean) {
        repo.saveIpv6(enabled)
        VpnState.updateSettings { it.copy(ipv6Enabled = enabled) }
    }

    fun setDarkTheme(enabled: Boolean) {
        repo.saveDarkTheme(enabled)
        VpnState.updateSettings { it.copy(darkTheme = enabled) }
    }

    fun setLanguage(code: String) {
        AppLang.code = code
        repo.saveLang(code)
        VpnState.updateSettings { it.copy(lang = code) }
    }

    fun setPerformanceMode(enabled: Boolean) {
        repo.savePerfMode(enabled)
        VpnState.updateSettings { it.copy(performanceMode = enabled) }
    }

    fun clearLogs() = VpnState.clearLogs()
}
