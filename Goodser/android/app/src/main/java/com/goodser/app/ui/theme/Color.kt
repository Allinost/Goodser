package com.goodser.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val Primary = Color(0xFF1890FF)
val PrimaryDark = Color(0xFF096DD9)
val Error = Color(0xFFFF4D4F)
val Success = Color(0xFF52C41A)
val Warning = Color(0xFFFA8C16)
val OnPrimary = Color(0xFFFFFFFF)

/** 应用内的语义色板，深色模式下整体替换，避免各页面直接写死浅色。 */
data class GoodserPalette(
    val primaryLight: Color,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val onBackground: Color,
    val onSurface: Color,
    val textSecondary: Color,
    val divider: Color,
    val outline: Color,
    val outlineVariant: Color,
    val tagBlueBg: Color,
    val tagBlueText: Color,
    val tagOrangeBg: Color,
    val tagOrangeText: Color,
    val tagGreenBg: Color,
    val tagGreenText: Color,
    val tagRedBg: Color,
    val tagRedText: Color,
    val tagGrayBg: Color,
    val tagGrayText: Color
)

val LightPalette = GoodserPalette(
    primaryLight = Color(0xFFE6F7FF),
    background = Color(0xFFF5F5F5),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF0F0F0),
    onBackground = Color(0xFF333333),
    onSurface = Color(0xFF333333),
    textSecondary = Color(0xFF999999),
    divider = Color(0xFFF0F0F0),
    outline = Color(0xFFD9D9D9),
    outlineVariant = Color(0xFFECECEC),
    tagBlueBg = Color(0xFFE6F7FF),
    tagBlueText = Color(0xFF1890FF),
    tagOrangeBg = Color(0xFFFFF7E6),
    tagOrangeText = Color(0xFFFA8C16),
    tagGreenBg = Color(0xFFF6FFED),
    tagGreenText = Color(0xFF52C41A),
    tagRedBg = Color(0xFFFFF2F0),
    tagRedText = Color(0xFFFF4D4F),
    tagGrayBg = Color(0xFFF5F5F5),
    tagGrayText = Color(0xFF999999)
)

val DarkPalette = GoodserPalette(
    primaryLight = Color(0xFF17324A),
    background = Color(0xFF0F1115),
    surface = Color(0xFF1A1D23),
    surfaceVariant = Color(0xFF24272E),
    onBackground = Color(0xFFE6E8EC),
    onSurface = Color(0xFFE6E8EC),
    textSecondary = Color(0xFF9AA0A6),
    divider = Color(0xFF2A2E35),
    outline = Color(0xFF3A3F47),
    outlineVariant = Color(0xFF2A2E35),
    tagBlueBg = Color(0xFF102A43),
    tagBlueText = Color(0xFF69B1FF),
    tagOrangeBg = Color(0xFF3A2A12),
    tagOrangeText = Color(0xFFFFB347),
    tagGreenBg = Color(0xFF14301A),
    tagGreenText = Color(0xFF73D13D),
    tagRedBg = Color(0xFF3A1717),
    tagRedText = Color(0xFFFF7875),
    tagGrayBg = Color(0xFF24272E),
    tagGrayText = Color(0xFF9AA0A6)
)

val LocalGoodserPalette = staticCompositionLocalOf { LightPalette }

private val palette: GoodserPalette
    @Composable @ReadOnlyComposable get() = LocalGoodserPalette.current

val PrimaryLight: Color
    @Composable @ReadOnlyComposable get() = palette.primaryLight

val Background: Color
    @Composable @ReadOnlyComposable get() = palette.background

val Surface: Color
    @Composable @ReadOnlyComposable get() = palette.surface

val SurfaceVariant: Color
    @Composable @ReadOnlyComposable get() = palette.surfaceVariant

val OnBackground: Color
    @Composable @ReadOnlyComposable get() = palette.onBackground

val OnSurface: Color
    @Composable @ReadOnlyComposable get() = palette.onSurface

val TextPrimary: Color
    @Composable @ReadOnlyComposable get() = palette.onBackground

val TextSecondary: Color
    @Composable @ReadOnlyComposable get() = palette.textSecondary

val SurfaceColor: Color
    @Composable @ReadOnlyComposable get() = palette.surface

val Divider: Color
    @Composable @ReadOnlyComposable get() = palette.divider

val Outline: Color
    @Composable @ReadOnlyComposable get() = palette.outline

val OutlineVariant: Color
    @Composable @ReadOnlyComposable get() = palette.outlineVariant

val TagBlueBg: Color
    @Composable @ReadOnlyComposable get() = palette.tagBlueBg

val TagBlueText: Color
    @Composable @ReadOnlyComposable get() = palette.tagBlueText

val TagOrangeBg: Color
    @Composable @ReadOnlyComposable get() = palette.tagOrangeBg

val TagOrangeText: Color
    @Composable @ReadOnlyComposable get() = palette.tagOrangeText

val TagGreenBg: Color
    @Composable @ReadOnlyComposable get() = palette.tagGreenBg

val TagGreenText: Color
    @Composable @ReadOnlyComposable get() = palette.tagGreenText

val TagRedBg: Color
    @Composable @ReadOnlyComposable get() = palette.tagRedBg

val TagRedText: Color
    @Composable @ReadOnlyComposable get() = palette.tagRedText

val TagGrayBg: Color
    @Composable @ReadOnlyComposable get() = palette.tagGrayBg

val TagGrayText: Color
    @Composable @ReadOnlyComposable get() = palette.tagGrayText
