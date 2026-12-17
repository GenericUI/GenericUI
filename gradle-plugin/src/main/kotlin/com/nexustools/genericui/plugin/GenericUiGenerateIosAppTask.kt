package com.nexustools.genericui.plugin

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import java.io.File

/**
 * Generates a self-contained Swift/Xcode iOS or iPadOS host application project (`build/genericui/iosApp/`
 * or `build/genericui/ipadosApp/`) that embeds the Kotlin/Native framework (`MainViewController()`)
 * inside a SwiftUI `@main` application (`iOSApp.swift` + `ContentView.swift` + `Info.plist` +
 * `Assets.xcassets/AppIcon.appiconset` + `project.yml` + `<app>.xcodeproj/project.pbxproj`).
 */
abstract class GenericUiGenerateIosAppTask : DefaultTask() {

    @get:Input
    abstract val iosEnabled: Property<Boolean>

    @get:Input
    abstract val projectRootPath: Property<String>

    @get:Input
    abstract val baseName: Property<String>

    @get:Input
    abstract val appName: Property<String>

    @get:Input
    abstract val appId: Property<String>

    @get:Input
    abstract val appVersion: Property<String>

    @get:Input
    @get:Optional
    abstract val buildVersion: Property<String>

    @get:Input
    @get:Optional
    abstract val gitHash: Property<String>

    @get:Input
    @get:Optional
    abstract val copyright: Property<String>

    @get:Input
    @get:Optional
    abstract val frameworkName: Property<String>

    @get:Input
    @get:Optional
    abstract val minimumOsVersion: Property<String>

    @get:Input
    @get:Optional
    abstract val supportedOrientations: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val deviceFamily: Property<Int>

    @get:Input
    @get:Optional
    abstract val frameworkSearchSubdirDebug: Property<String>

    @get:Input
    @get:Optional
    abstract val frameworkSearchSubdirRelease: Property<String>

    @get:Input
    @get:Optional
    abstract val iconPath: Property<String>

    @get:Input
    @get:Optional
    abstract val fallbackIconPath: Property<String>

    @get:Input
    @get:Optional
    abstract val appleIconExplicitlyProvided: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val projectBuildPath: Property<String>

    @get:Input
    @get:Optional
    abstract val enabledExtensionModulePaths: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val extensionOptions: org.gradle.api.provider.MapProperty<String, String>

    @get:Input
    @get:Optional
    abstract val pureUiKitHost: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val stripSymbols: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val deadStrip: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val stripDebugData: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val pruneUnreferencedResources: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val keepResources: ListProperty<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    init {
        deviceFamily.convention(DEVICE_FAMILY_IPHONE)
        extensionOptions.convention(emptyMap())
        frameworkSearchSubdirDebug.convention("debugFramework")
        frameworkSearchSubdirRelease.convention("releaseFramework")
        appleIconExplicitlyProvided.convention(false)
        pureUiKitHost.convention(false)
        stripSymbols.convention(true)
        deadStrip.convention(true)
        stripDebugData.convention(true)
        pruneUnreferencedResources.convention(true)
        keepResources.convention(emptyList())
    }

    @TaskAction
    fun generateIosApp() {
        val outDir = outputDirectory.get().asFile
        if (!iosEnabled.getOrElse(true)) {
            outDir.mkdirs()
            return
        }

        val resolvedBaseName = baseName.orNull?.trim().orEmpty().ifEmpty { "GenericUiApp" }
        val resolvedAppName = appName.orNull?.trim().orEmpty().ifEmpty { resolvedBaseName }
        val resolvedAppId = appId.orNull?.trim().orEmpty().ifEmpty { "com.nexustools.genericui.app" }
        val resolvedAppVersion = appVersion.orNull?.trim().orEmpty().ifEmpty { "1.0.0" }
        val resolvedCopyright = copyright.orNull?.trim().orEmpty().ifEmpty {
            GenericUiVariantResolver.deriveDefaultCopyright(
                packageName = null,
                appId = resolvedAppId
            )
        }
        val resolvedFramework = sanitizeFrameworkName(
            frameworkName.orNull?.trim().orEmpty().ifEmpty { resolvedBaseName }
        )
        val resolvedMinOs = minimumOsVersion.orNull?.trim().orEmpty().ifEmpty { DEFAULT_MIN_IOS_VERSION }
        val resolvedOrientations = supportedOrientations.orNull
            ?.filter { it.isNotBlank() }
            ?.ifEmpty { null }
            ?: DEFAULT_ORIENTATIONS
        val resolvedDeviceFamily = deviceFamily.getOrElse(DEVICE_FAMILY_IPHONE)
        val debugFwDir = frameworkSearchSubdirDebug.orNull?.trim().orEmpty().ifEmpty { "debugFramework" }
        val releaseFwDir = frameworkSearchSubdirRelease.orNull?.trim().orEmpty().ifEmpty { "releaseFramework" }
        val rootDir = projectRootPath.orNull?.trim()?.takeIf { it.isNotEmpty() }?.let { File(it) }
        val buildDir = projectBuildPath.orNull?.trim()?.takeIf { it.isNotEmpty() }?.let { File(it) }
            ?: rootDir?.let { File(it, "build") }
        val backendDirName = if (resolvedDeviceFamily == DEVICE_FAMILY_IPAD) "ipados" else "ios"
        val compiledBackendResDir = buildDir?.let {
            File(it, "generated/genericui/resources/backends/$backendDirName").takeIf { d -> d.isDirectory }
        }

        generateIosHostProject(
            outputDir = outDir,
            appName = resolvedAppName,
            appId = resolvedAppId,
            appVersion = resolvedAppVersion,
            buildVersion = buildVersion.orNull?.trim().orEmpty(),
            gitHash = gitHash.orNull?.trim().orEmpty(),
            frameworkName = resolvedFramework,
            minimumOsVersion = resolvedMinOs,
            orientations = resolvedOrientations,
            deviceFamily = resolvedDeviceFamily,
            frameworkSearchSubdirDebug = debugFwDir,
            frameworkSearchSubdirRelease = releaseFwDir,
            projectRootDir = rootDir,
            iconPath = iconPath.orNull,
            fallbackIconPath = fallbackIconPath.orNull,
            appleIconExplicitlyProvided = appleIconExplicitlyProvided.getOrElse(false),
            enabledExtensionModulePaths = enabledExtensionModulePaths.orNull.orEmpty(),
            extensionOptions = extensionOptions.getOrElse(emptyMap()),
            compiledBackendResourceDir = compiledBackendResDir,
            copyright = resolvedCopyright,
            pureUiKitHost = pureUiKitHost.getOrElse(false),
            stripSymbols = stripSymbols.getOrElse(true),
            deadStrip = deadStrip.getOrElse(true),
            stripDebugData = stripDebugData.getOrElse(true),
            pruneUnreferencedResources = pruneUnreferencedResources.getOrElse(true),
            keepResources = keepResources.orNull.orEmpty()
        )
    }

