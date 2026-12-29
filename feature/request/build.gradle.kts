plugins {
    alias(libs.plugins.towalong.kmp.feature)
}

kotlin {
    sourceSets.getByName("commonMain").dependencies {
        implementation(project(":core:maps"))
    }
}
