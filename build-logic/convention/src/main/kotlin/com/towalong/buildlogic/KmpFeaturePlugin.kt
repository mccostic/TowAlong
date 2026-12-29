package com.towalong.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * A screen-level module. It may use `core` modules but never another feature; `shared` wires features
 * together, so features stay independently buildable.
 */
class KmpFeaturePlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("towalong.kmp.compose")

        extensions.configure<KotlinMultiplatformExtension> {
            sourceSets.getByName("commonMain").dependencies {
                implementation(project(":core:model"))
                implementation(project(":core:mvi"))
                implementation(project(":core:data"))
                implementation(project(":core:designsystem"))
                implementation(library("koin-core"))
                implementation(library("koin-compose-viewmodel"))
                implementation(library("androidx-lifecycle-viewmodelCompose"))
            }
        }

        configurations.configureEach {
            withDependencies {
                forEach { dependency ->
                    val isOtherFeature = dependency is org.gradle.api.artifacts.ProjectDependency &&
                        dependency.path.startsWith(":feature:") && dependency.path != project.path
                    check(!isOtherFeature) { "${project.path} must not depend on ${dependency.name}: features stay independent" }
                }
            }
        }
    }
}