    companion object {
        const val DEFAULT_MIN_IOS_VERSION: String = "15.0"
        const val DEVICE_FAMILY_IPHONE: Int = 1
        const val DEVICE_FAMILY_IPAD: Int = 2

        val DEFAULT_ORIENTATIONS: List<String> = listOf(
            "UIInterfaceOrientationPortrait",
            "UIInterfaceOrientationLandscapeLeft",
            "UIInterfaceOrientationLandscapeRight",
            "UIInterfaceOrientationPortraitUpsideDown"
        )

        /**
         * Sanitizes an arbitrary project/base name into a valid Swift/Clang module identifier.
         */
        fun sanitizeFrameworkName(rawName: String): String {
            val cleaned = buildString {
                var capitalizeNext = true
                for (ch in rawName.trim()) {
                    if (ch.isLetterOrDigit()) {
                        append(if (capitalizeNext) ch.uppercaseChar() else ch)
                        capitalizeNext = false
                    } else {
                        capitalizeNext = true
                    }
                }
            }
            if (cleaned.isEmpty()) return "GenericUiApp"
            return if (cleaned.first().isDigit()) "App$cleaned" else cleaned
        }

        /**
         * Generates the complete Swift/Xcode host project (`Info.plist`, `iOSApp.swift`,
         * `ContentView.swift`, `Assets.xcassets/AppIcon.appiconset`, `project.yml`, and
         * `<xcodeProjName>.xcodeproj/project.pbxproj`) inside [outputDir].
         */
        fun generateIosHostProject(
            outputDir: File,
            appName: String,
            appId: String,
            appVersion: String,
            frameworkName: String = "GenericUiApp",
            minimumOsVersion: String = DEFAULT_MIN_IOS_VERSION,
            orientations: List<String> = DEFAULT_ORIENTATIONS,
            deviceFamily: Int = DEVICE_FAMILY_IPHONE,
            frameworkSearchSubdirDebug: String = "debugFramework",
            frameworkSearchSubdirRelease: String = "releaseFramework",
            projectRootDir: File? = null,
            iconPath: String? = null,
            fallbackIconPath: String? = null,
            appleIconExplicitlyProvided: Boolean = false,
            enabledExtensionModulePaths: List<String> = emptyList(),
            extensionOptions: Map<String, String> = emptyMap(),
            compiledBackendResourceDir: File? = null,
            copyright: String = "",
            buildVersion: String = "",
            gitHash: String = "",
            pureUiKitHost: Boolean = false,
            stripSymbols: Boolean = true,
            deadStrip: Boolean = true,
            stripDebugData: Boolean = true,
            pruneUnreferencedResources: Boolean = true,
            keepResources: List<String> = emptyList()
        ): List<File> {
            outputDir.mkdirs()
            val sanitizedFramework = sanitizeFrameworkName(frameworkName)
            val xcodeProjName = if (deviceFamily == DEVICE_FAMILY_IPAD) "ipadosApp" else "iosApp"
            val resolvedAppleBuildVersion = GenericUiGitVersionResolver.resolveNumericAppleBuildVersion(
                version = appVersion,
                buildVersion = buildVersion
            )
            val generatedFiles = mutableListOf<File>()

            val appleContributions = collectAppleContributions(
                appName = appName,
                appId = appId,
                appVersion = appVersion,
                enabledExtensionModulePaths = enabledExtensionModulePaths,
                projectRootDir = projectRootDir,
                extensionOptions = extensionOptions
            )
            val entitlements = linkedMapOf<String, Any>()
            for (c in appleContributions) {
                entitlements.putAll(c.entitlements)
            }
            val entitlementsFileName = if (entitlements.isNotEmpty()) {
                "${sanitizedFramework}.entitlements"
            } else {
                null
            }

            val infoPlistFile = File(outputDir, "Info.plist")
            infoPlistFile.writeText(
                renderInfoPlist(
                    appName = appName,
                    appId = appId,
                    appVersion = appVersion,
                    buildVersion = resolvedAppleBuildVersion,
                    gitHash = gitHash,
                    orientations = orientations,
                    deviceFamily = deviceFamily,
                    enabledExtensionModulePaths = enabledExtensionModulePaths,
                    extensionOptions = extensionOptions,
                    projectRootDir = projectRootDir,
                    copyright = copyright,
                    appleContributionsOverride = appleContributions
                ),
                Charsets.UTF_8
            )
            generatedFiles.add(infoPlistFile)

            if (entitlementsFileName != null) {
                val entitlementsFile = File(outputDir, entitlementsFileName)
                entitlementsFile.writeText(renderEntitlementsPlist(entitlements), Charsets.UTF_8)
                generatedFiles.add(entitlementsFile)
            }

            val appDelegateBridgeMethods =
                com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
                    .collectAppDelegateBridgeMethods(
                        com.nexustools.genericui.plugin.spi.ExtensionBuildContext(
                            projectRootDir = projectRootDir ?: File("."),
                            projectName = appName,
                            appId = appId,
                            appName = appName,
                            appVersion = appVersion,
                            baseName = frameworkName,
                            generatedPackageName = appId,
                            enabledExtensionModulePaths = enabledExtensionModulePaths
                                .map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
                            extensionOptions = extensionOptions
                        )
                    )
            if (pureUiKitHost) {
                File(outputDir, "iOSApp.swift").takeIf { it.isFile }?.delete()
                File(outputDir, "ContentView.swift").takeIf { it.isFile }?.delete()
                val appDelegateFile = File(outputDir, "AppDelegate.swift")
                appDelegateFile.writeText(
                    renderPureUiKitAppDelegateSwift(
                        frameworkName = sanitizedFramework,
                        deviceFamily = deviceFamily,
                        appDelegateBridgeMethods = appDelegateBridgeMethods
                    ),
                    Charsets.UTF_8
                )
                generatedFiles.add(appDelegateFile)
            } else {
                File(outputDir, "AppDelegate.swift").takeIf { it.isFile }?.delete()
                val iosAppSwiftFile = File(outputDir, "iOSApp.swift")
                iosAppSwiftFile.writeText(
                    renderIosAppSwift(
                        frameworkName = sanitizedFramework,
                        appDelegateBridgeMethods = appDelegateBridgeMethods
                    ),
                    Charsets.UTF_8
                )
                generatedFiles.add(iosAppSwiftFile)

                val contentViewSwiftFile = File(outputDir, "ContentView.swift")
                contentViewSwiftFile.writeText(
                    renderContentViewSwift(
                        frameworkName = sanitizedFramework,
                        deviceFamily = deviceFamily
                    ),
                    Charsets.UTF_8
                )
                generatedFiles.add(contentViewSwiftFile)
            }

            val xcassetsDir = File(outputDir, "Assets.xcassets").apply { mkdirs() }
            val xcassetsContents = File(xcassetsDir, "Contents.json")
            xcassetsContents.writeText(
                """
                {
                  "info": { "version": 1, "author": "genericui" }
                }
                """.trimIndent() + "\n",
                Charsets.UTF_8
            )
            generatedFiles.add(xcassetsContents)

            val appIconSetDir = File(xcassetsDir, "AppIcon.appiconset").apply { mkdirs() }
            val sourceIconFile = resolveIconCandidateFile(projectRootDir, iconPath, fallbackIconPath)
            val generatedIconPng = GenericUiDefaultIconProvider.ensurePngFromSourceOrDefault(
                sourceIconFile = sourceIconFile,
                projectRootDir = projectRootDir,
                outputDir = appIconSetDir,
                fileName = GenericUiDefaultIconProvider.DEFAULT_ICON_PNG_FILE_NAME,
                wrapInAppleTile = !appleIconExplicitlyProvided,
                fullBleedSquare = true,
                requestedSizeOverride = 1024
            )
            generatedFiles.add(generatedIconPng)

            val appIconContents = File(appIconSetDir, "Contents.json")
            appIconContents.writeText(
                """
                {
                  "images": [
                    {
                      "filename": "icon.png",
                      "idiom": "universal",
                      "platform": "ios",
                      "size": "1024x1024"
                    }
                  ],
                  "info": { "version": 1, "author": "genericui" }
                }
                """.trimIndent() + "\n",
                Charsets.UTF_8
            )
            generatedFiles.add(appIconContents)

            val resourcesGuiDir = File(outputDir, "Resources/gui").apply {
                if (exists()) deleteRecursively()
                mkdirs()
            }
            val resourcesAppDir = File(outputDir, "Resources/app").apply {
                if (exists()) deleteRecursively()
                mkdirs()
            }
            if (compiledBackendResourceDir != null && compiledBackendResourceDir.isDirectory) {
                val compiledXcassetsDir = File(compiledBackendResourceDir, "Assets.xcassets")
                if (compiledXcassetsDir.isDirectory) {
                    compiledXcassetsDir.listFiles()?.forEach { child ->
                        if (child.name == "AppIcon.appiconset" || child.name == "Contents.json") return@forEach
                        if (isExcludedIosBundleEntry(child)) return@forEach
                        val target = File(xcassetsDir, child.name)
                        if (child.isDirectory) {
                            copyFilteredIosBundleDirectory(child, target)
                        } else if (child.isFile) {
                            child.copyTo(target, overwrite = true)
                        }
                    }
                }
                val compiledGuiDir = File(compiledBackendResourceDir, "gui")
                if (compiledGuiDir.isDirectory) {
                    copyFilteredIosBundleDirectory(compiledGuiDir, resourcesGuiDir)
                }
                val compiledAppDir = File(compiledBackendResourceDir, "app")
                if (compiledAppDir.isDirectory) {
                    copyFilteredIosBundleDirectory(compiledAppDir, resourcesAppDir)
                }
                val compiledLprojDir = File(compiledBackendResourceDir, "en.lproj")
                if (compiledLprojDir.isDirectory) {
                    copyFilteredIosBundleDirectory(compiledLprojDir, File(outputDir, "en.lproj"))
                }
            }

            if (pruneUnreferencedResources) {
                val platformName = if (deviceFamily == DEVICE_FAMILY_IPAD) "ipados" else "ios"
                val pruneScriptFile = File(outputDir, "prune-genericui-resources.sh")
                pruneScriptFile.writeText(
                    GenericUiIosResourcePruner.renderXcodePostLinkPruneScript(
                        platformName = platformName,
                        keepResources = keepResources
                    ),
                    Charsets.UTF_8
                )
                pruneScriptFile.setExecutable(true, false)
                generatedFiles.add(pruneScriptFile)
            }

            val projectYmlFile = File(outputDir, "project.yml")
            projectYmlFile.writeText(
                renderProjectYml(
                    appName = appName,
                    appId = appId,
                    appVersion = appVersion,
                    frameworkName = sanitizedFramework,
                    minimumOsVersion = minimumOsVersion,
                    deviceFamily = deviceFamily,
                    projectName = xcodeProjName,
                    frameworkSearchSubdirDebug = frameworkSearchSubdirDebug,
                    frameworkSearchSubdirRelease = frameworkSearchSubdirRelease,
                    buildVersion = resolvedAppleBuildVersion,
                    entitlementsFileName = entitlementsFileName,
                    pureUiKitHost = pureUiKitHost,
                    stripSymbols = stripSymbols,
                    deadStrip = deadStrip,
                    stripDebugData = stripDebugData,
                    pruneUnreferencedResources = pruneUnreferencedResources,
                    keepResources = keepResources
                ),
                Charsets.UTF_8
            )
            generatedFiles.add(projectYmlFile)

            val xcodeProjDir = File(outputDir, "$xcodeProjName.xcodeproj").apply { mkdirs() }
            val pbxprojFile = File(xcodeProjDir, "project.pbxproj")
            pbxprojFile.writeText(
                renderPbxproj(
                    appName = appName,
                    appId = appId,
                    appVersion = appVersion,
                    frameworkName = sanitizedFramework,
                    minimumOsVersion = minimumOsVersion,
                    deviceFamily = deviceFamily,
                    projectName = xcodeProjName,
                    frameworkSearchSubdirDebug = frameworkSearchSubdirDebug,
                    frameworkSearchSubdirRelease = frameworkSearchSubdirRelease,
                    buildVersion = resolvedAppleBuildVersion,
                    entitlementsFileName = entitlementsFileName,
                    pureUiKitHost = pureUiKitHost,
                    stripSymbols = stripSymbols,
                    deadStrip = deadStrip,
                    stripDebugData = stripDebugData,
                    pruneUnreferencedResources = pruneUnreferencedResources,
                    keepResources = keepResources
                ),
                Charsets.UTF_8
            )
            generatedFiles.add(pbxprojFile)

            return generatedFiles
        }

        private fun resolveIconCandidateFile(
            projectRootDir: File?,
            configuredPath: String?,
            fallbackPath: String? = null
        ): File? {
            fun resolveCandidate(rawPath: String?): File? {
                val trimmed = rawPath?.trim()?.takeIf { it.isNotEmpty() } ?: return null
                return File(trimmed).let {
                    if (it.isAbsolute || projectRootDir == null) it else File(projectRootDir, trimmed)
                }
            }

            val candidates = linkedSetOf<File>()
            resolveCandidate(configuredPath)?.let { candidates.add(it.absoluteFile.normalize()) }
            resolveCandidate(fallbackPath)?.let { candidates.add(it.absoluteFile.normalize()) }
            if (projectRootDir != null) {
                val fallbackRelPaths = listOf(
                    "src/commonMain/resources/mipmap/ic_launcher.png",
                    "src/commonMain/resources/drawable/ic_launcher.png",
                    "src/commonMain/resources/icon.svg",
                    "src/commonMain/resources/icon.png",
                    "src/commonMain/resources/icon.ico",
                    "src/commonMain/resources/favicon.ico",
                    "icon.svg",
                    "icon.png",
                    "icon.ico"
                )
                for (relPath in fallbackRelPaths) {
                    candidates.add(File(projectRootDir, relPath).absoluteFile.normalize())
                }
            }
            return candidates.firstOrNull { candidate ->
                candidate.exists() &&
                    candidate.isFile &&
                    GenericUiDefaultIconProvider.decodeImageFromFile(candidate) != null
            }
        }

        private fun collectAppleContributions(
            appName: String,
            appId: String,
            appVersion: String,
            enabledExtensionModulePaths: List<String>,
            projectRootDir: File?,
            extensionOptions: Map<String, String>
        ): List<com.nexustools.genericui.plugin.spi.AppleMobileExtensionContribution> {
            val normalizedExtensions = enabledExtensionModulePaths.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            val discoveredFrags = if (projectRootDir != null) {
                GenericUiFragmentScanner.scanProject(projectRootDir)
            } else {
                emptyList()
            }
            val discoveredSyms = if (projectRootDir != null && normalizedExtensions.isNotEmpty()) {
                val scanSpecs = com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
                    .allAnnotationScanSpecs(normalizedExtensions, projectRootDir)
                GenericUiFragmentScanner.scanProjectSymbols(projectRootDir, scanSpecs)
            } else {
                emptyList()
            }
            return com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
                .collectAppleMobileContributions(
                    com.nexustools.genericui.plugin.spi.ExtensionBuildContext(
                        projectRootDir = projectRootDir ?: File("."),
                        projectName = appName,
                        appId = appId,
                        appName = appName,
                        appVersion = appVersion,
                        baseName = appName,
                        generatedPackageName = "",
                        enabledExtensionModulePaths = normalizedExtensions,
                        discoveredFragments = discoveredFrags,
                        discoveredSymbols = discoveredSyms,
                        extensionOptions = extensionOptions
                    )
                )
        }

        fun renderEntitlementsPlist(entitlements: Map<String, Any>): String = buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            appendLine("""<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">""")
            appendLine("""<plist version="1.0">""")
            appendLine("""<dict>""")
            for ((k, v) in entitlements) {
                appendLine("    <key>${escapeXml(k)}</key>")
                appendPlistValue(this, indent = "    ", value = v)
            }
            appendLine("""</dict>""")
            appendLine("""</plist>""")
        }

