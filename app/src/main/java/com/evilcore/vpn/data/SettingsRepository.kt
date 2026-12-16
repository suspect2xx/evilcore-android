package com.evilcore.vpn.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import com.evilcore.vpn.model.DEFAULT_BYPASS_LIST
import com.evilcore.vpn.model.SubUserInfo
import com.evilcore.vpn.model.VpnServer
import com.evilcore.vpn.state.VpnState
import com.evilcore.vpn.ui.AppLang

class SettingsRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("evilcore_prefs", Context.MODE_PRIVATE)

    private val securePrefs: SharedPreferences? by lazy {
        runCatching {
            val masterKey = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
            EncryptedSharedPreferences.create(
                "evilcore_secure_prefs",
                masterKey,
                appContext,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrNull()
    }

    fun loadIntoState(): String {
        val migratedUrl = prefs.getString("sub_url", "") ?: ""
        val secureUrl = runCatching { securePrefs?.getString("sub_url", null) }.getOrNull()
        val savedUrl = when {
            !secureUrl.isNullOrBlank() -> secureUrl
            migratedUrl.isNotBlank() -> {
                saveSubUrl(migratedUrl)
                migratedUrl
            }
            else -> ""
        }

        val savedLang = prefs.getString("lang", "ru") ?: "ru"
        val cachedServers = SubscriptionCache.decodeServers(prefs.getString("cached_servers", null))
        val cachedUserInfo = SubscriptionCache.decodeUserInfo(prefs.getString("cached_userinfo", null))
        val cachedSelectedId = prefs.getString("selected_server_id", null)
        val savedUpdatedAt = prefs.getLong("sub_updated_at", 0L).takeIf { it > 0L }

        AppLang.code = savedLang

        VpnState.updateSettings {
            it.copy(
                bypassEnabled = prefs.getBoolean("bypass_ru", true),
                bypassList = prefs.getString("bypass_list", DEFAULT_BYPASS_LIST) ?: DEFAULT_BYPASS_LIST,
                bypassApps = prefs.getString("bypass_apps", "") ?: "",
                dnsServer = prefs.getString("dns_server", "1.1.1.1") ?: "1.1.1.1",
                ipv6Enabled = prefs.getBoolean("ipv6_enabled", true),
                darkTheme = prefs.getBoolean("dark_theme", true),
                lang = savedLang,
                performanceMode = prefs.getBoolean("perf_mode", true)
            )
        }
        VpnState.updateServers {
            it.copy(
                subUrl = savedUrl,
                hideSubUrl = prefs.getBoolean("hide_sub_url", false),
                servers = cachedServers,
                selectedServer = cachedServers.firstOrNull { s -> s.id == cachedSelectedId }
                    ?: cachedServers.firstOrNull(),
                userInfo = cachedUserInfo,
                subUpdatedAtMs = savedUpdatedAt
            )
        }
        return savedUrl
    }

    fun saveSubUrl(url: String) {
        val sp = securePrefs
        if (sp != null) {
            runCatching {
                sp.edit().putString("sub_url", url).apply()
                prefs.edit().remove("sub_url").apply()
            }.onFailure {
                prefs.edit().putString("sub_url", url).apply()
            }
        } else {
            prefs.edit().putString("sub_url", url).apply()
        }
    }

    fun saveDarkTheme(enabled: Boolean) = prefs.edit().putBoolean("dark_theme", enabled).apply()
    fun saveLang(code: String) = prefs.edit().putString("lang", code).apply()
    fun savePerfMode(enabled: Boolean) = prefs.edit().putBoolean("perf_mode", enabled).apply()
    fun saveHideSubUrl(hidden: Boolean) = prefs.edit().putBoolean("hide_sub_url", hidden).apply()
    fun saveBypassEnabled(enabled: Boolean) = prefs.edit().putBoolean("bypass_ru", enabled).apply()
    fun saveBypassList(value: String) = prefs.edit().putString("bypass_list", value).apply()
    fun saveBypassApps(value: String) = prefs.edit().putString("bypass_apps", value).apply()
    fun saveDns(value: String) = prefs.edit().putString("dns_server", value).apply()
    fun saveIpv6(enabled: Boolean) = prefs.edit().putBoolean("ipv6_enabled", enabled).apply()
    fun saveSubUpdatedAt(ms: Long) = prefs.edit().putLong("sub_updated_at", ms).apply()
    fun saveSelectedServer(id: String) = prefs.edit().putString("selected_server_id", id).apply()

    fun cacheServers(servers: List<VpnServer>, userInfo: SubUserInfo?) {
        prefs.edit()
            .putString("cached_servers", SubscriptionCache.encodeServers(servers))
            .putString("cached_userinfo", SubscriptionCache.encodeUserInfo(userInfo))
            .apply()
    }
}
