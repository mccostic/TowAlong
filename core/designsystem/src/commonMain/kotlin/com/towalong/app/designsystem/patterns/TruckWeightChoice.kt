package com.towalong.app.designsystem.patterns

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import com.towalong.app.designsystem.components.TowAlongScrollingChoices
import com.towalong.app.designsystem.components.TowAlongTextField
import com.towalong.app.model.Truck
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

private val WEIGHTS = listOf(2000, 3500, 5000, 8000)

/** One of the usual limits, or one typed in. A weight that can't be right is passed on as 0, which isn't sent. */
@Composable
fun TruckWeightChoice(weightKg: Int, onChoose: (Int) -> Unit) {
    var custom by remember { mutableStateOf(weightKg !in WEIGHTS) }
    var typed by remember { mutableStateOf(if (custom && weightKg > 0) weightKg.toString() else "") }
    fun weightOf(text: String) = text.toIntOrNull()?.takeIf { it in Truck.WEIGHT_KG } ?: 0
    // Null stands for "Custom".
    TowAlongScrollingChoices(
        WEIGHTS + null,
        weightKg.takeUnless { custom },
        { it?.let { weight -> stringResource(Res.string.kg, weight) } ?: stringResource(Res.string.custom) },
        { weight ->
            custom = weight == null
            onChoose(weight ?: weightOf(typed))
        },
    )
    if (custom) {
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
}
