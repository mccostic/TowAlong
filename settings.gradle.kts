rootProject.name = "TowAlong"

pluginManagement {
    includeBuild("build-logic")
    // The code shrinker that comes with the Android plugin is older than our Kotlin and can't read its metadata,
    // which it says over and over in a release build. Drop this once the plugin brings one new enough.
    buildscript {
        repositories { google() }
        dependencies { classpath("com.android.tools:r8:9.6.3") }
    }
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
                // Used by the Mapbox SDK and published only here.
                includeGroupAndSubgroups("org.chromium.net")
            }
        }
        mavenCentral()
        maven("https://api.mapbox.com/downloads/v2/releases/maven") {
            mavenContent { includeGroupByRegex("com\\.mapbox.*") }
        }
    }
}

include(":androidApp")
include(":shared")
include(":core:model", ":core:mvi", ":core:data", ":core:network", ":core:firebase", ":core:maps", ":core:designsystem", ":core:inspector")
include(":feature:auth", ":feature:request", ":feature:jobs", ":feature:drive", ":feature:account", ":feature:settings")
