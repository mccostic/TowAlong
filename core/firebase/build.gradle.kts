@file:OptIn(ExperimentalKotlinGradlePluginApi::class)

import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

plugins {
    alias(libs.plugins.towalong.kmp.library)
}

// Names the generated iOS bindings: swiftPMImport.com.towalong.core.firebase
group = "com.towalong"

kotlin {
    // For the name of the notification channel.
    android { androidResources.enable = true }

    swiftPMDependencies {
        discoverClangModulesImplicitly = false
        swiftPackage(
            url = url("https://github.com/firebase/firebase-ios-sdk.git"),
            version = from("13.1.1"),
            products = listOf(
                product("FirebaseCore"),
                product("FirebaseAppCheck"),
                product("FirebaseAuth"),
                product("FirebaseFirestore"),
                product("FirebaseStorage"),
                product("FirebaseAnalytics"),
                product("FirebaseCrashlytics"),
                product("FirebaseMessaging"),
            ),
            importedClangModules = listOf(
                "FirebaseCore",
                "FirebaseAppCheck",
                "FirebaseAuth",
                // Firestore's Objective-C API lives in this module.
                "FirebaseFirestoreInternal",
                "FirebaseStorage",
                "FirebaseAnalytics",
                "FirebaseCrashlytics",
                "FirebaseMessaging",
            ),
        )
        swiftPackage(
            url = url("https://github.com/google/GoogleSignIn-iOS.git"),
            // 10.1 is the first release that can be resolved alongside Firebase 13.
            version = from("10.1.0"),
            products = listOf(product("GoogleSignIn")),
            importedClangModules = listOf("GoogleSignIn"),
        )
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":core:data"))
        }
        androidMain.dependencies {
            implementation(project.dependencies.platform(libs.firebase.bom))
            implementation(libs.firebase.auth)
            implementation(libs.firebase.firestore)
            implementation(libs.firebase.storage)
            implementation(libs.firebase.analytics)
            implementation(libs.firebase.crashlytics)
            implementation(libs.firebase.messaging)
            implementation(libs.androidx.credentials)
            implementation(libs.androidx.credentials.play.services)
            implementation(libs.google.id)
            implementation(libs.kotlinx.coroutines.play.services)
        }
    }
}