        private fun appendPlistValue(sb: StringBuilder, indent: String, value: Any) {
            when (value) {
                is Boolean -> sb.appendLine(if (value) "$indent<true/>" else "$indent<false/>")
                is Int, is Long -> sb.appendLine("$indent<integer>$value</integer>")
                is Map<*, *> -> {
                    if (value.isEmpty()) {
                        sb.appendLine("$indent<dict/>")
                    } else {
                        sb.appendLine("$indent<dict>")
                        for ((k, v) in value) {
                            if (k != null && v != null) {
                                sb.appendLine("$indent    <key>${escapeXml(k.toString())}</key>")
                                appendPlistValue(sb, "$indent    ", v)
                            }
                        }
                        sb.appendLine("$indent</dict>")
                    }
                }
                is Collection<*> -> {
                    if (value.isEmpty()) {
                        sb.appendLine("$indent<array/>")
                    } else {
                        sb.appendLine("$indent<array>")
                        for (item in value) {
                            if (item != null) {
                                appendPlistValue(sb, "$indent    ", item)
                            }
                        }
                        sb.appendLine("$indent</array>")
                    }
                }
                else -> sb.appendLine("$indent<string>${escapeXml(value.toString())}</string>")
            }
        }

        fun renderInfoPlist(
            appName: String,
            appId: String,
            appVersion: String,
            orientations: List<String> = DEFAULT_ORIENTATIONS,
            deviceFamily: Int = DEVICE_FAMILY_IPHONE,
            enabledExtensionModulePaths: List<String> = emptyList(),
            projectRootDir: File? = null,
            extensionOptions: Map<String, String> = emptyMap(),
            copyright: String = "",
            buildVersion: String = "",
            gitHash: String = "",
            appleContributionsOverride: List<com.nexustools.genericui.plugin.spi.AppleMobileExtensionContribution>? = null
        ): String {
            val orientationEntries = orientations.joinToString("\n") {
                "        <string>${escapeXml(it)}</string>"
            }
            val normalizedExtensions = enabledExtensionModulePaths.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            val appleContributions = appleContributionsOverride ?: collectAppleContributions(
                appName = appName,
                appId = appId,
                appVersion = appVersion,
                enabledExtensionModulePaths = enabledExtensionModulePaths,
                projectRootDir = projectRootDir,
                extensionOptions = extensionOptions
            )
            val backgroundModes = linkedSetOf<String>()
            appleContributions.flatMap { it.backgroundModes }
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach { backgroundModes.add(it) }
            val userActivityTypes = appleContributions.flatMap { it.userActivityTypes }
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            val extraPlistEntries = linkedMapOf<String, Any>()
            for (c in appleContributions) {
                extraPlistEntries.putAll(c.infoPlistEntries)
            }

            val trimmedCopyright = copyright.trim()
            val trimmedGitHash = gitHash.trim()
            val effectiveAppleBuildVersion = if (buildVersion.trim() == trimmedGitHash) "" else buildVersion
            val resolvedPlistBuildVersion = GenericUiGitVersionResolver.resolveNumericAppleBuildVersion(
                version = appVersion,
                buildVersion = effectiveAppleBuildVersion
            )
            val fullVersionWithHash = GenericUiGitVersionResolver.formatVersionWithGitHash(
                version = appVersion,
                gitHash = trimmedGitHash
            )
            val backgroundModesBlock = buildString {
                if (trimmedCopyright.isNotEmpty()) {
                    appendLine("    <key>NSHumanReadableCopyright</key>")
                    appendLine("    <string>${escapeXml(trimmedCopyright)}</string>")
                }
                if (trimmedGitHash.isNotEmpty()) {
                    appendLine("    <key>GenericUIGitCommit</key>")
                    appendLine("    <string>${escapeXml(trimmedGitHash)}</string>")
                    appendLine("    <key>GenericUIFullVersion</key>")
                    appendLine("    <string>${escapeXml(fullVersionWithHash)}</string>")
                }
                if (backgroundModes.isNotEmpty()) {
                    appendLine("    <key>UIBackgroundModes</key>")
                    appendLine("    <array>")
                    for (mode in backgroundModes) {
                        appendLine("        <string>${escapeXml(mode)}</string>")
                    }
                    appendLine("    </array>")
                }
                if (userActivityTypes.isNotEmpty()) {
                    appendLine("    <key>NSUserActivityTypes</key>")
                    appendLine("    <array>")
                    for (ua in userActivityTypes) {
                        appendLine("        <string>${escapeXml(ua)}</string>")
                    }
                    appendLine("    </array>")
                }
                for ((k, v) in extraPlistEntries) {
                    appendLine("    <key>${escapeXml(k)}</key>")
                    appendPlistValue(this, indent = "    ", value = v)
                }
            }
            return """
                |<?xml version="1.0" encoding="UTF-8"?>
                |<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
                |<plist version="1.0">
                |<dict>
                |    <key>CFBundleDevelopmentRegion</key>
                |    <string>en</string>
                |    <key>CFBundleDisplayName</key>
                |    <string>${escapeXml(appName)}</string>
                |    <key>CFBundleExecutable</key>
                |    <string>$(EXECUTABLE_NAME)</string>
                |    <key>CFBundleIconName</key>
                |    <string>AppIcon</string>
                |    <key>CFBundleIdentifier</key>
                |    <string>${escapeXml(appId)}</string>
                |    <key>CFBundleInfoDictionaryVersion</key>
                |    <string>6.0</string>
                |    <key>CFBundleName</key>
                |    <string>${escapeXml(appName)}</string>
                |    <key>CFBundlePackageType</key>
                |    <string>APPL</string>
                |    <key>CFBundleShortVersionString</key>
                |    <string>${escapeXml(appVersion)}</string>
                |    <key>CFBundleVersion</key>
                |    <string>${escapeXml(resolvedPlistBuildVersion)}</string>
                |    <key>LSRequiresIPhoneOS</key>
                |    <true/>
                |    <key>UIDeviceFamily</key>
                |    <array>
                |        <integer>$deviceFamily</integer>
                |    </array>
                |    <key>CADisableMinimumFrameDurationOnPhone</key>
                |    <true/>
                |    <key>UIApplicationSupportsIndirectInputEvents</key>
                |    <true/>
                |    <key>UILaunchScreen</key>
                |    <dict/>
                |    <key>UIRequiredDeviceCapabilities</key>
                |    <array>
                |        <string>arm64</string>
                |    </array>
                |    <key>UISupportedInterfaceOrientations</key>
                |    <array>
                |$orientationEntries
                |    </array>
                |    <key>UISupportedInterfaceOrientations~ipad</key>
                |    <array>
                |$orientationEntries
                |    </array>
                |$backgroundModesBlock</dict>
                |</plist>
                |
            """.trimMargin()
        }

