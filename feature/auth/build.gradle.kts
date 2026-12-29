plugins {
    alias(libs.plugins.towalong.kmp.feature)
}

kotlin {
    // The onboarding animations are files under composeResources.
    android { androidResources.enable = true }

    sourceSets.commonMain.dependencies {
        implementation(libs.compottie)
        implementation(libs.compose.components.resources)
    }
}
