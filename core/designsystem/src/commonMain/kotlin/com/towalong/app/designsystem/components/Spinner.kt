package com.towalong.app.designsystem.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import com.towalong.app.designsystem.theme.LocalContentColor
import com.towalong.app.designsystem.theme.TowAlong

@Composable
fun TowAlongSpinner(modifier: Modifier = Modifier, size: Dp = TowAlong.sizes.icon, color: Color = LocalContentColor.current) {
    val angle by rememberInfiniteTransition().animateFloat(
        0f,
        360f,
        infiniteRepeatable(tween(TowAlong.motion.slow, easing = LinearEasing)),
    )
    Canvas(modifier.size(size).progressSemantics()) {
        val width = this.size.minDimension / 10
        drawArc(color, angle, 270f, useCenter = false, style = Stroke(width, cap = StrokeCap.Round))
    }
}
