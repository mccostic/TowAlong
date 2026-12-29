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
    fun createAnAccountBookATruckAndSignOut() {
        compose.setContent { App() }

        await("Demo mode")
        tap("Create account")
        type("Email", "cara@example.com")
        type("Password", "secret123")
        tap("Create my account")

        await("Set up your account")
        type("Name", "Cara")
        type("Phone", "506 555 0123")
        tap("Continue")

        await("Request a tow")
        chooseTown("Pick-up", "Salisbury")
        chooseTown("Drop-off", "Fredericton")
        type("Make, model and what's wrong", "Grey sedan, dead battery")
        tap("Find trucks heading that way")

        await("Hub City Towing")
        tap("Book this truck")

        await("Looking for a truck")
        compose.onNodeWithText("Salisbury → Fredericton").assertExists()

        // A customer never sees the company screens, and signing out returns to sign-in.
        compose.onNodeWithText("Drive").assertDoesNotExist()
        compose.onNodeWithText("Account").performClick()
        await("Sign out")
        tap("Sign out")
        await("Forgot password?")
    }
}
