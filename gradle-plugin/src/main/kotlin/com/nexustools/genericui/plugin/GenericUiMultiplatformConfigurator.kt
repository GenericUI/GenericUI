package com.nexustools.genericui.plugin

import com.nexustools.knode.gradle.KNodeBackendsConfig
import com.nexustools.knode.gradle.KNodeExtension
import com.nexustools.knode.gradle.KNodeExtensionsConfig
import com.nexustools.knode.gradle.KNodeMultiplatformConfigurator
import com.nexustools.knode.gradle.KNodeTargetScope
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext
import com.nexustools.knode.jest.gradle.KJestSourceSetHierarchyConfigurator
import org.gradle.api.Action
import org.gradle.api.GradleException
import org.gradle.api.NamedDomainObjectCollection
import org.gradle.api.NamedDomainObjectContainer
import org.gradle.api.Project
import org.gradle.api.artifacts.Configuration
import org.gradle.api.file.SourceDirectorySet
import org.gradle.api.plugins.ExtensionAware
import org.gradle.api.tasks.TaskProvider
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType
import org.jetbrains.kotlin.gradle.plugin.KotlinSourceSet
import org.jetbrains.kotlin.gradle.plugin.KotlinTarget
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption

/**
 * Configures Kotlin Multiplatform targets, the GenericUI hierarchical sourceSet tree, KNode module
 * & extension wiring, `knode:jest` testing integration, native/web executable binaries, and
 * Development/Production build target tasks.
 *
 * Extends [KNodeMultiplatformConfigurator] so KNode core, built-in module, extension, SPI, and
 * `knode:jest:core` dependency wiring are inherited directly without duplicating KNode logic.
 */
open class GenericUiMultiplatformConfigurator : KNodeMultiplatformConfigurator() {

    /**
     * Resolves KNode module coordinates (`com.nexustools.knode...`) when invoked from GenericUI
     * consumer or library projects so paths such as `:common` or `:system` resolve to KNode's
     * composite/Maven modules rather than GenericUI's own `:common`/`:system` subprojects.
     */
    override fun resolveModuleDependency(
        project: Project,
        modulePath: String,
        version: String
    ): Any {
        if (!modulePath.startsWith(":")) {
            return modulePath
        }
        if (project.rootProject.name.equals("knode", ignoreCase = true)) {
            return super.resolveModuleDependency(project, modulePath, version)
        }
        val segments = modulePath.split(':').filter { it.isNotEmpty() }
        if (segments.isEmpty()) {
            throw GradleException("Invalid KNode module path: '$modulePath'")
        }
        val artifactId = segments.last()
        val groupSuffix = segments.dropLast(1).joinToString(".")
        val group = if (groupSuffix.isEmpty()) {
            DEFAULT_MAVEN_GROUP
        } else {
            "$DEFAULT_MAVEN_GROUP.$groupSuffix"
        }
        return "$group:$artifactId:$version"
    }

    override fun configureTargetsAndBinariesEarly(project: Project, extension: KNodeExtension) {
        val guiExt = project.extensions.findByType(GenericUiExtension::class.java)
        if (guiExt != null) {
            configureMultiplatform(project, guiExt)
        } else {
            super.configureTargetsAndBinariesEarly(project, extension)
        }
    }

    override fun configure(
        project: Project,
        extension: KNodeExtension,
        generatedBootstrapRoot: File?
    ) {
        val guiExt = project.extensions.findByType(GenericUiExtension::class.java)
        if (guiExt == null) {
            super.configure(project, extension, generatedBootstrapRoot)
            return
        }
        guiExt.syncKNodeConfiguration(isConsumerApp = !extension.isLibrary)
        if (!guiExt.configureMultiplatformTargets) {
            return
        }
        configureMultiplatform(project, guiExt)
        val kmp = project.extensions.findByName("kotlin") ?: return
        configureSourceSetsAndDependencies(project, kmp, extension, generatedBootstrapRoot)
    }

    override fun configureKotlinTargets(
        project: Project,
        kotlinExt: Any,
        extension: KNodeExtension
    ) {
        val guiExt = project.extensions.findByType(GenericUiExtension::class.java)
        if (guiExt != null) {
            // Targets are already configured by GenericUiMultiplatformConfigurator.configureMultiplatform.
            return
        }
        super.configureKotlinTargets(project, kotlinExt, extension)
    }

    override fun configureAndroidTarget(
        project: Project,
        kotlinExt: Any,
        hasTarget: (String) -> Boolean
    ) {
        val guiExt = project.extensions.findByType(GenericUiExtension::class.java)
        if (guiExt != null) {
            return
        }
        super.configureAndroidTarget(project, kotlinExt, hasTarget)
    }

    override fun configureNativeDesktopDependencies(
        project: Project,
        kotlinExt: Any,
        extension: KNodeExtension,
        systemExtensionPaths: List<String>,
        scope: KNodeTargetScope,
        candidateSourceSets: List<String>,
        generatedBootstrapRoot: File?
    ) {
        val guiExt = project.extensions.findByType(GenericUiExtension::class.java)
        if (guiExt != null) {
            return
        }
        super.configureNativeDesktopDependencies(
            project,
            kotlinExt,
            extension,
            systemExtensionPaths,
            scope,
            candidateSourceSets,
            generatedBootstrapRoot
        )
    }

    override fun configureNativeBinariesAndLinks(
        project: Project,
        kotlinExt: Any,
        extension: KNodeExtension
    ) {
        val guiExt = project.extensions.findByType(GenericUiExtension::class.java)
        if (guiExt != null) {
            return
        }
        super.configureNativeBinariesAndLinks(project, kotlinExt, extension)
    }

    override fun configureSourceSetsAndDependencies(
        project: Project,
        kotlinExt: Any,
        extension: KNodeExtension,
        generatedBootstrapRoot: File?
    ) {
        val guiExt = project.extensions.findByType(GenericUiExtension::class.java)
        if (guiExt == null) {
            super.configureSourceSetsAndDependencies(project, kotlinExt, extension, generatedBootstrapRoot)
            return
        }
        // Pass null to super so KNode doesn't register generatedBootstrapRoot onto leaf/jvm/web
        // source sets that overlap with GenericUI's intermediate sourceSet hierarchy.
        super.configureSourceSetsAndDependencies(project, kotlinExt, extension, null)
        wireGenericUiIntermediateKNodeDependencies(project, kotlinExt, guiExt, extension, generatedBootstrapRoot)
    }

    override fun buildSpiContext(project: Project, extension: KNodeExtension): KNodeExtensionBuildContext {
        val guiExt = project.extensions.findByType(GenericUiExtension::class.java)
            ?: return super.buildSpiContext(project, extension)
        return buildGenericUiKNodeSpiContext(project, guiExt, extension)
    }

    @Suppress("UNCHECKED_CAST")
    private fun wireGenericUiIntermediateKNodeDependencies(
        project: Project,
        kotlinExt: Any,
        guiExt: GenericUiExtension,
        knodeExt: KNodeExtension,
        generatedBootstrapRoot: File?
    ) {
        val ssContainer = invokeNoArg(kotlinExt, "getSourceSets") as? NamedDomainObjectContainer<*> ?: return
        val knodeVer = knodeExt.knodeVersion
        val backends = guiExt.backends

        fun addToConfigIfPresent(configName: String, modulePath: String) {
            if (project.configurations.findByName(configName) != null) {
                project.dependencies.add(configName, resolveModuleDependency(project, modulePath, knodeVer))
            }
        }

        fun addKNodeExtensionListToConfig(configName: String, scope: KNodeTargetScope) {
            if (project.configurations.findByName(configName) == null) return
            for (extPath in knodeExt.extensions.enabledExtensionModulePathsForTarget(scope)) {
                project.dependencies.add(configName, resolveModuleDependency(project, extPath, knodeVer))
            }
        }

        val cursesMainScopes = buildList {
            if (backends.cursesEnabled) {
                if (backends.cursesConfig.enableJvm && !backends.swingConfig.enabled) {
                    add(KNodeTargetScope.JVM)
                }
                if (backends.cursesConfig.enableMingwX64 && !backends.windowsEnabled) {
                    add(KNodeTargetScope.WINDOWS)
                }
                if (backends.cursesConfig.enableMacosArm64 && !backends.macosEnabled) {
                    add(KNodeTargetScope.MACOS)
                }
                if ((backends.cursesConfig.enableLinuxX64 || backends.cursesConfig.enableLinuxArm64) &&
                    !backends.gtkEnabled && !backends.kdeEnabled
                ) {
                    add(KNodeTargetScope.LINUX)
                }
            }
        }
        val soleCursesMainScope = cursesMainScopes.singleOrNull()

        if (backends.requiresSystemModule && ssContainer.findByName("systemMain") != null) {
            addToConfigIfPresent("systemMainImplementation", ":system")
            addKNodeExtensionListToConfig("systemMainImplementation", KNodeTargetScope.SYSTEM_COMMON)
        }
        if (backends.requiresJvmModule && ssContainer.findByName("jvmCommon") != null) {
            addToConfigIfPresent("jvmCommonImplementation", ":jvm")
            addKNodeExtensionListToConfig("jvmCommonImplementation", KNodeTargetScope.JVM)
        } else if (soleCursesMainScope == KNodeTargetScope.JVM && ssContainer.findByName("cursesMain") != null) {
            addToConfigIfPresent("cursesMainImplementation", ":jvm")
            addKNodeExtensionListToConfig("cursesMainImplementation", KNodeTargetScope.JVM)
        } else if (backends.cursesEnabled && backends.cursesConfig.enableJvm && ssContainer.findByName("jvmMain") != null) {
            addToConfigIfPresent("jvmMainImplementation", ":jvm")
            addKNodeExtensionListToConfig("jvmMainImplementation", KNodeTargetScope.JVM)
        }
        if (backends.requiresAppleModule && ssContainer.findByName("appleMain") != null) {
            addToConfigIfPresent("appleMainImplementation", ":apple")
            addKNodeExtensionListToConfig("appleMainImplementation", KNodeTargetScope.APPLE_COMMON)
        }
        if (backends.requiresDesktopModule && ssContainer.findByName("desktopCommon") != null) {
            addToConfigIfPresent("desktopCommonImplementation", ":desktop")
            addKNodeExtensionListToConfig("desktopCommonImplementation", KNodeTargetScope.DESKTOP_COMMON)
        }
        if (backends.requiresNativeDesktopCommonModule && ssContainer.findByName("nativeDesktopCommon") != null) {
            addToConfigIfPresent("nativeDesktopCommonImplementation", ":desktop")
            addKNodeExtensionListToConfig("nativeDesktopCommonImplementation", KNodeTargetScope.NATIVE_DESKTOP_COMMON)
        }
        if (backends.requiresMobileModule && ssContainer.findByName("mobileCommon") != null) {
            addToConfigIfPresent("mobileCommonImplementation", ":mobile")
            addKNodeExtensionListToConfig("mobileCommonImplementation", KNodeTargetScope.MOBILE_COMMON)
        }
        if (backends.webEnabled && ssContainer.findByName("webMain") != null) {
            addToConfigIfPresent("webMainImplementation", ":web")
            addKNodeExtensionListToConfig("webMainImplementation", KNodeTargetScope.WEB)
        }
        if (backends.requiresNativeDesktopCommonModule) {
            for (targetScopeName in listOf("windowsMain", "macMain", "macosMain", "linuxCommon", "gtkMain", "kdeMain")) {
                if (ssContainer.findByName(targetScopeName) != null) {
                    val cfg = "${targetScopeName}Implementation"
                    addToConfigIfPresent(cfg, ":desktop")
                    addKNodeExtensionListToConfig(cfg, KNodeTargetScope.NATIVE_DESKTOP_COMMON)
                }
            }
        }

        if (generatedBootstrapRoot != null && knodeExt.generateBootstrap) {
            fun addBootstrapDirIfPresent(ssName: String, scope: KNodeTargetScope): Boolean {
                val ssObj = ssContainer.findByName(ssName) ?: return false
                addKotlinSrcDir(ssObj, File(generatedBootstrapRoot, scope.id))
                return true
            }

            if (backends.windowsEnabled || (backends.cursesEnabled && backends.cursesConfig.enableMingwX64)) {
                val addedToCurses = !backends.windowsEnabled &&
                    soleCursesMainScope == KNodeTargetScope.WINDOWS &&
                    addBootstrapDirIfPresent("cursesMain", KNodeTargetScope.WINDOWS)
                if (!addedToCurses && !addBootstrapDirIfPresent("windowsMain", KNodeTargetScope.WINDOWS)) {
                    for (ss in listOf("mingwX64Main", "mingwArm64Main", "mingwX86Main")) {
                        addBootstrapDirIfPresent(ss, KNodeTargetScope.WINDOWS)
                    }
                }
            }
            if (backends.macosEnabled || (backends.cursesEnabled && backends.cursesConfig.enableMacosArm64)) {
                val addedToCurses = !backends.macosEnabled &&
                    soleCursesMainScope == KNodeTargetScope.MACOS &&
                    addBootstrapDirIfPresent("cursesMain", KNodeTargetScope.MACOS)
                if (!addedToCurses &&
                    !addBootstrapDirIfPresent("macMain", KNodeTargetScope.MACOS) &&
                    !addBootstrapDirIfPresent("macosMain", KNodeTargetScope.MACOS)
                ) {
                    for (ss in listOf("macosArm64Main", "macosX64Main")) {
                        addBootstrapDirIfPresent(ss, KNodeTargetScope.MACOS)
                    }
                }
            }
            if (backends.linuxEnabled || (backends.cursesEnabled && (backends.cursesConfig.enableLinuxX64 || backends.cursesConfig.enableLinuxArm64))) {
                val addedToCurses = !backends.linuxEnabled &&
                    soleCursesMainScope == KNodeTargetScope.LINUX &&
                    addBootstrapDirIfPresent("cursesMain", KNodeTargetScope.LINUX)
                if (!addedToCurses &&
                    !addBootstrapDirIfPresent("linuxCommon", KNodeTargetScope.LINUX) &&
                    !addBootstrapDirIfPresent("linuxMain", KNodeTargetScope.LINUX)
                ) {
                    for (ss in listOf("linuxX64Main", "linuxArm64Main")) {
                        addBootstrapDirIfPresent(ss, KNodeTargetScope.LINUX)
                    }
                }
            }
            if (backends.jvmEnabled || (backends.cursesEnabled && backends.cursesConfig.enableJvm)) {
                if (!(backends.swingConfig.enabled && addBootstrapDirIfPresent("swingMain", KNodeTargetScope.JVM))) {
                    if (!(soleCursesMainScope == KNodeTargetScope.JVM && addBootstrapDirIfPresent("cursesMain", KNodeTargetScope.JVM))) {
                        addBootstrapDirIfPresent("jvmMain", KNodeTargetScope.JVM)
                    }
                }
            }
            if (backends.androidEnabled) {
                addBootstrapDirIfPresent("androidMain", KNodeTargetScope.ANDROID)
            }
            if (backends.iosEnabled) {
                if (!addBootstrapDirIfPresent("iosCommon", KNodeTargetScope.IOS) &&
                    !addBootstrapDirIfPresent("iosMain", KNodeTargetScope.IOS)
                ) {
                    for (ss in listOf("iosArm64Main", "iosSimulatorArm64Main", "iosX64Main")) {
                        addBootstrapDirIfPresent(ss, KNodeTargetScope.IOS)
                    }
                }
            } else if (backends.ipadosEnabled) {
                if (!addBootstrapDirIfPresent("ipadosMain", KNodeTargetScope.IPADOS)) {
                    for (ss in listOf("iosArm64Main", "iosSimulatorArm64Main", "iosX64Main")) {
                        addBootstrapDirIfPresent(ss, KNodeTargetScope.IPADOS)
                    }
                }
            }
            if (backends.webEnabled) {
                if (!addBootstrapDirIfPresent("webMain", KNodeTargetScope.WEB)) {
                    val disambiguate = backends.requiresDualWebAndNodeDisambiguation()
                    if (backends.jsWebEnabled) {
                        addBootstrapDirIfPresent(if (disambiguate) "jsWebMain" else "jsMain", KNodeTargetScope.WEB)
                    }
                    if (backends.wasmJsWebEnabled) {
                        addBootstrapDirIfPresent(if (disambiguate) "wasmJsWebMain" else "wasmJsMain", KNodeTargetScope.WEB)
                    }
                }
            }
            if (backends.nodejsEnabled) {
                val disambiguate = backends.requiresDualWebAndNodeDisambiguation()
                if (backends.jsNodeEnabled) {
                    addBootstrapDirIfPresent(if (disambiguate) "jsNodeMain" else "jsMain", KNodeTargetScope.NODEJS)
                }
                if (backends.wasmJsNodeEnabled) {
                    addBootstrapDirIfPresent(if (disambiguate) "wasmJsNodeMain" else "wasmJsMain", KNodeTargetScope.NODEJS)
                }
            }
        }
    }

