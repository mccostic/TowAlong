package com.towalong.app.designsystem.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class TowAlongSpacing(
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
)

@Immutable
data class TowAlongShapes(
    val sm: Dp = 6.dp,
    val md: Dp = 10.dp,
    val lg: Dp = 16.dp,
    val full: Dp = 999.dp,
)

@Immutable
data class TowAlongSizes(
    /** Nothing tappable is smaller than this. */
    val touchTarget: Dp = 48.dp,
    val controlSm: Dp = 36.dp,
    val controlMd: Dp = 48.dp,
    val controlLg: Dp = 56.dp,
    /** Keeps a short label a pill rather than a circle. */
    val chipMinWidth: Dp = 72.dp,
    val iconSm: Dp = 16.dp,
    val icon: Dp = 24.dp,
    val iconLg: Dp = 40.dp,
    val avatar: Dp = 40.dp,
    val hairline: Dp = 1.dp,
    /** Reserved on focusable controls at rest, so focus never moves the layout. */
    val focusBorder: Dp = 2.dp,
    val contentMaxWidth: Dp = 560.dp,
    /** A bottom sheet is never shorter than this, however little is in it. */
    val sheetMinHeight: Dp = 280.dp,
)

/** Durations in milliseconds. */
@Immutable
data class TowAlongMotion(
    val fast: Int = 120,
    val medium: Int = 220,
    val slow: Int = 1100,
    /** Moving on a step: long enough to watch the progress fill. */
    val step: Int = 450,
)
