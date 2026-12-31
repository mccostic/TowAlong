plugins {
    alias(libs.plugins.towalong.kmp.compose)
}

// Xcode says which configuration it is building; an iOS release gets the empty version of the inspector.
val iosRelease = providers.environmentVariable("CONFIGURATION").orNull == "Release"

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.ktor.client.core)
        }
        androidMain.dependencies {
            // androidApp picks the real one or the empty one by build type, which a library can't.
            compileOnly(libs.ktor.monitor)
        }
        iosMain.dependencies {
            implementation(if (iosRelease) libs.ktor.monitor.noop else libs.ktor.monitor)
        }
    }
}