    companion object : GenericUiMultiplatformConfigurator() {

    internal fun buildGenericUiKNodeSpiContext(
        project: Project,
        guiExt: GenericUiExtension,
        knodeExt: KNodeExtension
    ): KNodeExtensionBuildContext {
        val appId = guiExt.app.id.trim()
            .ifEmpty { guiExt.application.appId.trim() }
            .ifEmpty { knodeExt.app.appId }
        val appName = guiExt.app.name.trim()
            .ifEmpty { guiExt.application.appName.trim() }
            .ifEmpty { project.name }
        val appVersion = guiExt.app.version.trim()
            .ifEmpty { guiExt.application.appVersion.trim() }
        val baseName = guiExt.application.baseName.trim()
            .ifEmpty { project.name }
        val mergedExtensionPaths = LinkedHashSet(knodeExt.extensions.enabledExtensionModulePaths())
        mergedExtensionPaths.addAll(guiExt.extensions.enabledExtensionModulePaths())
        for (scope in GenericUiGenerateLaunchersTask.enabledAllBackendScopes(guiExt.backends)) {
            mergedExtensionPaths.addAll(guiExt.extensions.enabledExtensionModulePathsForTarget(scope))
        }
        val mergedCustomPaths = LinkedHashSet(knodeExt.extensions.customModulePaths)
        mergedCustomPaths.addAll(guiExt.extensions.customModulePaths)
        return KNodeExtensionBuildContext(
            projectRootDir = project.projectDir,
            projectName = project.name,
            appId = appId,
            appName = appName,
            appVersion = appVersion,
            baseName = baseName,
            generatedPackageName = guiExt.app.resolveGeneratedPackageName(),
            enabledExtensionModulePaths = mergedExtensionPaths,
            customExtensionModulePaths = mergedCustomPaths,
            enabledTargetScopes = knodeExt.backends.enabledTargetScopes().toSet(),
            extensionOptions = guiExt.extensions.extensionOptions + knodeExt.extensions.extensionOptions
        )
    }

    const val DEFAULT_COROUTINES_VERSION: String = "1.11.0"
    const val EXTRA_DEPENDENCY_BUILD_TASKS: String = "com.nexustools.genericui.dependencyBuildTasks"
    const val EXTRA_GENERATED_KOTLIN_DIRS: String = "com.nexustools.genericui.generatedKotlinDirs"
    const val EXTRA_EXTERNAL_DEPENDENCIES: String = "com.nexustools.genericui.externalDependencies"

    val EXCLUDED_STATIC_CORE_LIBRARY_PREFIXES: List<String> = listOf(
        "libpng",
        "libjpeg",
        "libturbojpeg",
        "zlib",
        "libz.",
        "libz-",
        "libwebp",
        "libgcc_s",
        "libstdc++",
        "libwinpthread"
    )

    fun isExcludedStaticCoreLibrary(file: File): Boolean {
        if (GenericUiVlcBundler.isVlcPluginModuleFile(file)) return false
        val lowerName = file.name.lowercase()
        return EXCLUDED_STATIC_CORE_LIBRARY_PREFIXES.any { prefix -> lowerName.startsWith(prefix) }
    }

    /**
     * Ensures `org.jetbrains.kotlin.multiplatform` is applied when `configureMultiplatformTargets`
     * is enabled (unless the project explicitly applied the single-target `java` or `org.jetbrains.kotlin.jvm` plugin).
     */
    fun ensureKotlinMultiplatformApplied(project: Project, extension: GenericUiExtension) {
        if (!extension.configureMultiplatformTargets) return
        if (project.plugins.hasPlugin("org.jetbrains.kotlin.multiplatform")) return
        if (project.plugins.hasPlugin("org.jetbrains.kotlin.jvm") || project.plugins.hasPlugin("java")) return
        try {
            project.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        } catch (_: Throwable) {
            // Ignore if Kotlin Multiplatform plugin is unavailable.
        }
    }

    /**
     * Configures KMP targets, GenericUI sourceSets (`common`, `commonMain`, `desktopCommon`,
     * `nativeDesktopCommon`, `windowsMain`, `macMain`, `macosMain`, `linuxCommon`, `gtkMain`,
     * `kdeMain`, `swingMain`, `mobileCommon`, `androidMain`, `iosMain`, `webMain`), executable
     * binaries, and Development/Production lifecycle build tasks.
     */
    fun configureMultiplatform(project: Project, extension: GenericUiExtension) {
        if (!extension.configureMultiplatformTargets) return
        ensureKotlinMultiplatformApplied(project, extension)

        val kmp = project.extensions.findByName("kotlin") ?: return
        val targets = invokeNoArg(kmp, "getTargets") as? NamedDomainObjectCollection<*> ?: return
        val ss = invokeNoArg(kmp, "getSourceSets") as? NamedDomainObjectContainer<*> ?: return

        val backends = extension.backends
        val app = extension.application

        val discoveredFragments = GenericUiFragmentScanner.scanProject(project.projectDir)
        val hasMainAppFragment = discoveredFragments.any { it.isMainFragment }
        val generatedLauncherPackage = if (hasMainAppFragment) {
            GenericUiGenerateLaunchersTask.resolveGeneratedLauncherPackage(
                extension = extension,
                projectGroup = project.group.toString(),
                discoveredFragments = discoveredFragments
            )
        } else {
            ""
        }
        if (hasMainAppFragment && app.mainClass.isBlank()) {
            app.mainClass = if (backends.swingConfig.enabled) {
                "$generatedLauncherPackage.GeneratedSwingMain"
            } else if (backends.cursesEnabled && backends.cursesConfig.enableJvm) {
                "$generatedLauncherPackage.GeneratedCursesLauncherMainKt"
            } else {
                "$generatedLauncherPackage.GeneratedSwingMain"
            }
        }

        // 1. Register enabled KMP targets
        val mingwTarget: Any? = if (backends.windowsEnabled || (backends.cursesEnabled && backends.cursesConfig.enableMingwX64)) {
            targets.findByName("mingwX64") ?: invokeNoArg(kmp, "mingwX64")
        } else {
            targets.findByName("mingwX64")
        }

        val macArm64Target: Any? = if (backends.macosEnabled || (backends.cursesEnabled && backends.cursesConfig.enableMacosArm64)) {
            targets.findByName("macosArm64") ?: invokeNoArg(kmp, "macosArm64")
        } else {
            targets.findByName("macosArm64")
        }

        val linuxX64Target: Any? = if (backends.gtkEnabled || backends.kdeEnabled || (backends.cursesEnabled && backends.cursesConfig.enableLinuxX64)) {
            targets.findByName("linuxX64") ?: invokeNoArg(kmp, "linuxX64")
        } else {
            targets.findByName("linuxX64")
        }

        val linuxArm64Target: Any? = if (backends.gtkEnabled || backends.kdeEnabled || (backends.cursesEnabled && backends.cursesConfig.enableLinuxArm64)) {
            targets.findByName("linuxArm64") ?: invokeNoArg(kmp, "linuxArm64")
        } else {
            targets.findByName("linuxArm64")
        }

        if (backends.swingConfig.enabled || (backends.cursesEnabled && backends.cursesConfig.enableJvm)) {
            if (targets.findByName("jvm") == null) {
                invokeNoArg(kmp, "jvm")
            }
        }

        val anyAppleMobile = backends.iosEnabled || backends.ipadosEnabled
        val iosArm64Target: Any? = if (anyAppleMobile) {
            targets.findByName("iosArm64") ?: invokeNoArg(kmp, "iosArm64")
        } else {
            targets.findByName("iosArm64")
        }
        val iosSimArm64Target: Any? = if (anyAppleMobile) {
            targets.findByName("iosSimulatorArm64") ?: invokeNoArg(kmp, "iosSimulatorArm64")
        } else {
            targets.findByName("iosSimulatorArm64")
        }

        val disambiguateWebNode = backends.requiresDualWebAndNodeDisambiguation()
        if (backends.webEnabled) {
            val wasmName = if (disambiguateWebNode) "wasmJsWeb" else "wasmJs"
            val jsName = if (disambiguateWebNode) "jsWeb" else "js"
            if (backends.wasmJsWebEnabled) {
                val wasmJsTarget = targets.findByName(wasmName) ?: invokeTargetFactory(kmp, "wasmJs", wasmName)
                if (wasmJsTarget != null) {
                    if (disambiguateWebNode) {
                        configureJsTarget(wasmJsTarget, app, browser = true, nodejs = false)
                    } else {
                        configureJsTarget(wasmJsTarget, app)
                    }
                }
            }
            if (backends.jsWebEnabled) {
                val jsTarget = targets.findByName(jsName) ?: invokeTargetFactory(kmp, "js", jsName)
                if (jsTarget != null) {
                    if (disambiguateWebNode) {
                        configureJsTarget(jsTarget, app, browser = true, nodejs = false)
                    } else {
                        configureJsTarget(jsTarget, app)
                    }
                }
            }
        }
        if (backends.nodejsEnabled) {
            val wasmName = if (disambiguateWebNode) "wasmJsNode" else "wasmJs"
            val jsName = if (disambiguateWebNode) "jsNode" else "js"
            if (backends.wasmJsNodeEnabled) {
                val wasmJsTarget = targets.findByName(wasmName) ?: invokeTargetFactory(kmp, "wasmJs", wasmName)
                if (wasmJsTarget != null) {
                    configureJsTarget(wasmJsTarget, app, browser = !disambiguateWebNode && backends.webEnabled, nodejs = true)
                }
            }
            if (backends.jsNodeEnabled) {
                val jsTarget = targets.findByName(jsName) ?: invokeTargetFactory(kmp, "js", jsName)
                if (jsTarget != null) {
                    configureJsTarget(jsTarget, app, browser = !disambiguateWebNode && backends.webEnabled, nodejs = true)
                }
            }
        }

        if (backends.androidEnabled) {
            configureAndroidTargetIfPresent(project, kmp, targets, extension)
        }

        // 2. Create and connect GenericUI SourceSets hierarchy:
        // - common (commonMain / common / commonTest)
        //   - web (web / webMain / webTest)
        //   - systemCommon (systemCommon / systemMain / systemTest)
        //     - desktopCommon (desktopCommon / desktopMain / desktopTest)
        //       - swing (swing / swingMain / swingTest)
        //       - desktopNativeCommon (desktopNativeCommon / desktopNativeMain / desktopNativeTest)
        //         - kde, gtk, windows, mac
        //     - mobileCommon (mobileCommon / mobileMain / mobileTest)
        //       - android, ios
        val commonMain = ss.maybeCreate("commonMain").also {
            addKotlinSrcDir(it, "src/common/kotlin")
            addResourcesSrcDir(it, "src/common/resources")
        }
        val commonTest = ss.maybeCreate("commonTest").also {
            addKotlinSrcDir(it, "src/commonTest/kotlin")
        }
        val common = ss.maybeCreate("common").also {
            dependsOnIfNotConnected(it, commonMain)
            addKotlinSrcDir(it, "src/common/kotlin")
            addResourcesSrcDir(it, "src/common/resources")
        }

        if (backends.webEnabled) {
            val web = ss.maybeCreate("web").also {
                dependsOnIfNotConnected(it, common)
                addKotlinSrcDir(it, "src/web/kotlin")
                addResourcesSrcDir(it, "src/web/resources")
            }
            val webMain = ss.maybeCreate("webMain").also {
                dependsOnIfNotConnected(it, web)
                addKotlinSrcDir(it, "src/webMain/kotlin")
                addKotlinSrcDir(it, "src/web/kotlin")
                addKotlinSrcDir(it, project.layout.buildDirectory.dir("generated/genericui/launchers/web/kotlin"))
                addResourcesSrcDir(it, "src/webMain/resources")
                addResourcesSrcDir(it, "src/web/resources")
            }
            val webTest = ss.maybeCreate("webTest").also {
                dependsOnIfNotConnected(it, commonTest)
                addKotlinSrcDir(it, "src/webTest/kotlin")
            }
            if (disambiguateWebNode) {
                ss.findByName("jsWebMain")?.let { dependsOnIfNotConnected(it, webMain) }
                ss.findByName("jsWebTest")?.let { dependsOnIfNotConnected(it, webTest) }
                ss.findByName("wasmJsWebMain")?.let { dependsOnIfNotConnected(it, webMain) }
                ss.findByName("wasmJsWebTest")?.let { dependsOnIfNotConnected(it, webTest) }
            } else {
                ss.findByName("jsMain")?.let { dependsOnIfNotConnected(it, webMain) }
                ss.findByName("jsTest")?.let { dependsOnIfNotConnected(it, webTest) }
                ss.findByName("wasmJsMain")?.let { dependsOnIfNotConnected(it, webMain) }
                ss.findByName("wasmJsTest")?.let { dependsOnIfNotConnected(it, webTest) }
            }
        }

        val anyDesktop = backends.windowsEnabled ||
            backends.macosEnabled ||
            backends.gtkEnabled ||
            backends.kdeEnabled ||
            backends.swingConfig.enabled

        val anyNativeDesktop = backends.windowsEnabled ||
            backends.macosEnabled ||
            backends.gtkEnabled ||
            backends.kdeEnabled

        val anyMobile = backends.androidEnabled || backends.iosEnabled || backends.ipadosEnabled
        val anyApple = backends.macosEnabled || backends.iosEnabled || backends.ipadosEnabled
        val anyJvm = backends.swingConfig.enabled || backends.androidEnabled
        val anySystem = anyDesktop || anyMobile || backends.cursesEnabled

        var systemCommon: Any? = null
        var systemMain: Any? = null
        var systemTest: Any? = null
        if (anySystem) {
            systemCommon = ss.maybeCreate("systemCommon").also {
                dependsOnIfNotConnected(it, common)
                addKotlinSrcDir(it, "src/systemCommon/kotlin")
                addResourcesSrcDir(it, "src/systemCommon/resources")
            }
            systemMain = ss.maybeCreate("systemMain").also {
                dependsOnIfNotConnected(it, systemCommon)
                addKotlinSrcDir(it, "src/systemMain/kotlin")
                addKotlinSrcDir(it, "src/systemCommon/kotlin")
                addResourcesSrcDir(it, "src/systemMain/resources")
                addResourcesSrcDir(it, "src/systemCommon/resources")
            }
            systemTest = ss.maybeCreate("systemTest").also {
                dependsOnIfNotConnected(it, commonTest)
                addKotlinSrcDir(it, "src/systemTest/kotlin")
                addKotlinSrcDir(it, "src/systemCommonTest/kotlin")
            }
        }

        var appleCommon: Any? = null
        var appleMain: Any? = null
        var appleTest: Any? = null
        if (anyApple && systemMain != null && systemTest != null) {
            appleCommon = ss.maybeCreate("appleCommon").also {
                dependsOnIfNotConnected(it, systemMain)
                addKotlinSrcDir(it, "src/appleCommon/kotlin")
                addResourcesSrcDir(it, "src/appleCommon/resources")
            }
            appleMain = ss.maybeCreate("appleMain").also {
                dependsOnIfNotConnected(it, appleCommon)
                addKotlinSrcDir(it, "src/appleMain/kotlin")
                addKotlinSrcDir(it, "src/appleCommon/kotlin")
                addResourcesSrcDir(it, "src/appleMain/resources")
                addResourcesSrcDir(it, "src/appleCommon/resources")
            }
            appleTest = ss.maybeCreate("appleTest").also {
                dependsOnIfNotConnected(it, systemTest)
                addKotlinSrcDir(it, "src/appleTest/kotlin")
                addKotlinSrcDir(it, "src/appleCommonTest/kotlin")
            }
        }

        var jvmCommon: Any? = null
        var jvmCommonTest: Any? = null
        if (anyJvm && systemMain != null && systemTest != null) {
            jvmCommon = ss.maybeCreate("jvmCommon").also {
                dependsOnIfNotConnected(it, systemMain)
                addKotlinSrcDir(it, "src/jvmCommon/kotlin")
                addResourcesSrcDir(it, "src/jvmCommon/resources")
            }
            jvmCommonTest = ss.maybeCreate("jvmCommonTest").also {
                dependsOnIfNotConnected(it, systemTest)
                addKotlinSrcDir(it, "src/jvmCommonTest/kotlin")
            }
        }

        var desktopCommon: Any? = null
        var desktopMain: Any? = null
        var desktopTest: Any? = null
        if (anyDesktop && systemMain != null && systemTest != null) {
            desktopCommon = ss.maybeCreate("desktopCommon").also {
                dependsOnIfNotConnected(it, systemMain)
                addKotlinSrcDir(it, "src/desktopCommon/kotlin")
                addResourcesSrcDir(it, "src/desktopCommon/resources")
            }
            desktopMain = ss.maybeCreate("desktopMain").also {
                dependsOnIfNotConnected(it, desktopCommon)
                addKotlinSrcDir(it, "src/desktopMain/kotlin")
                addKotlinSrcDir(it, "src/desktopCommon/kotlin")
                addResourcesSrcDir(it, "src/desktopMain/resources")
                addResourcesSrcDir(it, "src/desktopCommon/resources")
            }
            desktopTest = ss.maybeCreate("desktopTest").also {
                dependsOnIfNotConnected(it, systemTest)
                addKotlinSrcDir(it, "src/desktopTest/kotlin")
            }
        }

        if (backends.swingConfig.enabled && desktopMain != null && desktopTest != null) {
            val swing = ss.maybeCreate("swing").also {
                dependsOnIfNotConnected(it, desktopMain)
                if (jvmCommon != null) dependsOnIfNotConnected(it, jvmCommon)
                addKotlinSrcDir(it, "src/swing/kotlin")
                addResourcesSrcDir(it, "src/swing/resources")
            }
            val swingMain = ss.maybeCreate("swingMain").also {
                dependsOnIfNotConnected(it, swing)
                addKotlinSrcDir(it, "src/swingMain/kotlin")
                addKotlinSrcDir(it, "src/swing/kotlin")
                addKotlinSrcDir(it, project.layout.buildDirectory.dir("generated/genericui/launchers/swing/kotlin"))
                addResourcesSrcDir(it, "src/swingMain/resources")
                addResourcesSrcDir(it, "src/swing/resources")
            }
            val swingTest = ss.maybeCreate("swingTest").also {
                dependsOnIfNotConnected(it, desktopTest)
                if (jvmCommonTest != null) dependsOnIfNotConnected(it, jvmCommonTest)
                addKotlinSrcDir(it, "src/swingTest/kotlin")
            }
            ss.findByName("jvmMain")?.let { dependsOnIfNotConnected(it, swingMain) }
            ss.findByName("jvmTest")?.let { dependsOnIfNotConnected(it, swingTest) }
        }

        if (backends.cursesEnabled && systemMain != null && systemTest != null) {
            val curses = ss.maybeCreate("curses").also {
                dependsOnIfNotConnected(it, systemMain)
                addKotlinSrcDir(it, "src/curses/kotlin")
                addResourcesSrcDir(it, "src/curses/resources")
            }
            val cursesMain = ss.maybeCreate("cursesMain").also {
                dependsOnIfNotConnected(it, curses)
                addKotlinSrcDir(it, "src/cursesMain/kotlin")
                addKotlinSrcDir(it, "src/curses/kotlin")
                addKotlinSrcDir(it, project.layout.buildDirectory.dir("generated/genericui/launchers/curses/kotlin"))
                addResourcesSrcDir(it, "src/cursesMain/resources")
                addResourcesSrcDir(it, "src/curses/resources")
            }
            val cursesTest = ss.maybeCreate("cursesTest").also {
                dependsOnIfNotConnected(it, systemTest)
                addKotlinSrcDir(it, "src/cursesTest/kotlin")
            }
            if (backends.cursesConfig.enableJvm && !backends.swingConfig.enabled) {
                ss.findByName("jvmMain")?.let { dependsOnIfNotConnected(it, cursesMain) }
                ss.findByName("jvmTest")?.let { dependsOnIfNotConnected(it, cursesTest) }
            }
            if (backends.cursesConfig.enableMingwX64 && !backends.windowsEnabled) {
                ss.findByName("mingwX64Main")?.let { dependsOnIfNotConnected(it, cursesMain) }
                ss.findByName("mingwX64Test")?.let { dependsOnIfNotConnected(it, cursesTest) }
            }
            if (backends.cursesConfig.enableMacosArm64 && !backends.macosEnabled) {
                ss.findByName("macosArm64Main")?.let { dependsOnIfNotConnected(it, cursesMain) }
                ss.findByName("macosArm64Test")?.let { dependsOnIfNotConnected(it, cursesTest) }
            }
            if (backends.cursesConfig.enableLinuxX64 && !backends.gtkEnabled && !backends.kdeEnabled) {
                ss.findByName("linuxX64Main")?.let { dependsOnIfNotConnected(it, cursesMain) }
                ss.findByName("linuxX64Test")?.let { dependsOnIfNotConnected(it, cursesTest) }
            }
            if (backends.cursesConfig.enableLinuxArm64 && !backends.gtkEnabled && !backends.kdeEnabled) {
                ss.findByName("linuxArm64Main")?.let { dependsOnIfNotConnected(it, cursesMain) }
                ss.findByName("linuxArm64Test")?.let { dependsOnIfNotConnected(it, cursesTest) }
            }
        }

        var nativeDesktopCommon: Any? = null
        var nativeDesktopMain: Any? = null
        var nativeDesktopTest: Any? = null
        if (anyNativeDesktop && desktopMain != null && desktopTest != null) {
            nativeDesktopCommon = ss.maybeCreate("nativeDesktopCommon").also {
                dependsOnIfNotConnected(it, desktopMain)
                addKotlinSrcDir(it, "src/nativeDesktopCommon/kotlin")
                addResourcesSrcDir(it, "src/nativeDesktopCommon/resources")
                addKotlinSrcDir(it, "src/desktopNativeCommon/kotlin")
                addResourcesSrcDir(it, "src/desktopNativeCommon/resources")
            }
            nativeDesktopMain = ss.maybeCreate("nativeDesktopMain").also {
                dependsOnIfNotConnected(it, nativeDesktopCommon)
                addKotlinSrcDir(it, "src/nativeDesktopMain/kotlin")
                addKotlinSrcDir(it, "src/nativeDesktopCommon/kotlin")
                addKotlinSrcDir(it, "src/desktopNativeMain/kotlin")
                addKotlinSrcDir(it, "src/desktopNativeCommon/kotlin")
                addResourcesSrcDir(it, "src/nativeDesktopMain/resources")
                addResourcesSrcDir(it, "src/nativeDesktopCommon/resources")
                addResourcesSrcDir(it, "src/desktopNativeMain/resources")
                addResourcesSrcDir(it, "src/desktopNativeCommon/resources")
            }
            nativeDesktopTest = ss.maybeCreate("nativeDesktopTest").also {
                dependsOnIfNotConnected(it, desktopTest)
                addKotlinSrcDir(it, "src/nativeDesktopTest/kotlin")
                addKotlinSrcDir(it, "src/desktopNativeTest/kotlin")
            }
            ss.maybeCreate("desktopNativeCommon").also {
                dependsOnIfNotConnected(it, nativeDesktopCommon)
            }
            ss.maybeCreate("desktopNativeMain").also {
                dependsOnIfNotConnected(it, nativeDesktopMain)
            }
            ss.maybeCreate("desktopNativeTest").also {
                dependsOnIfNotConnected(it, nativeDesktopTest)
            }
        }

        if (backends.windowsEnabled && nativeDesktopMain != null && nativeDesktopTest != null) {
            val windows = ss.maybeCreate("windows").also {
                dependsOnIfNotConnected(it, nativeDesktopMain)
                addKotlinSrcDir(it, "src/windows/kotlin")
                addResourcesSrcDir(it, "src/windows/resources")
            }
            val windowsMain = ss.maybeCreate("windowsMain").also {
                dependsOnIfNotConnected(it, windows)
                addKotlinSrcDir(it, "src/windowsMain/kotlin")
                addKotlinSrcDir(it, "src/windows/kotlin")
                addKotlinSrcDir(it, project.layout.buildDirectory.dir("generated/genericui/launchers/windows/kotlin"))
                addResourcesSrcDir(it, "src/windowsMain/resources")
                addResourcesSrcDir(it, "src/windows/resources")
            }
            val windowsTest = ss.maybeCreate("windowsTest").also {
                dependsOnIfNotConnected(it, nativeDesktopTest)
                addKotlinSrcDir(it, "src/windowsTest/kotlin")
            }
            ss.findByName("mingwMain")?.let { dependsOnIfNotConnected(it, windowsMain) }
            ss.findByName("mingwX64Main")?.let { dependsOnIfNotConnected(it, windowsMain) }
            ss.findByName("mingwX64Test")?.let { dependsOnIfNotConnected(it, windowsTest) }
        }

        if (backends.macosEnabled && nativeDesktopMain != null && nativeDesktopTest != null) {
            val mac = ss.maybeCreate("mac").also {
                dependsOnIfNotConnected(it, nativeDesktopMain)
                if (appleMain != null) dependsOnIfNotConnected(it, appleMain)
                addKotlinSrcDir(it, "src/mac/kotlin")
                addResourcesSrcDir(it, "src/mac/resources")
            }
            val macMain = ss.maybeCreate("macMain").also {
                dependsOnIfNotConnected(it, mac)
                addKotlinSrcDir(it, "src/macMain/kotlin")
                addKotlinSrcDir(it, "src/mac/kotlin")
                addResourcesSrcDir(it, "src/macMain/resources")
                addResourcesSrcDir(it, "src/mac/resources")
            }
            val macosMain = ss.maybeCreate("macosMain").also {
                dependsOnIfNotConnected(it, macMain)
                addKotlinSrcDir(it, "src/macosMain/kotlin")
                addKotlinSrcDir(it, project.layout.buildDirectory.dir("generated/genericui/launchers/macos/kotlin"))
                addResourcesSrcDir(it, "src/macosMain/resources")
            }
            val macTest = ss.maybeCreate("macTest").also {
                dependsOnIfNotConnected(it, nativeDesktopTest)
                if (appleTest != null) dependsOnIfNotConnected(it, appleTest)
                addKotlinSrcDir(it, "src/macTest/kotlin")
            }
            val macosTest = ss.maybeCreate("macosTest").also {
                dependsOnIfNotConnected(it, macTest)
                addKotlinSrcDir(it, "src/macosTest/kotlin")
            }
            ss.findByName("macosArm64Main")?.let { dependsOnIfNotConnected(it, macosMain) }
            ss.findByName("macosArm64Test")?.let { dependsOnIfNotConnected(it, macosTest) }
        }

        if ((backends.gtkEnabled || backends.kdeEnabled) && nativeDesktopMain != null && nativeDesktopTest != null) {
            val linuxCommon = ss.maybeCreate("linuxCommon").also {
                dependsOnIfNotConnected(it, nativeDesktopMain)
                addKotlinSrcDir(it, "src/linuxCommon/kotlin")
                addResourcesSrcDir(it, "src/linuxCommon/resources")
            }
            val linuxMain = ss.maybeCreate("linuxMain").also {
                dependsOnIfNotConnected(it, linuxCommon)
                addKotlinSrcDir(it, "src/linuxMain/kotlin")
                addKotlinSrcDir(it, "src/linuxCommon/kotlin")
                addResourcesSrcDir(it, "src/linuxMain/resources")
                addResourcesSrcDir(it, "src/linuxCommon/resources")
            }
            val linuxTest = ss.maybeCreate("linuxTest").also {
                dependsOnIfNotConnected(it, nativeDesktopTest)
                addKotlinSrcDir(it, "src/linuxTest/kotlin")
                addKotlinSrcDir(it, "src/linuxCommonTest/kotlin")
            }
            ss.findByName("linuxX64Main")?.let { dependsOnIfNotConnected(it, linuxMain) }
            ss.findByName("linuxArm64Main")?.let { dependsOnIfNotConnected(it, linuxMain) }
            ss.findByName("linuxX64Test")?.let { dependsOnIfNotConnected(it, linuxTest) }
            ss.findByName("linuxArm64Test")?.let { dependsOnIfNotConnected(it, linuxTest) }

            val linuxTargets = listOfNotNull(linuxX64Target, linuxArm64Target)
            val bothGtkAndKdeDirsExist = File(project.projectDir, "src/gtkMain").exists() &&
                File(project.projectDir, "src/kdeMain").exists()

            if (backends.gtkEnabled) {
                val gtk = ss.maybeCreate("gtk").also {
                    dependsOnIfNotConnected(it, linuxMain)
                    addKotlinSrcDir(it, "src/gtk/kotlin")
                    addResourcesSrcDir(it, "src/gtk/resources")
                }
                val gtkMain = ss.maybeCreate("gtkMain").also {
                    dependsOnIfNotConnected(it, gtk)
                    addKotlinSrcDir(it, "src/gtkMain/kotlin")
                    addKotlinSrcDir(it, "src/gtk/kotlin")
                    addKotlinSrcDir(it, project.layout.buildDirectory.dir("generated/genericui/launchers/gtk/kotlin"))
                    addResourcesSrcDir(it, "src/gtkMain/resources")
                    addResourcesSrcDir(it, "src/gtk/resources")
                }
                val gtkTest = ss.maybeCreate("gtkTest").also {
                    dependsOnIfNotConnected(it, linuxTest)
                    addKotlinSrcDir(it, "src/gtkTest/kotlin")
                }
                for (lt in linuxTargets) {
                    val comps = invokeNoArg(lt, "getCompilations") as? NamedDomainObjectContainer<*>
                    val gtkComp = comps?.maybeCreate("gtk")
                    val defaultSs = invokeNoArg(gtkComp, "getDefaultSourceSet")
                    if (defaultSs != null) {
                        dependsOnIfNotConnected(defaultSs, gtkMain)
                    }
                }
                if (!bothGtkAndKdeDirsExist) {
                    ss.findByName("linuxX64Main")?.let { dependsOnIfNotConnected(it, gtkMain) }
                    ss.findByName("linuxArm64Main")?.let { dependsOnIfNotConnected(it, gtkMain) }
                }
                ss.findByName("linuxX64Test")?.let { dependsOnIfNotConnected(it, gtkTest) }
                ss.findByName("linuxArm64Test")?.let { dependsOnIfNotConnected(it, gtkTest) }
            }

            if (backends.kdeEnabled) {
                val kde = ss.maybeCreate("kde").also {
                    dependsOnIfNotConnected(it, linuxMain)
                    addKotlinSrcDir(it, "src/kde/kotlin")
                    addResourcesSrcDir(it, "src/kde/resources")
                }
                val kdeMain = ss.maybeCreate("kdeMain").also {
                    dependsOnIfNotConnected(it, kde)
                    addKotlinSrcDir(it, "src/kdeMain/kotlin")
                    addKotlinSrcDir(it, "src/kde/kotlin")
                    addKotlinSrcDir(it, project.layout.buildDirectory.dir("generated/genericui/launchers/kde/kotlin"))
                    addResourcesSrcDir(it, "src/kdeMain/resources")
                    addResourcesSrcDir(it, "src/kde/resources")
                }
                val kdeTest = ss.maybeCreate("kdeTest").also {
                    dependsOnIfNotConnected(it, linuxTest)
                    addKotlinSrcDir(it, "src/kdeTest/kotlin")
                }
                for (lt in linuxTargets) {
                    val comps = invokeNoArg(lt, "getCompilations") as? NamedDomainObjectContainer<*>
                    val kdeComp = comps?.maybeCreate("kde")
                    val defaultSs = invokeNoArg(kdeComp, "getDefaultSourceSet")
                    if (defaultSs != null) {
                        dependsOnIfNotConnected(defaultSs, kdeMain)
                    }
                }
                if (!bothGtkAndKdeDirsExist && !(hasMainAppFragment && backends.gtkEnabled)) {
                    ss.findByName("linuxX64Main")?.let { dependsOnIfNotConnected(it, kdeMain) }
                    ss.findByName("linuxArm64Main")?.let { dependsOnIfNotConnected(it, kdeMain) }
                }
                ss.findByName("linuxX64Test")?.let { dependsOnIfNotConnected(it, kdeTest) }
                ss.findByName("linuxArm64Test")?.let { dependsOnIfNotConnected(it, kdeTest) }
            }
        }

        if (anyMobile && systemMain != null && systemTest != null) {
            val mobileCommon = ss.maybeCreate("mobileCommon").also {
                dependsOnIfNotConnected(it, systemMain)
                addKotlinSrcDir(it, "src/mobileCommon/kotlin")
                addResourcesSrcDir(it, "src/mobileCommon/resources")
            }
            val mobileMain = ss.maybeCreate("mobileMain").also {
                dependsOnIfNotConnected(it, mobileCommon)
                addKotlinSrcDir(it, "src/mobileMain/kotlin")
                addKotlinSrcDir(it, "src/mobileCommon/kotlin")
                addResourcesSrcDir(it, "src/mobileMain/resources")
                addResourcesSrcDir(it, "src/mobileCommon/resources")
            }
            val mobileTest = ss.maybeCreate("mobileTest").also {
                dependsOnIfNotConnected(it, systemTest)
                addKotlinSrcDir(it, "src/mobileTest/kotlin")
            }

            if (backends.androidEnabled) {
                val android = ss.maybeCreate("android").also {
                    dependsOnIfNotConnected(it, mobileMain)
                    if (jvmCommon != null) dependsOnIfNotConnected(it, jvmCommon)
                    addKotlinSrcDir(it, "src/android/kotlin")
                    addResourcesSrcDir(it, "src/android/resources")
                }
                ss.maybeCreate("androidMain").also {
                    dependsOnIfNotConnected(it, android)
                    addKotlinSrcDir(it, "src/androidMain/kotlin")
                    addKotlinSrcDir(it, "src/android/kotlin")
                    addKotlinSrcDir(it, project.layout.buildDirectory.dir("generated/genericui/android/kotlin"))
                    addResourcesSrcDir(it, "src/androidMain/resources")
                    addResourcesSrcDir(it, "src/android/resources")
                }
                val androidTest = ss.maybeCreate("androidTest").also {
                    dependsOnIfNotConnected(it, mobileTest)
                    if (jvmCommonTest != null) dependsOnIfNotConnected(it, jvmCommonTest)
                    addKotlinSrcDir(it, "src/androidTest/kotlin")
                }
                ss.findByName("androidUnitTest")?.let { dependsOnIfNotConnected(it, androidTest) }
                val androidTargetForHostCheck = (kmp as? KotlinMultiplatformExtension)?.targets?.firstOrNull {
                    it.platformType == KotlinPlatformType.androidJvm || it.name == "android"
                }
                val hostTestCompForCheck = androidTargetForHostCheck?.compilations?.firstOrNull {
                    it.name == "hostTest" || it.name == "androidHostTest" || it.name == "jestElectricRunner"
                }
                val hostTestInCustomTree = hostTestCompForCheck != null && (
                    KJestSourceSetHierarchyConfigurator.isCompilationInTree(hostTestCompForCheck, "jestElectricRunner") ||
                        KJestSourceSetHierarchyConfigurator.isCompilationInTree(hostTestCompForCheck, "jest")
                )
                if (!hostTestInCustomTree) {
                    ss.findByName("androidHostTest")?.let { dependsOnIfNotConnected(it, androidTest) }
                }
            }

            if (backends.iosEnabled || backends.ipadosEnabled) {
                val iosCommon = ss.maybeCreate("iosCommon").also {
                    dependsOnIfNotConnected(it, mobileMain)
                    if (appleMain != null) dependsOnIfNotConnected(it, appleMain)
                    addKotlinSrcDir(it, "src/iosCommonMain/kotlin")
                    addKotlinSrcDir(it, "src/iosCommon/kotlin")
                    addResourcesSrcDir(it, "src/iosCommonMain/resources")
                    addResourcesSrcDir(it, "src/iosCommon/resources")
                }
                val iosCommonTest = ss.maybeCreate("iosCommonTest").also {
                    dependsOnIfNotConnected(it, mobileTest)
                    if (appleTest != null) dependsOnIfNotConnected(it, appleTest)
                    addKotlinSrcDir(it, "src/iosCommonTest/kotlin")
                }
                val iosTargets = listOfNotNull(iosArm64Target, iosSimArm64Target)

                if (backends.iosEnabled) {
                    val ios = ss.maybeCreate("ios").also {
                        dependsOnIfNotConnected(it, iosCommon)
                        addKotlinSrcDir(it, "src/ios/kotlin")
                        addResourcesSrcDir(it, "src/ios/resources")
                    }
                    val iosMain = ss.maybeCreate("iosMain").also {
                        dependsOnIfNotConnected(it, ios)
                        addKotlinSrcDir(it, "src/iosMain/kotlin")
                        addKotlinSrcDir(it, "src/ios/kotlin")
                        addKotlinSrcDir(it, project.layout.buildDirectory.dir("generated/genericui/launchers/ios/kotlin"))
                        addResourcesSrcDir(it, "src/iosMain/resources")
                        addResourcesSrcDir(it, "src/ios/resources")
                    }
                    val iosTest = ss.maybeCreate("iosTest").also {
                        dependsOnIfNotConnected(it, iosCommonTest)
                        addKotlinSrcDir(it, "src/iosTest/kotlin")
                    }
                    ss.findByName("iosArm64Main")?.let { dependsOnIfNotConnected(it, iosMain) }
                    ss.findByName("iosSimulatorArm64Main")?.let { dependsOnIfNotConnected(it, iosMain) }
                    ss.findByName("iosArm64Test")?.let { dependsOnIfNotConnected(it, iosTest) }
                    ss.findByName("iosSimulatorArm64Test")?.let { dependsOnIfNotConnected(it, iosTest) }
                }

                if (backends.ipadosEnabled) {
                    val ipados = ss.maybeCreate("ipados").also {
                        dependsOnIfNotConnected(it, iosCommon)
                        addKotlinSrcDir(it, "src/ipados/kotlin")
                        addKotlinSrcDir(it, "src/ipad/kotlin")
                        addResourcesSrcDir(it, "src/ipados/resources")
                        addResourcesSrcDir(it, "src/ipad/resources")
                    }
                    val ipadosMain = ss.maybeCreate("ipadosMain").also {
                        dependsOnIfNotConnected(it, ipados)
                        addKotlinSrcDir(it, "src/ipadosMain/kotlin")
                        addKotlinSrcDir(it, "src/ipadMain/kotlin")
                        addKotlinSrcDir(it, "src/ipados/kotlin")
                        addKotlinSrcDir(it, "src/ipad/kotlin")
                        addKotlinSrcDir(it, project.layout.buildDirectory.dir("generated/genericui/launchers/ipados/kotlin"))
                        addResourcesSrcDir(it, "src/ipadosMain/resources")
                        addResourcesSrcDir(it, "src/ipadMain/resources")
                    }
                    val ipadosTest = ss.maybeCreate("ipadosTest").also {
                        dependsOnIfNotConnected(it, iosCommonTest)
                        addKotlinSrcDir(it, "src/ipadosTest/kotlin")
                        addKotlinSrcDir(it, "src/ipadTest/kotlin")
                    }
                    for (itgt in iosTargets) {
                        val comps = invokeNoArg(itgt, "getCompilations") as? NamedDomainObjectContainer<*>
                        val ipadosComp = comps?.maybeCreate("ipados")
                        val defaultSs = invokeNoArg(ipadosComp, "getDefaultSourceSet")
                        if (defaultSs != null) {
                            dependsOnIfNotConnected(defaultSs, ipadosMain)
                        }
                    }
                    if (!backends.iosEnabled) {
                        ss.findByName("iosArm64Main")?.let { dependsOnIfNotConnected(it, ipadosMain) }
                        ss.findByName("iosSimulatorArm64Main")?.let { dependsOnIfNotConnected(it, ipadosMain) }
                    }
                    ss.findByName("iosArm64Test")?.let { dependsOnIfNotConnected(it, ipadosTest) }
                    ss.findByName("iosSimulatorArm64Test")?.let { dependsOnIfNotConnected(it, ipadosTest) }
                }
            }
        }

        // 2b. Create and wire GenericUI *JestElectricRunner compilations & sourceSet hierarchy
        configureJestElectricRunnerHierarchy(
            project = project,
            kmp = kmp,
            ss = ss,
            extension = extension
        )

        // 3. Configure native desktop executable binaries (mingwX64, macosArm64, linuxX64, linuxArm64)
        configureNativeDesktopBinaries(
            project = project,
            extension = extension,
            mingwTarget = mingwTarget,
            macTargets = listOfNotNull(macArm64Target),
            linuxTargets = listOfNotNull(linuxX64Target, linuxArm64Target),
            defaultEntryPoint = if (hasMainAppFragment) "$generatedLauncherPackage.main" else ""
        )

        if (backends.iosEnabled || backends.ipadosEnabled) {
            configureIosFrameworks(
                project = project,
                extension = extension,
                iosTargets = listOfNotNull(iosArm64Target, iosSimArm64Target)
            )
        }

        // 3b. Wire consumer Kotlin/Native cinterops and nativeLibraries linker flags
        com.nexustools.genericui.plugin.nativebuild.GenericUiNativeBuildResolver
            .configureKotlinNativeInteropsAndLinks(project, extension)

        // 4. Register Development/Production build target tasks
        registerBuildTargetTasks(project, extension)

        for (cb in extension.externalTargetsConfiguredCallbacks.toList()) {
            try {
                cb.run()
            } catch (_: Throwable) {
                // Ignore failing external target callback.
            }
        }
    }

    /**
     * Applies user-configured `genericui { sourceSets { ... } }` dependencies and custom source dirs,
     * companion plugin extraProperties (`com.nexustools.genericui.*`), and default `kotlinx-coroutines-core`
     * and `com.nexustools.knode.jest:core` dependencies when enabled.
     */
    @Suppress("UNCHECKED_CAST")
    fun applySourceSetDependencies(project: Project, extension: GenericUiExtension) {
        val kmp = project.extensions.findByName("kotlin")
        val ssContainer = invokeNoArg(kmp, "getSourceSets") as? NamedDomainObjectContainer<*>

        val extraProps = project.extensions.extraProperties
        if (extraProps.has(EXTRA_GENERATED_KOTLIN_DIRS)) {
            val extraDirs = extraProps.get(EXTRA_GENERATED_KOTLIN_DIRS) as? Collection<*>
            extraDirs?.forEach { entry ->
                if (entry is Pair<*, *>) {
                    val ssName = entry.first?.toString() ?: "commonMain"
                    val dirObj = entry.second
                    if (dirObj != null) {
                        extension.registerGeneratedKotlinSrcDir(ssName, dirObj)
                    }
                }
            }
        }
        if (extraProps.has(EXTRA_EXTERNAL_DEPENDENCIES)) {
            val extraDeps = extraProps.get(EXTRA_EXTERNAL_DEPENDENCIES) as? Collection<*>
            extraDeps?.forEach { entry ->
                if (entry is Pair<*, *>) {
                    val ssName = entry.first?.toString() ?: "commonMain"
                    val depObj = entry.second
                    if (depObj != null) {
                        extension.registerExternalDependency(ssName, depObj)
                    }
                }
            }
        }
        if (extraProps.has(EXTRA_DEPENDENCY_BUILD_TASKS)) {
            val extraTasks = extraProps.get(EXTRA_DEPENDENCY_BUILD_TASKS) as? Collection<*>
            extraTasks?.forEach { taskObj ->
                if (taskObj != null) {
                    extension.registerDependencyBuildTask(taskObj)
                }
            }
        }

        if (extension.includeCoroutines) {
            val commonImpl = if (project.configurations.findByName("commonMainImplementation") != null) {
                "commonMainImplementation"
            } else {
                "implementation"
            }
            if (project.configurations.findByName(commonImpl) != null) {
                project.dependencies.add(
                    commonImpl,
                    "org.jetbrains.kotlinx:kotlinx-coroutines-core:${extension.coroutinesVersion}"
                )
            }
        }
        if (extension.testing.enabled) {
            val allowLegacyBridge = resolveAllowLegacyTestSourceSets(project, extension)
            val jestCoreDep = resolveModuleDependency(project, ":jest:core", extension.knodeVersion)
            if (project.configurations.findByName("commonJestElectricRunnerImplementation") != null) {
                project.dependencies.add("commonJestElectricRunnerImplementation", jestCoreDep)
            } else if (project.configurations.findByName("jestElectricRunnerImplementation") != null) {
                project.dependencies.add("jestElectricRunnerImplementation", jestCoreDep)
            }
            if (allowLegacyBridge && project.configurations.findByName("commonTestImplementation") != null) {
                project.dependencies.add("commonTestImplementation", jestCoreDep)
            }
        }

        for (spec in extension.sourceSets.allSpecs()) {
            val targetSs = ssContainer?.findByName(spec.name)
                ?: when (spec.name) {
                    "common" -> ssContainer?.findByName("commonMain")
                    "systemCommon" -> ssContainer?.findByName("systemMain") ?: ssContainer?.findByName("commonMain")
                    "appleCommon" -> ssContainer?.findByName("appleMain") ?: ssContainer?.findByName("systemMain")
                    "jvmCommon" -> ssContainer?.findByName("jvmCommon") ?: ssContainer?.findByName("systemMain")
                    "iosCommon" -> ssContainer?.findByName("iosCommon") ?: ssContainer?.findByName("mobileMain")
                    "macMain" -> ssContainer?.findByName("macosMain")
                    "linuxCommon" -> ssContainer?.findByName("linuxMain") ?: ssContainer?.findByName("linuxX64Main")
                    "nativeDesktopCommon", "desktopNativeCommon" ->
                        ssContainer?.findByName("nativeDesktopMain")
                            ?: ssContainer?.findByName("desktopNativeMain")
                            ?: ssContainer?.findByName("mingwX64Main")
                    "desktopCommon" -> ssContainer?.findByName("desktopMain") ?: ssContainer?.findByName("commonMain")
                    "macJestElectricRunner" -> ssContainer?.findByName("macosJestElectricRunner")
                    else -> null
                }

            if (targetSs != null) {
                for (srcPath in spec.kotlinSrcDirs) {
                    addKotlinSrcDir(targetSs, srcPath)
                }
                for (resPath in spec.resourcesSrcDirs) {
                    addResourcesSrcDir(targetSs, resPath)
                }
            }

            val configPrefix = when {
                targetSs != null -> spec.name
                spec.name.endsWith("JestElectricRunner") -> "commonJestElectricRunner"
                spec.name.endsWith("Test") -> "commonTest"
                else -> "commonMain"
            }
            addSpecDepsToConfig(project, "${configPrefix}Implementation", spec.implementationDependencies)
            addSpecDepsToConfig(project, "${configPrefix}Api", spec.apiDependencies)
            addSpecDepsToConfig(project, "${configPrefix}CompileOnly", spec.compileOnlyDependencies)
            addSpecDepsToConfig(project, "${configPrefix}RuntimeOnly", spec.runtimeOnlyDependencies)
        }
    }

    private fun addSpecDepsToConfig(project: Project, configName: String, deps: List<Any>) {
        if (deps.isEmpty()) return
        val cfg = project.configurations.findByName(configName)
            ?: when {
                configName.endsWith("JestElectricRunnerImplementation") ->
                    project.configurations.findByName("commonJestElectricRunnerImplementation")
                        ?: project.configurations.findByName("jestElectricRunnerImplementation")
                configName.endsWith("JestElectricRunnerApi") ->
                    project.configurations.findByName("commonJestElectricRunnerApi")
                configName.endsWith("JestElectricRunnerCompileOnly") ->
                    project.configurations.findByName("commonJestElectricRunnerCompileOnly")
                configName.endsWith("JestElectricRunnerRuntimeOnly") ->
                    project.configurations.findByName("commonJestElectricRunnerRuntimeOnly")
                configName.startsWith("linux") ->
                    project.configurations.findByName("linuxMainImplementation")
                        ?: project.configurations.findByName("linuxCommonImplementation")
                        ?: project.configurations.findByName("linuxX64MainImplementation")
                        ?: project.configurations.findByName("desktopNativeMainImplementation")
                        ?: project.configurations.findByName("nativeDesktopMainImplementation")
                        ?: project.configurations.findByName("commonMainImplementation")
                configName.startsWith("nativeDesktop") || configName.startsWith("desktopNative") ->
                    project.configurations.findByName("nativeDesktopMainImplementation")
                        ?: project.configurations.findByName("desktopNativeMainImplementation")
                        ?: project.configurations.findByName("mingwX64MainImplementation")
                        ?: project.configurations.findByName("commonMainImplementation")
                configName.startsWith("desktop") ->
                    project.configurations.findByName("desktopMainImplementation")
                        ?: project.configurations.findByName("systemMainImplementation")
                        ?: project.configurations.findByName("commonMainImplementation")
                configName.startsWith("system") ->
                    project.configurations.findByName("systemMainImplementation")
                        ?: project.configurations.findByName("commonMainImplementation")
                configName.startsWith("mobile") ->
                    project.configurations.findByName("mobileMainImplementation")
                        ?: project.configurations.findByName("systemMainImplementation")
                        ?: project.configurations.findByName("commonMainImplementation")
                configName.startsWith("apple") ->
                    project.configurations.findByName("appleMainImplementation")
                        ?: project.configurations.findByName("systemMainImplementation")
                        ?: project.configurations.findByName("commonMainImplementation")
                configName.startsWith("iosCommon") ->
                    project.configurations.findByName("iosCommonImplementation")
                        ?: project.configurations.findByName("mobileMainImplementation")
                        ?: project.configurations.findByName("commonMainImplementation")
                configName.startsWith("ipados") ->
                    project.configurations.findByName("ipadosMainImplementation")
                        ?: project.configurations.findByName("iosCommonImplementation")
                        ?: project.configurations.findByName("mobileMainImplementation")
                        ?: project.configurations.findByName("commonMainImplementation")
                configName.startsWith("jvmCommon") ->
                    project.configurations.findByName("jvmCommonImplementation")
                        ?: project.configurations.findByName("jvmMainImplementation")
                        ?: project.configurations.findByName("commonMainImplementation")
                else ->
                    project.configurations.findByName("commonMainImplementation")
                        ?: project.configurations.findByName("implementation")
            }
            ?: return
        for (dep in deps) {
            project.dependencies.add(cfg.name, dep)
        }
    }

    private fun configureJsTarget(jsTarget: Any, app: GenericUiApplicationConfig) {
        configureJsTarget(jsTarget, app, browser = true, nodejs = true)
    }

    private fun configureJsTarget(
        jsTarget: Any,
        app: GenericUiApplicationConfig,
        browser: Boolean,
        nodejs: Boolean
    ) {
        try {
            if (browser) invokeNoArg(jsTarget, "browser")
            if (nodejs) invokeNoArg(jsTarget, "nodejs")
            if (app.createExecutableBinaries) {
                val binaries = invokeNoArg(jsTarget, "getBinaries")
                invokeNoArg(binaries, "executable")
            }
        } catch (_: Throwable) {
            // Ignore optional JS/Wasm DSL failures.
        }
    }

    private fun invokeTargetFactory(kotlinExt: Any, methodName: String, targetName: String): Any? {
        if (targetName == methodName) {
            return invokeNoArg(kotlinExt, methodName)
        }
        val namedMethod = kotlinExt.javaClass.methods.firstOrNull {
            it.name == methodName &&
                it.parameterCount == 1 &&
                it.parameterTypes[0] == String::class.java
        }
        if (namedMethod != null) {
            return try {
                namedMethod.invoke(kotlinExt, targetName)
            } catch (_: Throwable) {
                invokeNoArg(kotlinExt, methodName)
            }
        }
        return invokeNoArg(kotlinExt, methodName)
    }

    internal fun resolveAllowLegacyTestSourceSets(project: Project, extension: GenericUiExtension): Boolean {
        val prop = project.providers.gradleProperty("kjest.allowLegacyTestSourceSets").orNull?.trim()
        return extension.testing.allowLegacyTestSourceSets && !prop.equals("false", ignoreCase = true)
    }

    internal fun bridgeLegacyConfigurations(
        project: Project,
        legacySourceSetName: String,
        electricSourceSetName: String
    ) {
        if (legacySourceSetName == electricSourceSetName) return
        for (suffix in listOf("Implementation", "CompileOnly", "RuntimeOnly", "Api")) {
            val legacyCfg = project.configurations.findByName("$legacySourceSetName$suffix") ?: continue
            val electricCfg = project.configurations.findByName("$electricSourceSetName$suffix") ?: continue
            if (legacyCfg !== electricCfg &&
                legacyCfg !in electricCfg.extendsFrom &&
                !transitivelyExtends(legacyCfg, electricCfg)
            ) {
                electricCfg.extendsFrom(legacyCfg)
            }
        }
    }

    private fun transitivelyExtends(root: Configuration, target: Configuration): Boolean {
        val visited = HashSet<Configuration>()
        val queue = ArrayDeque<Configuration>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (current === target) return true
            if (!visited.add(current)) continue
            queue.addAll(current.extendsFrom)
        }
        return false
    }