        fun renderIosAppSwift(
            frameworkName: String = "GenericUiApp",
            appDelegateBridgeMethods: List<com.nexustools.genericui.plugin.spi.ExtensionAppDelegateBridgeMethod> = emptyList()
        ): String = buildString {
            appendLine("// AUTO-GENERATED BY GenericUI Gradle Plugin — DO NOT EDIT.")
            appendLine("import UIKit")
            appendLine("import SwiftUI")
            appendLine("import $frameworkName")
            appendLine()
            if (appDelegateBridgeMethods.isNotEmpty()) {
                appendLine("final class GenericUiIosAppDelegateAdaptor: NSObject, UIApplicationDelegate {")
                appDelegateBridgeMethods.forEachIndexed { idx, method ->
                    if (idx > 0) appendLine()
                    val sigLines = method.swiftDelegateSignature.trim().lines()
                    sigLines.forEachIndexed { sIdx, line ->
                        if (sIdx == sigLines.lastIndex) {
                            appendLine("    $line {")
                        } else {
                            appendLine("    $line")
                        }
                    }
                    for (bodyLine in method.swiftDelegateBody.trim().lines()) {
                        appendLine("        $bodyLine")
                    }
                    appendLine("    }")
                }
                appendLine("}")
                appendLine()
            }
            appendLine("@main")
            appendLine("struct iOSApp: App {")
            if (appDelegateBridgeMethods.isNotEmpty()) {
                appendLine("    @UIApplicationDelegateAdaptor(GenericUiIosAppDelegateAdaptor.self) var appDelegate")
                appendLine()
            }
            appendLine("    var body: some Scene {")
            appendLine("        WindowGroup {")
            appendLine("            ContentView()")
            appendLine("                .ignoresSafeArea()")
            appendLine("        }")
            appendLine("    }")
            appendLine("}")
            appendLine()
        }

