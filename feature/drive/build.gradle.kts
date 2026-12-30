plugins {
    alias(libs.plugins.towalong.kmp.feature)
}

kotlin {
    // The off-duty animation is a file under composeResources.
    android { androidResources.enable = true }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compottie)
            implementation(libs.compose.components.resources)
            implementation(libs.filekit.dialogs.compose)
        }
    }
}

kotlin {
    sourceSets.getByName("commonMain").dependencies {
        implementation(project(":core:maps"))
    }
}
