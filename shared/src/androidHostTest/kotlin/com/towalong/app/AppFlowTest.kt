package com.towalong.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Drives the real app, with its real DI and navigation, against the demo backend. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h900dp")
class AppFlowTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()
    private fun type(label: String, value: String) =
        compose.onNode(hasSetTextAction() and hasText(label)).performScrollTo().performTextInput(value)
    private fun await(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), 5_000)

    private fun chooseTown(field: String, town: String) {
        tap(field)
        compose.onNode(hasSetTextAction() and hasText("Search")).performTextInput(town)
        compose.onNode(hasText(town) and hasClickAction() and !hasSetTextAction()).performClick()
    }

    @Test
    fun bookATruckThenListOneOfYourOwn() {
        compose.setContent { App() }

        await("Email me a code")
        type("Email", "cara@example.com")
        tap("Email me a code")
        await("Enter the code")
        type("Code", "123456")
        tap("Sign in")

        await("Your details")
        type("Name", "Cara")
        type("Phone", "506 555 0123")
        tap("Save")

        await("Request a tow")
        chooseTown("Pick-up", "Salisbury")
        chooseTown("Drop-off", "Fredericton")
        type("Make, model and what's wrong", "Grey sedan, dead battery")
        tap("Find trucks heading that way")

        await("Hub City Towing")
        tap("Book this truck")

        await("Looking for a truck")
        compose.onNodeWithText("Salisbury → Fredericton").assertExists()

        // A customer has no company screens until they register one.
        compose.onNodeWithText("Drive").assertDoesNotExist()
        compose.onNodeWithText("Account").performClick()
        await("Register a towing company")
        tap("Register a towing company")
        await("Business name")
        type("Business name", "Cara's Towing")
        tap("Apply")
        await("Heading somewhere?")
        chooseTown("Leaving from", "Moncton")
        chooseTown("Heading to", "Fredericton")
        tap("List me")
        await("You're listed: Moncton → Fredericton")
        compose.onNodeWithText("Request").assertDoesNotExist()
        tap("Stop listing")
        await("Heading to")
    }
}
