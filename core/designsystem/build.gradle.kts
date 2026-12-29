plugins {
    alias(libs.plugins.towalong.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":core:model"))
            implementation(libs.kotlinx.datetime)
        }
    }
}