        fun renderContentViewSwift(
            frameworkName: String,
            deviceFamily: Int = DEVICE_FAMILY_IPHONE
        ): String {
            val launcherFacade = if (deviceFamily == DEVICE_FAMILY_IPAD) {
                "GeneratedIpadosLauncherMainKt"
            } else {
                "GeneratedIosLauncherMainKt"
            }
            return """
                |// AUTO-GENERATED BY GenericUI Gradle Plugin — DO NOT EDIT.
                |import UIKit
                |import SwiftUI
                |import $frameworkName
                |
                |struct GenericUiHostViewController: UIViewControllerRepresentable {
                |    func makeUIViewController(context: Context) -> UIViewController {
                |        $launcherFacade.MainViewController()
                |    }
                |
                |    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
                |}
                |
                |struct ContentView: View {
                |    var body: some View {
                |        GenericUiHostViewController()
                |            .ignoresSafeArea()
                |    }
                |}
                |
            """.trimMargin()
        }

        fun renderPureUiKitAppDelegateSwift(
            frameworkName: String = "GenericUiApp",
            deviceFamily: Int = DEVICE_FAMILY_IPHONE,
            appDelegateBridgeMethods: List<com.nexustools.genericui.plugin.spi.ExtensionAppDelegateBridgeMethod> = emptyList()
        ): String = buildString {
            val launcherFacade = if (deviceFamily == DEVICE_FAMILY_IPAD) {
                "GeneratedIpadosLauncherMainKt"
            } else {
                "GeneratedIosLauncherMainKt"
            }
            appendLine("// AUTO-GENERATED BY GenericUI Gradle Plugin — DO NOT EDIT.")
            appendLine("import UIKit")
            appendLine("import $frameworkName")
            appendLine()
            appendLine("@main")
            appendLine("final class AppDelegate: UIResponder, UIApplicationDelegate {")
            appendLine("    var window: UIWindow?")
            appendLine()
            appendLine("    func application(")
            appendLine("        _ application: UIApplication,")
            appendLine("        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil")
            appendLine("    ) -> Bool {")
            appendLine("        let window = UIWindow(frame: UIScreen.main.bounds)")
            appendLine("        window.rootViewController = $launcherFacade.MainViewController()")
            appendLine("        window.makeKeyAndVisible()")
            appendLine("        self.window = window")
            appendLine("        return true")
            appendLine("    }")
            for (method in appDelegateBridgeMethods) {
                appendLine()
                val sigLines = method.swiftDelegateSignature.trim().lines()
                sigLines.forEachIndexed { sIdx, line ->
                    if (sIdx == sigLines.lastIndex) {
                        appendLine("    $line {")
                    } else {
                        appendLine("    $line")
                    }
                }
                for (bodyLine in method.swiftDelegateBody.trim().lines()) {
                    appendLine("        $bodyLine")
                }
                appendLine("    }")
            }
            appendLine("}")
            appendLine()
        }

        fun renderProjectYml(
            appName: String,
            appId: String,
            appVersion: String,
            frameworkName: String,
            minimumOsVersion: String = DEFAULT_MIN_IOS_VERSION,
            deviceFamily: Int = DEVICE_FAMILY_IPHONE,
            projectName: String = if (deviceFamily == DEVICE_FAMILY_IPAD) "ipadosApp" else "iosApp",
            frameworkSearchSubdirDebug: String = "debugFramework",
            frameworkSearchSubdirRelease: String = "releaseFramework",
            buildVersion: String = appVersion,
            entitlementsFileName: String? = null,
            pureUiKitHost: Boolean = false,
            stripSymbols: Boolean = true,
            deadStrip: Boolean = true,
            stripDebugData: Boolean = true,
            pruneUnreferencedResources: Boolean = true,
            keepResources: List<String> = emptyList()
        ): String {
            val entitlementsSettingLine = if (!entitlementsFileName.isNullOrBlank()) {
                "\n                |        CODE_SIGN_ENTITLEMENTS: \"$entitlementsFileName\""
            } else {
                ""
            }
            val hostModuleName = if (projectName.equals(frameworkName, ignoreCase = true)) {
                "${projectName}Host"
            } else {
                projectName
            }
            val swiftSourcesBlock = if (pureUiKitHost) {
                "      - AppDelegate.swift"
            } else {
                "      - iOSApp.swift\n                |      - ContentView.swift"
            }
            val releaseLdFlagsExtra = buildString {
                if (deadStrip) {
                    appendLine("            - \"-Wl,-dead_strip\"")
                    appendLine("            - \"-Wl,-dead_strip_dylibs\"")
                }
                if (pruneUnreferencedResources) {
                    appendLine("            - \"-Wl,-map,$(TARGET_TEMP_DIR)/genericui-linkmap.txt\"")
                }
            }.trimEnd()
            val releaseLdFlagsSection = if (releaseLdFlagsExtra.isNotEmpty()) {
                "\n                |          OTHER_LDFLAGS:\n                |            - \"$(inherited)\"\n                |            - \"-framework\"\n                |            - \"$frameworkName\"\n" +
                    releaseLdFlagsExtra.lines().joinToString("\n") { "                |${it}" }
            } else {
                ""
            }
            val postBuildBlock = if (pruneUnreferencedResources) {
                val platformName = if (deviceFamily == DEVICE_FAMILY_IPAD) "ipados" else "ios"
                val script = GenericUiIosResourcePruner.renderXcodePostLinkPruneScript(platformName, keepResources)
                    .replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                "\n                |    postBuildScripts:\n                |      - name: GenericUI Release Resource Prune\n                |        script: \"$script\""
            } else {
                ""
            }
            return """
                |# AUTO-GENERATED BY GenericUI Gradle Plugin — DO NOT EDIT.
                |name: $projectName
                |options:
                |  bundleIdPrefix: $appId
                |  deploymentTarget:
                |    iOS: "$minimumOsVersion"
                |targets:
                |  $projectName:
                |    type: application
                |    platform: iOS
                |    deploymentTarget: "$minimumOsVersion"
                |    sources:
                |$swiftSourcesBlock
                |      - Assets.xcassets
                |      - path: Resources/gui
                |        type: folder
                |      - path: Resources/app
                |        type: folder
                |    info:
                |      path: Info.plist
                |    settings:
                |      base:
                |        PRODUCT_NAME: "$appName"
                |        PRODUCT_MODULE_NAME: "$hostModuleName"
                |        PRODUCT_BUNDLE_IDENTIFIER: "$appId"
                |        MARKETING_VERSION: "$appVersion"
                |        CURRENT_PROJECT_VERSION: "$buildVersion"
                |        TARGETED_DEVICE_FAMILY: "$deviceFamily"
                |        ASSETCATALOG_COMPILER_APPICON_NAME: AppIcon$entitlementsSettingLine
                |        FRAMEWORK_SEARCH_PATHS:
                |          - "$(inherited)"
                |        "FRAMEWORK_SEARCH_PATHS[sdk=iphoneos*]":
                |          - "$(inherited)"
                |          - "$(SRCROOT)/../../bin/iosArm64/$frameworkSearchSubdirDebug"
                |          - "$(SRCROOT)/../../bin/iosArm64/$frameworkSearchSubdirRelease"
                |        "FRAMEWORK_SEARCH_PATHS[sdk=iphonesimulator*]":
                |          - "$(inherited)"
                |          - "$(SRCROOT)/../../bin/iosSimulatorArm64/$frameworkSearchSubdirDebug"
                |          - "$(SRCROOT)/../../bin/iosSimulatorArm64/$frameworkSearchSubdirRelease"
                |        OTHER_LDFLAGS:
                |          - "$(inherited)"
                |          - "-framework"
                |          - "$frameworkName"
                |      configs:
                |        Debug:
                |          DEBUG_INFORMATION_FORMAT: dwarf
                |          STRIP_INSTALLED_PRODUCT: NO
                |          COPY_PHASE_STRIP: NO
                |          ENABLE_TESTABILITY: YES
                |          DEAD_CODE_STRIPPING: NO
                |        Release:
                |          DEBUG_INFORMATION_FORMAT: dwarf-with-dsym
                |          DEPLOYMENT_POSTPROCESSING: YES
                |          STRIP_INSTALLED_PRODUCT: ${if (stripSymbols) "YES" else "NO"}
                |          SEPARATE_STRIP: ${if (stripSymbols) "YES" else "NO"}
                |          COPY_PHASE_STRIP: ${if (stripSymbols) "YES" else "NO"}
                |          STRIP_STYLE: all
                |          STRIP_SWIFT_SYMBOLS: ${if (stripSymbols) "YES" else "NO"}
                |          SWIFT_REFLECTION_METADATA_LEVEL: ${if (stripDebugData) "none" else "all"}
                |          ENABLE_TESTABILITY: NO
                |          VALIDATE_PRODUCT: YES
                |          SWIFT_OPTIMIZATION_LEVEL: "-Osize"
                |          SWIFT_COMPILATION_MODE: wholemodule
                |          GCC_OPTIMIZATION_LEVEL: s
                |          GCC_SYMBOLS_PRIVATE_EXTERN: YES
                |          LLVM_LTO: YES_THIN
                |          GCC_PREPROCESSOR_DEFINITIONS:
                |            - "NDEBUG=1"
                |            - "$(inherited)"
                |          DEAD_CODE_STRIPPING: ${if (deadStrip) "YES" else "NO"}
                |          ASSETCATALOG_COMPILER_OPTIMIZATION: space
                |          COMPRESS_PNG_FILES: YES
                |          STRIP_PNG_TEXT: YES
                |          REMOVE_HEADERS_FROM_EMBEDDED_BUNDLES: YES$releaseLdFlagsSection$postBuildBlock
                |
            """.trimMargin()
        }