    private fun addLauncherKotlinSrcDirOnce(
        project: Project,
        sourceSet: KotlinSourceSet,
        scopeId: String
    ) {
        val key = "com.nexustools.genericui.electricLauncherSrc.${sourceSet.name}.$scopeId"
        val extras = project.extensions.extraProperties
        if (extras.has(key)) return
        extras.set(key, true)
        sourceSet.kotlin.srcDir(
            project.layout.buildDirectory.dir("generated/genericui/launchers/${scopeId}JestElectricRunner/kotlin")
        )
    }

    private fun configureJestElectricRunnerHierarchy(
        project: Project,
        kmp: Any,
        ss: NamedDomainObjectContainer<*>,
        extension: GenericUiExtension
    ) {
        val kmpExt = kmp as? KotlinMultiplatformExtension ?: return
        val backends = extension.backends
        val allowLegacyBridge = resolveAllowLegacyTestSourceSets(project, extension)
        val disambiguateWebNode = backends.requiresDualWebAndNodeDisambiguation()

        val targetElectricSourceSets = linkedMapOf<String, KotlinSourceSet>()
        for (target in kmpExt.targets) {
            if (target.platformType == KotlinPlatformType.common ||
                target.platformType == KotlinPlatformType.androidJvm ||
                target.name == "android"
            ) {
                continue
            }
            val mainComp = target.compilations.findByName("main") ?: continue
            val electricComp = target.compilations.maybeCreate("jestElectricRunner")
            if (mainComp !in electricComp.associatedCompilations) {
                electricComp.associateWith(mainComp)
            }
            targetElectricSourceSets[target.name] = electricComp.defaultSourceSet
        }

        val registeredElectricSourceSets = linkedSetOf<KotlinSourceSet>()
        fun ensureElectricSourceSet(
            name: String,
            legacyNames: List<String> = emptyList(),
            launcherScopeId: String? = null,
            extraDirNames: List<String> = emptyList()
        ): KotlinSourceSet {
            val electricSs = kmpExt.sourceSets.maybeCreate(name)
            electricSs.kotlin.srcDir("src/$name/kotlin")
            electricSs.resources.srcDir("src/$name/resources")
            for (extra in extraDirNames) {
                electricSs.kotlin.srcDir("src/$extra/kotlin")
                electricSs.resources.srcDir("src/$extra/resources")
            }
            if (launcherScopeId != null) {
                addLauncherKotlinSrcDirOnce(project, electricSs, launcherScopeId)
            }
            if (allowLegacyBridge) {
                for (legacyName in legacyNames) {
                    electricSs.kotlin.srcDir("src/$legacyName/kotlin")
                    electricSs.resources.srcDir("src/$legacyName/resources")
                    bridgeLegacyConfigurations(project, legacyName, name)
                }
            }
            registeredElectricSourceSets.add(electricSs)
            return electricSs
        }

        val commonElectric = ensureElectricSourceSet(
            name = "commonJestElectricRunner",
            legacyNames = listOf("commonTest")
        )

        fun wireTargetElectric(targetName: String, legacyTargetName: String, vararg parents: KotlinSourceSet) {
            val targetSs = targetElectricSourceSets[targetName]
                ?: (ss.findByName("${targetName}JestElectricRunner") as? KotlinSourceSet)
                ?: return
            targetSs.kotlin.srcDir("src/${targetSs.name}/kotlin")
            targetSs.resources.srcDir("src/${targetSs.name}/resources")
            for (parent in parents) {
                dependsOnIfNotConnected(targetSs, parent)
            }
            if (allowLegacyBridge) {
                targetSs.kotlin.srcDir("src/$legacyTargetName/kotlin")
                targetSs.resources.srcDir("src/$legacyTargetName/resources")
                bridgeLegacyConfigurations(project, legacyTargetName, targetSs.name)
            }
            registeredElectricSourceSets.add(targetSs)
        }

        if (backends.webEnabled) {
            val webElectric = ensureElectricSourceSet(
                name = "webJestElectricRunner",
                legacyNames = listOf("webTest"),
                launcherScopeId = "web"
            )
            dependsOnIfNotConnected(webElectric, commonElectric)
            if (disambiguateWebNode) {
                wireTargetElectric("jsWeb", "jsWebTest", webElectric)
                wireTargetElectric("wasmJsWeb", "wasmJsWebTest", webElectric)
            } else {
                if (backends.jsWebEnabled) wireTargetElectric("js", "jsTest", webElectric)
                if (backends.wasmJsWebEnabled) wireTargetElectric("wasmJs", "wasmJsTest", webElectric)
            }
        }

        if (backends.nodejsEnabled) {
            val nodeElectric = ensureElectricSourceSet(
                name = "nodeJestElectricRunner",
                legacyNames = listOf("nodeTest")
            )
            dependsOnIfNotConnected(nodeElectric, commonElectric)
            if (disambiguateWebNode) {
                wireTargetElectric("jsNode", "jsNodeTest", nodeElectric)
                wireTargetElectric("wasmJsNode", "wasmJsNodeTest", nodeElectric)
            } else {
                if (backends.jsNodeEnabled) wireTargetElectric("js", "jsTest", nodeElectric)
                if (backends.wasmJsNodeEnabled) wireTargetElectric("wasmJs", "wasmJsTest", nodeElectric)
            }
        }

        val anyDesktop = backends.windowsEnabled ||
            backends.macosEnabled ||
            backends.gtkEnabled ||
            backends.kdeEnabled ||
            backends.swingConfig.enabled
        val anyNativeDesktop = backends.windowsEnabled ||
            backends.macosEnabled ||
            backends.gtkEnabled ||
            backends.kdeEnabled
        val anyMobile = backends.androidEnabled || backends.iosEnabled || backends.ipadosEnabled
        val anyApple = backends.macosEnabled || backends.iosEnabled || backends.ipadosEnabled
        val anyJvm = backends.swingConfig.enabled || backends.androidEnabled
        val anySystem = anyDesktop || anyMobile || backends.cursesEnabled

        val systemElectric = if (anySystem) {
            ensureElectricSourceSet(
                name = "systemJestElectricRunner",
                legacyNames = listOf("systemTest", "systemCommonTest")
            ).also { dependsOnIfNotConnected(it, commonElectric) }
        } else {
            null
        }

        val appleElectric = if (anyApple && systemElectric != null) {
            ensureElectricSourceSet(
                name = "appleJestElectricRunner",
                legacyNames = listOf("appleTest", "appleCommonTest")
            ).also { dependsOnIfNotConnected(it, systemElectric) }
        } else {
            null
        }

        val jvmCommonElectric = if (anyJvm && systemElectric != null) {
            ensureElectricSourceSet(
                name = "jvmCommonJestElectricRunner",
                legacyNames = listOf("jvmCommonTest")
            ).also { dependsOnIfNotConnected(it, systemElectric) }
        } else {
            null
        }

        val desktopElectric = if (anyDesktop && systemElectric != null) {
            ensureElectricSourceSet(
                name = "desktopJestElectricRunner",
                legacyNames = listOf("desktopTest")
            ).also { dependsOnIfNotConnected(it, systemElectric) }
        } else {
            null
        }

        if (backends.swingConfig.enabled && desktopElectric != null) {
            val swingElectric = ensureElectricSourceSet(
                name = "swingJestElectricRunner",
                legacyNames = listOf("swingTest"),
                launcherScopeId = "swing"
            )
            dependsOnIfNotConnected(swingElectric, desktopElectric)
            if (jvmCommonElectric != null) dependsOnIfNotConnected(swingElectric, jvmCommonElectric)
            wireTargetElectric("jvm", "jvmTest", swingElectric)
        }

        if (backends.cursesEnabled && systemElectric != null) {
            val cursesElectric = ensureElectricSourceSet(
                name = "cursesJestElectricRunner",
                legacyNames = listOf("cursesTest"),
                launcherScopeId = "curses"
            )
            dependsOnIfNotConnected(cursesElectric, systemElectric)
            if (backends.cursesConfig.enableJvm && !backends.swingConfig.enabled) {
                wireTargetElectric("jvm", "jvmTest", cursesElectric)
            }
            if (backends.cursesConfig.enableMingwX64 && !backends.windowsEnabled) {
                wireTargetElectric("mingwX64", "mingwX64Test", cursesElectric)
            }
            if (backends.cursesConfig.enableMacosArm64 && !backends.macosEnabled) {
                wireTargetElectric("macosArm64", "macosArm64Test", cursesElectric)
            }
            if (backends.cursesConfig.enableLinuxX64 && !backends.gtkEnabled && !backends.kdeEnabled) {
                wireTargetElectric("linuxX64", "linuxX64Test", cursesElectric)
            }
            if (backends.cursesConfig.enableLinuxArm64 && !backends.gtkEnabled && !backends.kdeEnabled) {
                wireTargetElectric("linuxArm64", "linuxArm64Test", cursesElectric)
            }
        }

        val nativeDesktopElectric = if (anyNativeDesktop && desktopElectric != null) {
            ensureElectricSourceSet(
                name = "nativeDesktopJestElectricRunner",
                legacyNames = listOf("nativeDesktopTest", "desktopNativeTest"),
                extraDirNames = listOf("desktopNativeJestElectricRunner")
            ).also { dependsOnIfNotConnected(it, desktopElectric) }
        } else {
            null
        }

        if (backends.windowsEnabled && nativeDesktopElectric != null) {
            val windowsElectric = ensureElectricSourceSet(
                name = "windowsJestElectricRunner",
                legacyNames = listOf("windowsTest"),
                launcherScopeId = "windows"
            )
            dependsOnIfNotConnected(windowsElectric, nativeDesktopElectric)
            wireTargetElectric("mingwX64", "mingwX64Test", windowsElectric)
        }

        if (backends.macosEnabled && nativeDesktopElectric != null) {
            val macElectric = ensureElectricSourceSet(
                name = "macJestElectricRunner",
                legacyNames = listOf("macTest")
            )
            dependsOnIfNotConnected(macElectric, nativeDesktopElectric)
            if (appleElectric != null) dependsOnIfNotConnected(macElectric, appleElectric)

            val macosElectric = ensureElectricSourceSet(
                name = "macosJestElectricRunner",
                legacyNames = listOf("macosTest"),
                launcherScopeId = "macos"
            )
            dependsOnIfNotConnected(macosElectric, macElectric)
            wireTargetElectric("macosArm64", "macosArm64Test", macosElectric)
        }

        if ((backends.gtkEnabled || backends.kdeEnabled) && nativeDesktopElectric != null) {
            val linuxElectric = ensureElectricSourceSet(
                name = "linuxJestElectricRunner",
                legacyNames = listOf("linuxTest", "linuxCommonTest")
            )
            dependsOnIfNotConnected(linuxElectric, nativeDesktopElectric)
            wireTargetElectric("linuxX64", "linuxX64Test", linuxElectric)
            wireTargetElectric("linuxArm64", "linuxArm64Test", linuxElectric)

            if (backends.gtkEnabled) {
                val gtkElectric = ensureElectricSourceSet(
                    name = "gtkJestElectricRunner",
                    legacyNames = listOf("gtkTest"),
                    launcherScopeId = "gtk"
                )
                dependsOnIfNotConnected(gtkElectric, linuxElectric)
                wireTargetElectric("linuxX64", "linuxX64Test", gtkElectric)
                wireTargetElectric("linuxArm64", "linuxArm64Test", gtkElectric)
            }
            if (backends.kdeEnabled) {
                val kdeElectric = ensureElectricSourceSet(
                    name = "kdeJestElectricRunner",
                    legacyNames = listOf("kdeTest"),
                    launcherScopeId = "kde"
                )
                dependsOnIfNotConnected(kdeElectric, linuxElectric)
                wireTargetElectric("linuxX64", "linuxX64Test", kdeElectric)
                wireTargetElectric("linuxArm64", "linuxArm64Test", kdeElectric)
            }
        }

        if (anyMobile && systemElectric != null) {
            val mobileElectric = ensureElectricSourceSet(
                name = "mobileJestElectricRunner",
                legacyNames = listOf("mobileTest")
            )
            dependsOnIfNotConnected(mobileElectric, systemElectric)

            if (backends.androidEnabled) {
                val androidElectric = ensureElectricSourceSet(
                    name = "androidJestElectricRunner",
                    legacyNames = listOf("androidTest", "androidUnitTest"),
                    launcherScopeId = "android"
                )
                dependsOnIfNotConnected(androidElectric, mobileElectric)
                if (jvmCommonElectric != null) dependsOnIfNotConnected(androidElectric, jvmCommonElectric)

                val androidTarget = kmpExt.targets.firstOrNull {
                    it.platformType == KotlinPlatformType.androidJvm || it.name == "android"
                }
                val hostTestComp = androidTarget?.compilations?.firstOrNull {
                    it.name == "hostTest" || it.name == "androidHostTest" || it.name == "jestElectricRunner"
                }
                if (hostTestComp != null &&
                    KJestSourceSetHierarchyConfigurator.isCompilationInTree(hostTestComp, "jestElectricRunner")
                ) {
                    dependsOnIfNotConnected(hostTestComp.defaultSourceSet, androidElectric)
                    registeredElectricSourceSets.add(hostTestComp.defaultSourceSet)
                } else if (allowLegacyBridge) {
                    bridgeLegacyConfigurations(project, "androidHostTest", androidElectric.name)
                    androidElectric.kotlin.srcDir("src/androidHostTest/kotlin")
                    androidElectric.resources.srcDir("src/androidHostTest/resources")
                }
            }

            if (backends.iosEnabled || backends.ipadosEnabled) {
                val iosCommonElectric = ensureElectricSourceSet(
                    name = "iosCommonJestElectricRunner",
                    legacyNames = listOf("iosCommonTest")
                )
                dependsOnIfNotConnected(iosCommonElectric, mobileElectric)
                if (appleElectric != null) dependsOnIfNotConnected(iosCommonElectric, appleElectric)

                if (backends.iosEnabled) {
                    val iosElectric = ensureElectricSourceSet(
                        name = "iosJestElectricRunner",
                        legacyNames = listOf("iosTest"),
                        launcherScopeId = "ios"
                    )
                    dependsOnIfNotConnected(iosElectric, iosCommonElectric)
                    wireTargetElectric("iosArm64", "iosArm64Test", iosElectric)
                    wireTargetElectric("iosSimulatorArm64", "iosSimulatorArm64Test", iosElectric)
                }

                if (backends.ipadosEnabled) {
                    val ipadosElectric = ensureElectricSourceSet(
                        name = "ipadosJestElectricRunner",
                        legacyNames = listOf("ipadosTest", "ipadTest"),
                        launcherScopeId = "ipados",
                        extraDirNames = listOf("ipadJestElectricRunner")
                    )
                    dependsOnIfNotConnected(ipadosElectric, iosCommonElectric)
                    wireTargetElectric("iosArm64", "iosArm64Test", ipadosElectric)
                    wireTargetElectric("iosSimulatorArm64", "iosSimulatorArm64Test", ipadosElectric)
                }
            }
        }

        val kotlinDirs = registeredElectricSourceSets.flatMap { it.kotlin.srcDirs }.distinct()
        val resourceDirs = registeredElectricSourceSets.flatMap { it.resources.srcDirs }.distinct()
        KJestSourceSetHierarchyConfigurator.registerIdeaTestRoots(project, kotlinDirs, resourceDirs)
    }

    private fun applyLinkerOptsToAllBinaries(nativeTarget: Any, opts: List<String>) {
        if (opts.isEmpty()) return
        try {
            val binaries = invokeNoArg(nativeTarget, "getBinaries") as? org.gradle.api.DomainObjectCollection<*>
            binaries?.all(Action<Any> {
                val bin = this
                val existingOpts = invokeNoArg(bin, "getLinkerOpts") as? MutableCollection<*>
                val missingOpts = if (existingOpts != null) {
                    opts.filter { it !in existingOpts }
                } else {
                    opts
                }
                if (missingOpts.isNotEmpty()) {
                    bin.javaClass.methods.firstOrNull {
                        it.name == "linkerOpts" && it.parameterCount == 1 &&
                            Iterable::class.java.isAssignableFrom(it.parameterTypes[0])
                    }?.invoke(bin, missingOpts)
                }
            })
        } catch (_: Throwable) {
            // Ignore unavailable native binary linkerOpts.
        }
    }

