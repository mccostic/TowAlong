package com.towalong.app.feature.account

import com.towalong.app.designsystem.patterns.TruckWeightChoice
import com.towalong.app.model.TruckType
import com.towalong.app.model.Truck
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import com.towalong.app.maps.PlaceField
import com.towalong.app.designsystem.components.TowAlongScrollingChoices
import com.towalong.app.designsystem.components.TowAlongBanner
import com.towalong.app.designsystem.components.TowAlongSkeletonButton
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
import com.towalong.app.designsystem.components.TowAlongAlert
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongDivider
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongListItem
import com.towalong.app.designsystem.components.TowAlongScaffold
import com.towalong.app.designsystem.components.TowAlongScreen
import com.towalong.app.designsystem.components.TowAlongSegmentedControl
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.components.TowAlongTextField
import com.towalong.app.designsystem.components.TowAlongTopBar
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.TowAlongAvatar
import com.towalong.app.designsystem.components.TowAlongBadge
import com.towalong.app.designsystem.components.TowAlongCard
import com.towalong.app.designsystem.components.TowAlongIcon
import com.towalong.app.designsystem.label
import com.towalong.app.designsystem.patterns.AppErrorBanner
import com.towalong.app.designsystem.styles.ButtonSize
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.model.DocumentKind
import com.towalong.app.model.ProviderDetails
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.Role
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun AccountScreen(
    /** False the first time, when the account type is chosen. */
    isSetUp: Boolean = true,
    onOpenGallery: (() -> Unit)? = null,
    viewModel: AccountViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AccountContent(state, isSetUp, onOpenGallery, viewModel::onIntent)
}

@Composable
internal fun AccountContent(
    state: AccountState,
    isSetUp: Boolean,
    onOpenGallery: (() -> Unit)?,
    onIntent: (AccountIntent) -> Unit,
) {
    val isCompany = state.role == Role.TOWING_COMPANY
    val title = when {
        !isSetUp -> "Set up your account"
        isCompany -> "Your company"
        else -> "Your details"
    }
    TowAlongScaffold(topBar = { TowAlongTopBar(title) }) {
        val loading = state.loading && isSetUp
        val save: @Composable ColumnScope.() -> Unit = {
            TowAlongBanner("Your details are saved.".takeIf { state.saved }, {}, tone = Tone.Success)
            AppErrorBanner(state.error)
            TowAlongButton(
                if (isSetUp) "Save" else "Continue", { onIntent(AccountIntent.Save) }, Modifier.fillMaxWidth(),
                size = ButtonSize.Large, loading = state.busy, enabled = state.canSave,
            )
        }
        TowAlongScreen(actions = save.takeUnless { loading }) {
            if (loading) {
                AccountSkeleton()
                return@TowAlongScreen
            }
            if (!isSetUp) {
                TowAlongText("How will you use TowAlong? This can't be changed later.", role = TextRole.Subtitle)
                TowAlongSegmentedControl(
                    Role.entries, state.role,
                    { if (it == Role.TOWING_COMPANY) "Towing company" else "I need tows" },
                    { onIntent(AccountIntent.RoleChanged(it)) },
                )
            } else if (isCompany) {
                Company(state.company, state.truck, onIntent)
            } else {
                TowAlongBadge("Customer", tone = Tone.Info)
            }
            TowAlongText(
                if (isCompany) {
                    "Your phone number is shared with a customer only once you accept their job."
                } else {
                    "Your phone number is shared only once a truck accepts a job, and only with that truck."
                },
                muted = true,
            )
            // A company goes by its business name, so there is no person to edit once it is set up.
            if (!isSetUp || !isCompany) {
                TowAlongTextField(state.name, { onIntent(AccountIntent.NameChanged(it)) }, "Name", leadingIcon = TowAlongIcons.Person)
            }
            TowAlongTextField(
                state.phone, { onIntent(AccountIntent.PhoneChanged(it)) }, if (isSetUp && isCompany) "Company phone" else "Phone",
                leadingIcon = TowAlongIcons.Phone, keyboardType = KeyboardType.Phone,
            )
            TowAlongDivider()
            if (onOpenGallery != null) {
                TowAlongListItem("Design system", supporting = "Every component, for development", onClick = onOpenGallery)
            }
            TowAlongButton("Sign out", { onIntent(AccountIntent.SignOut) }, Modifier.fillMaxWidth(), variant = ButtonVariant.Outline)
        }
    }
}

/** What the company registered. None of it is edited here; the name never changes. */
@Composable
private fun Company(company: ProviderDetails?, truck: Truck?, onIntent: (AccountIntent) -> Unit) {
    if (company == null) {
        TowAlongAlert("Register your company on the Drive tab.")
        return
    }
    TowAlongCard {
        TowAlongListItem(
            company.businessName,
            supporting = "${company.truck.type.label}, up to ${company.truck.maxWeightKg} kg",
            leading = { TowAlongAvatar(company.businessName) },
        )
        when (company.status) {
            ProviderStatus.APPROVED -> TowAlongBadge("Approved", tone = Tone.Success)
            ProviderStatus.REJECTED -> TowAlongBadge("Not approved", tone = Tone.Danger)
            ProviderStatus.SUSPENDED -> TowAlongBadge("Suspended", tone = Tone.Danger)
            else -> TowAlongBadge("In review", tone = Tone.Warning)
        }
    }
    // One turned down sends the whole application again, on the Drive tab.
    if (truck != null && company.status in listOf(ProviderStatus.APPROVED, ProviderStatus.PENDING)) {
        fun change(changed: Truck) = onIntent(AccountIntent.TruckChanged(changed))
        TowAlongText("Truck", role = TextRole.Subtitle)
        TowAlongScrollingChoices(TruckType.entries, truck.type, { it.label }, { change(truck.copy(type = it)) })
        TowAlongText("Heaviest vehicle you can carry", muted = true)
        TruckWeightChoice(truck.maxWeightKg) { change(truck.copy(maxWeightKg = it)) }
        TowAlongDivider()
    }
    if (company.status == ProviderStatus.APPROVED) {
        NearbyNow(company, onIntent)
        TowAlongDivider()
    }
    TowAlongText("Documents", role = TextRole.Subtitle)
    DocumentKind.entries.forEach { kind ->
        val onFile = kind in company.documents
        TowAlongListItem(
            kind.label,
            supporting = if (onFile) "On file" else "Not provided",
            trailing = { if (onFile) TowAlongIcon(TowAlongIcons.Check, null) },
        )
    }
    TowAlongDivider()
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
private fun NearbyNow(company: ProviderDetails, onIntent: (AccountIntent) -> Unit) {
    val at = company.availableAt
    val radius = company.availableRadiusKm
    TowAlongText("Nearby now", role = TextRole.Subtitle)
    TowAlongText("Say where you are to be offered jobs around there. They show under Jobs.", muted = true)
    PlaceField("Take jobs near", "Choose where you are", at) { onIntent(AccountIntent.SetAvailability(it, radius)) }
    if (at != null) RadiusChoice(radius) { onIntent(AccountIntent.SetAvailability(at, it)) }
}

/** The role badge, the note about the phone number, the two fields and the button. */
@Composable
private fun AccountSkeleton() {
    TowAlongLoading {
        TowAlongSkeletonText(0.25f, TextRole.Label)
        TowAlongSkeletonText(0.9f)
        TowAlongSkeletonField()
        TowAlongSkeletonField()
        TowAlongSkeletonButton()
    }
}
