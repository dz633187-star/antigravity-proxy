package com.antigravity.proxy.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class GlassPalette(
    val isDark: Boolean,
    val bgTop: Color,
    val bgBottom: Color,
    val orbCyan: Color,
    val orbBlue: Color,
    val orbViolet: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassElevated: Color,
    val glassHighlight: Color,
    val glassBorderLow: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val accentSecondary: Color,
    val ok: Color,
    val warn: Color,
    val err: Color
)

val DarkGlassPalette = GlassPalette(
    isDark = true,
    bgTop = Color(0xFF060A14),
    bgBottom = Color(0xFF0C1426),
    orbCyan = Color(0xFF14B8A6),
    orbBlue = Color(0xFF2563EB),
    orbViolet = Color(0xFF6366F1),
    glassFillTop = Color(0x24FFFFFF),
    glassFillBottom = Color(0x0DFFFFFF),
    glassElevated = Color(0x2EFFFFFF),
    glassHighlight = Color(0x52FFFFFF),
    glassBorderLow = Color(0x14FFFFFF),
    ink = Color(0xFFF8FAFC),
    muted = Color(0xFF94A3B8),
    accent = Color(0xFF2DD4BF),
    accentSecondary = Color(0xFF38BDF8),
    ok = Color(0xFF34D399),
    warn = Color(0xFFFBBF24),
    err = Color(0xFFF87171)
)

val LightGlassPalette = GlassPalette(
    isDark = false,
    bgTop = Color(0xFFEAF1FA),
    bgBottom = Color(0xFFDCE8F7),
    orbCyan = Color(0xFF2DD4BF),
    orbBlue = Color(0xFF60A5FA),
    orbViolet = Color(0xFFA78BFA),
    glassFillTop = Color(0xB8FFFFFF),
    glassFillBottom = Color(0x73FFFFFF),
    glassElevated = Color(0xCCFFFFFF),
    glassHighlight = Color(0xFFFFFFFF),
    glassBorderLow = Color(0x45FFFFFF),
    ink = Color(0xFF0F172A),
    muted = Color(0xFF475569),
    accent = Color(0xFF0D9488),
    accentSecondary = Color(0xFF0284C7),
    ok = Color(0xFF10B981),
    warn = Color(0xFFD97706),
    err = Color(0xFFEF4444)
)

val LocalGlassPalette = staticCompositionLocalOf { DarkGlassPalette }
