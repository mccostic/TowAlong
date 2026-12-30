plugins {
    alias(libs.plugins.towalong.kmp.feature)
}

kotlin {
    sourceSets.commonMain.dependencies {
        implementation(project(":core:maps"))
    }
}
