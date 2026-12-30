package com.towalong.app.designsystem.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Colours by meaning, never by hue. Screens use these names, so a rebrand only touches this file. */
@Immutable
data class TowAlongColors(
    val background: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val content: Color,
    val contentMuted: Color,
    /** Decorative lines and card edges. */
    val border: Color,
    /** Edges of things you can operate; needs 3:1 against the background. */
    val borderStrong: Color,
    val focus: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryMuted: Color,
    val onPrimaryMuted: Color,
    val danger: Color,
    val onDanger: Color,
    val dangerMuted: Color,
    val success: Color,
    val successMuted: Color,
    val warning: Color,
    val warningMuted: Color,
    val info: Color,
    val infoMuted: Color,
    val scrim: Color,
    /** The road drawn on a map: brighter than [primary], to stand out from the streets under it. */
    val route: Color = Color(0xFFFF5A00),
)

val LightColors = TowAlongColors(
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFF4F4F5),
    content = Color(0xFF18181B),
    contentMuted = Color(0xFF5F5F68),
    border = Color(0xFFE4E4E7),
    borderStrong = Color(0xFF85858F),
    focus = Color(0xFF1D4ED8),
    primary = Color(0xFF9A4600),
    onPrimary = Color(0xFFFFFFFF),
    primaryMuted = Color(0xFFFFE7D6),
    onPrimaryMuted = Color(0xFF5A2800),
    danger = Color(0xFFB91C1C),
    onDanger = Color(0xFFFFFFFF),
    dangerMuted = Color(0xFFFEE2E2),
    success = Color(0xFF146C34),
    successMuted = Color(0xFFDCFCE7),
    warning = Color(0xFF854D0E),
    warningMuted = Color(0xFFFEF3C7),
    info = Color(0xFF1D4ED8),
    infoMuted = Color(0xFFDBEAFE),
    scrim = Color(0x99000000),
)

val DarkColors = TowAlongColors(
    background = Color(0xFF0F0F11),
    surface = Color(0xFF18181B),
    surfaceMuted = Color(0xFF27272A),
    content = Color(0xFFF4F4F5),
    contentMuted = Color(0xFFB4B4BD),
    border = Color(0xFF303036),
    borderStrong = Color(0xFF75757F),
    focus = Color(0xFF93C5FD),
    primary = Color(0xFFFFB688),
    onPrimary = Color(0xFF4A1F00),
    primaryMuted = Color(0xFF5C2A07),
    onPrimaryMuted = Color(0xFFFFDBC7),
    danger = Color(0xFFFCA5A5),
    onDanger = Color(0xFF450A0A),
    dangerMuted = Color(0xFF4C1414),
    success = Color(0xFF86EFAC),
    successMuted = Color(0xFF12361F),
    warning = Color(0xFFFCD34D),
    warningMuted = Color(0xFF3D2E0A),
    info = Color(0xFF93C5FD),
    infoMuted = Color(0xFF172A4D),
    scrim = Color(0xB3000000),
)
