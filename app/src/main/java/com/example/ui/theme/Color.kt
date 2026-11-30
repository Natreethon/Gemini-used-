package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Obsidian Telemetry Dark Palette
val ObsidianBg = Color(0xFF070C17)
val ObsidianSurface = Color(0xFF0E1626)
val ObsidianSurfaceElevated = Color(0xFF152138)
val ObsidianSurfaceHighest = Color(0xFF1E2D4A)
val ObsidianOutline = Color(0xFF283A5C)
val ObsidianOutlineSubtle = Color(0xFF1B2942)

val PulseCyan = Color(0xFF38BDF8)
val PulseCyanDark = Color(0xFF0284C7)
val PulseCyanContainer = Color(0xFF0C2D48)

val PulseIndigo = Color(0xFF818CF8)
val PulseIndigoDark = Color(0xFF4F46E5)
val PulseIndigoContainer = Color(0xFF1E2252)

val PulseEmerald = Color(0xFF34D399)
val PulseEmeraldContainer = Color(0xFF0D3327)

val PulseAmber = Color(0xFFFBBF24)
val PulseAmberContainer = Color(0xFF3D2B07)

val PulseRose = Color(0xFFFB7185)
val PulseRoseContainer = Color(0xFF421220)

val TextPrimaryDark = Color(0xFFF8FAFC)
val TextSecondaryDark = Color(0xFF94A3B8)

// Crisp Alabaster Light Palette
val AlabasterBg = Color(0xFFF4F7FC)
val AlabasterSurface = Color(0xFFFFFFFF)
val AlabasterSurfaceElevated = Color(0xFFEAF0FA)
val AlabasterOutline = Color(0xFFCBD5E1)
val TextPrimaryLight = Color(0xFF0F172A)
val TextSecondaryLight = Color(0xFF475569)

fun accountAccentColor(key: String): Color = when (key) {
    "cyan" -> PulseCyan
    "indigo" -> PulseIndigo
    "emerald" -> PulseEmerald
    "amber" -> PulseAmber
    "rose" -> PulseRose
    else -> PulseCyan
}
