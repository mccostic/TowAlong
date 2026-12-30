package com.towalong.app.feature.settings

import com.towalong.app.designsystem.components.TowAlongSwitch
import com.towalong.app.designsystem.patterns.TruckWeightChoice
import com.towalong.app.model.TruckType
import com.towalong.app.model.Truck
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import com.towalong.app.maps.PlaceField
import com.towalong.app.designsystem.components.TowAlongScrollingChoices
import com.towalong.app.designsystem.components.TowAlongBanner
import com.towalong.app.designsystem.components.TowAlongSkeletonField
import com.towalong.app.designsystem.components.TowAlongSkeletonText
import com.towalong.app.designsystem.components.TowAlongLoading
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.components.Tone
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongDivider
import com.towalong.app.designsystem.components.TowAlongScaffold
import com.towalong.app.designsystem.components.TowAlongScreen
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.components.TowAlongTextField
import com.towalong.app.designsystem.components.TowAlongTopBar
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.label
import com.towalong.app.designsystem.patterns.AppErrorBanner
import com.towalong.app.designsystem.styles.ButtonSize
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.model.ProviderDetails
import com.towalong.app.model.ProviderStatus
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SettingsContent(state, viewModel::onIntent)
}

/** How a company is working: whether it is taking jobs, where from, and with what. */
@Composable
internal fun SettingsContent(state: SettingsState, onIntent: (SettingsIntent) -> Unit) {
    TowAlongScaffold(topBar = { TowAlongTopBar("Settings") }) {
        val company = state.company
        val truck = state.truck
        // One turned down sends the whole application again, on the Drive tab.
        val canChangeTruck = company?.status == ProviderStatus.APPROVED || company?.status == ProviderStatus.PENDING
        val save: @Composable ColumnScope.() -> Unit = {
            TowAlongBanner("Your truck is saved.".takeIf { state.saved }, {}, tone = Tone.Success)
            AppErrorBanner(state.error)
            TowAlongButton(
                "Save truck", { onIntent(SettingsIntent.SaveTruck) }, Modifier.fillMaxWidth(),
                size = ButtonSize.Large, loading = state.busy, enabled = state.canSave,
            )
        }
        TowAlongScreen(actions = save.takeIf { canChangeTruck }) {
            if (state.loading) {
                TowAlongLoading {
                    TowAlongSkeletonField()
                    TowAlongSkeletonText(0.3f, TextRole.Subtitle)
                    TowAlongSkeletonField()
                }
                return@TowAlongScreen
            }
            if (company?.status == ProviderStatus.APPROVED) {
                TowAlongSwitch(
                    "Available for jobs",
                    checked = company.takingWork,
                    onCheckedChange = { onIntent(SettingsIntent.SetTakingWork(it)) },
                )
                if (!company.takingWork) {
                    TowAlongText("Customers can't see or book you, and nearby jobs aren't offered to you.", muted = true)
                }
                TowAlongDivider()
                NearbyNow(company, onIntent)
                TowAlongDivider()
            }
            if (canChangeTruck && truck != null) {
                fun change(changed: Truck) = onIntent(SettingsIntent.TruckChanged(changed))
                TowAlongText("Truck", role = TextRole.Subtitle)
                TowAlongScrollingChoices(TruckType.entries, truck.type, { it.label }, { change(truck.copy(type = it)) })
                TowAlongText("Heaviest vehicle you can carry", muted = true)
                TruckWeightChoice(truck.maxWeightKg) { change(truck.copy(maxWeightKg = it)) }
            } else {
                TowAlongText("Register your company on the Drive tab.", muted = true)
                // Errors otherwise show beside the Save button.
                AppErrorBanner(state.error)
            }
        }
    }
}

private val RADII = listOf(25, 50, 100, 150)

/** Far enough for any run in the province and its neighbours. */
private const val MAX_RADIUS_KM = 1000

/** How far around to be offered jobs: one of the usual distances, or one typed in. */
@Composable
private fun RadiusChoice(radiusKm: Int, onChoose: (Int) -> Unit) {
    var typing by remember { mutableStateOf(false) }
    val custom = radiusKm !in RADII
    // Null stands for "Custom", which shows the distance once one is in use.
    TowAlongScrollingChoices(
        RADII + null,
        radiusKm.takeIf { !custom && !typing },
        { it?.let { km -> "$km km" } ?: if (custom) "Custom: $radiusKm km" else "Custom" },
        { km ->
            typing = km == null
            if (km != null) onChoose(km)
        },
    )
    if (typing) {
        var typed by remember { mutableStateOf(if (custom) radiusKm.toString() else "") }
        val km = typed.toIntOrNull()?.takeIf { it in 1..MAX_RADIUS_KM }
        TowAlongTextField(
            typed, { typed = it.take(4) }, "Radius in km",
            helper = "From 1 to $MAX_RADIUS_KM km", keyboardType = KeyboardType.Number, digitsOnly = true,
        )
        // Saved on the button, not on each digit typed.
        TowAlongButton(
            "Use this radius",
            {
                typing = false
                onChoose(km!!)
            },
            variant = ButtonVariant.Outline, size = ButtonSize.Small, enabled = km != null,
        )
    }
}

/** Where to be offered jobs from. The jobs themselves are on the Jobs tab. */
@Composable
private fun NearbyNow(company: ProviderDetails, onIntent: (SettingsIntent) -> Unit) {
    val at = company.availableAt
    val radius = company.availableRadiusKm
    TowAlongText("Nearby now", role = TextRole.Subtitle)
    TowAlongText("Say where you are to be offered jobs around there. They show under Jobs.", muted = true)
    PlaceField("Take jobs near", "Choose where you are", at) { onIntent(SettingsIntent.SetAvailability(it, radius)) }
    if (at != null) RadiusChoice(radius) { onIntent(SettingsIntent.SetAvailability(at, it)) }
}