    private fun configureNativeDesktopBinaries(
        project: Project,
        extension: GenericUiExtension,
        mingwTarget: Any?,
        macTargets: List<Any>,
        linuxTargets: List<Any>,
        defaultEntryPoint: String = ""
    ) {
        val baseWinLibs = listOf(
            "-Wl,--allow-multiple-definition",
            "-lgdi32",
            "-luser32",
            "-lcomdlg32",
            "-lshell32",
            "-lole32",
            "-ldwmapi",
            "-luxtheme",
            "-lmsimg32",
            "-static-libgcc",
            "-static-libstdc++",
            "-Wl,-Bstatic",
            "-lpthread",
            "-Wl,-Bdynamic"
        )
        val baseMacLinkerOpts = listOf(
            "-Wl,-rpath,@executable_path/../Frameworks",
            "-Wl,-rpath,@executable_path"
        )
        val baseLinuxLinkerOpts = listOf(
            "-Wl,-rpath,\$ORIGIN",
            "-Wl,-rpath,\$ORIGIN/lib"
        )

        if (mingwTarget != null) {
            applyLinkerOptsToAllBinaries(mingwTarget, baseWinLibs)
        }
        for (macTarget in macTargets) {
            applyLinkerOptsToAllBinaries(macTarget, baseMacLinkerOpts)
        }
        for (linuxTarget in linuxTargets) {
            applyLinkerOptsToAllBinaries(linuxTarget, baseLinuxLinkerOpts)
        }

        GenericUiBuildNativeSharedLibsTask.configureProject(project, extension)

        val app = extension.application
        val entryPointStr = defaultEntryPoint.trim()
        if (!app.createExecutableBinaries || entryPointStr.isEmpty()) {
            return
        }
        val resolvedBaseName = app.baseName.trim().ifEmpty { project.name }
        val buildDirFile = project.layout.buildDirectory.asFile.get()

        if (mingwTarget != null) {
            val winLinkerOpts = baseWinLibs.toMutableList()
            val winLinkDeps = mutableListOf<String>()
            if (!app.consoleApplication) {
                winLinkerOpts.add("-Wl,--subsystem,windows")
            }
            if (GenericUiDesktopResourceTask.findWindresExecutable() != null) {
                if (app.desktop.embedWindowsResources) {
                    val resFile = File(
                        buildDirFile,
                        "generated/genericui/desktop-resources/windows/app_resources.res"
                    )
                    winLinkerOpts.add(resFile.absolutePath)
                    winLinkDeps.add("prepareGenericUiDesktopResources")
                }
                val appResourcesObj = File(
                    buildDirFile,
                    "generated/genericui/resources/backends/windows/compiled/genericui_resources.o"
                )
                winLinkerOpts.add(appResourcesObj.absolutePath)
                winLinkDeps.add("compileGenericUiWindowsResources")
            }
            winLinkerOpts.addAll(app.extraWindowsLinkerOpts)
            configureTargetExecutable(
                nativeTarget = mingwTarget,
                namePrefix = null,
                compilationObj = null,
                entryPointStr = entryPointStr,
                baseNameStr = resolvedBaseName,
                linkerOptsList = winLinkerOpts,
                linkDependsOnTasks = winLinkDeps
            )
        }

        val (desktopCtx, secondaryDesktopExes) = collectDesktopContextAndSecondaryExecutables(project, extension)

        if (mingwTarget != null && secondaryDesktopExes.isNotEmpty()) {
            for (sec in secondaryDesktopExes) {
                val secWinOpts = baseWinLibs.toMutableList()
                val secWinDeps = mutableListOf<String>()
                if (!sec.windowsSubsystem.equals("console", ignoreCase = true)) {
                    secWinOpts.add("-Wl,--subsystem,${sec.windowsSubsystem}")
                }
                if (GenericUiDesktopResourceTask.findWindresExecutable() != null) {
                    if (app.desktop.embedWindowsResources) {
                        val resFile = File(
                            buildDirFile,
                            "generated/genericui/desktop-resources/windows/app_resources.res"
                        )
                        secWinOpts.add(resFile.absolutePath)
                        secWinDeps.add("prepareGenericUiDesktopResources")
                    }
                    val appResourcesObj = File(
                        buildDirFile,
                        "generated/genericui/resources/backends/windows/compiled/genericui_resources.o"
                    )
                    secWinOpts.add(appResourcesObj.absolutePath)
                    secWinDeps.add("compileGenericUiWindowsResources")
                }
                secWinOpts.addAll(
                    sec.windowsExtraLibs.mapNotNull { rawLib ->
                        val trimmed = rawLib.trim()
                        when {
                            trimmed.isEmpty() -> null
                            trimmed.startsWith("-") ||
                                trimmed.endsWith(".a", ignoreCase = true) ||
                                trimmed.endsWith(".lib", ignoreCase = true) ||
                                trimmed.endsWith(".o", ignoreCase = true) ||
                                trimmed.endsWith(".res", ignoreCase = true) ||
                                trimmed.contains('/') ||
                                trimmed.contains('\\') -> trimmed
                            else -> "-l$trimmed"
                        }
                    }
                )
                val safePrefix = sanitizeBinaryNamePrefix(sec.binaryBaseName)
                configureTargetExecutable(
                    nativeTarget = mingwTarget,
                    namePrefix = safePrefix,
                    compilationObj = null,
                    entryPointStr = sec.entryPointFqn,
                    baseNameStr = sec.binaryBaseName,
                    linkerOptsList = secWinOpts,
                    linkDependsOnTasks = secWinDeps
                )
            }
        }

        val macLinkerOpts = (baseMacLinkerOpts + listOf("-Wl,-export_dynamic") + app.extraPosixLinkerOpts).distinct()
        for (macTarget in macTargets) {
            val konanName = resolveKonanTargetName(macTarget)
            val (appResObj, compileTaskName) = ensurePosixAppResourcesObjectTask(
                project = project,
                platformDirName = "macos",
                konanTargetName = konanName
            )
            configureTargetExecutable(
                nativeTarget = macTarget,
                namePrefix = null,
                compilationObj = null,
                entryPointStr = entryPointStr,
                baseNameStr = resolvedBaseName,
                linkerOptsList = macLinkerOpts + appResObj.absolutePath,
                linkDependsOnTasks = listOf(compileTaskName)
            )
            for (sec in secondaryDesktopExes) {
                val safePrefix = sanitizeBinaryNamePrefix(sec.binaryBaseName)
                configureTargetExecutable(
                    nativeTarget = macTarget,
                    namePrefix = safePrefix,
                    compilationObj = null,
                    entryPointStr = sec.entryPointFqn,
                    baseNameStr = sec.binaryBaseName,
                    linkerOptsList = macLinkerOpts + sec.macosExtraLinkerOpts + appResObj.absolutePath,
                    linkDependsOnTasks = listOf(compileTaskName)
                )
            }
        }

        val linuxLinkerOpts = (
            baseLinuxLinkerOpts +
                listOf("-Wl,--export-dynamic-symbol=genericui_res_lookup_app") +
                app.extraPosixLinkerOpts
            ).distinct()
        val bothGtkAndKdeDirsExist = File(project.projectDir, "src/gtkMain").exists() &&
            File(project.projectDir, "src/kdeMain").exists()
        for (linuxTarget in linuxTargets) {
            val konanName = resolveKonanTargetName(linuxTarget)
            val (appResObj, compileTaskName) = ensurePosixAppResourcesObjectTask(
                project = project,
                platformDirName = "linux",
                konanTargetName = konanName
            )
            val targetLinuxLinkerOpts = linuxLinkerOpts + appResObj.absolutePath
            val targetLinuxDeps = listOf(compileTaskName)
            configureTargetExecutable(
                nativeTarget = linuxTarget,
                namePrefix = null,
                compilationObj = null,
                entryPointStr = entryPointStr,
                baseNameStr = resolvedBaseName,
                linkerOptsList = targetLinuxLinkerOpts,
                linkDependsOnTasks = targetLinuxDeps
            )
            if (!bothGtkAndKdeDirsExist) {
                for (sec in secondaryDesktopExes) {
                    val safePrefix = sanitizeBinaryNamePrefix(sec.binaryBaseName)
                    configureTargetExecutable(
                        nativeTarget = linuxTarget,
                        namePrefix = safePrefix,
                        compilationObj = null,
                        entryPointStr = sec.entryPointFqn,
                        baseNameStr = sec.binaryBaseName,
                        linkerOptsList = targetLinuxLinkerOpts + sec.linuxExtraLinkerOpts,
                        linkDependsOnTasks = targetLinuxDeps
                    )
                }
            }
            val comps = invokeNoArg(linuxTarget, "getCompilations") as? NamedDomainObjectContainer<*>
            if (extension.backends.gtkEnabled) {
                val gtkComp = comps?.findByName("gtk")
                if (gtkComp != null) {
                    configureTargetExecutable(
                        nativeTarget = linuxTarget,
                        namePrefix = "gtk",
                        compilationObj = gtkComp,
                        entryPointStr = entryPointStr,
                        baseNameStr = "$resolvedBaseName-gtk",
                        linkerOptsList = targetLinuxLinkerOpts,
                        linkDependsOnTasks = targetLinuxDeps
                    )
                    for (sec in secondaryDesktopExes) {
                        val safeCap = sanitizeBinaryNamePrefix(sec.binaryBaseName)
                            .replaceFirstChar { it.uppercaseChar() }
                        configureTargetExecutable(
                            nativeTarget = linuxTarget,
                            namePrefix = "gtk$safeCap",
                            compilationObj = gtkComp,
                            entryPointStr = sec.entryPointFqn,
                            baseNameStr = sec.binaryBaseName,
                            linkerOptsList = targetLinuxLinkerOpts + sec.linuxExtraLinkerOpts,
                            linkDependsOnTasks = targetLinuxDeps
                        )
                    }
                }
            }
            if (extension.backends.kdeEnabled) {
                val kdeComp = comps?.findByName("kde")
                if (kdeComp != null) {
                    configureTargetExecutable(
                        nativeTarget = linuxTarget,
                        namePrefix = "kde",
                        compilationObj = kdeComp,
                        entryPointStr = entryPointStr,
                        baseNameStr = "$resolvedBaseName-kde",
                        linkerOptsList = targetLinuxLinkerOpts,
                        linkDependsOnTasks = targetLinuxDeps
                    )
                    for (sec in secondaryDesktopExes) {
                        val safeCap = sanitizeBinaryNamePrefix(sec.binaryBaseName)
                            .replaceFirstChar { it.uppercaseChar() }
                        configureTargetExecutable(
                            nativeTarget = linuxTarget,
                            namePrefix = "kde$safeCap",
                            compilationObj = kdeComp,
                            entryPointStr = sec.entryPointFqn,
                            baseNameStr = sec.binaryBaseName,
                            linkerOptsList = targetLinuxLinkerOpts + sec.linuxExtraLinkerOpts,
                            linkDependsOnTasks = targetLinuxDeps
                        )
                    }
                }
            }
        }
    }

    @JvmName("sanitizeBinaryNamePrefix")
    internal fun sanitizeBinaryNamePrefix(binaryBaseName: String): String =
        binaryBaseName.replace(Regex("[^A-Za-z0-9]"), "")
            .ifEmpty { "secondary" }
            .replaceFirstChar { it.lowercaseChar() }

    @JvmName("collectDesktopContextAndSecondaryExecutables")
    internal fun collectDesktopContextAndSecondaryExecutables(
        project: Project,
        extension: GenericUiExtension
    ): Pair<
        com.nexustools.genericui.plugin.spi.ExtensionBuildContext,
        List<com.nexustools.genericui.plugin.spi.SecondaryDesktopExecutableContribution>
    > {
        val app = extension.application
        val resolvedBaseName = app.baseName.trim().ifEmpty { project.name }
        val enabledExtPathsSet = extension.extensions
            .enabledExtensionModulePathsForTarget(GenericUiVariantScope.DESKTOP_COMMON)
            .toSet()
        val extraSourceDirs = extension.sourceSets.allSpecs().flatMap { spec ->
            spec.kotlinSrcDirs.mapNotNull { dir ->
                when (dir) {
                    is File -> dir
                    is String -> File(dir).let { if (it.isAbsolute) it else File(project.projectDir, it.path) }
                    else -> null
                }
            }
        }
        val discoveredFrags = if (extraSourceDirs.isNotEmpty()) {
            (GenericUiFragmentScanner.scanProject(project.projectDir) +
                GenericUiFragmentScanner.scanSourceDirectories(extraSourceDirs))
                .distinctBy { "${it.qualifiedName}:${it.isMainFragment}:${it.isApplicationClass}" }
        } else {
            GenericUiFragmentScanner.scanProject(project.projectDir)
        }
        val scanSpecs = com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
            .allAnnotationScanSpecs(enabledExtPathsSet, project.projectDir)
        val discoveredSyms = GenericUiFragmentScanner.scanProjectSymbols(
            projectDir = project.projectDir,
            scanSpecs = scanSpecs,
            extraDirectories = extraSourceDirs
        )
        val resolvedLauncherPkg = GenericUiGenerateLaunchersTask.resolveGeneratedLauncherPackage(
            extension = extension,
            projectGroup = project.group.toString(),
            discoveredFragments = discoveredFrags
        )
        val desktopOptions = LinkedHashMap<String, String>(extension.extensions.extensionOptions).apply {
            put(
                com.nexustools.genericui.plugin.spi.ExtensionBuildContext.OPTION_ENABLED_BACKENDS,
                GenericUiGenerateLaunchersTask.enabledAllBackendScopes(extension.backends).joinToString(",") { it.id }
            )
            put(
                com.nexustools.genericui.plugin.spi.ExtensionBuildContext.OPTION_RESOURCES_ENABLED,
                extension.resources.enabled.toString()
            )
            val resPkg = extension.resources.packageName.trim()
            if (resPkg.isNotEmpty()) {
                put(
                    com.nexustools.genericui.plugin.spi.ExtensionBuildContext.OPTION_RESOURCE_PACKAGE,
                    resPkg
                )
            }
            val schemaEnabled = com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
                .allDescriptors(project.projectDir)
                .any { desc ->
                    desc.codegenContributions.any { it.kind == GenericUiCodegenTask.KIND_SCHEMA } &&
                        desc.modulePath in enabledExtPathsSet
                }
            put(
                com.nexustools.genericui.plugin.spi.ExtensionBuildContext.OPTION_SCHEMA_ENABLED,
                schemaEnabled.toString()
            )
            put(
                com.nexustools.genericui.plugin.spi.ExtensionBuildContext.OPTION_BINARY_CODECS_ENABLED,
                extension.includeCommon.toString()
            )
        }
        val desktopCtx = com.nexustools.genericui.plugin.spi.ExtensionBuildContext(
            projectRootDir = project.projectDir,
            projectName = project.name,
            appId = app.desktop.appId.trim().ifEmpty { resolvedBaseName },
            appName = app.desktop.appName.trim().ifEmpty { resolvedBaseName },
            appVersion = GenericUiGradlePlugin.resolveVariantWithProjectFallbacksStatic(
                project,
                extension,
                GenericUiVariantScope.COMMON
            ).appVersion,
            baseName = resolvedBaseName,
            generatedPackageName = resolvedLauncherPkg,
            enabledExtensionModulePaths = enabledExtPathsSet,
            customExtensionModulePaths = extension.extensions.customModulePaths.toSet(),
            discoveredFragments = discoveredFrags,
            discoveredSymbols = discoveredSyms,
            extensionOptions = desktopOptions
        )
        val secondaryDesktopExes = com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
            .collectDesktopContributions(desktopCtx)
            .flatMap { it.secondaryExecutables }
            .filter { it.binaryBaseName.isNotBlank() && it.entryPointFqn.isNotBlank() }
        return desktopCtx to secondaryDesktopExes
    }

    @JvmName("resolveKonanTargetName")
    internal fun resolveKonanTargetName(nativeTarget: Any): String {
        val gradleTargetName = (invokeNoArg(nativeTarget, "getName") as? String).orEmpty()
        return when (gradleTargetName) {
            "macosArm64" -> "macos_arm64"
            "macosX64" -> "macos_x64"
            "linuxX64" -> "linux_x64"
            "linuxArm64" -> "linux_arm64"
            "mingwX64" -> "mingw_x64"
            "iosArm64" -> "ios_arm64"
            "iosSimulatorArm64" -> "ios_simulator_arm64"
            else -> gradleTargetName.replace(Regex("([a-z0-9])([A-Z])"), "$1_$2").lowercase()
        }
    }

    @JvmName("ensurePosixAppResourcesObjectTask")
    internal fun ensurePosixAppResourcesObjectTask(
        project: Project,
        platformDirName: String,
        konanTargetName: String
    ): Pair<File, String> {
        val buildDir = project.layout.buildDirectory.asFile.get()
        val objOut = File(
            buildDir,
            "generated/genericui/resources/backends/$platformDirName/compiled/genericui_app_resources_$konanTargetName.o"
        )
        val suffix = konanTargetName.split('_', '-')
            .filter { it.isNotEmpty() }
            .joinToString("") { part -> part.replaceFirstChar { it.uppercaseChar() } }
        val taskName = "compileGenericUiAppResources$suffix"
        if (project.tasks.findByName(taskName) == null) {
            val cSourceFile = File(
                buildDir,
                "generated/genericui/resources/backends/$platformDirName/genericui_app_resources.c"
            )
            project.tasks.register(taskName) {
                group = GenericUiGradlePlugin.TASK_GROUP
                description = "Compiles embedded $platformDirName application resources C table for $konanTargetName."
                project.tasks.findByName("compileGenericUiResources")?.let { dependsOn(it) }
                doLast {
                    val effectiveC = if (cSourceFile.isFile) {
                        cSourceFile
                    } else {
                        cSourceFile.parentFile?.mkdirs()
                        cSourceFile.writeText(
                            GenericUiNativeResourceEmbedder.generatePosixResourceTableCSource(
                                lookupSymbol = "genericui_res_lookup_app",
                                resources = emptyMap(),
                                includeMachOConstSection = platformDirName == "macos"
                            ),
                            Charsets.UTF_8
                        )
                        cSourceFile
                    }
                    GenericUiNativeResourceEmbedder.compileCSourceToObject(
                        cFile = effectiveC,
                        objOut = objOut,
                        konanTargetName = konanTargetName
                    )
                }
            }
        }
        return objOut to taskName
    }

    private fun configureIosFrameworks(
        project: Project,
        extension: GenericUiExtension,
        iosTargets: List<Any>
    ) {
        val app = extension.application
        if (!app.createExecutableBinaries) return
        val frameworkBaseName = GenericUiGenerateIosAppTask.sanitizeFrameworkName(
            app.baseName.trim().ifEmpty { project.name }
        )
        val backends = extension.backends
        for (iosTarget in iosTargets) {
            try {
                val binaries = invokeNoArg(iosTarget, "getBinaries")
                if (binaries != null) {
                    fun configureFrameworkBinary(fw: Any) {
                        fw.javaClass.methods.firstOrNull {
                            it.name == "setBaseName" && it.parameterCount == 1
                        }?.invoke(fw, frameworkBaseName)
                        fw.javaClass.methods.firstOrNull {
                            it.name == "setStatic" && it.parameterCount == 1 &&
                                (it.parameterTypes[0] == Boolean::class.javaPrimitiveType ||
                                    it.parameterTypes[0] == java.lang.Boolean::class.java)
                        }?.invoke(fw, true)
                        val buildTypeName = invokeNoArg(fw, "getBuildType")?.toString().orEmpty()
                        val fwName = invokeNoArg(fw, "getName")?.toString().orEmpty()
                        val isReleaseFramework = buildTypeName.equals("RELEASE", ignoreCase = true) ||
                            fwName.contains("Release", ignoreCase = true)
                        if (isReleaseFramework) {
                            val releaseFlags = listOf(
                                "-opt",
                                "-Xadd-light-debug=disable",
                                "-Xg-generate-debug-trampoline=disable",
                                "-Xno-objc-generics"
                            )
                            val existingArgs = (invokeNoArg(fw, "getFreeCompilerArgs") as? List<*>)
                                ?.mapNotNull { it as? String }
                                .orEmpty()
                            val mergedArgs = (existingArgs + releaseFlags).distinct()
                            fw.javaClass.methods.firstOrNull {
                                it.name == "setFreeCompilerArgs" && it.parameterCount == 1 &&
                                    List::class.java.isAssignableFrom(it.parameterTypes[0])
                            }?.invoke(fw, mergedArgs)
                        }
                    }
                    val configureAction = Action<Any> {
                        configureFrameworkBinary(this)
                    }
                    val findFw = binaries.javaClass.methods.firstOrNull {
                        it.name == "findFramework" && it.parameterCount == 1 && it.parameterTypes[0] == String::class.java
                    }
                    if (backends.iosEnabled || !backends.ipadosEnabled) {
                        val existingDebug = findFw?.invoke(binaries, "DEBUG")
                        val existingRelease = findFw?.invoke(binaries, "RELEASE")
                        if (existingDebug == null && existingRelease == null) {
                            binaries.javaClass.methods.firstOrNull {
                                it.name == "framework" && it.parameterCount == 1 &&
                                    Action::class.java.isAssignableFrom(it.parameterTypes[0])
                            }?.invoke(binaries, configureAction)
                        } else {
                            existingDebug?.let { configureAction.execute(it) }
                            existingRelease?.let { configureAction.execute(it) }
                        }
                    }
                    if (backends.ipadosEnabled) {
                        if (!backends.iosEnabled) {
                            val existingDebug = findFw?.invoke(binaries, "DEBUG")
                            val existingRelease = findFw?.invoke(binaries, "RELEASE")
                            if (existingDebug == null && existingRelease == null) {
                                binaries.javaClass.methods.firstOrNull {
                                    it.name == "framework" && it.parameterCount == 1 &&
                                        Action::class.java.isAssignableFrom(it.parameterTypes[0])
                                }?.invoke(binaries, configureAction)
                            } else {
                                existingDebug?.let { configureAction.execute(it) }
                                existingRelease?.let { configureAction.execute(it) }
                            }
                        } else {
                            val comps = invokeNoArg(iosTarget, "getCompilations") as? NamedDomainObjectContainer<*>
                            val ipadosComp = comps?.findByName("ipados")
                            if (ipadosComp != null) {
                                val ipadosFwAction = Action<Any> {
                                    val fw = this
                                    fw.javaClass.methods.firstOrNull {
                                        it.name == "setCompilation" && it.parameterCount == 1
                                    }?.invoke(fw, ipadosComp)
                                    configureFrameworkBinary(fw)
                                }
                                val existingNamed = (binaries as? Iterable<*>)?.filterNotNull()?.filter { bin ->
                                    val binName = try {
                                        bin.javaClass.getMethod("getName").invoke(bin) as? String
                                    } catch (_: Throwable) {
                                        null
                                    }.orEmpty()
                                    binName.startsWith("ipados", ignoreCase = true) && binName.endsWith("Framework", ignoreCase = true)
                                }.orEmpty()
                                if (existingNamed.isEmpty()) {
                                    binaries.javaClass.methods.firstOrNull {
                                        it.name == "framework" && it.parameterCount == 2 &&
                                            it.parameterTypes[0] == String::class.java &&
                                            Action::class.java.isAssignableFrom(it.parameterTypes[1])
                                    }?.invoke(binaries, "ipados", ipadosFwAction)
                                } else {
                                    existingNamed.forEach { ipadosFwAction.execute(it) }
                                }
                            }
                        }
                    }
                }
            } catch (_: Throwable) {
                // Ignore unavailable Apple framework binary DSL hooks.
            }
        }
    }

    private fun configureTargetExecutable(
        nativeTarget: Any,
        namePrefix: String?,
        compilationObj: Any?,
        entryPointStr: String,
        baseNameStr: String,
        linkerOptsList: List<String>,
        linkDependsOnTasks: List<String> = emptyList()
    ) {
        val binaries = invokeNoArg(nativeTarget, "getBinaries") ?: return
        val configureAction = Action<Any> {
            val exe = this
            if (compilationObj != null) {
                exe.javaClass.methods.firstOrNull {
                    it.name == "setCompilation" && it.parameterCount == 1
                }?.invoke(exe, compilationObj)
            }
            exe.javaClass.methods.firstOrNull {
                it.name == "setEntryPoint" && it.parameterCount == 1
            }?.invoke(exe, entryPointStr)
            exe.javaClass.methods.firstOrNull {
                it.name == "setBaseName" && it.parameterCount == 1
            }?.invoke(exe, baseNameStr)
            if (linkerOptsList.isNotEmpty()) {
                val existingOpts = invokeNoArg(exe, "getLinkerOpts") as? MutableCollection<*>
                val missingOpts = if (existingOpts != null) {
                    linkerOptsList.filter { it !in existingOpts }
                } else {
                    linkerOptsList
                }
                if (missingOpts.isNotEmpty()) {
                    exe.javaClass.methods.firstOrNull {
                        it.name == "linkerOpts" && it.parameterCount == 1 &&
                            Iterable::class.java.isAssignableFrom(it.parameterTypes[0])
                    }?.invoke(exe, missingOpts)
                }
            }
            if (linkDependsOnTasks.isNotEmpty()) {
                val linkTaskProvider = invokeNoArg(exe, "getLinkTaskProvider") as? TaskProvider<*>
                linkTaskProvider?.configure {
                    for (depName in linkDependsOnTasks) {
                        project.tasks.findByName(depName)?.let { dependsOn(it) } ?: dependsOn(depName)
                    }
                }
            }
        }

        try {
            if (namePrefix == null) {
                val findExec = binaries.javaClass.methods.firstOrNull {
                    it.name == "findExecutable" && it.parameterCount == 1 && it.parameterTypes[0] == String::class.java
                }
                val existingDebug = findExec?.invoke(binaries, "DEBUG")
                val existingRelease = findExec?.invoke(binaries, "RELEASE")
                if (existingDebug == null && existingRelease == null) {
                    binaries.javaClass.methods.firstOrNull {
                        it.name == "executable" && it.parameterCount == 1 &&
                            Action::class.java.isAssignableFrom(it.parameterTypes[0])
                    }?.invoke(binaries, configureAction)
                } else {
                    existingDebug?.let { configureAction.execute(it) }
                    existingRelease?.let { configureAction.execute(it) }
                }
            } else {
                val findNamedExec = binaries.javaClass.methods.firstOrNull {
                    it.name == "findExecutable" && it.parameterCount == 2 &&
                        it.parameterTypes[0] == String::class.java &&
                        it.parameterTypes[1] == String::class.java
                }
                val existingNamedDebug = findNamedExec?.invoke(binaries, namePrefix, "DEBUG")
                val existingNamedRelease = findNamedExec?.invoke(binaries, namePrefix, "RELEASE")
                if (existingNamedDebug == null && existingNamedRelease == null) {
                    binaries.javaClass.methods.firstOrNull {
                        it.name == "executable" && it.parameterCount == 2 &&
                            it.parameterTypes[0] == String::class.java &&
                            Action::class.java.isAssignableFrom(it.parameterTypes[1])
                    }?.invoke(binaries, namePrefix, configureAction)
                } else {
                    existingNamedDebug?.let { configureAction.execute(it) }
                    existingNamedRelease?.let { configureAction.execute(it) }
                }
            }
        } catch (_: Throwable) {
            // Ignore unavailable native executable binary configuration.
        }
    }

    /**
     * Registers canonical GenericUI `development<Target>` and `production<Target>` build target tasks:
     * - Windows (`X32`, `X64`, `Arm64` + Host Aggregate): `developmentWindows`, `productionWindows`,
     *   `developmentWindowsX64`, `productionWindowsX64`, `developmentWindowsX32`, `productionWindowsX32`,
     *   `developmentWindowsArm64`, `productionWindowsArm64`
     * - macOS (Apple Silicon `Arm64` Only): `developmentMac`, `productionMac`, `developmentMacArm64`, `productionMacArm64`
     * - Linux GTK (`X32`, `X64`, `Arm32`, `Arm64` + Aggregate): `developmentLinuxGtk`, `productionLinuxGtk`,
     *   `developmentLinuxGtkX32`, `productionLinuxGtkX32`, `developmentLinuxGtkX64`, `productionLinuxGtkX64`,
     *   `developmentLinuxGtkArm32`, `productionLinuxGtkArm32`, `developmentLinuxGtkArm64`, `productionLinuxGtkArm64`
     * - Linux KDE (`X32`, `X64`, `Arm32`, `Arm64` + Aggregate): `developmentLinuxKde`, `productionLinuxKde`,
     *   `developmentLinuxKdeX32`, `productionLinuxKdeX32`, `developmentLinuxKdeX64`, `productionLinuxKdeX64`,
     *   `developmentLinuxKdeArm32`, `productionLinuxKdeArm32`, `developmentLinuxKdeArm64`, `productionLinuxKdeArm64`
     * - Android (Pure Java/DEX Universal APK + CPU-Specific Kotlin/Native Targets `X32`, `X64`, `Arm32`, `Arm64`):
     *   `developmentAndroid`, `productionAndroid`, `developmentAndroidX32`, `productionAndroidX32`,
     *   `developmentAndroidX64`, `productionAndroidX64`, `developmentAndroidArm32`, `productionAndroidArm32`,
     *   `developmentAndroidArm64`, `productionAndroidArm64`
     * - iOS (`Arm64` Device & `SimulatorArm64` Apple Silicon Simulator + Aggregate): `developmentIos`, `productionIos`,
     *   `developmentIosArm64`, `productionIosArm64`, `developmentIosSimulatorArm64`, `productionIosSimulatorArm64`
     * - Swing & Web (Unified, No Sub-Targets): `developmentSwing`, `productionSwing`, `developmentWeb`, `productionWeb`
     */
    internal fun isMediaExtensionEnabled(extension: GenericUiExtension): Boolean =
        extension.extensions.mediaEnabled ||
            ":extensions:media:media" in extension.extensions.enabledExtensionModulePathsForTarget(
                GenericUiVariantScope.DESKTOP_COMMON
            )

