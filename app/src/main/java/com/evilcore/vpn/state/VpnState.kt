package com.evilcore.vpn.state

import com.evilcore.vpn.model.ConnectionState
import com.evilcore.vpn.model.MAX_LOG_LINES
import com.evilcore.vpn.model.ServersState
import com.evilcore.vpn.model.SettingsState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object VpnState {
    private val _connection = MutableStateFlow(ConnectionState())
    val connection = _connection.asStateFlow()

    private val _servers = MutableStateFlow(ServersState())
    val servers = _servers.asStateFlow()

    private val _settings = MutableStateFlow(SettingsState())
    val settings = _settings.asStateFlow()

    private val _logs = MutableStateFlow(listOf("[EvilCore] Клиент готов к работе."))
    val logs = _logs.asStateFlow()

    fun updateConnection(block: (ConnectionState) -> ConnectionState) {
        _connection.update(block)
    }

    fun updateServers(block: (ServersState) -> ServersState) {
        _servers.update(block)
    }

    fun updateSettings(block: (SettingsState) -> SettingsState) {
        _settings.update(block)
    }

    fun clearError() {
        _connection.update { it.copy(error = null) }
    }

    fun setError(message: String?) {
        _connection.update { it.copy(error = message) }
    }

    fun log(line: String) {
        _logs.update { (it + line).takeLast(MAX_LOG_LINES) }
    }

    fun clearLogs() {
        _logs.value = listOf("[EvilCore] Журнал очищен.")
    }
}
