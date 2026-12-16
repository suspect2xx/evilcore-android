package com.evilcore.vpn.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class AppPalette(
    val bg: Color,
    val panel: Color,
    val surface: Color,
    val border: Color,
    val borderStrong: Color,
    val text: Color,
    val textMuted: Color
)

val DarkPalette = AppPalette(
    bg = Color(0xFF09090B),
    panel = Color(0xFF101012),
    surface = Color(0xFF161619),
    border = Color(0xFF232327),
    borderStrong = Color(0xFF34343A),
    text = Color(0xFFFAFAFA),
    textMuted = Color(0xFF8E8E98)
)

val LightPalette = AppPalette(
    bg = Color(0xFFF2F2F5),
    panel = Color(0xFFFFFFFF),
    surface = Color(0xFFE8E8EC),
    border = Color(0xFFE2E2E7),
    borderStrong = Color(0xFFB9B9C3),
    text = Color(0xFF111114),
    textMuted = Color(0xFF6B6B75)
)

val LocalPalette = staticCompositionLocalOf { DarkPalette }

val AppBg: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.bg
val AppPanel: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.panel
val AppSurface: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.surface
val AppBorder: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.border
val AppBorderStrong: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.borderStrong
val AppText: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.text
val AppTextMuted: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.textMuted
