package com.towalong.app.maps

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongFullScreen
import com.towalong.app.designsystem.components.TowAlongIcon
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongListItem
import com.towalong.app.designsystem.components.TowAlongRadioGroup
import com.towalong.app.designsystem.components.TowAlongSlider
import com.towalong.app.designsystem.components.TowAlongTextField
import com.towalong.app.designsystem.components.TowAlongTopBar
import com.towalong.app.designsystem.styles.ButtonSize
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.model.Place
import com.towalong.app.model.ProviderDetails
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/** What a company starts with. */
private val SUGGESTED_KM = ProviderDetails.DEFAULT_RADIUS_KM

/** As far as sliding goes; further can be typed. */
private const val SLIDER_KM = 400
private const val MAX_RADIUS_KM = 1000

/** How far around [at] jobs are taken from. Pressing it opens the map to change that. */
@Composable
fun JobRadius(at: Place, radiusKm: Int, onChoose: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    TowAlongListItem(
        stringResource(Res.string.job_radius),
        supporting = stringResource(Res.string.km, radiusKm),
        onClick = { open = true },
        trailing = { TowAlongIcon(TowAlongIcons.ChevronRight, null) },
    )
    if (open) {
        RadiusScreen(at, radiusKm, { open = false }) {
            open = false
            onChoose(it)
        }
    }
}

/** The area on a map, over the choice of the suggested distance or one's own. Nothing changes until applied. */
@Composable
private fun RadiusScreen(at: Place, radiusKm: Int, onDismiss: () -> Unit, onApply: (Int) -> Unit) {
    var custom by remember { mutableStateOf(radiusKm != SUGGESTED_KM) }
    var typed by remember { mutableStateOf(radiusKm.toString()) }
    val own = typed.toIntOrNull()?.takeIf { it in 1..MAX_RADIUS_KM }
    val chosen = if (custom) own else SUGGESTED_KM
    // While what is typed makes no distance, the map keeps the last one.
    var shown by remember { mutableStateOf(radiusKm) }
    if (chosen != null) shown = chosen

    val title = stringResource(Res.string.job_radius)
    TowAlongFullScreen(title, onDismiss) {
        TowAlongTopBar(title, onBack = onDismiss)
        RadiusMap(at.location, shown, Modifier.weight(1f).fillMaxWidth())
        // Scrolls where the screen is short or the keyboard is up.
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                .padding(horizontal = TowAlong.spacing.lg, vertical = TowAlong.spacing.sm),
        ) {
            TowAlongRadioGroup(
                listOf(false, true),
                custom,
                {
                    if (it) {
                        stringResource(Res.string.custom_radius)
                    } else {
                        stringResource(Res.string.suggested_radius, SUGGESTED_KM)
                    }
                },
                { custom = it },
            )
            if (custom) {
                TowAlongSlider(own ?: shown, { typed = it.toString() }, 1..SLIDER_KM, title)
                TowAlongTextField(
                    typed,
                    { typed = it.take(4) },
                    stringResource(Res.string.radius_km),
                    helper = stringResource(Res.string.radius_range, MAX_RADIUS_KM),
                    keyboardType = KeyboardType.Number,
                    digitsOnly = true,
                )
            }
        }
        TowAlongButton(
            stringResource(Res.string.apply),
            { onApply(chosen!!) },
            Modifier.fillMaxWidth().padding(TowAlong.spacing.lg),
            size = ButtonSize.Large,
            enabled = chosen != null,
        )
    }
}