        fun renderPbxproj(
            appName: String,
            appId: String,
            appVersion: String,
            frameworkName: String,
            minimumOsVersion: String = DEFAULT_MIN_IOS_VERSION,
            deviceFamily: Int = DEVICE_FAMILY_IPHONE,
            projectName: String = if (deviceFamily == DEVICE_FAMILY_IPAD) "ipadosApp" else "iosApp",
            frameworkSearchSubdirDebug: String = "debugFramework",
            frameworkSearchSubdirRelease: String = "releaseFramework",
            buildVersion: String = appVersion,
            entitlementsFileName: String? = null,
            pureUiKitHost: Boolean = false,
            stripSymbols: Boolean = true,
            deadStrip: Boolean = true,
            stripDebugData: Boolean = true,
            pruneUnreferencedResources: Boolean = true,
            keepResources: List<String> = emptyList()
        ): String {
            val entitlementsFileRefLine = if (!entitlementsFileName.isNullOrBlank()) {
                "\n                |\t\tA20000080000000000000008 /* $entitlementsFileName */ = {isa = PBXFileReference; lastKnownFileType = text.plist.entitlements; path = $entitlementsFileName; sourceTree = \"<group>\"; };"
            } else {
                ""
            }
            val entitlementsGroupChildLine = if (!entitlementsFileName.isNullOrBlank()) {
                "\n                |\t\t\t\tA20000080000000000000008 /* $entitlementsFileName */,"
            } else {
                ""
            }
            val entitlementsBuildSettingLine = if (!entitlementsFileName.isNullOrBlank()) {
                "\n                |\t\t\t\tCODE_SIGN_ENTITLEMENTS = $entitlementsFileName;"
            } else {
                ""
            }
            val hostModuleName = if (projectName.equals(frameworkName, ignoreCase = true)) {
                "${projectName}Host"
            } else {
                projectName
            }
            val sourceBuildFilesSection = if (pureUiKitHost) {
                "\t\tA10000010000000000000001 /* AppDelegate.swift in Sources */ = {isa = PBXBuildFile; fileRef = A20000010000000000000001 /* AppDelegate.swift */; };"
            } else {
                "\t\tA10000010000000000000001 /* iOSApp.swift in Sources */ = {isa = PBXBuildFile; fileRef = A20000010000000000000001 /* iOSApp.swift */; };\n" +
                    "\t\tA10000020000000000000002 /* ContentView.swift in Sources */ = {isa = PBXBuildFile; fileRef = A20000020000000000000002 /* ContentView.swift */; };"
            }
            val sourceFileRefsSection = if (pureUiKitHost) {
                "\t\tA20000010000000000000001 /* AppDelegate.swift */ = {isa = PBXFileReference; lastKnownFileType = sourcecode.swift; path = AppDelegate.swift; sourceTree = \"<group>\"; };"
            } else {
                "\t\tA20000010000000000000001 /* iOSApp.swift */ = {isa = PBXFileReference; lastKnownFileType = sourcecode.swift; path = iOSApp.swift; sourceTree = \"<group>\"; };\n" +
                    "\t\tA20000020000000000000002 /* ContentView.swift */ = {isa = PBXFileReference; lastKnownFileType = sourcecode.swift; path = ContentView.swift; sourceTree = \"<group>\"; };"
            }
            val sourceGroupChildren = if (pureUiKitHost) {
                "\t\t\t\tA20000010000000000000001 /* AppDelegate.swift */,"
            } else {
                "\t\t\t\tA20000010000000000000001 /* iOSApp.swift */,\n" +
                    "\t\t\t\tA20000020000000000000002 /* ContentView.swift */,"
            }
            val sourcesBuildPhaseFiles = if (pureUiKitHost) {
                "\t\t\t\tA10000010000000000000001 /* AppDelegate.swift in Sources */,"
            } else {
                "\t\t\t\tA10000010000000000000001 /* iOSApp.swift in Sources */,\n" +
                    "\t\t\t\tA10000020000000000000002 /* ContentView.swift in Sources */,"
            }
            val prunePhaseRefLine = if (pruneUnreferencedResources) {
                "\n\t\t\t\tA50000030000000000000003 /* GenericUI Release Resource Prune */,"
            } else {
                ""
            }
            val pruneShellPhaseSection = if (pruneUnreferencedResources) {
                val platformName = if (deviceFamily == DEVICE_FAMILY_IPAD) "ipados" else "ios"
                val escapedScript = GenericUiIosResourcePruner.renderXcodePostLinkPruneScript(platformName, keepResources)
                    .replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                """
                |/* Begin PBXShellScriptBuildPhase section */
                |		A50000030000000000000003 /* GenericUI Release Resource Prune */ = {
                |			isa = PBXShellScriptBuildPhase;
                |			buildActionMask = 2147483647;
                |			files = (
                |			);
                |			inputPaths = (
                |			);
                |			name = "GenericUI Release Resource Prune";
                |			outputPaths = (
                |			);
                |			runOnlyForDeploymentPostprocessing = 0;
                |			shellPath = /bin/sh;
                |			shellScript = "$escapedScript";
                |		};
                |/* End PBXShellScriptBuildPhase section */
                |
                """.trimMargin()
            } else {
                ""
            }
            val releaseExtraLdFlags = buildString {
                if (deadStrip) {
                    appendLine("\t\t\t\t\t\"-Wl,-dead_strip\",")
                    appendLine("\t\t\t\t\t\"-Wl,-dead_strip_dylibs\",")
                }
                if (pruneUnreferencedResources) {
                    appendLine("\t\t\t\t\t\"-Wl,-map,$(TARGET_TEMP_DIR)/genericui-linkmap.txt\",")
                }
            }.trimEnd()
            val releaseExtraLdFlagsBlock = if (releaseExtraLdFlags.isNotEmpty()) "\n$releaseExtraLdFlags" else ""
            val stripFlag = if (stripSymbols) "YES" else "NO"
            val deadStripFlag = if (deadStrip) "YES" else "NO"
            val swiftReflectionLevel = if (stripDebugData) "none" else "all"
            return """
                |// !$*UTF8*$!
                |{
                |	archiveVersion = 1;
                |	classes = {
                |	};
                |	objectVersion = 56;
                |	objects = {
                |/* Begin PBXBuildFile section */
                |$sourceBuildFilesSection
                |		A10000030000000000000003 /* Assets.xcassets in Resources */ = {isa = PBXBuildFile; fileRef = A20000050000000000000005 /* Assets.xcassets */; };
                |		A10000040000000000000004 /* Resources/gui in Resources */ = {isa = PBXBuildFile; fileRef = A20000060000000000000006 /* Resources/gui */; };
                |		A10000050000000000000005 /* Resources/app in Resources */ = {isa = PBXBuildFile; fileRef = A20000070000000000000007 /* Resources/app */; };
                |/* End PBXBuildFile section */
                |
                |/* Begin PBXFileReference section */
                |$sourceFileRefsSection
                |		A20000030000000000000003 /* Info.plist */ = {isa = PBXFileReference; lastKnownFileType = text.plist.xml; path = Info.plist; sourceTree = "<group>"; };
                |		A20000040000000000000004 /* $projectName.app */ = {isa = PBXFileReference; explicitFileType = wrapper.application; includeInIndex = 0; path = $projectName.app; sourceTree = BUILT_PRODUCTS_DIR; };
                |		A20000050000000000000005 /* Assets.xcassets */ = {isa = PBXFileReference; lastKnownFileType = folder.assetcatalog; path = Assets.xcassets; sourceTree = "<group>"; };
                |		A20000060000000000000006 /* gui */ = {isa = PBXFileReference; lastKnownFileType = folder; name = gui; path = Resources/gui; sourceTree = "<group>"; };
                |		A20000070000000000000007 /* app */ = {isa = PBXFileReference; lastKnownFileType = folder; name = app; path = Resources/app; sourceTree = "<group>"; };$entitlementsFileRefLine
                |/* End PBXFileReference section */
                |
                |/* Begin PBXGroup section */
                |		A30000010000000000000001 = {
                |			isa = PBXGroup;
                |			children = (
                |$sourceGroupChildren
                |				A20000030000000000000003 /* Info.plist */,
                |				A20000050000000000000005 /* Assets.xcassets */,
                |				A20000060000000000000006 /* gui */,
                |				A20000070000000000000007 /* app */,$entitlementsGroupChildLine
                |				A20000040000000000000004 /* $projectName.app */,
                |			);
                |			sourceTree = "<group>";
                |		};
                |/* End PBXGroup section */
                |
                |/* Begin PBXNativeTarget section */
                |		A40000010000000000000001 /* $projectName */ = {
                |			isa = PBXNativeTarget;
                |			buildConfigurationList = A60000020000000000000002 /* Build configuration list for PBXNativeTarget "$projectName" */;
                |			buildPhases = (
                |				A50000010000000000000001 /* Sources */,
                |				A50000020000000000000002 /* Resources */,$prunePhaseRefLine
                |			);
                |			buildRules = (
                |			);
                |			dependencies = (
                |			);
                |			name = $projectName;
                |			productName = "$appName";
                |			productReference = A20000040000000000000004 /* $projectName.app */;
                |			productType = "com.apple.product-type.application";
                |		};
                |/* End PBXNativeTarget section */
                |
                |/* Begin PBXProject section */
                |		A70000010000000000000001 /* Project object */ = {
                |			isa = PBXProject;
                |			buildConfigurationList = A60000010000000000000001 /* Build configuration list for PBXProject "$projectName" */;
                |			compatibilityVersion = "Xcode 14.0";
                |			developmentRegion = en;
                |			hasScannedForEncodings = 0;
                |			knownRegions = (
                |				en,
                |				Base,
                |			);
                |			mainGroup = A30000010000000000000001;
                |			productRefGroup = A30000010000000000000001;
                |			projectDirPath = "";
                |			projectRoot = "";
                |			targets = (
                |				A40000010000000000000001 /* $projectName */,
                |			);
                |		};
                |/* End PBXProject section */
                |
                |/* Begin PBXResourcesBuildPhase section */
                |		A50000020000000000000002 /* Resources */ = {
                |			isa = PBXResourcesBuildPhase;
                |			buildActionMask = 2147483647;
                |			files = (
                |				A10000030000000000000003 /* Assets.xcassets in Resources */,
                |				A10000040000000000000004 /* Resources/gui in Resources */,
                |				A10000050000000000000005 /* Resources/app in Resources */,
                |			);
                |			runOnlyForDeploymentPostprocessing = 0;
                |		};
                |/* End PBXResourcesBuildPhase section */
                |
                |$pruneShellPhaseSection/* Begin PBXSourcesBuildPhase section */
                |		A50000010000000000000001 /* Sources */ = {
                |			isa = PBXSourcesBuildPhase;
                |			buildActionMask = 2147483647;
                |			files = (
                |$sourcesBuildPhaseFiles
                |			);
                |			runOnlyForDeploymentPostprocessing = 0;
                |		};
                |/* End PBXSourcesBuildPhase section */
                |
                |/* Begin XCBuildConfiguration section */
                |		A80000010000000000000001 /* Debug */ = {
                |			isa = XCBuildConfiguration;
                |			buildSettings = {
                |				ASSETCATALOG_COMPILER_APPICON_NAME = AppIcon;
                |				CLANG_ENABLE_MODULES = YES;$entitlementsBuildSettingLine
                |				COPY_PHASE_STRIP = NO;
                |				CURRENT_PROJECT_VERSION = "$buildVersion";
                |				DEAD_CODE_STRIPPING = NO;
                |				DEBUG_INFORMATION_FORMAT = dwarf;
                |				ENABLE_TESTABILITY = YES;
                |				FRAMEWORK_SEARCH_PATHS = (
                |					"$(inherited)",
                |				);
                |				"FRAMEWORK_SEARCH_PATHS[sdk=iphoneos*]" = (
                |					"$(inherited)",
                |					"$(SRCROOT)/../../bin/iosArm64/$frameworkSearchSubdirDebug",
                |				);
                |				"FRAMEWORK_SEARCH_PATHS[sdk=iphonesimulator*]" = (
                |					"$(inherited)",
                |					"$(SRCROOT)/../../bin/iosSimulatorArm64/$frameworkSearchSubdirDebug",
                |				);
                |				INFOPLIST_FILE = Info.plist;
                |				IPHONEOS_DEPLOYMENT_TARGET = $minimumOsVersion;
                |				LD_RUNPATH_SEARCH_PATHS = (
                |					"$(inherited)",
                |					"@executable_path/Frameworks",
                |				);
                |				MARKETING_VERSION = "$appVersion";
                |				OTHER_LDFLAGS = (
                |					"$(inherited)",
                |					"-framework",
                |					"$frameworkName",
                |				);
                |				PRODUCT_BUNDLE_IDENTIFIER = "$appId";
                |				PRODUCT_MODULE_NAME = "$hostModuleName";
                |				PRODUCT_NAME = "$appName";
                |				SDKROOT = iphoneos;
                |				STRIP_INSTALLED_PRODUCT = NO;
                |				SWIFT_VERSION = 5.0;
                |				TARGETED_DEVICE_FAMILY = "$deviceFamily";
                |			};
                |			name = Debug;
                |		};
                |		A80000020000000000000002 /* Release */ = {
                |			isa = XCBuildConfiguration;
                |			buildSettings = {
                |				ASSETCATALOG_COMPILER_APPICON_NAME = AppIcon;
                |				ASSETCATALOG_COMPILER_OPTIMIZATION = space;
                |				CLANG_ENABLE_MODULES = YES;$entitlementsBuildSettingLine
                |				COMPRESS_PNG_FILES = YES;
                |				COPY_PHASE_STRIP = $stripFlag;
                |				CURRENT_PROJECT_VERSION = "$buildVersion";
                |				DEAD_CODE_STRIPPING = $deadStripFlag;
                |				DEBUG_INFORMATION_FORMAT = "dwarf-with-dsym";
                |				DEPLOYMENT_POSTPROCESSING = YES;
                |				ENABLE_TESTABILITY = NO;
                |				FRAMEWORK_SEARCH_PATHS = (
                |					"$(inherited)",
                |				);
                |				"FRAMEWORK_SEARCH_PATHS[sdk=iphoneos*]" = (
                |					"$(inherited)",
                |					"$(SRCROOT)/../../bin/iosArm64/$frameworkSearchSubdirRelease",
                |				);
                |				"FRAMEWORK_SEARCH_PATHS[sdk=iphonesimulator*]" = (
                |					"$(inherited)",
                |					"$(SRCROOT)/../../bin/iosSimulatorArm64/$frameworkSearchSubdirRelease",
                |				);
                |				GCC_OPTIMIZATION_LEVEL = s;
                |				GCC_PREPROCESSOR_DEFINITIONS = (
                |					"NDEBUG=1",
                |					"$(inherited)",
                |				);
                |				GCC_SYMBOLS_PRIVATE_EXTERN = YES;
                |				INFOPLIST_FILE = Info.plist;
                |				IPHONEOS_DEPLOYMENT_TARGET = $minimumOsVersion;
                |				LD_RUNPATH_SEARCH_PATHS = (
                |					"$(inherited)",
                |					"@executable_path/Frameworks",
                |				);
                |				LLVM_LTO = YES_THIN;
                |				MARKETING_VERSION = "$appVersion";
                |				OTHER_LDFLAGS = (
                |					"$(inherited)",
                |					"-framework",
                |					"$frameworkName",$releaseExtraLdFlagsBlock
                |				);
                |				PRODUCT_BUNDLE_IDENTIFIER = "$appId";
                |				PRODUCT_MODULE_NAME = "$hostModuleName";
                |				PRODUCT_NAME = "$appName";
                |				REMOVE_HEADERS_FROM_EMBEDDED_BUNDLES = YES;
                |				SDKROOT = iphoneos;
                |				SEPARATE_STRIP = $stripFlag;
                |				STRIP_INSTALLED_PRODUCT = $stripFlag;
                |				STRIP_PNG_TEXT = YES;
                |				STRIP_STYLE = all;
                |				STRIP_SWIFT_SYMBOLS = $stripFlag;
                |				SWIFT_COMPILATION_MODE = wholemodule;
                |				SWIFT_OPTIMIZATION_LEVEL = "-Osize";
                |				SWIFT_REFLECTION_METADATA_LEVEL = $swiftReflectionLevel;
                |				SWIFT_VERSION = 5.0;
                |				TARGETED_DEVICE_FAMILY = "$deviceFamily";
                |				VALIDATE_PRODUCT = YES;
                |			};
                |			name = Release;
                |		};
                |/* End XCBuildConfiguration section */
                |
                |/* Begin XCConfigurationList section */
                |		A60000010000000000000001 /* Build configuration list for PBXProject "$projectName" */ = {
                |			isa = XCConfigurationList;
                |			buildConfigurations = (
                |				A80000010000000000000001 /* Debug */,
                |				A80000020000000000000002 /* Release */,
                |			);
                |			defaultConfigurationIsVisible = 0;
                |			defaultConfigurationName = Release;
                |		};
                |		A60000020000000000000002 /* Build configuration list for PBXNativeTarget "$projectName" */ = {
                |			isa = XCConfigurationList;
                |			buildConfigurations = (
                |				A80000010000000000000001 /* Debug */,
                |				A80000020000000000000002 /* Release */,
                |			);
                |			defaultConfigurationIsVisible = 0;
                |			defaultConfigurationName = Release;
                |		};
                |/* End XCConfigurationList section */
                |	};
                |	rootObject = A70000010000000000000001 /* Project object */;
                |}
                |
            """.trimMargin()
        }

