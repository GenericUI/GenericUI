rootProject.name = "GenericUI"

pluginManagement {
    if (gradle.parent == null) {
        includeBuild("lib/knode")
    }
    if (file("lib/knode/jest/gradle-plugin/build.gradle.kts").isFile) {
        includeBuild("lib/knode/jest/gradle-plugin") {
            name = "genericui-knode-jest-gradle-plugin"
        }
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
            }
        }
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

// Symlinked KNode & NJS Runtimes (will become git submodules in Wave 9)
val parentHasKnodeBuild = run {
    var found = false
    var parentGradle = gradle.parent
    while (parentGradle != null && !found) {
        found = try {
            parentGradle.includedBuilds.any { it.name == "knode" }
        } catch (_: Throwable) {
            false
        }
        if (!found) {
            found = try {
                val baseDir = parentGradle.startParameter.projectDir ?: parentGradle.startParameter.currentDir
                baseDir != null && generateSequence(baseDir) { it.parentFile }.take(5).any { java.io.File(it, "lib/knode/settings.gradle.kts").isFile }
            } catch (_: Throwable) {
                false
            }
        }
        parentGradle = parentGradle.parent
    }
    found
}
if (!parentHasKnodeBuild && file("lib/knode/settings.gradle.kts").isFile) {
    includeBuild("lib/knode")
}
if (gradle.parent == null) {
    includeBuild("lib/NJS")
}

include(":common")
include(":system")
include(":jvm")
include(":apple")
include(":desktop")
include(":curses")
include(":mobile")
include(":web")

// Categorized First-Party Extensions
// Graphics
include(":extensions:graphics:gpu")
include(":extensions:graphics:gpuprocess")
include(":extensions:graphics:imageprocessing")
include(":extensions:graphics:svg")
include(":extensions:graphics:svg:dsl")
include(":extensions:graphics:svg:alien")
include(":extensions:graphics:svg:remote")
include(":extensions:graphics:canvas2d")
include(":extensions:graphics:canvas2d:dsl")
include(":extensions:graphics:canvas2d:alien")
include(":extensions:graphics:canvas2d:remote")
include(":extensions:graphics:canvas3d")
include(":extensions:graphics:canvas3d:dsl")
include(":extensions:graphics:canvas3d:alien")
include(":extensions:graphics:canvas3d:remote")
include(":extensions:graphics:threejs")
include(":extensions:graphics:threejs:dsl")

// Physics
include(":extensions:physics:box2d")
include(":extensions:physics:box2d:dsl")
include(":extensions:physics:box3d")
include(":extensions:physics:box3d:dsl")

// Game & Input
include(":extensions:game:gamepad")
include(":extensions:game:engine")
include(":extensions:game:engine:dsl")
include(":extensions:game:engine2d")
include(":extensions:game:engine2d:dsl")
include(":extensions:game:engine3d")
include(":extensions:game:engine3d:dsl")

// Media
include(":extensions:media:media")
include(":extensions:media:media:dsl")
include(":extensions:media:media:remote")
include(":extensions:media:media:alien")
include(":extensions:media:mediacontrols")

// Data
include(":extensions:data:schema")
include(":extensions:data:schema:dsl")

// System
include(":extensions:system:serviceworker")
include(":extensions:system:daemongui")

// UI
include(":extensions:ui:dsl")
include(":extensions:ui:overlay")
include(":extensions:ui:overlay:dsl")
include(":extensions:ui:alien")
include(":extensions:ui:alien:dsl")
include(":extensions:ui:webview")
include(":extensions:ui:webview:dsl")
include(":extensions:ui:webviewdevtools")
include(":extensions:ui:wysiwyg")
include(":extensions:ui:wysiwyg:dsl")
include(":extensions:ui:codeeditor")
include(":extensions:ui:codeeditor:dsl")
include(":extensions:ui:aichat")
include(":extensions:ui:aichat:dsl")
include(":extensions:ui:pip")
include(":extensions:ui:remote")

// JestElectricRunner Multi-Backend UI Testing Suite
include(":tests")

// Custom GenericUI Gradle Plugin Module
include(":gradle-plugin")

// IntelliJ IDEA IDE Plugin Module for Creating & Managing GenericUI Projects
include(":idea-plugin")

// Automated Chrome vs. Alien Pixel-Parity Test Harness
include(":tools:alien-parity-harness")
