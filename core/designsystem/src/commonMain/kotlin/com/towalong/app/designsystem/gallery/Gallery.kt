// It shows every component.
@file:Suppress("ktlint:standard:no-wildcard-imports")

package com.towalong.app.designsystem.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.towalong.app.designsystem.components.*
import com.towalong.app.designsystem.components.TowAlongLoading
import com.towalong.app.designsystem.components.TowAlongSkeletonButton
import com.towalong.app.designsystem.components.TowAlongSkeletonField
import com.towalong.app.designsystem.components.TowAlongSkeletonListItem
import com.towalong.app.designsystem.patterns.JobCardSkeleton
import com.towalong.app.designsystem.styles.ButtonSize
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.designsystem.styles.CardVariant
import com.towalong.app.designsystem.theme.TowAlong

enum class GallerySection(val label: String) { Basics("Basics"), Inputs("Inputs"), Feedback("Feedback") }

/** Every component in every state: the place to look before adding a new one. */
@Composable
fun DesignSystemGallery(onBack: () -> Unit, initial: GallerySection = GallerySection.Basics) {
    var section by remember { mutableStateOf(initial) }
    TowAlongScaffold(topBar = { TowAlongTopBar("Design system", onBack = onBack) }) {
        TowAlongScreen {
            TowAlongSegmentedControl(GallerySection.entries, section, { it.label }, { section = it })
            when (section) {
                GallerySection.Basics -> Basics()
                GallerySection.Inputs -> Inputs()
                GallerySection.Feedback -> FeedbackSamples()
            }
        }
    }
}

@Composable
private fun Row(content: @Composable () -> Unit) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm),
    verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm),
) { content() }

@Composable
private fun Basics() {
    TowAlongText("Headline", role = TextRole.Headline)
    TowAlongText("Title", role = TextRole.Title)
    TowAlongText("Subtitle", role = TextRole.Subtitle)
    TowAlongText("Body text for reading.")
    TowAlongText("Small, muted supporting text.", role = TextRole.BodySmall, muted = true)
    TowAlongDivider()
    ButtonVariant.entries.forEach { TowAlongButton("${it.name} button", {}, variant = it) }
    Row {
        ButtonSize.entries.forEach { TowAlongButton(it.name, {}, size = it) }
        TowAlongButton("Disabled", {}, enabled = false)
        TowAlongButton("Saving", {}, loading = true)
        TowAlongButton("Upload", {}, variant = ButtonVariant.Outline, icon = TowAlongIcons.Upload)
        TowAlongIconButton(TowAlongIcons.Phone, "Call", {}, variant = ButtonVariant.Secondary)
    }
}

@Composable
private fun Inputs() {
    var text by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("secret") }
    var code by remember { mutableStateOf("123") }
    var checked by remember { mutableStateOf(true) }
    var on by remember { mutableStateOf(true) }
    var choice by remember { mutableStateOf("Car") }
    var distance by remember { mutableStateOf(120) }
    var town by remember { mutableStateOf<String?>(null) }

    TowAlongTextField(text, {
        text = it
    }, "Text field", placeholder = "Placeholder", helper = "Helper text", leadingIcon = TowAlongIcons.Person)
    TowAlongTextField("506", {}, "With an error", error = "Enter all 10 digits")
    TowAlongTextField("", {}, "Text area", singleLine = false, minLines = 3)
    TowAlongPasswordField(password, { password = it }, "Password")
    TowAlongCodeField(code, { code = it }, "Code")
    TowAlongSelect("Select", listOf("Moncton", "Sussex", "Fredericton"), town, { it }, { town = it })
    TowAlongChoiceGroup(listOf("Car", "SUV", "Pickup"), choice, { it }, { choice = it })
    TowAlongCheckbox("Checkbox", checked, { checked = it })
    TowAlongSwitch("Switch", on, { on = it })
    TowAlongSlider(distance, { distance = it }, 1..400, "Slider")
    TowAlongRadioGroup(listOf("Car", "SUV"), choice, { it }, { choice = it })
    TowAlongSegmentedChoice(listOf("Car", "SUV"), choice, { it }, { choice = it })
}

@Composable
private fun FeedbackSamples() {
    var dialog by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    var stars by remember { mutableStateOf(3) }

    Row { Tone.entries.forEach { TowAlongBadge(it.name, tone = it) } }
    Tone.entries.forEach { TowAlongAlert("Message in the ${it.name.lowercase()} tone.", tone = it, title = it.name) }
    CardVariant.entries.forEach {
        TowAlongCard(variant = it) {
            TowAlongText("${it.name} card", role = TextRole.Subtitle)
            TowAlongText("Groups related content.", muted = true)
        }
    }
    TowAlongListItem("Hub City Towing", supporting = "Flatbed", leading = { TowAlongAvatar("Hub City") }, onClick = {})
    TowAlongRating(stars, onRate = { stars = it })
    TowAlongProgressBar(0.6f)
    TowAlongSpinner()
    TowAlongLoading {
        TowAlongSkeleton()
        TowAlongSkeletonListItem(leading = true, supporting = true)
        TowAlongSkeletonField()
        TowAlongSkeletonButton()
        JobCardSkeleton()
    }
    TowAlongEmptyState(TowAlongIcons.List, "Nothing here", "An empty list says what to do next.")
    TowAlongButton("Open dialog", { dialog = true }, variant = ButtonVariant.Outline)
    TowAlongButton("Open bottom sheet", { sheet = true }, variant = ButtonVariant.Outline)
    TowAlongButton("Show toast", { toast = "Saved" }, variant = ButtonVariant.Outline)
    TowAlongToast(toast, { toast = null })

    if (dialog) {
        TowAlongDialog("Cancel this request?", "The truck will be told.", "Cancel request", {
            dialog = false
        }, { dialog = false }, "Keep it", destructive = true)
    }
    if (sheet) TowAlongBottomSheet("Bottom sheet", { sheet = false }) { TowAlongText("Content goes here.") }
}