    internal fun isGpuExtensionEnabled(extension: GenericUiExtension): Boolean =
        extension.extensions.gpuEnabled ||
            ":extensions:graphics:gpu" in extension.extensions.enabledExtensionModulePathsForTarget(
                GenericUiVariantScope.DESKTOP_COMMON
            )

    private fun ensureExtensionNativeBundleTasksRegistered(project: Project, extension: GenericUiExtension) {
        if (project.tasks.findByName("bundleGenericUiVlc") == null) {
            project.tasks.register("bundleGenericUiVlc", GenericUiNativeBundleTask::class.java) {
                group = GenericUiGradlePlugin.TASK_GROUP
                description = "Stages LibVLC native runtime libraries (libvlc, libvlccore, plugins/) for desktop media targets."
                bundleId.set("vlc")
                bundleKind.set("vlc")
                bundleEnabled.set(project.provider {
                    extension.graphics.bundleVlcOnDesktop && isMediaExtensionEnabled(extension)
                })
                options.set(project.provider {
                    mapOf(
                        GenericUiNativeBundleTask.OPT_VLC_HDR_TONEMAPPING to extension.graphics.enableVlcHdrToneMapping.toString(),
                        GenericUiNativeBundleTask.OPT_VLC_HARDWARE_DECODE to extension.graphics.enableVlcHardwareDecode.toString()
                    )
                })
                if (System.getProperty("os.name").orEmpty().lowercase().let { it.contains("mac") || it.contains("darwin") }) {
                    val mediaProj = project.rootProject.findProject(":extensions:media:media")
                    if (mediaProj != null) {
                        dependsOn(mediaProj.tasks.named("compileMacosOpusVlcPlugin"))
                        sourceFiles.from(
                            mediaProj.layout.buildDirectory.file("generated/genericui/macosOpusVlcPlugin/libgenericui_opus_plugin.dylib")
                        )
                    } else {
                        val genericUiBuild = project.gradle.includedBuilds.firstOrNull {
                            it.name.equals("GenericUI", ignoreCase = true)
                        }
                        if (genericUiBuild != null) {
                            dependsOn(genericUiBuild.task(":extensions:media:media:compileMacosOpusVlcPlugin"))
                            sourceFiles.from(
                                File(genericUiBuild.projectDir, "extensions/media/media/build/generated/genericui/macosOpusVlcPlugin/libgenericui_opus_plugin.dylib")
                            )
                        }
                    }
                }
                outputDirectory.set(project.layout.buildDirectory.dir("generated/genericui/nativeBundle/vlc"))
            }
        }
        val desktopPaths = extension.extensions
            .enabledExtensionModulePathsForTarget(GenericUiVariantScope.DESKTOP_COMMON).toSet()
        val ctx = com.nexustools.genericui.plugin.spi.ExtensionBuildContext(
            projectRootDir = project.projectDir,
            projectName = project.name,
            appId = extension.app.id,
            appName = extension.app.name,
            appVersion = extension.app.version,
            baseName = extension.application.baseName.trim().ifEmpty { project.name },
            generatedPackageName = extension.app.packageName,
            enabledExtensionModulePaths = desktopPaths,
            customExtensionModulePaths = extension.extensions.customModulePaths.toSet(),
            extensionOptions = extension.extensions.extensionOptions
        )
        for (bundleSpec in com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
            .collectNativeBundleSpecs(ctx)
        ) {
            if (bundleSpec.taskName.isBlank() || bundleSpec.kind == "daemongui") continue
            if (project.tasks.findByName(bundleSpec.taskName) == null) {
                project.tasks.register(bundleSpec.taskName, GenericUiNativeBundleTask::class.java) {
                    group = GenericUiGradlePlugin.TASK_GROUP
                    description = bundleSpec.description.ifBlank { "Stages ${bundleSpec.id} native bundle." }
                    bundleId.set(bundleSpec.id)
                    bundleKind.set(bundleSpec.kind)
                    bundleEnabled.set(true)
                    outputDirectory.set(project.layout.buildDirectory.dir(bundleSpec.outputRelativeDir))
                }
            }
        }
    }

    internal fun copyFilteredDirectoryContents(sourceDir: File, targetDir: File, setExecutableOnBinaries: Boolean = false) {
        GenericUiSymlinkPreservingCopy.copyDirectoryContentsPreservingSymlinks(
            sourceDir = sourceDir,
            targetDir = targetDir,
            sourceRoot = sourceDir,
            setExecutableOnBinaries = setExecutableOnBinaries,
            entryFilter = { !isExcludedStaticCoreLibrary(it) }
        )
    }

    private fun purgeExcludedStaticCoreLibraries(rootDir: File) {
        GenericUiSymlinkPreservingCopy.walkPathsNoFollow(rootDir, bottomUp = true) { p ->
            val f = p.toFile()
            if (!Files.isDirectory(p, LinkOption.NOFOLLOW_LINKS) && isExcludedStaticCoreLibrary(f)) {
                try {
                    Files.deleteIfExists(p)
                } catch (_: Throwable) {
                    // Best-effort cleanup of excluded static core libraries.
                }
            }
        }
    }

    internal fun stageWindowsNativeExtensionBundles(
        buildDir: File,
        distDir: File,
        candidateBinDirs: List<File>,
        mode: String,
        mediaEnabled: Boolean,
        gpuEnabled: Boolean,
        legacySecondaryBinaryNames: Set<String> = emptySet()
    ) {
        val destinations = buildList {
            add(distDir)
            candidateBinDirs.filter { it.exists() || it.name.contains("Executable") || it.name.contains("Test") }.forEach { add(it) }
        }.distinct()

        if (mediaEnabled) {
            val vlcWinDir = File(buildDir, "generated/genericui/nativeBundle/vlc/windows")
            if (vlcWinDir.isDirectory) {
                for (dest in destinations) {
                    copyFilteredDirectoryContents(vlcWinDir, dest)
                }
            }
        }

        if (gpuEnabled) {
            val gpuWinDir = File(buildDir, "generated/genericui/nativeBundle/gpu/windows")
            if (gpuWinDir.isDirectory) {
                for (dest in destinations) {
                    copyFilteredDirectoryContents(gpuWinDir, dest)
                }
            }
        }

        for (dest in destinations) {
            purgeExcludedStaticCoreLibraries(dest)
            listOf("gui", "app", "res").forEach { staleDir ->
                File(dest, staleDir).takeIf { it.exists() }?.deleteRecursively()
            }
            for (legacyName in legacySecondaryBinaryNames) {
                File(dest, "$legacyName.exe").takeIf { it.exists() }?.delete()
                File(dest, legacyName).takeIf { it.exists() }?.delete()
            }
            dest.listFiles()?.forEach { f ->
                if (f.isFile && f.name.lowercase().endsWith(".dll.a")) {
                    try {
                        f.delete()
                    } catch (_: Throwable) {
                        // Ignore locked import library files.
                    }
                }
            }
        }
    }

