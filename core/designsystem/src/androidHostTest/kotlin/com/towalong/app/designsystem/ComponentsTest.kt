package com.towalong.app.designsystem

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.towalong.app.designsystem.components.TowAlongBanner
import com.towalong.app.designsystem.components.TowAlongBottomSheet
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongCheckbox
import com.towalong.app.designsystem.components.TowAlongChoiceGroup
import com.towalong.app.designsystem.components.TowAlongCodeField
import com.towalong.app.designsystem.components.TowAlongDateTimeField
import com.towalong.app.designsystem.components.TowAlongOfflineFrame
import com.towalong.app.designsystem.components.TowAlongPasswordField
import com.towalong.app.designsystem.components.TowAlongRating
import com.towalong.app.designsystem.components.TowAlongScreen
import com.towalong.app.designsystem.components.TowAlongScrollingChoices
import com.towalong.app.designsystem.components.TowAlongSelect
import com.towalong.app.designsystem.components.TowAlongSwitch
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.components.TowAlongTextField
import com.towalong.app.designsystem.components.TowAlongToast
import com.towalong.app.designsystem.components.holdsScroll
import com.towalong.app.designsystem.styles.ButtonSize
import com.towalong.app.designsystem.theme.TowAlongTheme
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Behaviour and accessibility of the controls, which is what a restyle must not break. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h900dp")
class ComponentsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) = compose.setContent { TowAlongTheme { content() } }

    @Test
    fun aButtonClicksAndASmallOneStillHasAFullTouchTarget() {
        var clicks = 0
        show { TowAlongButton("Go", { clicks++ }, size = ButtonSize.Small) }
        compose.onNodeWithText("Go").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun aLoadingButtonCannotBePressed() {
        var clicks = 0
        show { TowAlongButton("Save", { clicks++ }, loading = true) }
        compose.onNodeWithText("Save").assertIsNotEnabled().performClick()
        assertEquals(0, clicks)
    }

    @Test
    fun aTextFieldIsFoundByItsLabelAndReportsItsError() {
        var value by mutableStateOf("")
        show { TowAlongTextField(value, { value = it }, "Phone", error = "Too short") }
        compose.onNode(hasSetTextAction() and hasText("Phone"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "Too short"))
            .performTextInput("506")
        compose.waitForIdle()
        assertEquals("506", value)
    }

    @Test
    fun aPasswordFieldIsAsTallAsATextFieldAndCanBeRevealed() {
        show {
            Column {
                TowAlongTextField("", {}, "Name")
                TowAlongPasswordField("secret", {}, "Password")
            }
        }
        fun height(label: String) = compose.onNode(hasSetTextAction() and hasText(label)).getUnclippedBoundsInRoot().run { bottom - top }
        assertEquals(height("Name"), height("Password"))
        compose.onNodeWithContentDescription("Show password").performClick()
        compose.onNodeWithContentDescription("Hide password").assertIsDisplayed()
    }

    @Test
    fun theCodeFieldKeepsOnlyDigitsUpToItsLength() {
        var value by mutableStateOf("")
        show { TowAlongCodeField(value, { value = it }, "Code") }
        compose.onNode(hasSetTextAction()).performTextInput("12a34567")
        compose.waitForIdle()
        assertEquals("123456", value)
    }

    @Test
    fun checkboxAndSwitchToggleFromTheirLabels() {
        var checked by mutableStateOf(false)
        var on by mutableStateOf(true)
        show {
            androidx.compose.foundation.layout.Column {
                TowAlongCheckbox("Agree", checked, { checked = it })
                TowAlongSwitch("Available", on, { on = it })
            }
        }
        compose.onNodeWithText("Agree").performClick().assertIsOn()
        compose.onNodeWithText("Available").performClick().assertIsOff()
    }

    @Test
    fun choosingAChipSelectsIt() {
        var selected by mutableStateOf("Car")
        show { TowAlongChoiceGroup(listOf("Car", "Van"), selected, { it }, { selected = it }) }
        compose.onNodeWithText("Van").performClick().assertIsSelected()
    }

    @Test
    fun aShortChipIsStillWiderThanItIsTall() {
        show { TowAlongChoiceGroup(listOf("A"), null, { it }, {}) }
        compose.onNodeWithText("A").assertWidthIsAtLeast(72.dp)
    }

    @Test
    fun draggingWhatHoldsTheScrollLeavesThePageWhereItIs() {
        show {
            TowAlongScreen {
                TowAlongText("Map", Modifier.fillMaxWidth().height(200.dp).holdsScroll())
                TowAlongText("Below")
                Spacer(Modifier.height(2000.dp))
            }
        }
        val before = compose.onNodeWithText("Below").getUnclippedBoundsInRoot().top
        compose.onNodeWithText("Map").performTouchInput { swipeUp() }
        assertEquals(before, compose.onNodeWithText("Below").getUnclippedBoundsInRoot().top)

        // Dragged from anywhere else, it scrolls as before.
        compose.onNodeWithText("Below").performTouchInput { swipeUp(startY = centerY, endY = centerY - 300f) }
        assertTrue(compose.onNodeWithText("Below").getUnclippedBoundsInRoot().top < before)
    }

    @Test
    fun aToastIsOnScreenEvenWhenPlacedBelowTheFold() {
        show {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(2000.dp))
                TowAlongToast("Saved", {})
            }
        }
        compose.onNodeWithText("Saved").assertIsDisplayed()
    }

    @Test
    fun aBannerIsSeenBelowTheFoldAndLeavesByItself() {
        var dismissed = false
        compose.mainClock.autoAdvance = false
        show {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(2000.dp))
                TowAlongBanner("No truck", { dismissed = true })
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("No truck").assertIsDisplayed()

        // Still there well into reading it.
        compose.mainClock.advanceTimeBy(8_000)
        compose.onNodeWithText("No truck").assertIsDisplayed()

        compose.mainClock.advanceTimeBy(2_000)
        compose.onNodeWithText("No truck").assertDoesNotExist()
        assertTrue(dismissed)
    }

    @Test
    fun aBottomSheetWithLittleInItStillHasSomeHeight() {
        show { TowAlongBottomSheet("Sheet", {}) { TowAlongText("Short") } }
        // The title sits at the top of the sheet, so a tall sheet puts it well above the bottom edge.
        val title = compose.onNodeWithText("Sheet").getUnclippedBoundsInRoot()
        val screen = compose.onNode(isDialog()).getUnclippedBoundsInRoot()
        assertTrue(screen.bottom - title.top >= 260.dp)
    }

    @Test
    fun aLongSelectCanBeSearched() {
        var town by mutableStateOf<String?>(null)
        val towns = (1..20).map { "Town $it" }
        show { TowAlongSelect("Pick-up", towns, town, { it }, { town = it }) }
        compose.onNodeWithText("Pick-up").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("19")
        compose.onNodeWithText("Town 19").performClick()
        assertEquals("Town 19", town)
    }

    @Test
    fun aFullScreenSelectHidesSearchUntilAskedForAndCanTakeWhatWasTyped() {
        var make by mutableStateOf<String?>(null)
        show { TowAlongSelect("Make", listOf("Honda", "Mazda"), make, { it }, { make = it }, custom = { it }, fullScreen = true) }
        compose.onNodeWithText("Make").performClick()
        compose.onNodeWithText("Choose make").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithContentDescription("Search").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Saab")
        compose.onNodeWithText("Honda").assertDoesNotExist()
        compose.onNodeWithText("Use \"Saab\"").performClick()
        assertEquals("Saab", make)
    }

    @Test
    fun aListStillLoadingSaysSo() {
        show { TowAlongSelect("Make", emptyList<String>(), null, { it }, {}, loading = true, fullScreen = true) }
        compose.onNodeWithText("Make").performClick()
        compose.onNodeWithContentDescription("Loading").assertIsDisplayed()
    }

    @Test
    fun aStarCanBePickedByName() {
        var rating = 0
        show { TowAlongRating(0, onRate = { rating = it }) }
        compose.onNodeWithContentDescription("Rate 4 out of 5").performClick()
        assertEquals(4, rating)
    }

    @Test
    fun pastDaysAndTimesCannotBeChosen() {
        var chosen: Instant? = null
        var now by mutableStateOf(Instant.parse("2027-01-10T12:10:00Z"))
        show { TowAlongDateTimeField("When", chosen, { chosen = it }, now, "As soon as possible", zone = TimeZone.UTC) }
        compose.onNodeWithContentDescription("When").performClick()

        compose.onNodeWithContentDescription("January 9").assertIsNotEnabled()
        compose.onNodeWithText("12:00").assertIsNotEnabled()
        compose.onNodeWithText("12:30").assertIsEnabled().performClick()
        compose.onNodeWithText("Set Jan 10, 12:30").assertIsEnabled()

        // The screen stays open until the chosen time has gone by.
        now = Instant.parse("2027-01-10T12:30:00Z")
        compose.waitForIdle()
        compose.onNodeWithText("Choose a time").assertIsNotEnabled()
        compose.onNodeWithText("That time has passed. Pick a later one.").assertIsDisplayed()

        compose.onNodeWithText("13:00").performClick()
        compose.onNodeWithText("Set Jan 10, 13:00").performClick()
        assertEquals(Instant.parse("2027-01-10T13:00:00Z"), chosen)
    }

    @Test
    @Config(qualifiers = "w240dp-h600dp")
    fun choicesThatDoNotFitStayOnOneLineAndCanBeScrolledTo() {
        val options = listOf("Motorcycle", "Car", "SUV", "Pickup", "Van")
        show { TowAlongScrollingChoices(options, "Car", { it }, {}) }
        val top = compose.onNodeWithText("Motorcycle").getUnclippedBoundsInRoot().top
        assertEquals(top, compose.onNodeWithText("Van").getUnclippedBoundsInRoot().top)
        compose.onNodeWithContentDescription("Show earlier options").assertDoesNotExist()

        compose.onNodeWithText("Van").performScrollTo()
        compose.onNodeWithContentDescription("Show earlier options").assertIsDisplayed()
        compose.onNodeWithContentDescription("Show more options").assertDoesNotExist()
    }

    @Test
    fun goingOfflineIsSaidAfterAMomentAndTakenBackOnReturning() {
        var offline by mutableStateOf(false)
        var retries = 0
        compose.setContent { TowAlongTheme { TowAlongOfflineFrame(offline, { retries++ }) { TowAlongText("screen") } } }
        val notice = "No internet connection"
        compose.onNodeWithText(notice).assertDoesNotExist()
        compose.runOnIdle { offline = true }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(3_000)
        compose.onNodeWithText(notice).assertExists()
        compose.onNodeWithText("screen").assertDoesNotExist()
        compose.onNodeWithText("Try again").performClick()
        assertEquals(1, retries)
        compose.runOnIdle { offline = false }
        compose.waitForIdle()
        compose.onNodeWithText(notice).assertDoesNotExist()
        compose.onNodeWithText("screen").assertExists()
    }
}