        internal fun isExcludedIosBundleEntry(file: File): Boolean {
            val lowerName = file.name.lowercase()
            val ext = file.extension.lowercase()
            if (lowerName == ".ds_store" || lowerName == "thumbs.db" || lowerName == "desktop.ini") return true
            if (lowerName.endsWith(".dsym") || lowerName == "icon.icns") return true
            if (ext in setOf("scss", "sass", "icns", "dsym", "bcsymbolmap", "map")) return true
            if (lowerName.endsWith("-resource-usage.txt") ||
                lowerName == "genericui-linkmap.txt" ||
                lowerName == "app-validation.txt" ||
                lowerName == "r8-usage.txt" ||
                lowerName == "r8-mapping.txt"
            ) {
                return true
            }
            if (lowerName.startsWith("bootstrap.") ||
                lowerName == "genericui-theme.css" ||
                lowerName == "genericui-resource-vars.css" ||
                lowerName == "index.html" ||
                lowerName == "loader.js" ||
                lowerName == "manifest.webmanifest" ||
                lowerName == "sw.js" ||
                lowerName == "favicon.ico"
            ) {
                return true
            }
            return false
        }

        internal fun copyFilteredIosBundleDirectory(sourceDir: File, targetDir: File) {
            if (!sourceDir.isDirectory) return
            targetDir.mkdirs()
            sourceDir.listFiles()?.sortedBy { it.name }?.forEach { child ->
                if (isExcludedIosBundleEntry(child)) return@forEach
                val dst = File(targetDir, child.name)
                if (child.isDirectory) {
                    copyFilteredIosBundleDirectory(child, dst)
                } else if (child.isFile) {
                    child.copyTo(dst, overwrite = true)
                }
            }
        }

        private fun escapeXml(value: String): String =
            value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;")
    }
}
