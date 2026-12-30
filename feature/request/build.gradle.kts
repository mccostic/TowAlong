plugins {
    alias(libs.plugins.towalong.kmp.feature)
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:maps"))
            implementation(project(":core:network"))
        }
        commonTest.dependencies {
            implementation(libs.ktor.client.mock)
        }
    }
}

kotlin {
    sourceSets.commonMain.dependencies {
        implementation(libs.navigationevent.compose)
    }
}
