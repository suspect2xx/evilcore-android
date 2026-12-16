package com.evilcore.vpn.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object AppLang {
    var code by mutableStateOf("ru")

    fun isEnglish(): Boolean = code == "en"

    fun t(ru: String, en: String): String = if (isEnglish()) en else ru

    fun format(ru: String, en: String, vararg args: Any?): String =
        if (isEnglish()) en.format(*args) else ru.format(*args)
}
