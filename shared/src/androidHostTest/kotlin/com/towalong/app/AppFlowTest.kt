package com.towalong.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.towalong.app.feature.request.VehicleCatalog
import com.towalong.app.maps.MapsConfig
import com.towalong.app.model.Outcome
import com.towalong.app.model.VehicleClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities

private object FixedCatalog : VehicleCatalog {
    override suspend fun makes(vehicleClass: VehicleClass) = Outcome.Success(listOf("Honda"))
    override suspend fun models(make: String, vehicleClass: VehicleClass) = Outcome.Success(listOf("Civic"))
}

/** Drives the real app, with its real DI and navigation, against the demo backend. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h900dp")
class AppFlowTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    /** A form's button is pinned under the scrolling content, so there is nothing to scroll to. */
    private fun press(text: String) = compose.onNodeWithText(text).assertIsDisplayed().performClick()
    private fun type(label: String, value: String) =
        compose.onNode(hasSetTextAction() and hasText(label)).performScrollTo().performTextInput(value)
    private fun await(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), 5_000)

    /** On the route screen, which moves to the next empty field by itself. */
    private fun chooseTown(field: String, town: String) {
        compose.onNode(hasSetTextAction() and hasContentDescription(field)).performTextInput(town)
        val suggestion = hasText(town) and hasText("New Brunswick") and hasClickAction()
        compose.waitUntilAtLeastOneExists(suggestion, 5_000)
        compose.onNode(suggestion).performScrollTo().performClick()
        compose.waitForIdle()
    }

    /** The simulated phone has a network, but not one that Android has seen get through. */
    private fun goOnline() {
        val manager = ApplicationProvider.getApplicationContext<Context>().getSystemService(ConnectivityManager::class.java)
        val through = ShadowNetworkCapabilities.newInstance()
        shadowOf(through).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        shadowOf(manager).setNetworkCapabilities(manager.activeNetwork, through)
    }

    @Test
    fun createAnAccountBookATruckAndSignOut() {
        // The vehicle list comes from the network, which a test must not depend on.
        initKoin(firebase = false, maps = MapsConfig())
        goOnline()
        loadKoinModules(module { single<VehicleCatalog> { FixedCatalog } })
        // The slides advance by themselves, so the screen is never idle: step the clock by hand.
        compose.mainClock.autoAdvance = false
        compose.setContent { App() }
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("A tow truck, without the phone calls").assertExists()
        compose.mainClock.advanceTimeBy(5_500)
        compose.onNodeWithText("Book a truck already going your way").assertExists()
        compose.onNodeWithText("Join TowAlong").performClick()
        compose.mainClock.autoAdvance = true

        await("Demo mode")
        type("Phone number", "506 555 0123")
        press("Text me a code")
        await("Enter the code")
        type("Code", "123456")

        await("Set up your account")
        type("Name", "Cara")
        press("Continue")

        await("Pick-up and drop-off")
        tap("Choose pick-up")
        chooseTown("Pick-up", "Salisbury")
        chooseTown("Drop-off", "Fredericton")
        press("Continue")
        await("Make")
        tap("Make")
        compose.onNodeWithText("Honda").performClick()
        compose.waitForIdle()
        tap("Model")
        compose.onNodeWithText("Civic").performClick()
        compose.waitForIdle()
        tap("Year")
        // The newest years are at the top of the list.
        val thisYear = java.time.Year.now().value.toString()
        compose.onNodeWithText(thisYear).performScrollTo().performClick()
        compose.waitForIdle()
        press("Continue")

        await("Condition")
        tap("Doesn't start, but rolls")
        type("What's wrong (optional)", "Dead battery")
        press("Continue")

        await("Note for the driver (optional)")
        press("Continue")

        await("About 1500 kg")
        press("Find trucks heading that way")

        await("Hub City Towing")
        tap("Book this truck")

        await("Looking for a truck")
        compose.onNodeWithText("Salisbury → Fredericton").assertExists()

        // A customer never sees the company screens, and signing out returns to sign-in.
        compose.onNodeWithText("Drive").assertDoesNotExist()
        compose.onNodeWithText("Account").performClick()
        await("Sign out")
        tap("Sign out")
        await("Continue with Google")
        // Having signed in once, they are not shown the onboarding again.
        compose.onNodeWithText("Join TowAlong").assertDoesNotExist()
    }
}