    private fun assembleMacosAppBundle(
        project: Project,
        extension: GenericUiExtension,
        buildDir: File,
        distDir: File,
        candidateBinDirs: List<File>,
        mode: String,
        mediaEnabled: Boolean,
        gpuEnabled: Boolean,
        secondaryExes: List<com.nexustools.genericui.plugin.spi.SecondaryDesktopExecutableContribution> = emptyList()
    ) {
        val appName = extension.application.desktop.appName.trim().ifEmpty {
            extension.app.name.trim().ifEmpty {
                extension.application.baseName.trim().ifEmpty { project.name }
            }
        }
        val baseName = extension.application.baseName.trim().ifEmpty { project.name }
        val appId = extension.application.desktop.appId.trim().ifEmpty {
            extension.app.id.trim().ifEmpty {
                val grp = project.group.toString().trim()
                if (grp.isNotEmpty() && grp != "unspecified") grp else "com.nexustools.${baseName.lowercase()}"
            }
        }
        val resolvedMac = GenericUiGradlePlugin.resolveVariantWithProjectFallbacksStatic(
            project,
            extension,
            GenericUiVariantScope.MACOS
        )
        val appVersion = resolvedMac.appVersion
        val gitHash = resolvedMac.gitHash
        val macosBundleVersion = GenericUiGitVersionResolver.resolveMacosBundleVersion(
            version = appVersion,
            buildVersion = resolvedMac.buildVersion,
            gitHash = gitHash
        )

        val appVendor = extension.app.vendor.trim().ifEmpty {
            extension.application.desktop.vendor.trim().ifEmpty { "NexusTools" }
        }
        val resolvedPackageName = extension.app.packageName.trim().ifEmpty {
            extension.application.androidNamespace.trim().ifEmpty { appId }
        }
        val appCopyright = extension.app.copyright.trim().ifEmpty {
            extension.application.desktop.copyright.trim().ifEmpty {
                GenericUiVariantResolver.deriveDefaultCopyright(
                    packageName = resolvedPackageName,
                    appId = appId,
                    fallbackVendor = appVendor
                )
            }
        }
        val appBundleDir = File(distDir, "$appName.app")
        val contentsDir = File(appBundleDir, "Contents")
        val macOsDir = File(contentsDir, "MacOS")
        val frameworksDir = File(contentsDir, "Frameworks")
        val resourcesDir = File(contentsDir, "Resources")
        macOsDir.mkdirs()
        frameworksDir.mkdirs()
        resourcesDir.mkdirs()

        // 1.PkgInfo
        File(contentsDir, "PkgInfo").writeText("APPL????", Charsets.US_ASCII)

        // 2. Main executable in Contents/MacOS/<executable>
        macOsDir.listFiles()?.forEach { existing ->
            if (existing.isFile && existing.name.endsWith(".dylib", ignoreCase = true)) {
                try {
                    existing.delete()
                } catch (_: Throwable) {
                    // Ignore failure deleting stale macOS dylib.
                }
            }
        }
        val exeCandidates = buildList {
            for (binDir in candidateBinDirs) {
                if (binDir.isDirectory) {
                    binDir.listFiles()?.filter {
                        it.isFile && (it.extension == "kexe" || it.name == baseName || it.canExecute()) &&
                            !it.name.endsWith(".dylib") && !it.name.endsWith(".plist")
                    }?.forEach { add(it) }
                }
            }
        }
        fun candidateBinaryName(file: File): String =
            if (file.extension.equals("kexe", ignoreCase = true)) {
                file.nameWithoutExtension
            } else {
                file.name
            }
        val secondaryByBaseName = secondaryExes.associateBy { it.binaryBaseName }
        val protectedPrimaryNames = setOf(baseName, "$baseName-gtk", "$baseName-kde")
        val legacySecondaryNames = secondaryExes
            .flatMap { it.legacyBinaryBaseNames }
            .filter { it.isNotBlank() && it !in secondaryByBaseName && it !in protectedPrimaryNames }
            .toSet()
        val excludedPrimaryNames = secondaryByBaseName.keys + legacySecondaryNames
        val primaryExe = exeCandidates.firstOrNull { candidate ->
            candidateBinaryName(candidate) !in excludedPrimaryNames
        }
        val bundleExecutableName = baseName
        val targetExeFile = File(macOsDir, bundleExecutableName)
        for (staleName in legacySecondaryNames) {
            File(macOsDir, staleName).takeIf { it.exists() }?.delete()
            File(macOsDir, "$staleName.kexe").takeIf { it.exists() }?.delete()
        }
        for (sec in secondaryExes) {
            if (!sec.macosHelperBundleSuffix.isNullOrBlank()) {
                val helperExeName = if (sec.binaryBaseName.endsWith(".exe", ignoreCase = true)) {
                    sec.binaryBaseName.dropLast(4)
                } else {
                    sec.binaryBaseName
                }
                if (helperExeName != bundleExecutableName) {
                    File(macOsDir, helperExeName).takeIf { it.exists() }?.delete()
                    File(macOsDir, "$helperExeName.kexe").takeIf { it.exists() }?.delete()
                }
            }
        }

        extension.extensions.syncAllExtensionOptions()
        val desktopModules = extension.extensions
            .enabledExtensionModulePathsForTarget(GenericUiVariantScope.DESKTOP_COMMON).toSet()
        val localNetDescKeys = com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
            .collectMacosLocalNetworkDescOptionKeys(desktopModules, project.projectDir)
        val bonjourKeys = com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
            .collectMacosBonjourServicesOptionKeys(desktopModules, project.projectDir)
        val extOpts = extension.extensions.extensionOptions
        val localNetDesc = localNetDescKeys
            .firstNotNullOfOrNull { key -> extOpts[key]?.trim()?.takeIf { it.isNotEmpty() } }
            ?: extension.application.desktop.macLocalNetworkUsageDescription.trim().takeIf { it.isNotEmpty() }
        val bonjourServices = (
            bonjourKeys.flatMap { key -> extOpts[key]?.split(',').orEmpty() } +
                extension.application.desktop.macBonjourServices
            )
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val macMinSystemVersion = extension.application.desktop.macMinimumSystemVersion.trim().ifEmpty { "12.0" }
        val macCategory = extension.application.desktop.macCategory.trim().ifEmpty { "public.app-category.utilities" }
        val multipleInstancesProhibited = extension.application.desktop.macMultipleInstancesProhibited
        val helpersDir = File(contentsDir, "Helpers")
        data class StagedHelperBundle(
            val bundleDir: File,
            val executableFile: File,
            val bundleIdentifier: String
        )
        val stagedHelperBundles = mutableListOf<StagedHelperBundle>()

        if (primaryExe != null && primaryExe.isFile) {
            if (targetExeFile.exists()) {
                targetExeFile.delete()
            }
            primaryExe.copyTo(targetExeFile, overwrite = true)
            targetExeFile.setExecutable(true, false)
            macOsDir.listFiles()?.forEach { existing ->
                if (existing.isFile && existing.name.endsWith(".kexe", ignoreCase = true) && existing != targetExeFile) {
                    try {
                        existing.delete()
                    } catch (_: Throwable) {
                        // Ignore stale kexe cleanup failure.
                    }
                }
            }
        } else {
            // Ensure Contents/MacOS/<baseName> placeholder exists when cross-building on non-macOS host
            if (!targetExeFile.exists()) {
                writeMinimalMachOArm64Executable(targetExeFile)
            }
            targetExeFile.setExecutable(true, false)
        }

        for (secondaryExe in exeCandidates.filter { it != primaryExe }) {
            if (!secondaryExe.isFile) continue
            val secName = candidateBinaryName(secondaryExe)
            if (secName.isBlank() || secName == bundleExecutableName || secName in legacySecondaryNames) continue
            val spec = secondaryByBaseName[secName]
            val helperSuffix = spec?.macosHelperBundleSuffix?.trim()?.takeIf { it.isNotEmpty() }
            if (spec != null && helperSuffix != null) {
                helpersDir.mkdirs()
                val helperDisplayName = "$appName $helperSuffix"
                val helperBundleDir = File(helpersDir, "$helperDisplayName.app")
                val helperContentsDir = File(helperBundleDir, "Contents")
                val helperMacOsDir = File(helperContentsDir, "MacOS")
                val helperResourcesDir = File(helperContentsDir, "Resources")
                helperMacOsDir.mkdirs()
                helperResourcesDir.mkdirs()
                File(helperContentsDir, "PkgInfo").writeText("APPL????", Charsets.US_ASCII)

                val helperExeName = if (spec.binaryBaseName.endsWith(".exe", ignoreCase = true)) {
                    spec.binaryBaseName.dropLast(4)
                } else {
                    spec.binaryBaseName
                }
                for (legacyName in spec.legacyBinaryBaseNames) {
                    if (legacyName.isNotBlank() && legacyName != helperExeName) {
                        File(helperMacOsDir, legacyName).takeIf { it.exists() }?.delete()
                        File(helperMacOsDir, "$legacyName.kexe").takeIf { it.exists() }?.delete()
                    }
                }
                helperMacOsDir.listFiles()?.forEach { existing ->
                    if (existing.isFile && existing.extension.equals("kexe", ignoreCase = true)) {
                        try {
                            existing.delete()
                        } catch (_: Throwable) {
                            // Ignore stale helper kexe cleanup failure.
                        }
                    }
                }
                val targetHelperExe = File(helperMacOsDir, helperExeName)
                if (targetHelperExe.exists()) {
                    targetHelperExe.delete()
                }
                secondaryExe.copyTo(targetHelperExe, overwrite = true)
                targetHelperExe.setExecutable(true, false)

                val helperBundleIdSuffix = spec.macosHelperBundleIdSuffix?.trim()?.takeIf { it.isNotEmpty() } ?: helperExeName
                val helperBundleId = "$appId.$helperBundleIdSuffix"
                stagedHelperBundles.add(StagedHelperBundle(helperBundleDir, targetHelperExe, helperBundleId))

                val helperLocalNetDesc = localNetDesc
                    ?: "$appName uses local network access to discover and communicate with devices on your local network."
                File(helperContentsDir, "Info.plist").writeText(
                    buildString {
                        appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
                        appendLine("<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\" \"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">")
                        appendLine("<plist version=\"1.0\">")
                        appendLine("<dict>")
                        appendLine("    <key>CFBundleName</key>")
                        appendLine("    <string>${escapePlistXml(helperDisplayName)}</string>")
                        appendLine("    <key>CFBundleDisplayName</key>")
                        appendLine("    <string>${escapePlistXml(helperDisplayName)}</string>")
                        appendLine("    <key>CFBundleIdentifier</key>")
                        appendLine("    <string>${escapePlistXml(helperBundleId)}</string>")
                        appendLine("    <key>CFBundleVersion</key>")
                        appendLine("    <string>${escapePlistXml(macosBundleVersion)}</string>")
                        appendLine("    <key>CFBundleShortVersionString</key>")
                        appendLine("    <string>${escapePlistXml(appVersion)}</string>")
                        if (gitHash.isNotEmpty()) {
                            appendLine("    <key>GenericUIGitCommit</key>")
                            appendLine("    <string>${escapePlistXml(gitHash)}</string>")
                        }
                        appendLine("    <key>CFBundleExecutable</key>")
                        appendLine("    <string>${escapePlistXml(helperExeName)}</string>")
                        appendLine("    <key>CFBundleIconFile</key>")
                        appendLine("    <string>icon.icns</string>")
                        appendLine("    <key>CFBundlePackageType</key>")
                        appendLine("    <string>APPL</string>")
                        appendLine("    <key>LSMinimumSystemVersion</key>")
                        appendLine("    <string>${escapePlistXml(macMinSystemVersion)}</string>")
                        appendLine("    <key>LSUIElement</key>")
                        appendLine("    <${if (spec.macosHelperLsUiElement) "true" else "false"}/>")
                        appendLine("    <key>LSMultipleInstancesProhibited</key>")
                        appendLine("    <${if (multipleInstancesProhibited) "true" else "false"}/>")
                        appendLine("    <key>NSHighResolutionCapable</key>")
                        appendLine("    <true/>")
                        appendLine("    <key>NSHumanReadableCopyright</key>")
                        appendLine("    <string>${escapePlistXml(appCopyright)}</string>")
                        appendLine("    <key>NSLocalNetworkUsageDescription</key>")
                        appendLine("    <string>${escapePlistXml(helperLocalNetDesc)}</string>")
                        if (bonjourServices.isNotEmpty()) {
                            appendLine("    <key>NSBonjourServices</key>")
                            appendLine("    <array>")
                            for (svc in bonjourServices) {
                                appendLine("        <string>${escapePlistXml(svc)}</string>")
                            }
                            appendLine("    </array>")
                        }
                        appendLine("</dict>")
                        appendLine("</plist>")
                    },
                    Charsets.UTF_8
                )
            } else {
                val targetSecondary = File(macOsDir, secName)
                secondaryExe.copyTo(targetSecondary, overwrite = true)
                targetSecondary.setExecutable(true, false)
            }
        }

        // 3. Info.plist
        val desktopInfoPlist = File(buildDir, "generated/genericui/desktop-resources/macos/Info.plist")
        val resourceCompilerInfoPlist = File(buildDir, "generated/genericui/resources/backends/macos/Info.plist")
        val targetInfoPlist = File(contentsDir, "Info.plist")
        when {
            desktopInfoPlist.isFile -> desktopInfoPlist.copyTo(targetInfoPlist, overwrite = true)
            resourceCompilerInfoPlist.isFile -> resourceCompilerInfoPlist.copyTo(targetInfoPlist, overwrite = true)
            else -> {
                val mainLocalNetDesc = localNetDesc
                    ?: if (bonjourServices.isNotEmpty()) "$appName accesses devices on your local network." else null
                targetInfoPlist.writeText(
                    buildString {
                        appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
                        appendLine("<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\" \"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">")
                        appendLine("<plist version=\"1.0\">")
                        appendLine("<dict>")
                        appendLine("    <key>CFBundleName</key>")
                        appendLine("    <string>${escapePlistXml(appName)}</string>")
                        appendLine("    <key>CFBundleDisplayName</key>")
                        appendLine("    <string>${escapePlistXml(appName)}</string>")
                        appendLine("    <key>CFBundleIdentifier</key>")
                        appendLine("    <string>${escapePlistXml(appId)}</string>")
                        appendLine("    <key>CFBundleVersion</key>")
                        appendLine("    <string>${escapePlistXml(macosBundleVersion)}</string>")
                        appendLine("    <key>CFBundleShortVersionString</key>")
                        appendLine("    <string>${escapePlistXml(appVersion)}</string>")
                        if (gitHash.isNotEmpty()) {
                            appendLine("    <key>GenericUIGitCommit</key>")
                            appendLine("    <string>${escapePlistXml(gitHash)}</string>")
                        }
                        appendLine("    <key>CFBundleExecutable</key>")
                        appendLine("    <string>${escapePlistXml(bundleExecutableName)}</string>")
                        appendLine("    <key>CFBundleIconFile</key>")
                        appendLine("    <string>icon.icns</string>")
                        appendLine("    <key>CFBundlePackageType</key>")
                        appendLine("    <string>APPL</string>")
                        appendLine("    <key>LSMinimumSystemVersion</key>")
                        appendLine("    <string>${escapePlistXml(macMinSystemVersion)}</string>")
                        appendLine("    <key>LSApplicationCategoryType</key>")
                        appendLine("    <string>${escapePlistXml(macCategory)}</string>")
                        appendLine("    <key>LSMultipleInstancesProhibited</key>")
                        appendLine("    <${if (multipleInstancesProhibited) "true" else "false"}/>")
                        appendLine("    <key>NSHighResolutionCapable</key>")
                        appendLine("    <true/>")
                        appendLine("    <key>NSHumanReadableCopyright</key>")
                        appendLine("    <string>${escapePlistXml(appCopyright)}</string>")
                        if (mainLocalNetDesc != null) {
                            appendLine("    <key>NSLocalNetworkUsageDescription</key>")
                            appendLine("    <string>${escapePlistXml(mainLocalNetDesc)}</string>")
                        }
                        if (bonjourServices.isNotEmpty()) {
                            appendLine("    <key>NSBonjourServices</key>")
                            appendLine("    <array>")
                            for (svc in bonjourServices) {
                                appendLine("        <string>${escapePlistXml(svc)}</string>")
                            }
                            appendLine("    </array>")
                        }
                        appendLine("</dict>")
                        appendLine("</plist>")
                    },
                    Charsets.UTF_8
                )
            }
        }

        // 4. GenericUI & extension dynamic libraries + plugins in Contents/Frameworks/
        val activeFrameworkDylibNames = buildSet {
            for (binDir in candidateBinDirs) {
                if (!binDir.isDirectory) continue
                binDir.listFiles()?.forEach { f ->
                    val fPath = f.toPath()
                    if ((Files.isSymbolicLink(fPath) || Files.isRegularFile(fPath, LinkOption.NOFOLLOW_LINKS)) &&
                        f.extension.equals("dylib", ignoreCase = true) &&
                        !isExcludedStaticCoreLibrary(f)
                    ) {
                        add(f.name)
                    }
                }
            }
        }
        frameworksDir.listFiles()?.forEach { existing ->
            val existingPath = existing.toPath()
            if ((Files.isSymbolicLink(existingPath) || Files.isRegularFile(existingPath, LinkOption.NOFOLLOW_LINKS)) &&
                GenericUiBuildNativeSharedLibsTask.isManagedSharedLibraryFileName(existing.name) &&
                existing.name !in activeFrameworkDylibNames
            ) {
                try {
                    Files.deleteIfExists(existingPath)
                } catch (_: Throwable) {
                    // Ignore stale framework dylib cleanup failure.
                }
            }
        }
        for (binDir in candidateBinDirs) {
            if (!binDir.isDirectory) continue
            val sortedEntries = binDir.listFiles()?.sortedWith(
                compareBy<File> { if (Files.isSymbolicLink(it.toPath())) 1 else 0 }
                    .thenBy { it.name }
            ).orEmpty()
            for (f in sortedEntries) {
                if ((!f.extension.equals("dylib", ignoreCase = true) &&
                        !f.name.endsWith(".framework", ignoreCase = true)) ||
                    isExcludedStaticCoreLibrary(f)
                ) {
                    continue
                }
                GenericUiSymlinkPreservingCopy.copyEntryPreservingSymlinks(
                    src = f,
                    dst = File(frameworksDir, f.name),
                    sourceRoot = binDir,
                    setExecutableOnBinaries = true,
                    entryFilter = { !isExcludedStaticCoreLibrary(it) }
                )
            }
        }

        if (mediaEnabled) {
            val vlcMacDir = File(buildDir, "generated/genericui/nativeBundle/vlc/macos")
            if (vlcMacDir.isDirectory) {
                copyFilteredDirectoryContents(vlcMacDir, frameworksDir, setExecutableOnBinaries = true)
            }
        }
        if (gpuEnabled) {
            val gpuMacDir = File(buildDir, "generated/genericui/nativeBundle/gpu/macos")
            if (gpuMacDir.isDirectory) {
                GenericUiSymlinkPreservingCopy.copyDirectoryContentsPreservingSymlinks(
                    sourceDir = gpuMacDir,
                    targetDir = frameworksDir,
                    sourceRoot = gpuMacDir,
                    setExecutableOnBinaries = true,
                    entryFilter = { it.name != "MoltenVK_icd.json" && !isExcludedStaticCoreLibrary(it) }
                )
            }
        }

        // 6. Resources (icon.icns + optional vulkan/icd.d/MoltenVK_icd.json ONLY; runtime resources live in Mach-O sections)
        val desktopIcns = File(buildDir, "generated/genericui/desktop-resources/macos/icon.icns")
        if (desktopIcns.isFile) {
            desktopIcns.copyTo(File(resourcesDir, "icon.icns"), overwrite = true)
            for (helperBundle in stagedHelperBundles) {
                if (helperBundle.bundleDir.isDirectory) {
                    val helperResDir = File(helperBundle.bundleDir, "Contents/Resources").apply { mkdirs() }
                    desktopIcns.copyTo(File(helperResDir, "icon.icns"), overwrite = true)
                }
            }
        }
        listOf("gui", "app", "res", "Assets.xcassets", "genericui_app_resources.c", "genericui_app_resources.o").forEach { staleName ->
            File(resourcesDir, staleName).takeIf { it.exists() }?.deleteRecursively()
        }
        if (gpuEnabled) {
            val moltenVkIcd = File(buildDir, "generated/genericui/nativeBundle/gpu/macos/MoltenVK_icd.json")
            if (moltenVkIcd.isFile) {
                val icdTarget = File(resourcesDir, "vulkan/icd.d/MoltenVK_icd.json")
                icdTarget.parentFile?.mkdirs()
                moltenVkIcd.copyTo(icdTarget, overwrite = true)
                for (helperBundle in stagedHelperBundles) {
                    if (helperBundle.bundleDir.isDirectory) {
                        val helperIcdTarget = File(helperBundle.bundleDir, "Contents/Resources/vulkan/icd.d/MoltenVK_icd.json")
                        helperIcdTarget.parentFile?.mkdirs()
                        moltenVkIcd.copyTo(helperIcdTarget, overwrite = true)
                    }
                }
            }
        }

        purgeExcludedStaticCoreLibraries(appBundleDir)
        purgeExcludedStaticCoreLibraries(distDir)
        distDir.listFiles()?.forEach { loose ->
            if (loose.isFile && (loose.extension.equals("kexe", ignoreCase = true) || loose.extension.equals("dylib", ignoreCase = true))) {
                try {
                    loose.delete()
                } catch (_: Throwable) {
                    // Ignore failure deleting loose macOS binary.
                }
            }
        }
        val nowMs = System.currentTimeMillis()
        try {
            appBundleDir.setLastModified(nowMs)
        } catch (_: Throwable) {
            // Ignore timestamp update failure.
        }
        val osName = System.getProperty("os.name").orEmpty().lowercase()
        if (osName.contains("mac") || osName.contains("darwin")) {
            if ((primaryExe != null && primaryExe.isFile) || stagedHelperBundles.isNotEmpty()) {
                val (regularBinaries, frameworkBundles) = GenericUiSymlinkPreservingCopy.collectMacCodeSignTargets(frameworksDir)
                for (dylib in regularBinaries) {
                    GenericUiBuildNativeSharedLibsTask.signMacBinary(dylib)
                }
                for (frameworkBundle in frameworkBundles) {
                    GenericUiBuildNativeSharedLibsTask.signMacBinary(frameworkBundle)
                }
                for (helperBundle in stagedHelperBundles) {
                    val stagedHelperExe = helperBundle.executableFile
                    if (stagedHelperExe.isFile) {
                        if (isMachOBinary(stagedHelperExe)) {
                            ensureMacBinaryHasRpath(stagedHelperExe, "@executable_path/../../../../Frameworks")
                        }
                        GenericUiBuildNativeSharedLibsTask.signMacBinary(
                            stagedHelperExe,
                            identifier = helperBundle.bundleIdentifier
                        )
                        if (helperBundle.bundleDir.isDirectory) {
                            GenericUiBuildNativeSharedLibsTask.signMacBinary(
                                helperBundle.bundleDir,
                                identifier = helperBundle.bundleIdentifier
                            )
                        }
                    }
                }
                if (primaryExe != null && primaryExe.isFile) {
                    macOsDir.listFiles()?.sortedBy { it.name }?.forEach { macExe ->
                        if (macExe.isFile && !Files.isSymbolicLink(macExe.toPath())) {
                            GenericUiBuildNativeSharedLibsTask.signMacBinary(macExe)
                        }
                    }
                    GenericUiBuildNativeSharedLibsTask.signMacBinary(appBundleDir)
                }
            }
            val lsregister = File("/System/Library/Frameworks/CoreServices.framework/Frameworks/LaunchServices.framework/Support/lsregister")
            if (lsregister.isFile && lsregister.canExecute()) {
                try {
                    val proc = ProcessBuilder(lsregister.absolutePath, "-f", appBundleDir.absolutePath)
                        .redirectErrorStream(true)
                        .start()
                    proc.waitFor(5, java.util.concurrent.TimeUnit.SECONDS)
                } catch (_: Throwable) {
                    // Best-effort macOS LaunchServices registration.
                }
            }
        }
    }

    private fun isMachOBinary(file: File): Boolean {
        if (!file.isFile || file.length() < 4L) return false
        val magic = ByteArray(4)
        file.inputStream().use { input ->
            if (input.read(magic) != 4) return false
        }
        val b0 = magic[0].toInt() and 0xFF
        val b1 = magic[1].toInt() and 0xFF
        val b2 = magic[2].toInt() and 0xFF
        val b3 = magic[3].toInt() and 0xFF
        val be = (b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3
        val le = (b3 shl 24) or (b2 shl 16) or (b1 shl 8) or b0
        return be == 0xFEEDFACE.toInt() ||
            be == 0xFEEDFACF.toInt() ||
            be == 0xCAFEBABE.toInt() ||
            le == 0xFEEDFACE.toInt() ||
            le == 0xFEEDFACF.toInt() ||
            le == 0xCAFEBABE.toInt()
    }

    private fun ensureMacBinaryHasRpath(binaryFile: File, rpath: String) {
        val existingRpaths = try {
            val otoolProc = ProcessBuilder("otool", "-l", binaryFile.absolutePath)
                .redirectErrorStream(true)
                .start()
            val otoolOut = otoolProc.inputStream.bufferedReader(Charsets.UTF_8).readText()
            otoolProc.waitFor(5, java.util.concurrent.TimeUnit.SECONDS)
            otoolOut
        } catch (_: Throwable) {
            ""
        }
        if (existingRpaths.contains(rpath)) {
            return
        }
        try {
            val proc = ProcessBuilder("install_name_tool", "-add_rpath", rpath, binaryFile.absolutePath)
                .redirectErrorStream(true)
                .start()
            proc.inputStream.bufferedReader(Charsets.UTF_8).readText()
            proc.waitFor(5, java.util.concurrent.TimeUnit.SECONDS)
        } catch (_: Throwable) {
            // Best-effort macOS rpath injection.
        }
    }

    private fun escapePlistXml(value: String): String =
        value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    private fun writeMinimalMachOArm64Executable(target: File) {
        target.parentFile?.mkdirs()
        val buf = java.nio.ByteBuffer.allocate(4096).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        buf.putInt(0, 0xFEEDFACF.toInt())
        buf.putInt(4, 0x0100000C)
        buf.putInt(8, 0)
        buf.putInt(12, 2)
        buf.putInt(16, 1)
        buf.putInt(20, 72)
        buf.putInt(24, 0x00200085)
        buf.putInt(28, 0)
        buf.putInt(32, 0x19)
        buf.putInt(36, 72)
        "__TEXT".toByteArray(Charsets.US_ASCII).forEachIndexed { idx, b -> buf.put(40 + idx, b) }
        buf.putLong(56, 0x100000000L)
        buf.putLong(64, 4096L)
        buf.putLong(72, 0L)
        buf.putLong(80, 4096L)
        buf.putInt(88, 5)
        buf.putInt(92, 5)
        buf.putInt(96, 0)
        buf.putInt(100, 0)
        buf.putInt(256, 0x52800000)
        buf.putInt(260, 0xD65F03C0.toInt())
        target.writeBytes(buf.array())
        target.setExecutable(true, false)
    }

    private fun stageLinuxNativeExtensionBundles(
        buildDir: File,
        distDir: File,
        candidateBinDirs: List<File>,
        mode: String,
        mediaEnabled: Boolean,
        gpuEnabled: Boolean,
        legacySecondaryBinaryNames: Set<String> = emptySet()
    ) {
        val destinations = buildList {
            add(distDir)
            candidateBinDirs.filter { it.exists() }.forEach { add(it) }
        }.distinct()

        if (mediaEnabled) {
            val vlcLinuxDir = File(buildDir, "generated/genericui/nativeBundle/vlc/linux")
            if (vlcLinuxDir.isDirectory) {
                for (dest in destinations) {
                    copyFilteredDirectoryContents(vlcLinuxDir, dest, setExecutableOnBinaries = true)
                }
            }
        }

        if (gpuEnabled) {
            val gpuLinuxDir = File(buildDir, "generated/genericui/nativeBundle/gpu/linux")
            if (gpuLinuxDir.isDirectory) {
                for (dest in destinations) {
                    copyFilteredDirectoryContents(gpuLinuxDir, dest, setExecutableOnBinaries = true)
                }
            }
        }

        distDir.listFiles()?.forEach { f ->
            val p = f.toPath()
            if (!Files.isSymbolicLink(p) &&
                Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS) &&
                (f.extension == "kexe" || f.extension.isEmpty() || f.name.contains(".so"))
            ) {
                try {
                    f.setExecutable(true, false)
                } catch (_: Throwable) {
                    // Best-effort executable bit assignment on Linux.
                }
            }
        }

        for (dest in destinations) {
            purgeExcludedStaticCoreLibraries(dest)
            listOf("gui", "app", "res").forEach { staleDir ->
                File(dest, staleDir).takeIf { it.exists() }?.deleteRecursively()
            }
            for (legacyName in legacySecondaryBinaryNames) {
                File(dest, "$legacyName.kexe").takeIf { it.exists() }?.delete()
                File(dest, legacyName).takeIf { it.exists() }?.delete()
            }
            dest.listFiles()?.forEach { f ->
                if (f.isFile && f.name.lowercase().endsWith(".dll.a")) {
                    try {
                        f.delete()
                    } catch (_: Throwable) {
                        // Ignore locked import library files.
                    }
                }
            }
        }
    }

    private fun expandDesktopCandidateTasks(
        project: Project,
        candidateTaskNames: List<String>,
        secondaryExecutables: List<com.nexustools.genericui.plugin.spi.SecondaryDesktopExecutableContribution>
    ): List<String> {
        if (secondaryExecutables.isEmpty()) return candidateTaskNames
        val linkPattern = Regex("^link(Gtk|Kde)?(Debug|Release)Executable(.+)$")
        val hasToolkitSpecificPrimary = candidateTaskNames.any {
            it.startsWith("linkGtk") || it.startsWith("linkKde")
        }
        val expanded = mutableListOf<String>()
        for (taskName in candidateTaskNames) {
            expanded.add(taskName)
            val match = linkPattern.matchEntire(taskName) ?: continue
            val toolkitPrefix = match.groupValues[1]
            val mode = match.groupValues[2]
            val targetSuffix = match.groupValues[3]
            for (sec in secondaryExecutables) {
                val safeCap = sanitizeBinaryNamePrefix(sec.binaryBaseName)
                    .replaceFirstChar { it.uppercaseChar() }
                if (toolkitPrefix.isNotEmpty()) {
                    val toolkitTask = "link$toolkitPrefix$safeCap${mode}Executable$targetSuffix"
                    val fallbackTask = "link$safeCap${mode}Executable$targetSuffix"
                    if (project.tasks.findByName(toolkitTask) != null) {
                        expanded.add(toolkitTask)
                    } else if (project.tasks.findByName(fallbackTask) != null) {
                        expanded.add(fallbackTask)
                    }
                } else {
                    val fallbackTask = "link$safeCap${mode}Executable$targetSuffix"
                    val gtkTask = "linkGtk$safeCap${mode}Executable$targetSuffix"
                    val kdeTask = "linkKde$safeCap${mode}Executable$targetSuffix"
                    if (!hasToolkitSpecificPrimary ||
                        (project.tasks.findByName(gtkTask) == null && project.tasks.findByName(kdeTask) == null)
                    ) {
                        expanded.add(fallbackTask)
                    }
                }
            }
        }
        return expanded.distinct()
    }

    private fun expandDesktopCandidateSourceDirs(
        candidateSourceDirs: List<String>,
        secondaryExecutables: List<com.nexustools.genericui.plugin.spi.SecondaryDesktopExecutableContribution>
    ): List<String> {
        if (secondaryExecutables.isEmpty()) return candidateSourceDirs
        val dirPattern = Regex("^bin/([^/]+)/(gtk|kde)?(Debug|Release|debug|release)Executable$")
        val extraDirs = mutableListOf<String>()
        for (relDir in candidateSourceDirs) {
            val match = dirPattern.matchEntire(relDir) ?: continue
            val targetName = match.groupValues[1]
            val toolkit = match.groupValues[2]
            val modeCap = match.groupValues[3].replaceFirstChar { it.uppercaseChar() }
            for (sec in secondaryExecutables) {
                val safePrefix = sanitizeBinaryNamePrefix(sec.binaryBaseName)
                val secDir = if (toolkit.isEmpty()) {
                    "bin/$targetName/$safePrefix${modeCap}Executable"
                } else {
                    val safeCap = safePrefix.replaceFirstChar { it.uppercaseChar() }
                    "bin/$targetName/$toolkit$safeCap${modeCap}Executable"
                }
                extraDirs.add(secDir)
            }
        }
        return (candidateSourceDirs + extraDirs).distinct()
    }

    fun registerBuildTargetTasks(project: Project, extension: GenericUiExtension) {
        ensureExtensionNativeBundleTasksRegistered(project, extension)

        fun registerTargetTask(
            name: String,
            desc: String,
            distRelativePath: String,
            candidateTaskNames: List<String>,
            candidateSourceDirs: List<String> = emptyList()
        ): TaskProvider<*> {
            val existing = project.tasks.findByName(name)
            if (existing != null) {
                return project.tasks.named(name)
            }
            val buildDirProvider = project.layout.buildDirectory.asFile
            return project.tasks.register(name) {
                group = GenericUiGradlePlugin.TASK_GROUP
                description = desc
                extensions.extraProperties.set("genericUiDistRelativePath", distRelativePath)
                dependsOn(project.provider {
                    val isDesktopDist = distRelativePath.startsWith("dist/windows/") ||
                        distRelativePath.startsWith("dist/mac/") ||
                        distRelativePath.startsWith("dist/linux-")
                    val secondaryExes = if (isDesktopDist && extension.application.createExecutableBinaries) {
                        collectDesktopContextAndSecondaryExecutables(project, extension).second
                    } else {
                        emptyList()
                    }
                    val effectiveCandidateTasks = if (isDesktopDist) {
                        expandDesktopCandidateTasks(project, candidateTaskNames, secondaryExes)
                    } else {
                        candidateTaskNames
                    }
                    val dynamicExtensionTasks = buildList {
                        if (isDesktopDist) {
                            add("prepareGenericUiDesktopResources")
                            val desktopPaths = extension.extensions
                                .enabledExtensionModulePathsForTarget(GenericUiVariantScope.DESKTOP_COMMON).toSet()
                            val bundleCtx = com.nexustools.genericui.plugin.spi.ExtensionBuildContext(
                                projectRootDir = project.projectDir,
                                projectName = project.name,
                                appId = extension.app.id,
                                appName = extension.app.name,
                                appVersion = extension.app.version,
                                baseName = extension.application.baseName.trim().ifEmpty { project.name },
                                generatedPackageName = extension.app.packageName,
                                enabledExtensionModulePaths = desktopPaths,
                                customExtensionModulePaths = extension.extensions.customModulePaths.toSet(),
                                extensionOptions = extension.extensions.extensionOptions
                            )
                            for (bundleSpec in com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
                                .collectNativeBundleSpecs(bundleCtx)
                            ) {
                                if (bundleSpec.taskName.isNotBlank() && project.tasks.findByName(bundleSpec.taskName) != null) {
                                    add(bundleSpec.taskName)
                                }
                            }
                            if (isMediaExtensionEnabled(extension)) {
                                add("bundleGenericUiVlc")
                            }
                            if (isGpuExtensionEnabled(extension)) {
                                add("bundleGenericUiAngle")
                                add("bundleGenericUiVulkan")
                            }
                        }
                    }
                    val baseTasks = (
                        listOf(
                            "genericuiValidateApp",
                            "generateGenericUiLaunchers",
                            "compileGenericUiResources"
                        ) + dynamicExtensionTasks + effectiveCandidateTasks
                    ).distinct().mapNotNull { taskName -> project.tasks.findByName(taskName) }
                    val depBuildTasks = resolveCompanionDependencyBuildTasks(project, extension)
                    val daemonCoBundleTasks = if (isDesktopDist) {
                        resolveDaemonCoBundleTasks(project, extension, effectiveCandidateTasks)
                    } else {
                        emptyList()
                    }
                    baseTasks + depBuildTasks + daemonCoBundleTasks
                })
                doLast {
                    val buildDir = buildDirProvider.get()
                    val distDir = File(buildDir, distRelativePath)
                    distDir.mkdirs()
                    val isDesktopDist = distRelativePath.startsWith("dist/windows/") ||
                        distRelativePath.startsWith("dist/mac/") ||
                        distRelativePath.startsWith("dist/linux-")
                    val secondaryExes = if (isDesktopDist && extension.application.createExecutableBinaries) {
                        collectDesktopContextAndSecondaryExecutables(project, extension).second
                    } else {
                        emptyList()
                    }
                    val resolvedMainBaseName = extension.application.baseName.trim().ifEmpty { project.name }
                    val protectedPrimaryNames = setOf(
                        resolvedMainBaseName,
                        "$resolvedMainBaseName-gtk",
                        "$resolvedMainBaseName-kde"
                    )
                    val secondaryBaseNames = secondaryExes.map { it.binaryBaseName }.toSet()
                    val legacySecondaryBinaryNames = secondaryExes
                        .flatMap { it.legacyBinaryBaseNames }
                        .filter { it.isNotBlank() && it !in secondaryBaseNames && it !in protectedPrimaryNames }
                        .toSet()
                    val expandedSourceDirs = if (isDesktopDist) {
                        expandDesktopCandidateSourceDirs(candidateSourceDirs, secondaryExes)
                    } else {
                        candidateSourceDirs
                    }
                    val isMacDist = distRelativePath.startsWith("dist/mac/")
                    val isIosFamilyDist = distRelativePath.startsWith("dist/ios/") || distRelativePath.startsWith("dist/ipados/")
                    val isLinuxGtkDist = distRelativePath.startsWith("dist/linux-gtk/")
                    val isLinuxKdeDist = distRelativePath.startsWith("dist/linux-kde/")
                    val excludedExtensions = setOf("svg", "png", "ico", "icns", "rc", "res", "desktop", "plist", "cur")
                    val excludedNames = setOf("androidmanifest.xml", "info.plist", "cached-libraries.txt")
                    fun isExcludedIosBundleArtifact(file: File): Boolean {
                        if (!isIosFamilyDist) return false
                        val lowerName = file.name.lowercase()
                        val ext = file.extension.lowercase()
                        if (lowerName == ".ds_store" || lowerName == "thumbs.db") return true
                        if (lowerName.endsWith(".dsym") || lowerName.contains(".dsym/")) return true
                        if (ext in setOf("scss", "sass", "icns", "bcsymbolmap", "map")) return true
                        if (lowerName.endsWith("-resource-usage.txt") || lowerName == "genericui-linkmap.txt") return true
                        if (lowerName.startsWith("bootstrap.") || lowerName == "genericui-theme.css" || lowerName == "genericui-resource-vars.css") return true
                        return false
                    }
                    fun isExcludedNonWebDistFile(file: File): Boolean {
                        val lowerName = file.name.lowercase()
                        if (isIosFamilyDist) {
                            return isExcludedIosBundleArtifact(file)
                        }
                        if (lowerName.contains(".exe.old") || lowerName.endsWith(".dll.a") || lowerName in excludedNames) {
                            return true
                        }
                        if (isExcludedStaticCoreLibrary(file)) return true
                        val baseOrFull = when {
                            lowerName.endsWith(".exe") -> lowerName.dropLast(4)
                            lowerName.endsWith(".kexe") -> lowerName.dropLast(5)
                            else -> lowerName
                        }
                        if (legacySecondaryBinaryNames.any { it.equals(baseOrFull, ignoreCase = true) }) {
                            return true
                        }
                        if (isLinuxKdeDist && (lowerName == "libgenericui-gtk.so" || lowerName.endsWith("-gtk.kexe"))) {
                            return true
                        }
                        if (isLinuxGtkDist && (lowerName == "libgenericui-kde.so" || lowerName.endsWith("-kde.kexe"))) {
                            return true
                        }
                        if (file.isFile && file.extension.lowercase() in excludedExtensions) return true
                        return false
                    }
                    distDir.listFiles()?.forEach { existing ->
                        if (isExcludedNonWebDistFile(existing) ||
                            (isMacDist && (existing.extension.equals("kexe", ignoreCase = true) ||
                                existing.extension.equals("dylib", ignoreCase = true) ||
                                existing.name.endsWith(".dSYM", ignoreCase = true)))
                        ) {
                            try {
                                GenericUiSymlinkPreservingCopy.deletePathNoFollow(existing.toPath())
                            } catch (_: Throwable) {
                                // Best-effort dist cleanup.
                            }
                        }
                    }
                    val resolvedSourceDirs = when {
                        isLinuxKdeDist -> {
                            val kdeOnly = expandedSourceDirs.filter { it.contains("/kde") }
                            if (kdeOnly.any { File(buildDir, it).let { d -> d.isDirectory && !d.list().isNullOrEmpty() } }) {
                                kdeOnly
                            } else {
                                expandedSourceDirs
                            }
                        }
                        isLinuxGtkDist -> {
                            val gtkOnly = expandedSourceDirs.filter { it.contains("/gtk") }
                            if (gtkOnly.any { File(buildDir, it).let { d -> d.isDirectory && !d.list().isNullOrEmpty() } }) {
                                gtkOnly
                            } else {
                                expandedSourceDirs
                            }
                        }
                        else -> expandedSourceDirs
                    }
                    if (!isMacDist) {
                        val activeManagedNames = buildSet {
                            for (relSrc in resolvedSourceDirs) {
                                val srcDir = File(buildDir, relSrc)
                                if (!srcDir.exists() || !srcDir.isDirectory) continue
                                srcDir.listFiles()?.forEach { f ->
                                    val fp = f.toPath()
                                    if ((Files.isSymbolicLink(fp) || Files.isRegularFile(fp, LinkOption.NOFOLLOW_LINKS)) &&
                                        GenericUiBuildNativeSharedLibsTask.isManagedSharedLibraryFileName(f.name)
                                    ) {
                                        add(f.name)
                                    }
                                }
                            }
                        }
                        distDir.listFiles()?.forEach { existing ->
                            val ep = existing.toPath()
                            if ((Files.isSymbolicLink(ep) || Files.isRegularFile(ep, LinkOption.NOFOLLOW_LINKS)) &&
                                (existing.name.lowercase().endsWith(".dll.a") ||
                                    (GenericUiBuildNativeSharedLibsTask.isManagedSharedLibraryFileName(existing.name) &&
                                        existing.name !in activeManagedNames))
                            ) {
                                try {
                                    GenericUiSymlinkPreservingCopy.deletePathNoFollow(ep)
                                } catch (_: Throwable) {
                                    // Best-effort stale shared library removal.
                                }
                            }
                        }
                        for (relSrc in resolvedSourceDirs) {
                            val srcDir = File(buildDir, relSrc)
                            if (!srcDir.exists() || !srcDir.isDirectory) continue
                            val sortedChildren = srcDir.listFiles()?.sortedWith(
                                compareBy<File> { if (Files.isSymbolicLink(it.toPath())) 1 else 0 }
                                    .thenBy { it.name }
                            ).orEmpty()
                            for (child in sortedChildren) {
                                if (isExcludedNonWebDistFile(child)) continue
                                val target = File(distDir, child.name)
                                try {
                                    GenericUiSymlinkPreservingCopy.copyEntryPreservingSymlinks(
                                        src = child,
                                        dst = target,
                                        sourceRoot = srcDir,
                                        setExecutableOnBinaries = isLinuxGtkDist || isLinuxKdeDist,
                                        entryFilter = { !isExcludedNonWebDistFile(it) }
                                    )
                                } catch (_: Throwable) {
                                    // Ignore individual dist staging entry copy failures.
                                }
                            }
                        }
                        if (isLinuxGtkDist || isLinuxKdeDist) {
                            for (sec in secondaryExes) {
                                val kexeFile = File(distDir, "${sec.binaryBaseName}.kexe")
                                val aliasFile = File(distDir, sec.binaryBaseName)
                                if (kexeFile.isFile) {
                                    kexeFile.copyTo(aliasFile, overwrite = true)
                                    aliasFile.setExecutable(true, false)
                                }
                            }
                        }
                    }

                    val mode = if (distRelativePath.endsWith("/production")) "production" else "development"
                    val candidateBinDirs = resolvedSourceDirs.map { File(buildDir, it) }
                    val mediaEnabled = isMediaExtensionEnabled(extension)
                    val gpuEnabled = isGpuExtensionEnabled(extension)

                    when {
                        distRelativePath.startsWith("dist/windows/") -> {
                            stageWindowsNativeExtensionBundles(
                                buildDir = buildDir,
                                distDir = distDir,
                                candidateBinDirs = candidateBinDirs,
                                mode = mode,
                                mediaEnabled = mediaEnabled,
                                gpuEnabled = gpuEnabled,
                                legacySecondaryBinaryNames = legacySecondaryBinaryNames
                            )
                        }
                        distRelativePath.startsWith("dist/mac/") -> {
                            assembleMacosAppBundle(
                                project = project,
                                extension = extension,
                                buildDir = buildDir,
                                distDir = distDir,
                                candidateBinDirs = candidateBinDirs,
                                mode = mode,
                                mediaEnabled = mediaEnabled,
                                gpuEnabled = gpuEnabled,
                                secondaryExes = secondaryExes
                            )
                        }
                        distRelativePath.startsWith("dist/linux-gtk/") || distRelativePath.startsWith("dist/linux-kde/") -> {
                            stageLinuxNativeExtensionBundles(
                                buildDir = buildDir,
                                distDir = distDir,
                                candidateBinDirs = candidateBinDirs,
                                mode = mode,
                                mediaEnabled = mediaEnabled,
                                gpuEnabled = gpuEnabled,
                                legacySecondaryBinaryNames = legacySecondaryBinaryNames
                            )
                        }
                        else -> {
                            purgeExcludedStaticCoreLibraries(distDir)
                        }
                    }
                    if (isDesktopDist) {
                        stageDaemonCoBundleIntoDesktopDist(
                            project = project,
                            extension = extension,
                            distRelativePath = distRelativePath,
                            distDir = distDir,
                            candidateSourceDirs = candidateSourceDirs,
                            taskName = name
                        )
                    }
                }
            }
        }

        val backends = extension.backends

        // 1. Windows (X32, X64, Arm64 + Host Aggregate)
        if (backends.windowsEnabled) {
            val winX64DevCandidates = listOf(
                "prepareGenericUiDesktopResources",
                "linkDebugExecutableMingwX64",
                "compileKotlinMingwX64",
                "bundleGenericUiAngle",
                "bundleGenericUiVulkan"
            )
            val winX64ProdCandidates = listOf(
                "prepareGenericUiDesktopResources",
                "linkReleaseExecutableMingwX64",
                "compileKotlinMingwX64",
                "bundleGenericUiAngle",
                "bundleGenericUiVulkan"
            )
            val winX64DevSources = listOf(
                "bin/mingwX64/debugExecutable"
            )
            val winX64ProdSources = listOf(
                "bin/mingwX64/releaseExecutable"
            )
            registerTargetTask(
                name = "developmentWindows",
                desc = "Builds the Windows (Win32 / Direct2D / ANGLE / Vulkan) Development target into build/dist/windows/x64/development.",
                distRelativePath = "dist/windows/x64/development",
                candidateTaskNames = winX64DevCandidates,
                candidateSourceDirs = winX64DevSources
            )
            registerTargetTask(
                name = "productionWindows",
                desc = "Builds the Windows (Win32 / Direct2D / ANGLE / Vulkan) Production target into build/dist/windows/x64/production.",
                distRelativePath = "dist/windows/x64/production",
                candidateTaskNames = winX64ProdCandidates,
                candidateSourceDirs = winX64ProdSources
            )
            registerTargetTask(
                name = "developmentWindowsX64",
                desc = "Builds the Windows x64 (Win32 / Direct2D / ANGLE / Vulkan) Development target into build/dist/windows/x64/development.",
                distRelativePath = "dist/windows/x64/development",
                candidateTaskNames = winX64DevCandidates,
                candidateSourceDirs = winX64DevSources
            )
            registerTargetTask(
                name = "productionWindowsX64",
                desc = "Builds the Windows x64 (Win32 / Direct2D / ANGLE / Vulkan) Production target into build/dist/windows/x64/production.",
                distRelativePath = "dist/windows/x64/production",
                candidateTaskNames = winX64ProdCandidates,
                candidateSourceDirs = winX64ProdSources
            )
            registerTargetTask(
                name = "developmentWindowsX32",
                desc = "Builds the Windows x32 (Win32 / Direct2D / ANGLE / Vulkan) Development target into build/dist/windows/x32/development.",
                distRelativePath = "dist/windows/x32/development",
                candidateTaskNames = listOf(
                    "prepareGenericUiDesktopResources",
                    "linkDebugExecutableWindowsX32",
                    "linkDebugExecutableMingwX86",
                    "compileKotlinWindowsX32",
                    "compileKotlinMingwX86",
                    "bundleGenericUiAngle",
                    "bundleGenericUiVulkan"
                ),
                candidateSourceDirs = listOf(
                    "bin/windowsX32/debugExecutable",
                    "bin/mingwX86/debugExecutable"
                )
            )
            registerTargetTask(
                name = "productionWindowsX32",
                desc = "Builds the Windows x32 (Win32 / Direct2D / ANGLE / Vulkan) Production target into build/dist/windows/x32/production.",
                distRelativePath = "dist/windows/x32/production",
                candidateTaskNames = listOf(
                    "prepareGenericUiDesktopResources",
                    "linkReleaseExecutableWindowsX32",
                    "linkReleaseExecutableMingwX86",
                    "compileKotlinWindowsX32",
                    "compileKotlinMingwX86",
                    "bundleGenericUiAngle",
                    "bundleGenericUiVulkan"
                ),
                candidateSourceDirs = listOf(
                    "bin/windowsX32/releaseExecutable",
                    "bin/mingwX86/releaseExecutable"
                )
            )
            registerTargetTask(
                name = "developmentWindowsArm64",
                desc = "Builds the Windows Arm64 (Win32 / Direct2D / ANGLE / Vulkan) Development target into build/dist/windows/arm64/development.",
                distRelativePath = "dist/windows/arm64/development",
                candidateTaskNames = listOf(
                    "prepareGenericUiDesktopResources",
                    "linkDebugExecutableWindowsArm64",
                    "linkDebugExecutableMingwArm64",
                    "compileKotlinWindowsArm64",
                    "compileKotlinMingwArm64",
                    "bundleGenericUiAngle",
                    "bundleGenericUiVulkan"
                ),
                candidateSourceDirs = listOf(
                    "bin/windowsArm64/debugExecutable",
                    "bin/mingwArm64/debugExecutable"
                )
            )
            registerTargetTask(
                name = "productionWindowsArm64",
                desc = "Builds the Windows Arm64 (Win32 / Direct2D / ANGLE / Vulkan) Production target into build/dist/windows/arm64/production.",
                distRelativePath = "dist/windows/arm64/production",
                candidateTaskNames = listOf(
                    "prepareGenericUiDesktopResources",
                    "linkReleaseExecutableWindowsArm64",
                    "linkReleaseExecutableMingwArm64",
                    "compileKotlinWindowsArm64",
                    "compileKotlinMingwArm64",
                    "bundleGenericUiAngle",
                    "bundleGenericUiVulkan"
                ),
                candidateSourceDirs = listOf(
                    "bin/windowsArm64/releaseExecutable",
                    "bin/mingwArm64/releaseExecutable"
                )
            )

            val buildDirProvider = project.layout.buildDirectory.asFile
            project.tasks.matching {
                it.name.startsWith("link") && it.name.endsWith("ExecutableMingwX64")
            }.configureEach {
                dependsOn(project.provider {
                    buildList {
                        add("prepareGenericUiDesktopResources")
                        if (isMediaExtensionEnabled(extension)) add("bundleGenericUiVlc")
                        if (isGpuExtensionEnabled(extension)) {
                            add("bundleGenericUiAngle")
                            add("bundleGenericUiVulkan")
                        }
                    }.mapNotNull { taskName -> project.tasks.findByName(taskName) }
                })
                doLast {
                    if (name.startsWith("link")) {
                        val bDir = buildDirProvider.get()
                        val isRelease = name.contains("Release")
                        val modeStr = if (isRelease) "production" else "development"
                        val destProp = invokeNoArg(this, "getDestinationDirectory") as? org.gradle.api.file.DirectoryProperty
                        val targetBinDir = destProp?.orNull?.asFile ?: when {
                            name.contains("jestRunner", ignoreCase = true) -> File(bDir, "bin/mingwX64/jestRunnerDebugExecutable")
                            isRelease -> File(bDir, "bin/mingwX64/releaseExecutable")
                            else -> File(bDir, "bin/mingwX64/debugExecutable")
                        }
                        stageWindowsNativeExtensionBundles(
                            buildDir = bDir,
                            distDir = targetBinDir,
                            candidateBinDirs = listOf(targetBinDir),
                            mode = modeStr,
                            mediaEnabled = isMediaExtensionEnabled(extension),
                            gpuEnabled = isGpuExtensionEnabled(extension)
                        )
                    }
                }
            }
        }

        // 2. macOS (Apple Silicon Arm64 Only — macosX64 Removed)
        if (backends.macosEnabled) {
            val macArm64DevCandidates = listOf(
                "prepareGenericUiDesktopResources",
                "linkDebugExecutableMacosArm64",
                "compileKotlinMacosArm64",
                "bundleGenericUiVulkan"
            )
            val macArm64ProdCandidates = listOf(
                "prepareGenericUiDesktopResources",
                "linkReleaseExecutableMacosArm64",
                "compileKotlinMacosArm64",
                "bundleGenericUiVulkan"
            )
            val macDevSources = listOf(
                "bin/macosArm64/debugExecutable"
            )
            val macProdSources = listOf(
                "bin/macosArm64/releaseExecutable"
            )
            registerTargetTask(
                name = "developmentMac",
                desc = "Builds the macOS (AppKit / MoltenVK) Development target into build/dist/mac/development.",
                distRelativePath = "dist/mac/development",
                candidateTaskNames = macArm64DevCandidates,
                candidateSourceDirs = macDevSources
            )
            registerTargetTask(
                name = "productionMac",
                desc = "Builds the macOS (AppKit / MoltenVK) Production target into build/dist/mac/production.",
                distRelativePath = "dist/mac/production",
                candidateTaskNames = macArm64ProdCandidates,
                candidateSourceDirs = macProdSources
            )
            registerTargetTask(
                name = "developmentMacArm64",
                desc = "Builds the macOS Arm64 (AppKit / MoltenVK) Development target into build/dist/mac/development.",
                distRelativePath = "dist/mac/development",
                candidateTaskNames = macArm64DevCandidates,
                candidateSourceDirs = macDevSources
            )
            registerTargetTask(
                name = "productionMacArm64",
                desc = "Builds the macOS Arm64 (AppKit / MoltenVK) Production target into build/dist/mac/production.",
                distRelativePath = "dist/mac/production",
                candidateTaskNames = macArm64ProdCandidates,
                candidateSourceDirs = macProdSources
            )

            project.tasks.matching {
                it.name.startsWith("link") && it.name.endsWith("ExecutableMacosArm64")
            }.configureEach {
                dependsOn(project.provider {
                    buildList {
                        add("prepareGenericUiDesktopResources")
                        if (isMediaExtensionEnabled(extension)) add("bundleGenericUiVlc")
                    }.mapNotNull { taskName -> project.tasks.findByName(taskName) }
                })
            }
        }

        // 3. Linux GTK (X32, X64, Arm32, Arm64 + Aggregate)
        if (backends.gtkEnabled) {
            registerTargetTask(
                name = "developmentLinuxGtk",
                desc = "Builds the Linux GTK (GTK4 / Cairo / EGL / Vulkan) Development target into build/dist/linux-gtk/x64/development.",
                distRelativePath = "dist/linux-gtk/x64/development",
                candidateTaskNames = listOf(
                    "linkGtkDebugExecutableLinuxX64",
                    "linkGtkDebugExecutableLinuxArm64",
                    "compileGtkKotlinLinuxX64",
                    "compileGtkKotlinLinuxArm64",
                    "linkDebugExecutableLinuxX64",
                    "compileKotlinLinuxX64"
                ),
                candidateSourceDirs = listOf(
                    "bin/linuxX64/gtkDebugExecutable",
                    "bin/linuxX64/debugExecutable"
                )
            )
            registerTargetTask(
                name = "productionLinuxGtk",
                desc = "Builds the Linux GTK (GTK4 / Cairo / EGL / Vulkan) Production target into build/dist/linux-gtk/x64/production.",
                distRelativePath = "dist/linux-gtk/x64/production",
                candidateTaskNames = listOf(
                    "linkGtkReleaseExecutableLinuxX64",
                    "linkGtkReleaseExecutableLinuxArm64",
                    "compileGtkKotlinLinuxX64",
                    "compileGtkKotlinLinuxArm64",
                    "linkReleaseExecutableLinuxX64",
                    "compileKotlinLinuxX64"
                ),
                candidateSourceDirs = listOf(
                    "bin/linuxX64/gtkReleaseExecutable",
                    "bin/linuxX64/releaseExecutable"
                )
            )
            registerTargetTask(
                name = "developmentLinuxGtkX32",
                desc = "Builds the Linux GTK x32 (GTK4 / Cairo / EGL / Vulkan) Development target into build/dist/linux-gtk/x32/development.",
                distRelativePath = "dist/linux-gtk/x32/development",
                candidateTaskNames = listOf(
                    "linkGtkDebugExecutableLinuxX32",
                    "compileGtkKotlinLinuxX32",
                    "linkDebugExecutableLinuxX32",
                    "compileKotlinLinuxX32"
                ),
                candidateSourceDirs = listOf(
                    "bin/linuxX32/gtkDebugExecutable",
                    "bin/linuxX32/debugExecutable"
                )
            )
            registerTargetTask(
                name = "productionLinuxGtkX32",
                desc = "Builds the Linux GTK x32 (GTK4 / Cairo / EGL / Vulkan) Production target into build/dist/linux-gtk/x32/production.",
                distRelativePath = "dist/linux-gtk/x32/production",
                candidateTaskNames = listOf(
                    "linkGtkReleaseExecutableLinuxX32",
                    "compileGtkKotlinLinuxX32",
                    "linkReleaseExecutableLinuxX32",
                    "compileKotlinLinuxX32"
                ),
                candidateSourceDirs = listOf(
                    "bin/linuxX32/gtkReleaseExecutable",
                    "bin/linuxX32/releaseExecutable"
                )
            )
            registerTargetTask(
                name = "developmentLinuxGtkX64",
                desc = "Builds the Linux GTK x64 (GTK4 / Cairo / EGL / Vulkan) Development target into build/dist/linux-gtk/x64/development.",
                distRelativePath = "dist/linux-gtk/x64/development",
                candidateTaskNames = listOf(
                    "linkGtkDebugExecutableLinuxX64",
                    "compileGtkKotlinLinuxX64",
                    "linkDebugExecutableLinuxX64",
                    "compileKotlinLinuxX64"
                ),
                candidateSourceDirs = listOf(
                    "bin/linuxX64/gtkDebugExecutable",
                    "bin/linuxX64/debugExecutable"
                )
            )
            registerTargetTask(
                name = "productionLinuxGtkX64",
                desc = "Builds the Linux GTK x64 (GTK4 / Cairo / EGL / Vulkan) Production target into build/dist/linux-gtk/x64/production.",
                distRelativePath = "dist/linux-gtk/x64/production",
                candidateTaskNames = listOf(
                    "linkGtkReleaseExecutableLinuxX64",
                    "compileGtkKotlinLinuxX64",
                    "linkReleaseExecutableLinuxX64",
                    "compileKotlinLinuxX64"
                ),
                candidateSourceDirs = listOf(
                    "bin/linuxX64/gtkReleaseExecutable",
                    "bin/linuxX64/releaseExecutable"
                )
            )
            registerTargetTask(
                name = "developmentLinuxGtkArm32",
                desc = "Builds the Linux GTK Arm32 (GTK4 / Cairo / EGL / Vulkan) Development target into build/dist/linux-gtk/arm32/development.",
                distRelativePath = "dist/linux-gtk/arm32/development",
                candidateTaskNames = listOf(
                    "linkGtkDebugExecutableLinuxArm32Hfp",
                    "compileGtkKotlinLinuxArm32Hfp",
                    "linkDebugExecutableLinuxArm32Hfp",
                    "compileKotlinLinuxArm32Hfp"
                ),
                candidateSourceDirs = listOf(
                    "bin/linuxArm32Hfp/gtkDebugExecutable",
                    "bin/linuxArm32Hfp/debugExecutable"
                )
            )
            registerTargetTask(
                name = "productionLinuxGtkArm32",
                desc = "Builds the Linux GTK Arm32 (GTK4 / Cairo / EGL / Vulkan) Production target into build/dist/linux-gtk/arm32/production.",
                distRelativePath = "dist/linux-gtk/arm32/production",
                candidateTaskNames = listOf(
                    "linkGtkReleaseExecutableLinuxArm32Hfp",
                    "compileGtkKotlinLinuxArm32Hfp",
                    "linkReleaseExecutableLinuxArm32Hfp",
                    "compileKotlinLinuxArm32Hfp"
                ),
                candidateSourceDirs = listOf(
                    "bin/linuxArm32Hfp/gtkReleaseExecutable",
                    "bin/linuxArm32Hfp/releaseExecutable"
                )
            )
            registerTargetTask(
                name = "developmentLinuxGtkArm64",
                desc = "Builds the Linux GTK Arm64 (GTK4 / Cairo / EGL / Vulkan) Development target into build/dist/linux-gtk/arm64/development.",
                distRelativePath = "dist/linux-gtk/arm64/development",
                candidateTaskNames = listOf(
                    "linkGtkDebugExecutableLinuxArm64",
                    "compileGtkKotlinLinuxArm64",
                    "linkDebugExecutableLinuxArm64",
                    "compileKotlinLinuxArm64"
                ),
                candidateSourceDirs = listOf(
                    "bin/linuxArm64/gtkDebugExecutable",
                    "bin/linuxArm64/debugExecutable"
                )
            )
            registerTargetTask(
                name = "productionLinuxGtkArm64",
                desc = "Builds the Linux GTK Arm64 (GTK4 / Cairo / EGL / Vulkan) Production target into build/dist/linux-gtk/arm64/production.",
                distRelativePath = "dist/linux-gtk/arm64/production",
                candidateTaskNames = listOf(
                    "linkGtkReleaseExecutableLinuxArm64",
                    "compileGtkKotlinLinuxArm64",
                    "linkReleaseExecutableLinuxArm64",
                    "compileKotlinLinuxArm64"
                ),
                candidateSourceDirs = listOf(
                    "bin/linuxArm64/gtkReleaseExecutable",
                    "bin/linuxArm64/releaseExecutable"
                )
            )

        }

        // 4. Linux KDE (X32, X64, Arm32, Arm64 + Aggregate)
        if (backends.kdeEnabled) {
            registerTargetTask(
                name = "developmentLinuxKde",
                desc = "Builds the Linux KDE (KF6 / Kirigami / QPainter / QVulkanWindow) Development target into build/dist/linux-kde/x64/development.",
                distRelativePath = "dist/linux-kde/x64/development",
                candidateTaskNames = listOf(
                    "linkKdeDebugExecutableLinuxX64",
                    "linkKdeDebugExecutableLinuxArm64",
                    "compileKdeKotlinLinuxX64",
                    "compileKdeKotlinLinuxArm64",
                    "linkDebugExecutableLinuxX64",
                    "compileKotlinLinuxX64"
                ),
                candidateSourceDirs = listOf(
                    "bin/linuxX64/kdeDebugExecutable",
                    "bin/linuxX64/debugExecutable"
                )
            )
            registerTargetTask(
                name = "productionLinuxKde",
                desc = "Builds the Linux KDE (KF6 / Kirigami / QPainter / QVulkanWindow) Production target into build/dist/linux-kde/x64/production.",
                distRelativePath = "dist/linux-kde/x64/production",
                candidateTaskNames = listOf(
                    "linkKdeReleaseExecutableLinuxX64",
                    "linkKdeReleaseExecutableLinuxArm64",
                    "compileKdeKotlinLinuxX64",
                    "compileKdeKotlinLinuxArm64",
                    "linkReleaseExecutableLinuxX64",
                    "compileKotlinLinuxX64"
                ),
                candidateSourceDirs = listOf(
                    "bin/linuxX64/kdeReleaseExecutable",
                    "bin/linuxX64/releaseExecutable"
                )
            )
            registerTargetTask(
                name = "developmentLinuxKdeX32",
                desc = "Builds the Linux KDE x32 (KF6 / Kirigami / QPainter / QVulkanWindow) Development target into build/dist/linux-kde/x32/development.",
                distRelativePath = "dist/linux-kde/x32/development",
                candidateTaskNames = listOf(
                    "linkKdeDebugExecutableLinuxX32",
                    "compileKdeKotlinLinuxX32",
                    "linkDebugExecutableLinuxX32",
                    "compileKotlinLinuxX32"
                ),
                candidateSourceDirs = listOf(
                    "bin/linuxX32/kdeDebugExecutable",
                    "bin/linuxX32/debugExecutable"
                )
            )
            registerTargetTask(
                name = "productionLinuxKdeX32",
                desc = "Builds the Linux KDE x32 (KF6 / Kirigami / QPainter / QVulkanWindow) Production target into build/dist/linux-kde/x32/production.",
                distRelativePath = "dist/linux-kde/x32/production",
                candidateTaskNames = listOf(
                    "linkKdeReleaseExecutableLinuxX32",
                    "compileKdeKotlinLinuxX32",
                    "linkReleaseExecutableLinuxX32",
                    "compileKotlinLinuxX32"
                ),
                candidateSourceDirs = listOf(
                    "bin/linuxX32/kdeReleaseExecutable",
                    "bin/linuxX32/releaseExecutable"
                )
            )
            registerTargetTask(
                name = "developmentLinuxKdeX64",
                desc = "Builds the Linux KDE x64 (KF6 / Kirigami / QPainter / QVulkanWindow) Development target into build/dist/linux-kde/x64/development.",
                distRelativePath = "dist/linux-kde/x64/development",
                candidateTaskNames = listOf(
                    "linkKdeDebugExecutableLinuxX64",
                    "compileKdeKotlinLinuxX64",
                    "linkDebugExecutableLinuxX64",
                    "compileKotlinLinuxX64"
                ),
                candidateSourceDirs = listOf(
                    "bin/linuxX64/kdeDebugExecutable",
                    "bin/linuxX64/debugExecutable"
                )
            )
            registerTargetTask(
                name = "productionLinuxKdeX64",
                desc = "Builds the Linux KDE x64 (KF6 / Kirigami / QPainter / QVulkanWindow) Production target into build/dist/linux-kde/x64/production.",
                distRelativePath = "dist/linux-kde/x64/production",
                candidateTaskNames = listOf(
                    "linkKdeReleaseExecutableLinuxX64",
                    "compileKdeKotlinLinuxX64",
                    "linkReleaseExecutableLinuxX64",
                    "compileKotlinLinuxX64"
                ),
                candidateSourceDirs = listOf(
                    "bin/linuxX64/kdeReleaseExecutable",
                    "bin/linuxX64/releaseExecutable"
                )
            )
            registerTargetTask(
                name = "developmentLinuxKdeArm32",
                desc = "Builds the Linux KDE Arm32 (KF6 / Kirigami / QPainter / QVulkanWindow) Development target into build/dist/linux-kde/arm32/development.",
                distRelativePath = "dist/linux-kde/arm32/development",
                candidateTaskNames = listOf(
                    "linkKdeDebugExecutableLinuxArm32Hfp",
                    "compileKdeKotlinLinuxArm32Hfp",
                    "linkDebugExecutableLinuxArm32Hfp",
                    "compileKotlinLinuxArm32Hfp"
                ),
                candidateSourceDirs = listOf(
                    "bin/linuxArm32Hfp/kdeDebugExecutable",
                    "bin/linuxArm32Hfp/debugExecutable"
                )
            )
            registerTargetTask(
                name = "productionLinuxKdeArm32",
                desc = "Builds the Linux KDE Arm32 (KF6 / Kirigami / QPainter / QVulkanWindow) Production target into build/dist/linux-kde/arm32/production.",
                distRelativePath = "dist/linux-kde/arm32/production",
                candidateTaskNames = listOf(
                    "linkKdeReleaseExecutableLinuxArm32Hfp",
                    "compileKdeKotlinLinuxArm32Hfp",
                    "linkReleaseExecutableLinuxArm32Hfp",
                    "compileKotlinLinuxArm32Hfp"
                ),
                candidateSourceDirs = listOf(
                    "bin/linuxArm32Hfp/kdeReleaseExecutable",
                    "bin/linuxArm32Hfp/releaseExecutable"
                )
            )
            registerTargetTask(
                name = "developmentLinuxKdeArm64",
                desc = "Builds the Linux KDE Arm64 (KF6 / Kirigami / QPainter / QVulkanWindow) Development target into build/dist/linux-kde/arm64/development.",
                distRelativePath = "dist/linux-kde/arm64/development",
                candidateTaskNames = listOf(
                    "linkKdeDebugExecutableLinuxArm64",
                    "compileKdeKotlinLinuxArm64",
                    "linkDebugExecutableLinuxArm64",
                    "compileKotlinLinuxArm64"
                ),
                candidateSourceDirs = listOf(
                    "bin/linuxArm64/kdeDebugExecutable",
                    "bin/linuxArm64/debugExecutable"
                )
            )
            registerTargetTask(
                name = "productionLinuxKdeArm64",
                desc = "Builds the Linux KDE Arm64 (KF6 / Kirigami / QPainter / QVulkanWindow) Production target into build/dist/linux-kde/arm64/production.",
                distRelativePath = "dist/linux-kde/arm64/production",
                candidateTaskNames = listOf(
                    "linkKdeReleaseExecutableLinuxArm64",
                    "compileKdeKotlinLinuxArm64",
                    "linkReleaseExecutableLinuxArm64",
                    "compileKotlinLinuxArm64"
                ),
                candidateSourceDirs = listOf(
                    "bin/linuxArm64/kdeReleaseExecutable",
                    "bin/linuxArm64/releaseExecutable"
                )
            )

        }

        // 5. Android (Pure Java/DEX Universal APK + CPU-Specific Kotlin/Native Targets X32, X64, Arm32, Arm64)
        if (backends.androidEnabled) {
            registerTargetTask(
                name = "developmentAndroid",
                desc = "Builds the Android (Pure Java/Kotlin DEX universal APK) Development target into build/dist/android/dex/development.",
                distRelativePath = "dist/android/dex/development",
                candidateTaskNames = listOf(
                    "generateGenericUiAndroidManifest",
                    "generateGenericUiAndroidActivities",
                    "compileAndroidMain",
                    "bundleAndroidMainClassesToRuntimeJar",
                    "assembleDebug",
                    "compileDebugKotlinAndroid",
                    "packageGenericUiAndroidDevelopmentApk"
                ),
                candidateSourceDirs = emptyList()
            )
            registerTargetTask(
                name = "productionAndroid",
                desc = "Builds the Android (Pure Java/Kotlin DEX universal APK) Production target into build/dist/android/dex/production.",
                distRelativePath = "dist/android/dex/production",
                candidateTaskNames = listOf(
                    "generateGenericUiAndroidManifest",
                    "generateGenericUiAndroidActivities",
                    "compileAndroidMain",
                    "bundleAndroidMainClassesToRuntimeJar",
                    "assembleRelease",
                    "compileReleaseKotlinAndroid",
                    "packageGenericUiAndroidProductionApk"
                ),
                candidateSourceDirs = emptyList()
            )
            registerTargetTask(
                name = "developmentAndroidDex",
                desc = "Builds the Android DEX (Pure Java/Kotlin universal APK) Development target into build/dist/android/dex/development.",
                distRelativePath = "dist/android/dex/development",
                candidateTaskNames = listOf(
                    "generateGenericUiAndroidManifest",
                    "generateGenericUiAndroidActivities",
                    "compileAndroidMain",
                    "bundleAndroidMainClassesToRuntimeJar",
                    "assembleDebug",
                    "compileDebugKotlinAndroid",
                    "packageGenericUiAndroidDevelopmentApk"
                ),
                candidateSourceDirs = emptyList()
            )
            registerTargetTask(
                name = "productionAndroidDex",
                desc = "Builds the Android DEX (Pure Java/Kotlin universal APK) Production target into build/dist/android/dex/production.",
                distRelativePath = "dist/android/dex/production",
                candidateTaskNames = listOf(
                    "generateGenericUiAndroidManifest",
                    "generateGenericUiAndroidActivities",
                    "compileAndroidMain",
                    "bundleAndroidMainClassesToRuntimeJar",
                    "assembleRelease",
                    "compileReleaseKotlinAndroid",
                    "packageGenericUiAndroidProductionApk"
                ),
                candidateSourceDirs = emptyList()
            )
            registerTargetTask(
                name = "developmentAndroidX32",
                desc = "Builds the Android x32 (Kotlin/Native AndroidNativeX86 + APK) Development target into build/dist/android/x32/development.",
                distRelativePath = "dist/android/x32/development",
                candidateTaskNames = listOf(
                    "generateGenericUiAndroidManifest",
                    "generateGenericUiAndroidActivities",
                    "linkDebugSharedAndroidNativeX86",
                    "linkDebugExecutableAndroidNativeX86",
                    "compileKotlinAndroidNativeX86",
                    "compileAndroidMain",
                    "bundleAndroidMainClassesToRuntimeJar",
                    "assembleDebug",
                    "packageGenericUiAndroidX32DevelopmentApk"
                ),
                candidateSourceDirs = listOf(
                    "bin/androidNativeX86/debugShared",
                    "bin/androidNativeX86/debugExecutable"
                )
            )
            registerTargetTask(
                name = "productionAndroidX32",
                desc = "Builds the Android x32 (Kotlin/Native AndroidNativeX86 + APK) Production target into build/dist/android/x32/production.",
                distRelativePath = "dist/android/x32/production",
                candidateTaskNames = listOf(
                    "generateGenericUiAndroidManifest",
                    "generateGenericUiAndroidActivities",
                    "linkReleaseSharedAndroidNativeX86",
                    "linkReleaseExecutableAndroidNativeX86",
                    "compileKotlinAndroidNativeX86",
                    "compileAndroidMain",
                    "bundleAndroidMainClassesToRuntimeJar",
                    "assembleRelease",
                    "packageGenericUiAndroidX32ProductionApk"
                ),
                candidateSourceDirs = listOf(
                    "bin/androidNativeX86/releaseShared",
                    "bin/androidNativeX86/releaseExecutable"
                )
            )
            registerTargetTask(
                name = "developmentAndroidX64",
                desc = "Builds the Android x64 (Kotlin/Native AndroidNativeX64 + APK) Development target into build/dist/android/x64/development.",
                distRelativePath = "dist/android/x64/development",
                candidateTaskNames = listOf(
                    "generateGenericUiAndroidManifest",
                    "generateGenericUiAndroidActivities",
                    "linkDebugSharedAndroidNativeX64",
                    "linkDebugExecutableAndroidNativeX64",
                    "compileKotlinAndroidNativeX64",
                    "compileAndroidMain",
                    "bundleAndroidMainClassesToRuntimeJar",
                    "assembleDebug",
                    "packageGenericUiAndroidX64DevelopmentApk"
                ),
                candidateSourceDirs = listOf(
                    "bin/androidNativeX64/debugShared",
                    "bin/androidNativeX64/debugExecutable"
                )
            )
            registerTargetTask(
                name = "productionAndroidX64",
                desc = "Builds the Android x64 (Kotlin/Native AndroidNativeX64 + APK) Production target into build/dist/android/x64/production.",
                distRelativePath = "dist/android/x64/production",
                candidateTaskNames = listOf(
                    "generateGenericUiAndroidManifest",
                    "generateGenericUiAndroidActivities",
                    "linkReleaseSharedAndroidNativeX64",
                    "linkReleaseExecutableAndroidNativeX64",
                    "compileKotlinAndroidNativeX64",
                    "compileAndroidMain",
                    "bundleAndroidMainClassesToRuntimeJar",
                    "assembleRelease",
                    "packageGenericUiAndroidX64ProductionApk"
                ),
                candidateSourceDirs = listOf(
                    "bin/androidNativeX64/releaseShared",
                    "bin/androidNativeX64/releaseExecutable"
                )
            )
            registerTargetTask(
                name = "developmentAndroidArm32",
                desc = "Builds the Android Arm32 (Kotlin/Native AndroidNativeArm32 + APK) Development target into build/dist/android/arm32/development.",
                distRelativePath = "dist/android/arm32/development",
                candidateTaskNames = listOf(
                    "generateGenericUiAndroidManifest",
                    "generateGenericUiAndroidActivities",
                    "linkDebugSharedAndroidNativeArm32",
                    "linkDebugExecutableAndroidNativeArm32",
                    "compileKotlinAndroidNativeArm32",
                    "compileAndroidMain",
                    "bundleAndroidMainClassesToRuntimeJar",
                    "assembleDebug",
                    "packageGenericUiAndroidArm32DevelopmentApk"
                ),
                candidateSourceDirs = listOf(
                    "bin/androidNativeArm32/debugShared",
                    "bin/androidNativeArm32/debugExecutable"
                )
            )
            registerTargetTask(
                name = "productionAndroidArm32",
                desc = "Builds the Android Arm32 (Kotlin/Native AndroidNativeArm32 + APK) Production target into build/dist/android/arm32/production.",
                distRelativePath = "dist/android/arm32/production",
                candidateTaskNames = listOf(
                    "generateGenericUiAndroidManifest",
                    "generateGenericUiAndroidActivities",
                    "linkReleaseSharedAndroidNativeArm32",
                    "linkReleaseExecutableAndroidNativeArm32",
                    "compileKotlinAndroidNativeArm32",
                    "compileAndroidMain",
                    "bundleAndroidMainClassesToRuntimeJar",
                    "assembleRelease",
                    "packageGenericUiAndroidArm32ProductionApk"
                ),
                candidateSourceDirs = listOf(
                    "bin/androidNativeArm32/releaseShared",
                    "bin/androidNativeArm32/releaseExecutable"
                )
            )
            registerTargetTask(
                name = "developmentAndroidArm64",
                desc = "Builds the Android Arm64 (Kotlin/Native AndroidNativeArm64 + APK) Development target into build/dist/android/arm64/development.",
                distRelativePath = "dist/android/arm64/development",
                candidateTaskNames = listOf(
                    "generateGenericUiAndroidManifest",
                    "generateGenericUiAndroidActivities",
                    "linkDebugSharedAndroidNativeArm64",
                    "linkDebugExecutableAndroidNativeArm64",
                    "compileKotlinAndroidNativeArm64",
                    "compileAndroidMain",
                    "bundleAndroidMainClassesToRuntimeJar",
                    "assembleDebug",
                    "packageGenericUiAndroidArm64DevelopmentApk"
                ),
                candidateSourceDirs = listOf(
                    "bin/androidNativeArm64/debugShared",
                    "bin/androidNativeArm64/debugExecutable"
                )
            )
            registerTargetTask(
                name = "productionAndroidArm64",
                desc = "Builds the Android Arm64 (Kotlin/Native AndroidNativeArm64 + APK) Production target into build/dist/android/arm64/production.",
                distRelativePath = "dist/android/arm64/production",
                candidateTaskNames = listOf(
                    "generateGenericUiAndroidManifest",
                    "generateGenericUiAndroidActivities",
                    "linkReleaseSharedAndroidNativeArm64",
                    "linkReleaseExecutableAndroidNativeArm64",
                    "compileKotlinAndroidNativeArm64",
                    "compileAndroidMain",
                    "bundleAndroidMainClassesToRuntimeJar",
                    "assembleRelease",
                    "packageGenericUiAndroidArm64ProductionApk"
                ),
                candidateSourceDirs = listOf(
                    "bin/androidNativeArm64/releaseShared",
                    "bin/androidNativeArm64/releaseExecutable"
                )
            )

        }

        // 6. iOS (Arm64 Device & SimulatorArm64 Apple Silicon Simulator + Aggregate — iosX64 Removed)
        if (backends.iosEnabled) {
            registerTargetTask(
                name = "developmentIos",
                desc = "Builds the iOS (UIKit / MoltenVK) Development target into build/dist/ios/arm64/development.",
                distRelativePath = "dist/ios/arm64/development",
                candidateTaskNames = listOf(
                    "generateGenericUiIosApp",
                    "linkDebugFrameworkIosSimulatorArm64",
                    "linkDebugFrameworkIosArm64",
                    "compileKotlinIosSimulatorArm64",
                    "compileKotlinIosArm64"
                ),
                candidateSourceDirs = listOf(
                    "bin/iosArm64/debugFramework",
                    "genericui/iosApp"
                )
            )
            registerTargetTask(
                name = "productionIos",
                desc = "Builds the iOS (UIKit / MoltenVK) Production target into build/dist/ios/arm64/production.",
                distRelativePath = "dist/ios/arm64/production",
                candidateTaskNames = listOf(
                    "generateGenericUiIosApp",
                    "linkReleaseFrameworkIosArm64",
                    "compileKotlinIosArm64"
                ),
                candidateSourceDirs = listOf(
                    "bin/iosArm64/releaseFramework",
                    "genericui/iosApp"
                )
            )
            registerTargetTask(
                name = "developmentIosArm64",
                desc = "Builds the iOS Arm64 Device (UIKit / MoltenVK) Development target into build/dist/ios/arm64/development.",
                distRelativePath = "dist/ios/arm64/development",
                candidateTaskNames = listOf(
                    "generateGenericUiIosApp",
                    "linkDebugFrameworkIosArm64",
                    "compileKotlinIosArm64"
                ),
                candidateSourceDirs = listOf(
                    "bin/iosArm64/debugFramework",
                    "genericui/iosApp"
                )
            )
            registerTargetTask(
                name = "productionIosArm64",
                desc = "Builds the iOS Arm64 Device (UIKit / MoltenVK) Production target into build/dist/ios/arm64/production.",
                distRelativePath = "dist/ios/arm64/production",
                candidateTaskNames = listOf(
                    "generateGenericUiIosApp",
                    "linkReleaseFrameworkIosArm64",
                    "compileKotlinIosArm64"
                ),
                candidateSourceDirs = listOf(
                    "bin/iosArm64/releaseFramework",
                    "genericui/iosApp"
                )
            )
            registerTargetTask(
                name = "developmentIosSimulatorArm64",
                desc = "Builds the iOS Simulator Arm64 (UIKit / MoltenVK) Development target into build/dist/ios/simulatorArm64/development.",
                distRelativePath = "dist/ios/simulatorArm64/development",
                candidateTaskNames = listOf(
                    "generateGenericUiIosApp",
                    "linkDebugFrameworkIosSimulatorArm64",
                    "compileKotlinIosSimulatorArm64"
                ),
                candidateSourceDirs = listOf(
                    "bin/iosSimulatorArm64/debugFramework",
                    "genericui/iosApp"
                )
            )
            registerTargetTask(
                name = "productionIosSimulatorArm64",
                desc = "Builds the iOS Simulator Arm64 (UIKit / MoltenVK) Production target into build/dist/ios/simulatorArm64/production.",
                distRelativePath = "dist/ios/simulatorArm64/production",
                candidateTaskNames = listOf(
                    "generateGenericUiIosApp",
                    "linkReleaseFrameworkIosSimulatorArm64",
                    "compileKotlinIosSimulatorArm64"
                ),
                candidateSourceDirs = listOf(
                    "bin/iosSimulatorArm64/releaseFramework",
                    "genericui/iosApp"
                )
            )

        }

        // 6b. iPadOS (Arm64 Device & SimulatorArm64 Apple Silicon Simulator + Aggregate)
        if (backends.ipadosEnabled) {
            val usePrefixedIpadosFramework = backends.iosEnabled
            val debugFwSubdir = if (usePrefixedIpadosFramework) "ipadosDebugFramework" else "debugFramework"
            val releaseFwSubdir = if (usePrefixedIpadosFramework) "ipadosReleaseFramework" else "releaseFramework"
            val linkDebugArm64Task = if (usePrefixedIpadosFramework) "linkIpadosDebugFrameworkIosArm64" else "linkDebugFrameworkIosArm64"
            val linkReleaseArm64Task = if (usePrefixedIpadosFramework) "linkIpadosReleaseFrameworkIosArm64" else "linkReleaseFrameworkIosArm64"
            val linkDebugSimTask = if (usePrefixedIpadosFramework) "linkIpadosDebugFrameworkIosSimulatorArm64" else "linkDebugFrameworkIosSimulatorArm64"
            val linkReleaseSimTask = if (usePrefixedIpadosFramework) "linkIpadosReleaseFrameworkIosSimulatorArm64" else "linkReleaseFrameworkIosSimulatorArm64"
            val compileArm64Task = if (usePrefixedIpadosFramework) "compileIpadosKotlinIosArm64" else "compileKotlinIosArm64"
            val compileSimTask = if (usePrefixedIpadosFramework) "compileIpadosKotlinIosSimulatorArm64" else "compileKotlinIosSimulatorArm64"

            registerTargetTask(
                name = "developmentIpados",
                desc = "Builds the iPadOS (UIKit / MoltenVK) Development target into build/dist/ipados/arm64/development.",
                distRelativePath = "dist/ipados/arm64/development",
                candidateTaskNames = listOf(
                    "generateGenericUiIpadosApp",
                    linkDebugSimTask,
                    linkDebugArm64Task,
                    compileSimTask,
                    compileArm64Task
                ),
                candidateSourceDirs = listOf(
                    "bin/iosArm64/$debugFwSubdir",
                    "genericui/ipadosApp"
                )
            )
            registerTargetTask(
                name = "productionIpados",
                desc = "Builds the iPadOS (UIKit / MoltenVK) Production target into build/dist/ipados/arm64/production.",
                distRelativePath = "dist/ipados/arm64/production",
                candidateTaskNames = listOf(
                    "generateGenericUiIpadosApp",
                    linkReleaseArm64Task,
                    compileArm64Task
                ),
                candidateSourceDirs = listOf(
                    "bin/iosArm64/$releaseFwSubdir",
                    "genericui/ipadosApp"
                )
            )
            registerTargetTask(
                name = "developmentIpadosArm64",
                desc = "Builds the iPadOS Arm64 Device (UIKit / MoltenVK) Development target into build/dist/ipados/arm64/development.",
                distRelativePath = "dist/ipados/arm64/development",
                candidateTaskNames = listOf(
                    "generateGenericUiIpadosApp",
                    linkDebugArm64Task,
                    compileArm64Task
                ),
                candidateSourceDirs = listOf(
                    "bin/iosArm64/$debugFwSubdir",
                    "genericui/ipadosApp"
                )
            )
            registerTargetTask(
                name = "productionIpadosArm64",
                desc = "Builds the iPadOS Arm64 Device (UIKit / MoltenVK) Production target into build/dist/ipados/arm64/production.",
                distRelativePath = "dist/ipados/arm64/production",
                candidateTaskNames = listOf(
                    "generateGenericUiIpadosApp",
                    linkReleaseArm64Task,
                    compileArm64Task
                ),
                candidateSourceDirs = listOf(
                    "bin/iosArm64/$releaseFwSubdir",
                    "genericui/ipadosApp"
                )
            )
            registerTargetTask(
                name = "developmentIpadosSimulatorArm64",
                desc = "Builds the iPadOS Simulator Arm64 (UIKit / MoltenVK) Development target into build/dist/ipados/simulatorArm64/development.",
                distRelativePath = "dist/ipados/simulatorArm64/development",
                candidateTaskNames = listOf(
                    "generateGenericUiIpadosApp",
                    linkDebugSimTask,
                    compileSimTask
                ),
                candidateSourceDirs = listOf(
                    "bin/iosSimulatorArm64/$debugFwSubdir",
                    "genericui/ipadosApp"
                )
            )
            registerTargetTask(
                name = "productionIpadosSimulatorArm64",
                desc = "Builds the iPadOS Simulator Arm64 (UIKit / MoltenVK) Production target into build/dist/ipados/simulatorArm64/production.",
                distRelativePath = "dist/ipados/simulatorArm64/production",
                candidateTaskNames = listOf(
                    "generateGenericUiIpadosApp",
                    linkReleaseSimTask,
                    compileSimTask
                ),
                candidateSourceDirs = listOf(
                    "bin/iosSimulatorArm64/$releaseFwSubdir",
                    "genericui/ipadosApp"
                )
            )

        }

        // 7. Swing & Web (Unified, No Sub-Targets)
        if (backends.swingConfig.enabled) {
            registerTargetTask(
                name = "developmentSwing",
                desc = "Builds the Java Swing (JVM / AWT / LWJGL) Development fat JAR target into build/dist/swing/development.",
                distRelativePath = "dist/swing/development",
                candidateTaskNames = listOf(
                    "prepareGenericUiDesktopResources",
                    "compileKotlinJvm",
                    "jvmProcessResources",
                    "packageGenericUiSwingDevelopmentJar"
                ),
                candidateSourceDirs = emptyList()
            )
            registerTargetTask(
                name = "productionSwing",
                desc = "Builds the Java Swing (JVM / AWT / LWJGL) Production fat JAR target into build/dist/swing/production.",
                distRelativePath = "dist/swing/production",
                candidateTaskNames = listOf(
                    "prepareGenericUiDesktopResources",
                    "compileKotlinJvm",
                    "jvmProcessResources",
                    "jvmJar",
                    "packageGenericUiSwingProductionJar"
                ),
                candidateSourceDirs = emptyList()
            )
        }

        if (backends.cursesEnabled) {
            if (backends.cursesConfig.enableJvm) {
                registerTargetTask(
                    name = "developmentCursesJvm",
                    desc = "Builds the Curses Terminal UI (JVM) Development target.",
                    distRelativePath = "dist/curses/jvm/development",
                    candidateTaskNames = listOf(
                        "generateGenericUiLaunchers",
                        "compileKotlinJvm",
                        "jvmProcessResources",
                        "jvmJar",
                        "packageGenericUiCursesJvmDevelopmentJar"
                    ),
                    candidateSourceDirs = emptyList()
                )
                registerTargetTask(
                    name = "productionCursesJvm",
                    desc = "Builds the Curses Terminal UI (JVM) Production target.",
                    distRelativePath = "dist/curses/jvm/production",
                    candidateTaskNames = listOf(
                        "generateGenericUiLaunchers",
                        "compileKotlinJvm",
                        "jvmProcessResources",
                        "jvmJar",
                        "packageGenericUiCursesJvmProductionJar"
                    ),
                    candidateSourceDirs = emptyList()
                )
            }
        }

        if (backends.webEnabled) {
            registerTargetTask(
                name = "developmentWeb",
                desc = "Builds the Web (Wasm default + JS IR fallback, HTML5 DOM / Canvas2D / WebGL2 / WebGPU + compiled SASS CSS) Development target into build/dist/web/development.",
                distRelativePath = "dist/web/development",
                candidateTaskNames = listOf(
                    "compileGenericUiSass",
                    "wasmJsProcessResources",
                    "jsProcessResources",
                    "compileDevelopmentExecutableKotlinWasmJs",
                    "wasmJsDevelopmentExecutableCompileSync",
                    "wasmJsBrowserDevelopmentWebpack",
                    "wasmJsBrowserDevelopmentExecutableDistribution",
                    "compileKotlinWasmJs",
                    "compileDevelopmentExecutableKotlinJs",
                    "jsDevelopmentExecutableCompileSync",
                    "jsBrowserDevelopmentWebpack",
                    "jsBrowserDevelopmentExecutableDistribution",
                    "compileKotlinJs",
                    "packageGenericUiWebDevelopmentDistribution"
                )
            )
            registerTargetTask(
                name = "productionWeb",
                desc = "Builds the Web (Wasm default + JS IR fallback, HTML5 DOM / Canvas2D / WebGL2 / WebGPU + compiled SASS CSS) Production distribution target into build/dist/web/production.",
                distRelativePath = "dist/web/production",
                candidateTaskNames = listOf(
                    "compileGenericUiSass",
                    "wasmJsProcessResources",
                    "jsProcessResources",
                    "compileProductionExecutableKotlinWasmJs",
                    "wasmJsProductionExecutableCompileSync",
                    "wasmJsBrowserProductionWebpack",
                    "wasmJsBrowserDistribution",
                    "compileKotlinWasmJs",
                    "compileProductionExecutableKotlinJs",
                    "jsProductionExecutableCompileSync",
                    "jsBrowserProductionWebpack",
                    "jsBrowserDistribution",
                    "compileKotlinJs",
                    "packageGenericUiWebProductionDistribution"
                )
            )
        }

        GenericUiJestRunnerConfigurator.configure(project, extension)
    }

    private fun configureAndroidTargetIfPresent(
        project: Project,
        kmp: Any,
        targets: NamedDomainObjectCollection<*>,
        extension: GenericUiExtension
    ) {
        val hasKmpAndroidLibraryPlugin = project.plugins.hasPlugin("com.android.kotlin.multiplatform.library")
        if (!hasKmpAndroidLibraryPlugin) return

        try {
            val androidExt = (kmp as? ExtensionAware)?.extensions?.findByName("android")
                ?: targets.findByName("android")
                ?: return
            val resolvedAndroidVariant = GenericUiVariantResolver.resolve(extension, GenericUiVariantScope.ANDROID)
            val ns = resolvedAndroidVariant.packageName.trim()
                .ifEmpty { extension.application.androidNamespace.trim() }
                .ifEmpty { resolvedAndroidVariant.appId.trim() }
                .ifEmpty {
                    val grp = project.group.toString().trim()
                    if (grp.isNotEmpty() && grp != "unspecified") grp else "com.nexustools.genericui.app"
                }
            androidExt.javaClass.methods.firstOrNull {
                it.name == "setNamespace" && it.parameterCount == 1
            }?.invoke(androidExt, ns)

            val compileSdk = extension.android.manifestConfig.takeIf {
                "compileSdk" in it.explicitFields && it.compileSdk > 0
            }?.compileSdk
                ?: extension.application.androidCompileSdk
            androidExt.javaClass.methods.firstOrNull {
                it.name == "setCompileSdk" && it.parameterCount == 1 && it.parameterTypes[0] == Int::class.javaObjectType
            }?.invoke(androidExt, compileSdk)

            val minSdk = extension.android.manifestConfig.takeIf {
                "minSdk" in it.explicitFields && it.minSdk > 0
            }?.minSdk
                ?: extension.application.androidMinSdk
            androidExt.javaClass.methods.firstOrNull {
                it.name == "setMinSdk" && it.parameterCount == 1 && it.parameterTypes[0] == Int::class.javaObjectType
            }?.invoke(androidExt, minSdk)

            val treeName = extension.testing.sourceSetTreeName.trim().ifEmpty { "jestElectricRunner" }
            configureHostTest(androidExt, treeName)
        } catch (_: Throwable) {
            // Ignore Android target property failures when AGP DSL differs.
        }
    }

    private fun applyHostTestBuilderTreeName(builder: Any?, treeName: String) {
        if (builder == null) return
        val cls = builder::class.java
        cls.methods.firstOrNull {
            it.name == "setSourceSetTreeName" &&
                it.parameterCount == 1 &&
                it.parameterTypes[0] == String::class.java
        }?.invoke(builder, treeName)
    }

    private fun applyHostTestOptions(builder: Any?) {
        if (builder == null) return
        val cls = builder::class.java
        cls.methods.firstOrNull {
            it.name == "setIncludeAndroidResources" && it.parameterCount == 1
        }?.invoke(builder, true)
        cls.methods.firstOrNull {
            it.name == "setReturnDefaultValues" && it.parameterCount == 1
        }?.invoke(builder, true)
    }

    private fun configureHostTest(androidExt: Any) {
        configureHostTest(androidExt, "jestElectricRunner")
    }

    private fun configureHostTest(androidExt: Any, treeName: String) {
        val builderFn1Method = androidExt::class.java.methods.firstOrNull {
            it.name == "withHostTestBuilder" &&
                it.parameterCount == 1 &&
                Function1::class.java.isAssignableFrom(it.parameterTypes[0])
        }
        if (builderFn1Method != null) {
            try {
                val builderCfg: (Any?) -> Unit = { builder ->
                    applyHostTestBuilderTreeName(builder, treeName)
                }
                val configurableValue = builderFn1Method.invoke(androidExt, builderCfg)
                if (configurableValue != null) {
                    val configureFn1 = configurableValue::class.java.methods.firstOrNull {
                        it.name == "configure" &&
                            it.parameterCount == 1 &&
                            Function1::class.java.isAssignableFrom(it.parameterTypes[0])
                    }
                    if (configureFn1 != null) {
                        val hostTestCfg: (Any?) -> Unit = { hostTest -> applyHostTestOptions(hostTest) }
                        configureFn1.invoke(configurableValue, hostTestCfg)
                        return
                    }
                    val configureAction = configurableValue::class.java.methods.firstOrNull {
                        it.name == "configure" &&
                            it.parameterCount == 1 &&
                            org.gradle.api.Action::class.java.isAssignableFrom(it.parameterTypes[0])
                    }
                    if (configureAction != null) {
                        configureAction.invoke(configurableValue, org.gradle.api.Action<Any> {
                            applyHostTestOptions(this)
                        })
                        return
                    }
                }
                return
            } catch (_: Throwable) {
                // Fall through to Action overload / legacy withHostTest.
            }
        }
        val builderActionMethod = androidExt::class.java.methods.firstOrNull {
            it.name == "withHostTestBuilder" &&
                it.parameterCount == 1 &&
                org.gradle.api.Action::class.java.isAssignableFrom(it.parameterTypes[0])
        }
        if (builderActionMethod != null) {
            try {
                val configurableValue = builderActionMethod.invoke(androidExt, org.gradle.api.Action<Any> {
                    applyHostTestBuilderTreeName(this, treeName)
                })
                if (configurableValue != null) {
                    val configureAction = configurableValue::class.java.methods.firstOrNull {
                        it.name == "configure" &&
                            it.parameterCount == 1 &&
                            org.gradle.api.Action::class.java.isAssignableFrom(it.parameterTypes[0])
                    }
                    if (configureAction != null) {
                        configureAction.invoke(configurableValue, org.gradle.api.Action<Any> {
                            applyHostTestOptions(this)
                        })
                        return
                    }
                    val configureFn1 = configurableValue::class.java.methods.firstOrNull {
                        it.name == "configure" &&
                            it.parameterCount == 1 &&
                            Function1::class.java.isAssignableFrom(it.parameterTypes[0])
                    }
                    if (configureFn1 != null) {
                        val hostTestCfg: (Any?) -> Unit = { hostTest -> applyHostTestOptions(hostTest) }
                        configureFn1.invoke(configurableValue, hostTestCfg)
                        return
                    }
                }
                return
            } catch (_: Throwable) {
                // Fall through to legacy withHostTest.
            }
        }
        val actionMethod = androidExt::class.java.methods.firstOrNull {
            it.name == "withHostTest" &&
                it.parameterCount == 1 &&
                org.gradle.api.Action::class.java.isAssignableFrom(it.parameterTypes[0])
        }
        if (actionMethod != null) {
            try {
                actionMethod.invoke(androidExt, object : org.gradle.api.Action<Any> {
                    override fun execute(builder: Any) {
                        applyHostTestOptions(builder)
                    }
                })
                return
            } catch (_: Throwable) {
                // Fall through to Kotlin Function1 overload.
            }
        }
        val fn1Method = androidExt::class.java.methods.firstOrNull {
            it.name == "withHostTest" &&
                it.parameterCount == 1 &&
                Function1::class.java.isAssignableFrom(it.parameterTypes[0])
        }
        if (fn1Method != null) {
            try {
                val cfg: (Any?) -> Unit = { builder -> applyHostTestOptions(builder) }
                fn1Method.invoke(androidExt, cfg)
                return
            } catch (_: Throwable) {
                // Fall through to no-arg overload.
            }
        }
        invokeNoArg(androidExt, "withHostTest")
    }

    private fun invokeNoArg(target: Any?, methodName: String): Any? {
        if (target == null) return null
        return try {
            val noArgMethod = target.javaClass.methods.firstOrNull {
                it.name == methodName && it.parameterCount == 0
            }
            if (noArgMethod != null) {
                return noArgMethod.invoke(target)
            }
            val actionMethod = target.javaClass.methods.firstOrNull {
                it.name == methodName &&
                    it.parameterCount == 1 &&
                    org.gradle.api.Action::class.java.isAssignableFrom(it.parameterTypes[0])
            }
            if (actionMethod != null) {
                val noOpAction = org.gradle.api.Action<Any> {}
                return actionMethod.invoke(target, noOpAction)
            }
            val fn1Method = target.javaClass.methods.firstOrNull {
                it.name == methodName &&
                    it.parameterCount == 1 &&
                    Function1::class.java.isAssignableFrom(it.parameterTypes[0])
            }
            if (fn1Method != null) {
                val noOpFn: (Any?) -> Unit = {}
                return fn1Method.invoke(target, noOpFn)
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    fun resolveCompanionDependencyBuildTasks(project: Project, extension: GenericUiExtension): List<Any> {
        val result = mutableListOf<Any>()
        for (item in extension.dependencyBuildTasks) {
            if (item is String) {
                project.tasks.findByName(item)?.let { result.add(it) }
            } else {
                result.add(item)
            }
        }
        val extraProps = project.extensions.extraProperties
        if (extraProps.has(EXTRA_DEPENDENCY_BUILD_TASKS)) {
            val extraTasks = extraProps.get(EXTRA_DEPENDENCY_BUILD_TASKS) as? Collection<*>
            extraTasks?.forEach { item ->
                if (item is String) {
                    project.tasks.findByName(item)?.let { result.add(it) }
                } else if (item != null) {
                    result.add(item)
                }
            }
        }
        return result
    }

    private fun resolveDaemonCoBundleTasks(
        project: Project,
        extension: GenericUiExtension,
        candidateTaskNames: List<String>
    ): List<Any> {
        val daemonCfg = extension.extensions.daemonGuiConfig
        if (!extension.extensions.daemonGuiEnabled && !daemonCfg.enabled) return emptyList()
        if (!daemonCfg.coBundleDaemon) return emptyList()
        val daemonPath = daemonCfg.daemonBinaryProject?.trim()?.takeIf { it.isNotEmpty() } ?: return emptyList()
        val linkPattern = Regex("^link(?:Gtk|Kde)?(Debug|Release)Executable(.+)$")
        val coLinkTasks = candidateTaskNames.mapNotNull { cand ->
            val match = linkPattern.matchEntire(cand) ?: return@mapNotNull null
            val mode = match.groupValues[1]
            val targetSuffix = match.groupValues[2]
            project.tasks.findByName("linkCoBundledDaemon${mode}Executable${targetSuffix}")
        }.distinct()
        if (coLinkTasks.isNotEmpty()) return coLinkTasks

        val daemonProject = project.rootProject.findProject(daemonPath) ?: project.findProject(daemonPath) ?: return emptyList()
        val linkCandidates = candidateTaskNames.filter { it.startsWith("link") }
        val resolved = linkCandidates.mapNotNull { linkName -> daemonProject.tasks.findByName(linkName) }
        return resolved.ifEmpty {
            listOfNotNull(daemonProject.tasks.findByName("assemble"))
        }
    }

    private fun stageDaemonCoBundleIntoDesktopDist(
        project: Project,
        extension: GenericUiExtension,
        distRelativePath: String,
        distDir: File,
        candidateSourceDirs: List<String>,
        taskName: String
    ) {
        val daemonCfg = extension.extensions.daemonGuiConfig
        if (!extension.extensions.daemonGuiEnabled && !daemonCfg.enabled) return
        val daemonPath = daemonCfg.daemonBinaryProject?.trim()?.takeIf { it.isNotEmpty() }
        val daemonProject = daemonPath?.let { project.rootProject.findProject(it) ?: project.findProject(it) }
        val resolvedDaemonId = daemonCfg.daemonId.trim().ifEmpty { "daemon" }
        val execName = daemonCfg.daemonExecutableName.trim().ifEmpty { resolvedDaemonId }
        val resolvedEndpoint = daemonCfg.ipcEndpointName.trim().ifEmpty { resolvedDaemonId }

        val normalizedRel = distRelativePath.replace('\\', '/').lowercase()
        val isWindows = normalizedRel.contains("windows/")
        val isMac = normalizedRel.contains("mac/")
        val isProduction = normalizedRel.endsWith("/production") || taskName.startsWith("production")
        val modeLower = if (isProduction) "release" else "debug"
        val targetDirName = when {
            normalizedRel.contains("windows/x64") -> "mingwX64"
            normalizedRel.contains("windows/x32") -> "mingwX86"
            normalizedRel.contains("windows/arm64") -> "mingwArm64"
            normalizedRel.contains("mac/") -> "macosArm64"
            normalizedRel.contains("/arm64/") -> "linuxArm64"
            normalizedRel.contains("/x32/") -> "linuxX86"
            normalizedRel.contains("/arm32/") -> "linuxArm32Hfp"
            normalizedRel.contains("linux") -> "linuxX64"
            else -> ""
        }
        val distExeName = GenericUiDaemonCoBundler.formatDistExecutableName(execName, isWindows)
        val buildDir = project.layout.buildDirectory.asFile.get()
        val coLinkedExe = if (targetDirName.isNotEmpty()) {
            val candidate = File(buildDir, "genericui/daemongui/$targetDirName/$modeLower/$distExeName")
            val kexeSibling = if (!isWindows) File(candidate.parentFile, "${candidate.name}.kexe") else null
            when {
                candidate.isFile -> candidate
                kexeSibling != null && kexeSibling.isFile -> kexeSibling
                else -> null
            }
        } else {
            null
        }

        val daemonBuildDir = daemonProject?.layout?.buildDirectory?.asFile?.orNull
        val sourceDirs = if (coLinkedExe == null && daemonBuildDir != null) {
            candidateSourceDirs.map { rel -> File(daemonBuildDir, rel) }.filter { it.exists() }.toSet()
        } else {
            emptySet()
        }
        val assetBaseDir = daemonProject?.projectDir ?: project.projectDir
        val resolvedAssets = daemonCfg.daemonAssets.map { asset ->
            val src = File(asset.sourceRelativePath).let { f ->
                if (f.isAbsolute) f else File(assetBaseDir, f.path)
            }
            src to asset.distRelativePath
        }
        val outDir = project.layout.buildDirectory.dir("generated/genericui/daemongui/$distRelativePath").get().asFile
        GenericUiDaemonCoBundler.stageBundle(
            outDir = outDir,
            execName = execName,
            resolvedDaemonId = resolvedDaemonId,
            resolvedDisplayName = daemonCfg.daemonDisplayName.trim().ifEmpty { "Daemon" },
            resolvedEndpoint = resolvedEndpoint,
            shouldCoBundle = daemonCfg.coBundleDaemon,
            autostart = daemonCfg.autoStartOnLogin,
            remoteEnabled = daemonCfg.enableRemoteBridge,
            cursesEnabled = daemonCfg.enableCursesAttach,
            tray = daemonCfg.trayIcon?.trim().orEmpty(),
            sourceProject = daemonPath.orEmpty(),
            linkedDaemonExecutable = coLinkedExe,
            sourceBinaryFiles = sourceDirs,
            desktopDistDirectories = setOf(distDir),
            daemonAssets = resolvedAssets,
            isWindowsTarget = isWindows,
            isMacTarget = isMac
        )
    }

    private fun addKotlinSrcDir(sourceSetObj: Any?, srcDir: Any) {
        val dirSet = invokeNoArg(sourceSetObj, "getKotlin") as? SourceDirectorySet ?: return
        dirSet.srcDir(srcDir)
    }

    private fun addResourcesSrcDir(sourceSetObj: Any?, resDir: Any) {
        val dirSet = invokeNoArg(sourceSetObj, "getResources") as? SourceDirectorySet ?: return
        dirSet.srcDir(resDir)
    }

    private fun dependsOnIfNotConnected(childSs: Any?, parentSs: Any?) {
        if (childSs == null || parentSs == null || childSs === parentSs) return
        try {
            val existing = invokeNoArg(childSs, "getDependsOn") as? Set<*>
            if (existing != null && parentSs in existing) return
            childSs.javaClass.methods.firstOrNull {
                it.name == "dependsOn" && it.parameterCount == 1
            }?.invoke(childSs, parentSs)
        } catch (_: Throwable) {
            // Ignore circular or duplicate dependsOn wiring.
        }
    }
    }
}
