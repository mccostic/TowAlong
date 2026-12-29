package com.towalong.buildlogic

import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.ExtensionAware
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/** Targets, Android settings and test dependencies every shared module needs. */
class KmpLibraryPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        pluginManager.apply("com.android.kotlin.multiplatform.library")

        extensions.configure<KotlinMultiplatformExtension> {
            iosArm64()
            iosSimulatorArm64()

            (this as ExtensionAware).extensions.configure<KotlinMultiplatformAndroidLibraryTarget>("android") {
                // :feature:jobs -> com.towalong.app.feature.jobs
                namespace = "com.towalong.app" + project.path.replace(':', '.')
                compileSdk {
                    version = release(version("android-compileSdk").toInt()) {
                        minorApiLevel = version("android-compileSdkMinor").toInt()
                    }
                }
                minSdk = version("android-minSdk").toInt()
                compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
                withHostTest { isIncludeAndroidResources = true }
            }

            sourceSets.getByName("commonMain").dependencies {
                implementation(library("kotlinx-coroutines-core"))
            }
            sourceSets.getByName("commonTest").dependencies {
                implementation(library("kotlin-test"))
                implementation(library("kotlinx-coroutines-test"))
                implementation(library("turbine"))
            }
        }
    }
}
