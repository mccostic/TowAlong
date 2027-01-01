plugins {
    alias(libs.plugins.towalong.kmp.compose)
}

compose.resources {
    // Every module's text is here, so each language is one file.
    publicResClass = true
}

kotlin {
    android { androidResources.enable = true }

    sourceSets {
        commonMain.dependencies {
            api(project(":core:model"))
            // In public signatures (time zones), so users of this module see it too.
            api(libs.kotlinx.datetime)
            api(libs.compose.components.resources)
            implementation(libs.filekit.dialogs.compose)
            implementation(libs.compottie)
        }
        androidMain.dependencies {
            implementation(libs.androidx.core)
        }
    }
}

kotlin {
    // The Styles API is experimental. Only this module touches it: no public component exposes it, so a
    // Compose upgrade that changes it is fixed here and nowhere else.
    sourceSets.configureEach { languageSettings.optIn("androidx.compose.foundation.style.ExperimentalFoundationStyleApi") }
}

kotlin {
    sourceSets.getByName("androidHostTest").dependencies {
        implementation(libs.compose.uiTest)
        implementation(libs.junit)
        implementation(libs.robolectric)
    }
}
