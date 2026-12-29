plugins {
    alias(libs.plugins.towalong.kmp.library)
}

// Names the generated iOS bindings: swiftPMImport.com.towalong.firebase
group = "com.towalong"

kotlin {
    swiftPMDependencies {
        discoverClangModulesImplicitly = false
        swiftPackage(
            url = url("https://github.com/firebase/firebase-ios-sdk.git"),
            version = from("13.1.1"),
            products = listOf(
                product("FirebaseCore"),
                product("FirebaseAuth"),
                product("FirebaseFirestore"),
                product("FirebaseAnalytics"),
                product("FirebaseCrashlytics"),
                product("FirebaseMessaging"),
            ),
            importedClangModules = listOf(
                "FirebaseCore",
                "FirebaseAuth",
                // Firestore's Objective-C API lives in this module.
                "FirebaseFirestoreInternal",
                "FirebaseAnalytics",
                "FirebaseCrashlytics",
                "FirebaseMessaging",
            ),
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
            implementation(libs.firebase.analytics)
            implementation(libs.firebase.crashlytics)
            implementation(libs.firebase.messaging)
            implementation(libs.kotlinx.coroutines.play.services)
        }
    }
}
