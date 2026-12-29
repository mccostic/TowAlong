plugins {
    `kotlin-dsl`
}

dependencies {
    // compileOnly: the root build puts the real plugins on the classpath once, at the catalog versions.
    compileOnly(libs.gradlePlugin.kotlin)
    compileOnly(libs.gradlePlugin.android)
}

gradlePlugin {
    plugins {
        fun convention(pluginId: String, className: String) = register(className) {
            id = pluginId
            implementationClass = "com.towalong.buildlogic.$className"
        }
        convention("towalong.kmp.library", "KmpLibraryPlugin")
        convention("towalong.kmp.compose", "KmpComposePlugin")
        convention("towalong.kmp.feature", "KmpFeaturePlugin")
    }
}
