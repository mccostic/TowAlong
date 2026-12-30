package com.towalong.app.feature.settings

import androidx.compose.ui.text.intl.Locale
import com.towalong.app.model.AppLanguage
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res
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
import com.towalong.app.designsystem.components.TowAlongSegmentedControl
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
fun SettingsScreen(isCompany: Boolean, viewModel: SettingsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SettingsContent(isCompany, state, viewModel::onIntent)
}

/** The language for everyone, and for a company how it is working: whether it takes jobs, where and with what. */
@Composable
internal fun SettingsContent(isCompany: Boolean, state: SettingsState, onIntent: (SettingsIntent) -> Unit) {
    TowAlongScaffold(topBar = { TowAlongTopBar(stringResource(Res.string.tab_settings)) }) {
        val company = state.company
        val truck = state.truck
        // One turned down sends the whole application again, on the Drive tab.
        val canChangeTruck = isCompany &&
            (company?.status == ProviderStatus.APPROVED || company?.status == ProviderStatus.PENDING)
        val save: @Composable ColumnScope.() -> Unit = {
            TowAlongBanner(stringResource(Res.string.truck_saved).takeIf { state.saved }, {}, tone = Tone.Success)
            AppErrorBanner(state.error)
            TowAlongButton(
                stringResource(Res.string.save_truck), { onIntent(SettingsIntent.SaveTruck) }, Modifier.fillMaxWidth(),
                size = ButtonSize.Large, loading = state.busy, enabled = state.canSave,
            )
        }
        TowAlongScreen(actions = save.takeIf { canChangeTruck }) {
            if (isCompany && state.loading) {
                TowAlongLoading {
                    TowAlongSkeletonField()
                    TowAlongSkeletonText(0.3f, TextRole.Subtitle)
                    TowAlongSkeletonField()
                }
                return@TowAlongScreen
            }
            if (isCompany && company?.status == ProviderStatus.APPROVED) {
                TowAlongSwitch(
                    stringResource(Res.string.available_for_jobs),
                    checked = company.takingWork,
                    onCheckedChange = { onIntent(SettingsIntent.SetTakingWork(it)) },
                )
                if (!company.takingWork) {
                    TowAlongText(stringResource(Res.string.off_help), muted = true)
                }
                TowAlongDivider()
                NearbyNow(company, onIntent)
                TowAlongDivider()
            }
            // Above the truck, whose Save button has nothing to do with it.
            Language(state.language) { onIntent(SettingsIntent.LanguageChanged(it)) }
            if (!isCompany) return@TowAlongScreen
            TowAlongDivider()
            if (canChangeTruck && truck != null) {
                fun change(changed: Truck) = onIntent(SettingsIntent.TruckChanged(changed))
                TowAlongText(stringResource(Res.string.truck), role = TextRole.Subtitle)
                TowAlongScrollingChoices(TruckType.entries, truck.type, { it.label }, { change(truck.copy(type = it)) })
                TowAlongText(stringResource(Res.string.heaviest_vehicle), muted = true)
                TruckWeightChoice(truck.maxWeightKg) { change(truck.copy(maxWeightKg = it)) }
            } else {
                TowAlongText(stringResource(Res.string.register_on_drive), muted = true)
                // Errors otherwise show beside the Save button.
                AppErrorBanner(state.error)
            }
        }
    }
}

/** Until one is picked, the one the phone is set to is shown as chosen. */
@Composable
private fun Language(chosen: AppLanguage?, onChoose: (AppLanguage) -> Unit) {
    val shown = chosen ?: AppLanguage.entries.find { it.tag == Locale.current.language } ?: AppLanguage.ENGLISH
    TowAlongText(stringResource(Res.string.language), role = TextRole.Subtitle)
    TowAlongSegmentedControl(
        AppLanguage.entries, shown,
        // Each is named in itself, so it can be found by someone who can't read the other.
        { if (it == AppLanguage.FRENCH) "Français" else "English" },
        onChoose,
    )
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
        { it?.let { km -> stringResource(Res.string.km, km) } ?: if (custom) stringResource(Res.string.custom_km, radiusKm) else stringResource(Res.string.custom) },
        { km ->
            typing = km == null
            if (km != null) onChoose(km)
        },
    )
    if (typing) {
        var typed by remember { mutableStateOf(if (custom) radiusKm.toString() else "") }
        val km = typed.toIntOrNull()?.takeIf { it in 1..MAX_RADIUS_KM }
        TowAlongTextField(
            typed, { typed = it.take(4) }, stringResource(Res.string.radius_km),
            helper = stringResource(Res.string.radius_range, MAX_RADIUS_KM), keyboardType = KeyboardType.Number, digitsOnly = true,
        )
        // Saved on the button, not on each digit typed.
        TowAlongButton(
            stringResource(Res.string.use_radius),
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
    TowAlongText(stringResource(Res.string.nearby_now), role = TextRole.Subtitle)
    TowAlongText(stringResource(Res.string.nearby_help), muted = true)
    PlaceField(stringResource(Res.string.take_jobs_near), stringResource(Res.string.choose_where), at) { onIntent(SettingsIntent.SetAvailability(it, radius)) }
    if (at != null) RadiusChoice(radius) { onIntent(SettingsIntent.SetAvailability(at, it)) }
}
