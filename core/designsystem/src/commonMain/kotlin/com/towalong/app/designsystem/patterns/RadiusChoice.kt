package com.towalong.app.designsystem.patterns

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongScrollingChoices
import com.towalong.app.designsystem.components.TowAlongTextField
import com.towalong.app.designsystem.styles.ButtonSize
import com.towalong.app.designsystem.styles.ButtonVariant
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

private val RADII = listOf(25, 50, 100, 150)

/** Far enough for any run in the province and its neighbours. */
private const val MAX_RADIUS_KM = 1000

/** How far around to be offered jobs: one of the usual distances, or one typed in. */
@Composable
fun RadiusChoice(radiusKm: Int, onChoose: (Int) -> Unit) {
    var typing by remember { mutableStateOf(false) }
    val custom = radiusKm !in RADII
    // Null stands for "Custom", which shows the distance once one is in use.
    TowAlongScrollingChoices(
        RADII + null,
        radiusKm.takeIf { !custom && !typing },
        {
            it?.let { km -> stringResource(Res.string.km, km) }
                ?: if (custom) stringResource(Res.string.custom_km, radiusKm) else stringResource(Res.string.custom)
        },
        { km ->
            typing = km == null
            if (km != null) onChoose(km)
        },
    )
    if (typing) {
        var typed by remember { mutableStateOf(if (custom) radiusKm.toString() else "") }
        val km = typed.toIntOrNull()?.takeIf { it in 1..MAX_RADIUS_KM }
        TowAlongTextField(
            typed,
            { typed = it.take(4) },
            stringResource(Res.string.radius_km),
            helper = stringResource(Res.string.radius_range, MAX_RADIUS_KM),
            keyboardType = KeyboardType.Number,
            digitsOnly = true,
        )
        // Saved on the button, not on each digit typed.
        TowAlongButton(
            stringResource(Res.string.use_radius),
            {
                typing = false
                onChoose(km!!)
            },
            variant = ButtonVariant.Outline,
            size = ButtonSize.Small,
            enabled = km != null,
        )
    }
}
