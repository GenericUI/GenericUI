rootProject.name = "GenericUI"

pluginManagement {
    fun realBuildDir(path: String): String =
        file(path).let { if (it.exists()) it.toPath().toRealPath().toString() else path }

    if (file("lib/knode/jest/gradle-plugin/build.gradle.kts").isFile) {
        includeBuild(realBuildDir("lib/knode/jest/gradle-plugin")) {
            name = if (gradle.parent == null) "knode-jest-gradle-plugin" else "genericui-knode-jest-gradle-plugin"
        }
    }
    if (file("lib/knode/npm-gradle-plugin/build.gradle.kts").isFile) {
        includeBuild(realBuildDir("lib/knode/npm-gradle-plugin")) {
            name = if (gradle.parent == null) "knode-npm-gradle-plugin" else "genericui-knode-npm-gradle-plugin"
        }
    }
    if (gradle.parent == null) {
        includeBuild(realBuildDir("lib/knode"))
    }
    if (gradle.parent == null && file("nodejs/codegen/settings.gradle.kts").isFile) {
        includeBuild(realBuildDir("nodejs/codegen"))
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
fun realDirFile(file: java.io.File): java.io.File =
    if (file.exists()) file.toPath().toRealPath().toFile() else file.canonicalFile

fun realBuildDir(path: String): String =
    file(path).let { if (it.exists()) it.toPath().toRealPath().toString() else path }

val selfDirCanonical = realDirFile(settingsDir)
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
                baseDir != null && generateSequence(baseDir) { it.parentFile }.take(5).any { dir ->
                    if (realDirFile(dir) == selfDirCanonical) return@any false
                    val parentSettingsFile = java.io.File(dir, "settings.gradle.kts")
                    val appliesGenericUiSettings = parentSettingsFile.isFile &&
                        parentSettingsFile.readText().contains("com.nexustools.genericui.settings")
                    !appliesGenericUiSettings && java.io.File(dir, "lib/knode/settings.gradle.kts").isFile
                }
            } catch (_: Throwable) {
                false
            }
        }
        parentGradle = parentGradle.parent
    }
    found
}
val parentHasNjsBuild = run {
    var found = false
    var parentGradle = gradle.parent
    while (parentGradle != null && !found) {
        found = try {
            parentGradle.includedBuilds.any { it.name == "NJS" }
        } catch (_: Throwable) {
            false
        }
        if (!found) {
            found = try {
                val baseDir = parentGradle.startParameter.projectDir ?: parentGradle.startParameter.currentDir
                baseDir != null && generateSequence(baseDir) { it.parentFile }.take(5).any {
                    realDirFile(it) != selfDirCanonical && java.io.File(it, "lib/NJS/settings.gradle.kts").isFile
                }
            } catch (_: Throwable) {
                false
            }
        }
        parentGradle = parentGradle.parent
    }
    found
}
if (!parentHasKnodeBuild && file("lib/knode/jest/gradle-plugin/settings.gradle.kts").isFile) {
    val canonicalJestDir = realDirFile(file("lib/knode/jest/gradle-plugin"))
    val ancestorHasDirectJestPlugin = run {
        var p = gradle.parent
        var found = false
        while (p != null && !found) {
            found = runCatching {
                p.includedBuilds.any { realDirFile(it.projectDir) == canonicalJestDir }
            }.getOrElse { false }
            p = p.parent
        }
        found
    }
    if (!ancestorHasDirectJestPlugin) {
        val buildName = if (gradle.parent == null) "knode-jest-gradle-plugin" else "genericui-knode-jest-gradle-plugin"
        val selfIdentity = runCatching {
            gradle.javaClass.getMethod("getIdentityPath").invoke(gradle)?.toString()
        }.getOrNull().orEmpty().trimStart(':')
        val childIdentity = if (selfIdentity.isEmpty()) buildName else "$selfIdentity:$buildName"
        val rootHasDirectJestPlugin = run {
            var rootGradle = gradle
            while (rootGradle.parent != null) {
                rootGradle = rootGradle.parent!!
            }
            if (rootGradle == gradle) {
                false
            } else {
                runCatching {
                    rootGradle.includedBuilds.any { realDirFile(it.projectDir) == canonicalJestDir }
                }.getOrElse { false }
            }
        }
        val isPrimaryTarget = gradle.parent == null ||
            (!rootHasDirectJestPlugin && childIdentity == "GenericUI:genericui-knode-jest-gradle-plugin")
        val targetProjectPath = if (isPrimaryTarget) ":" else ":${childIdentity.replace(Regex("[^A-Za-z0-9_-]"), "_")}"
        includeBuild(realBuildDir("lib/knode/jest/gradle-plugin")) {
            name = buildName
            dependencySubstitution {
                substitute(module("com.nexustools.knode.jest:knode-jest-gradle-plugin")).using(project(targetProjectPath))
            }
        }
    }
}
if (!parentHasKnodeBuild && file("lib/knode/npm-gradle-plugin/settings.gradle.kts").isFile) {
    val canonicalNpmDir = realDirFile(file("lib/knode/npm-gradle-plugin"))
    val ancestorHasDirectNpmPlugin = run {
        var p = gradle.parent
        var found = false
        while (p != null && !found) {
            found = runCatching {
                p.includedBuilds.any { realDirFile(it.projectDir) == canonicalNpmDir }
            }.getOrElse { false }
            p = p.parent
        }
        found
    }
    if (!ancestorHasDirectNpmPlugin) {
        val buildName = if (gradle.parent == null) "knode-npm-gradle-plugin" else "genericui-knode-npm-gradle-plugin"
        val selfIdentity = runCatching {
            gradle.javaClass.getMethod("getIdentityPath").invoke(gradle)?.toString()
        }.getOrNull().orEmpty().trimStart(':')
        val childIdentity = if (selfIdentity.isEmpty()) buildName else "$selfIdentity:$buildName"
        val rootHasDirectNpmPlugin = run {
            var rootGradle = gradle
            while (rootGradle.parent != null) {
                rootGradle = rootGradle.parent!!
            }
            if (rootGradle == gradle) {
                false
            } else {
                runCatching {
                    rootGradle.includedBuilds.any { realDirFile(it.projectDir) == canonicalNpmDir }
                }.getOrElse { false }
            }
        }
        val isPrimaryTarget = gradle.parent == null ||
            (!rootHasDirectNpmPlugin && childIdentity == "GenericUI:genericui-knode-npm-gradle-plugin")
        val targetProjectPath = if (isPrimaryTarget) ":" else ":${childIdentity.replace(Regex("[^A-Za-z0-9_-]"), "_")}"
        includeBuild(realBuildDir("lib/knode/npm-gradle-plugin")) {
            name = buildName
            dependencySubstitution {
                substitute(module("com.nexustools.knode.npm:knode-npm-gradle-plugin")).using(project(targetProjectPath))
            }
        }
    }
}
if (!parentHasKnodeBuild && file("lib/knode/settings.gradle.kts").isFile) {
    includeBuild(realBuildDir("lib/knode"))
}
if (!parentHasNjsBuild && file("lib/NJS/settings.gradle.kts").isFile) {
    includeBuild(realBuildDir("lib/NJS"))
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
include(":extensions:graphics:svg:webview")
include(":extensions:graphics:canvas2d")
include(":extensions:graphics:canvas2d:dsl")
include(":extensions:graphics:canvas2d:alien")
include(":extensions:graphics:canvas2d:remote")
include(":extensions:graphics:canvas3d")
include(":extensions:graphics:canvas3d:dsl")
include(":extensions:graphics:canvas3d:alien")
include(":extensions:graphics:canvas3d:remote")
include(":extensions:graphics:canvas3d:webview")
include(":extensions:graphics:threejs")
include(":extensions:graphics:threejs:dsl")

// Physics
include(":extensions:physics:box2d")
include(":extensions:physics:box2d:dsl")
include(":extensions:physics:box3d")
include(":extensions:physics:box3d:dsl")

// Game & Input
include(":extensions:game:gamepad")
include(":extensions:game:gamepad:webview")
include(":extensions:game:engine")
include(":extensions:game:engine:dsl")
include(":extensions:game:engine2d")
include(":extensions:game:engine2d:dsl")
include(":extensions:game:engine3d")
include(":extensions:game:engine3d:dsl")

// Media
include(":extensions:media:media")
include(":extensions:media:media:overlay")
include(":extensions:media:media:dsl")
include(":extensions:media:media:remote")
include(":extensions:media:media:alien")
include(":extensions:media:media:webview")
include(":extensions:media:mediacontrols")
include(":extensions:media:capture")
include(":extensions:media:capture:webview")
include(":extensions:media:speech2text")
include(":extensions:media:speech2text:webview")
include(":extensions:graphics:xr")
include(":extensions:graphics:xr:webview")
include(":extensions:system:payments")
include(":extensions:system:payments:webview")
include(":extensions:media:text2speech")
include(":extensions:media:text2speech:remote")
include(":extensions:media:text2speech:webview")

// Data
include(":extensions:data:schema")
include(":extensions:data:schema:dsl")

// System
include(":extensions:system:serviceworker")
include(":extensions:system:serviceworker:webview")
include(":extensions:system:notifications")
include(":extensions:system:notifications:webview")
include(":extensions:system:servicenotifications")
include(":extensions:system:daemongui")
include(":extensions:system:daemongui:remote")
include(":extensions:system:pushnotifications")
include(":extensions:system:pushnotifications:webview")

// UI
include(":extensions:ui:dsl")
include(":extensions:ui:overlay")
include(":extensions:ui:overlay:dsl")
include(":extensions:ui:alien")
include(":extensions:ui:alien:dsl")
include(":extensions:ui:webview")
include(":extensions:ui:webview:dsl")
include(":extensions:ui:webview:websockets")
include(":extensions:ui:webview:webrtc")
include(":extensions:ui:webview:location")
include(":extensions:ui:webview:bluetooth")
include(":extensions:ui:webview:usb")
include(":extensions:ui:webview:webauthn")
include(":extensions:ui:webviewdevtools")
include(":extensions:ui:wysiwyg")
include(":extensions:ui:wysiwyg:dsl")
include(":extensions:ui:codeeditor")
include(":extensions:ui:codeeditor:dsl")
include(":extensions:ui:codeeditor:analysis")
include(":extensions:ui:codeeditor:analysis:dsl")
include(":extensions:ui:aichat")
include(":extensions:ui:aichat:dsl")
include(":extensions:ui:pip")
include(":extensions:ui:fontawesome")
include(":extensions:ui:remote")

// JestElectricRunner Multi-Backend UI Testing Suite
include(":tests")
include(":tests:android-host-harness")
include(":tests:web-runner")

// Custom GenericUI Gradle Plugin Module
include(":gradle-plugin")

// IntelliJ IDEA IDE Plugin Module for Creating & Managing GenericUI Projects
include(":idea-plugin")

// Automated Chrome vs. Alien Pixel-Parity Test Harness
include(":tools:alien-parity-harness")

// Node.js Bindings (Bridge Core, Backends, and Integration Tests)
if (gradle.parent == null && file("nodejs/bridge-core/build.gradle.kts").isFile) {
    include(":nodejs:bridge-core")
    for (backend in listOf("windows", "macos", "gtk", "kde", "curses", "swing")) {
        if (file("nodejs/bridge-backends/$backend/build.gradle.kts").isFile) {
            include(":nodejs:bridge-backends:$backend")
        }
    }
    val bridgeExtensionsDir = file("nodejs/bridge-extensions")
    if (bridgeExtensionsDir.isDirectory) {
        bridgeExtensionsDir
            .listFiles()
            ?.filter { it.isDirectory && it.resolve("build.gradle.kts").isFile }
            ?.sortedBy { it.name }
            ?.forEach { dir ->
                include(":nodejs:bridge-extensions:${dir.name}")
            }
    }
}
if (gradle.parent == null && file("nodejs/tests/build.gradle.kts").isFile) {
    include(":nodejs:tests")
}
