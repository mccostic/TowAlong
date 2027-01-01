import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

// Real accounts need google-services.json from your Firebase project; without it the app runs in demo mode.
if (file("google-services.json").exists()) {
    apply(plugin = libs.plugins.googleServices.get().pluginId)
    apply(plugin = libs.plugins.firebaseCrashlytics.get().pluginId)
}

// The release key and its passwords stay on your computer: keystore.properties is not in the repository.
val releaseKey = rootProject.file("keystore.properties").takeIf { it.exists() }
    ?.let { file -> Properties().apply { file.inputStream().use(::load) } }

// The maps' keys are not in the repository: on your computer they are in local.properties, and in CI they are
// environment variables from the repository's secrets, under the same names. See scripts/setup-keys.sh.
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}
fun mapKey(name: String): String? = providers.environmentVariable(name).orNull?.ifBlank { null }
    ?: localProperties.getProperty(name)?.trim()?.ifBlank { null }
val mapKeys = mapOf(
    "mapbox_access_token" to "MAPBOX_ACCESS_TOKEN",
    "google_maps_api_key" to "GOOGLE_MAPS_API_KEY",
    "google_maps_services_key" to "GOOGLE_MAPS_SERVICES_KEY",
)

val version = Properties().apply { rootProject.file("version.properties").inputStream().use(::load) }
val featureSuffix: String = version.getProperty("versionNameSuffix").trim()
require(featureSuffix.matches(Regex("(-[a-z0-9]+)+"))) {
    "versionNameSuffix in version.properties must be like -payment, not \"$featureSuffix\""
}
// Zero where there is no git history, such as a downloaded zip.
val commits = providers.exec {
    commandLine("git", "rev-list", "--count", "HEAD")
    isIgnoreExitValue = true
}.standardOutput.asText.map { it.trim().toIntOrNull() ?: 0 }

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}
dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)

    // App Check: Play Integrity vouches for a release, and a token you register vouches for a debug build.
    implementation(platform(libs.firebase.bom))
    releaseImplementation(libs.firebase.appcheck.playintegrity)
    debugImplementation(libs.firebase.appcheck.debug)

    // The network inspector (core:inspector): the real one in debug builds, an empty one in release.
    debugImplementation(libs.ktor.monitor)
    releaseImplementation(libs.ktor.monitor.noop)

    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)
}

android {
    namespace = "com.towalong.app"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "com.towalong.app"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        // See version.properties.
        versionCode = version.getProperty("buildNumberBase").trim().toInt() + commits.get()
        versionName = version.getProperty("versionName").trim()
        // Whose maps: "mapbox" or "google". See gradle.properties and docs/maps.md.
        resValue("string", "map_provider", providers.gradleProperty("towalong.mapProvider").getOrElse("mapbox"))
        mapKeys.forEach { (resource, name) ->
            // A key file from before would define the same string twice; it wins until setup-keys.sh removes it.
            val file = if (resource.startsWith("mapbox")) "mapbox.xml" else "google_maps.xml"
            if (!project.file("src/main/res/values/$file").exists()) {
                mapKey(name)?.let { resValue("string", resource, it) }
            }
        }
    }
    // All three are the same app to Android and Firebase, so one google-services.json serves them.
    flavorDimensions += "env"
    productFlavors {
        create("feature") {
            dimension = "env"
            isDefault = true
            versionNameSuffix = featureSuffix
        }
        create("uat") {
            dimension = "env"
            versionNameSuffix = "-uat"
        }
        create("prod") {
            dimension = "env"
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    signingConfigs {
        if (releaseKey != null) {
            create("release") {
                storeFile = rootProject.file(releaseKey.getProperty("storeFile"))
                storePassword = releaseKey.getProperty("storePassword")
                keyAlias = releaseKey.getProperty("keyAlias")
                keyPassword = releaseKey.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        release {
            // Without the key the build still works, only unsigned, which no phone will install.
            signingConfig = signingConfigs.findByName("release")
            // R8 drops unused code and renames the rest, which makes the app smaller and harder to read.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        resValues = true
    }
}
