package com.towalong.app.feature.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.intl.Locale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.Tone
import com.towalong.app.designsystem.components.TowAlongBanner
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongDivider
import com.towalong.app.designsystem.components.TowAlongFullScreen
import com.towalong.app.designsystem.components.TowAlongLoading
import com.towalong.app.designsystem.components.TowAlongScaffold
import com.towalong.app.designsystem.components.TowAlongScreen
import com.towalong.app.designsystem.components.TowAlongSegmentedChoice
import com.towalong.app.designsystem.components.TowAlongSkeletonField
import com.towalong.app.designsystem.components.TowAlongSkeletonText
import com.towalong.app.designsystem.components.TowAlongSwitch
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.components.TowAlongTopBar
import com.towalong.app.designsystem.label
import com.towalong.app.designsystem.patterns.AppErrorBanner
import com.towalong.app.designsystem.patterns.TruckWeightChoice
import com.towalong.app.designsystem.styles.ButtonSize
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.maps.JobRadius
import com.towalong.app.maps.PlaceField
import com.towalong.app.model.AppLanguage
import com.towalong.app.model.ProviderDetails
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.Truck
import com.towalong.app.model.TruckType
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

@Composable
fun SettingsScreen(
    isCompany: Boolean,
    build: String? = null,
    /** A debug build's network inspector, opened from the foot of the page. */
    inspector: (@Composable () -> Unit)? = null,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SettingsContent(isCompany, state, viewModel::onIntent, build, inspector)
}

/** The language for everyone, and for a company how it is working: whether it takes jobs, where and with what. */
@Composable
internal fun SettingsContent(
    isCompany: Boolean,
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit,
    build: String? = null,
    inspector: (@Composable () -> Unit)? = null,
) {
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
                stringResource(Res.string.save_truck),
                { onIntent(SettingsIntent.SaveTruck) },
                Modifier.fillMaxWidth(),
                size = ButtonSize.Large,
                loading = state.busy,
                enabled = state.canSave,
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
                JobsView(state.jobsOnMap) { onIntent(SettingsIntent.ShowJobsOnMap(it)) }
                TowAlongDivider()
            }
            // Above the truck, whose Save button has nothing to do with it.
            Language(state.language) { onIntent(SettingsIntent.LanguageChanged(it)) }
            if (!isCompany) {
                Build(build)
                Inspector(inspector)
                return@TowAlongScreen
            }
            TowAlongDivider()
            if (canChangeTruck && truck != null) {
                fun change(changed: Truck) = onIntent(SettingsIntent.TruckChanged(changed))
                TowAlongText(stringResource(Res.string.truck), role = TextRole.Subtitle)
                TowAlongSegmentedChoice(
                    TruckType.entries,
                    truck.type,
                    { it.label },
                    { change(truck.copy(type = it)) },
                    enabled = !state.onJob,
                )
                TowAlongText(stringResource(Res.string.heaviest_vehicle), muted = true)
                TruckWeightChoice(truck.maxWeightKg, enabled = !state.onJob) { change(truck.copy(maxWeightKg = it)) }
            } else {
                TowAlongText(stringResource(Res.string.register_on_drive), muted = true)
                // Errors otherwise show beside the Save button.
                AppErrorBanner(state.error)
            }
            Build(build)
            Inspector(inspector)
        }
    }
}

/** For testers to quote. */
@Composable
private fun Build(build: String?) {
    if (build != null) TowAlongText(stringResource(Res.string.build_label, build), muted = true)
}

/** A button that opens [inspector] over the whole screen. Nothing without one. */
@Composable
private fun Inspector(inspector: (@Composable () -> Unit)?) {
    if (inspector == null) return
    var open by remember { mutableStateOf(false) }
    val title = stringResource(Res.string.network_inspector)
    TowAlongButton(title, { open = true }, Modifier.fillMaxWidth(), variant = ButtonVariant.Outline)
    if (open) {
        TowAlongFullScreen(title, { open = false }) {
            TowAlongTopBar(title, onBack = { open = false })
            inspector()
        }
    }
}

/** How the Jobs tab shows what could be taken. */
@Composable
private fun JobsView(onMap: Boolean, onChoose: (Boolean) -> Unit) {
    val list = stringResource(Res.string.list_view)
    val map = stringResource(Res.string.map)
    TowAlongText(stringResource(Res.string.jobs_view), role = TextRole.Subtitle)
    TowAlongSegmentedChoice(listOf(false, true), onMap, { if (it) map else list }, onChoose)
}

/** Until one is picked, the one the phone is set to is shown as chosen. */
@Composable
private fun Language(chosen: AppLanguage?, onChoose: (AppLanguage) -> Unit) {
    val shown = chosen ?: AppLanguage.entries.find { it.tag == LocalLocale.current.language } ?: AppLanguage.ENGLISH
    TowAlongText(stringResource(Res.string.language), role = TextRole.Subtitle)
    TowAlongSegmentedChoice(
        AppLanguage.entries,
        shown,
        // Each is named in itself, so it can be found by someone who can't read the other.
        { if (it == AppLanguage.FRENCH) "Français" else "English" },
        onChoose,
    )
}

/** Where to be offered jobs from. The jobs themselves are on the Jobs tab. */
@Composable
private fun NearbyNow(company: ProviderDetails, onIntent: (SettingsIntent) -> Unit) {
    val at = company.availableAt
    val radius = company.availableRadiusKm
    TowAlongText(stringResource(Res.string.nearby_now), role = TextRole.Subtitle)
    TowAlongText(stringResource(Res.string.nearby_help), muted = true)
    PlaceField(
        stringResource(Res.string.take_jobs_near),
        stringResource(Res.string.choose_where),
        at,
        trailing = at?.let { { JobRadius(it, radius) { km -> onIntent(SettingsIntent.SetAvailability(it, km)) } } },
    ) { onIntent(SettingsIntent.SetAvailability(it, radius)) }
}
