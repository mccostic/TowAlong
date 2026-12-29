import java.util.Properties

plugins {
    alias(libs.plugins.towalong.kmp.compose)
    alias(libs.plugins.kotlinSerialization)
}

// Supabase settings come from local.properties (or -P / environment in CI). Blank means demo mode.
val localProperties = Properties().apply {
    providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText.orNull
        ?.let { load(it.reader()) }
}

fun setting(name: String, environment: String): String =
    providers.gradleProperty(name).orElse(providers.environmentVariable(environment)).orNull
        ?: localProperties.getProperty(name).orEmpty()

abstract class GenerateBackendConfig : DefaultTask() {
    @get:Input abstract val url: Property<String>
    @get:Input abstract val anonKey: Property<String>
    @get:OutputDirectory abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun generate() {
        fun literal(value: String) = value.trim().replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$")
        outputDirectory.file("com/towalong/app/BackendConfig.kt").get().asFile.apply {
            parentFile.mkdirs()
            writeText(
                """
                |package com.towalong.app
                |
                |internal object BackendConfig {
                |    const val SUPABASE_URL = "${literal(url.get())}"
                |    const val SUPABASE_ANON_KEY = "${literal(anonKey.get())}"
                |}
                |
                """.trimMargin(),
            )
        }
    }
}

val generateBackendConfig by tasks.registering(GenerateBackendConfig::class) {
    url.set(setting("towalong.supabaseUrl", "TOWALONG_SUPABASE_URL"))
    anonKey.set(setting("towalong.supabaseAnonKey", "TOWALONG_SUPABASE_ANON_KEY"))
    outputDirectory.set(layout.buildDirectory.dir("generated/backendConfig"))
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }
    sourceSets {
        commonMain {
            kotlin.srcDir(generateBackendConfig)
            dependencies {
                implementation(project(":core:model"))
                implementation(project(":core:mvi"))
                implementation(project(":core:data"))
                implementation(project(":core:supabase"))
                implementation(project(":core:designsystem"))
                implementation(project(":feature:auth"))
                implementation(project(":feature:request"))
                implementation(project(":feature:jobs"))
                implementation(project(":feature:drive"))
                implementation(project(":feature:account"))
                implementation(libs.androidx.lifecycle.viewmodelCompose)
                implementation(libs.androidx.lifecycle.runtimeCompose)
                implementation(libs.androidx.navigation.compose)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.koin.core)
                implementation(libs.koin.compose.viewmodel)
            }
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.compose.uiTest)
            implementation(libs.junit)
            implementation(libs.robolectric)
        }
    }
}
