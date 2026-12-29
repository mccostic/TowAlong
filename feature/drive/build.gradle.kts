plugins {
    alias(libs.plugins.towalong.kmp.feature)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.filekit.dialogs.compose)
        }
    }
}

kotlin {
    sourceSets.getByName("commonMain").dependencies {
        implementation(project(":core:maps"))
    }
}
