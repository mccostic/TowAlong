package com.towalong.app.designsystem.patterns

import androidx.compose.runtime.Composable
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.TowAlongSlider
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.model.Truck
import kotlin.math.abs
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/** Up to here the steps are fine; past it are only the heavy wreckers, where coarse ones will do. */
private const val FINE_UP_TO_KG = 10_000

/** What the slider stops at. Finer where most trucks are, so that they get most of its length. */
internal val TRUCK_WEIGHTS: List<Int> =
    (Truck.WEIGHT_KG.first..FINE_UP_TO_KG step 100) + (FINE_UP_TO_KG + 1000..Truck.WEIGHT_KG.last step 1000)

/** The stop closest to [weightKg]. */
internal fun stopFor(weightKg: Int): Int = TRUCK_WEIGHTS.indices.minBy { abs(TRUCK_WEIGHTS[it] - weightKg) }

/** The heaviest a truck can carry, slid to. One saved between two stops is shown as it is until moved. */
@Composable
fun TruckWeightChoice(weightKg: Int, enabled: Boolean = true, onChoose: (Int) -> Unit) {
    val words = TRUCK_WEIGHTS.map { stringResource(Res.string.kg, it) }
    TowAlongText(stringResource(Res.string.kg, weightKg), role = TextRole.Title)
    TowAlongSlider(
        stopFor(weightKg),
        { onChoose(TRUCK_WEIGHTS[it]) },
        TRUCK_WEIGHTS.indices,
        stringResource(Res.string.heaviest_vehicle),
        format = { words[it] },
        enabled = enabled,
    )
}
