plugins {
    alias(libs.plugins.towalong.kmp.compose)
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    // For the default map keys and provider.
    android { androidResources.enable = true }

    sourceSets {
        commonMain.dependencies {
            api(project(":core:data"))
            implementation(project(":core:mvi"))
            implementation(project(":core:network"))
            implementation(project(":core:designsystem"))
            implementation(libs.koin.core)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
        }
        commonTest.dependencies {
            implementation(libs.ktor.client.mock)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.play.services.location)
            implementation(libs.mapbox.maps)
            implementation(libs.mapbox.maps.compose)
            implementation(libs.google.maps)
            implementation(libs.google.maps.compose)
            implementation(libs.kotlinx.coroutines.play.services)
        }
    }
}
