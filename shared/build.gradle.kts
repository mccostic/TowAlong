plugins {
    alias(libs.plugins.towalong.kmp.compose)
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
            // The Swift map implements an interface from core:maps.
            export(project.dependencies.project(":core:maps"))
            export(project.dependencies.project(":core:model"))
        }
    }
    sourceSets {
        commonMain {
            dependencies {
                api(project(":core:model"))
                implementation(project(":core:mvi"))
                implementation(project(":core:data"))
                implementation(project(":core:network"))
                implementation(project(":core:inspector"))
                implementation(project(":core:firebase"))
                api(project(":core:maps"))
                implementation(project(":core:designsystem"))
                implementation(project(":feature:auth"))
                implementation(project(":feature:request"))
                implementation(project(":feature:jobs"))
                implementation(project(":feature:drive"))
                implementation(project(":feature:account"))
                implementation(project(":feature:settings"))
                implementation(libs.androidx.lifecycle.viewmodelCompose)
                implementation(libs.androidx.lifecycle.runtimeCompose)
                implementation(libs.androidx.navigation.compose)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.koin.core)
                implementation(libs.koin.compose.viewmodel)
            }
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.compose.uiTest)
            implementation(libs.junit)
            implementation(libs.robolectric)
        }
    }
}
