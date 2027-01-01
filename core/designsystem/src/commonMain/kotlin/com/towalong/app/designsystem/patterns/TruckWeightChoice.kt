package com.towalong.app.designsystem.patterns

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import com.towalong.app.designsystem.components.TowAlongSlider
import com.towalong.app.designsystem.components.TowAlongTextField
import com.towalong.app.model.Truck
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/** As far as sliding goes, which takes in all but the heavy wreckers; more can be typed. */
private const val SLIDER_KG = 10_000
private const val STEP_KG = 100

/** The heaviest a truck can carry, slid to or typed. A weight that can't be right is passed on as 0, which isn't sent. */
@Composable
fun TruckWeightChoice(weightKg: Int, onChoose: (Int) -> Unit) {
    var typed by remember { mutableStateOf("") }
    fun weightOf(text: String) = text.toIntOrNull()?.takeIf { it in Truck.WEIGHT_KG } ?: 0
    // A weight slid to, or one that has just arrived, replaces what was typed.
    if (weightKg != 0 && weightOf(typed) != weightKg) typed = weightKg.toString()
    TowAlongSlider(
        weightKg,
        {
            typed = it.toString()
            onChoose(it)
        },
        Truck.WEIGHT_KG.first..SLIDER_KG,
        stringResource(Res.string.heaviest_vehicle),
        step = STEP_KG,
    )
    TowAlongTextField(
        typed,
        {
            typed = it.take(5)
            onChoose(weightOf(typed))
        },
        stringResource(Res.string.heaviest_kg),
        helper = stringResource(Res.string.from_to_kg, Truck.WEIGHT_KG.first, Truck.WEIGHT_KG.last),
        keyboardType = KeyboardType.Number,
        digitsOnly = true,
    )
}
