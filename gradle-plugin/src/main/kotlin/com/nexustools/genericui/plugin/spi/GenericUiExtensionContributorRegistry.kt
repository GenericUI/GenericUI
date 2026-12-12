package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiDiscoveredFragment
import com.nexustools.genericui.plugin.GenericUiVariantScope
import com.nexustools.knode.gradle.spi.KNodeExtensionContributorRegistry
import java.io.File
import java.net.URLDecoder
import java.util.ServiceLoader
import java.util.concurrent.CopyOnWriteArrayList
import java.util.jar.JarFile

/**
 * Discovers, caches, and queries [GenericUiExtensionContributor] implementations across:
 * 1. Declarative `META-INF/genericui/extensions/<id>.json` descriptors on the classpath
 *    (which may specify a custom [GenericUiExtensionDescriptor.contributorClass] singleton or
 *    be wrapped directly by [JsonGenericUiExtensionContributor])
 * 2. Java `ServiceLoader<GenericUiExtensionContributor>` entries
 * 3. Repository extension resource folders (`extensions/<group>/<module>/src/commonMain/resources/META-INF/genericui/extensions/<id>.json`)
 *    and project-local `META-INF/genericui/extensions/` directories
 * 4. Programmatically registered contributors (for third-party DSL plugins and tests)
 *
 * Mirrors active contributors into [KNodeExtensionContributorRegistry] so KNode SPI discovery
 * sees all GenericUI extension contributors natively.
 */
object GenericUiExtensionContributorRegistry {

    private data class LoadedEntry(
        val descriptor: GenericUiExtensionDescriptor?,
        val contributor: GenericUiExtensionContributor
    )

    private val customContributors = CopyOnWriteArrayList<GenericUiExtensionContributor>()

    @Volatile
    private var cachedClasspathEntries: List<LoadedEntry>? = null

    @Volatile
    private var cachedRepoFallbackEntries: List<LoadedEntry>? = null

    init {
        syncToKNodeRegistry()
    }

    fun syncToKNodeRegistry(
        projectRootDir: File? = null,
        additionalClasspathDirs: Collection<File> = emptyList()
    ) {
        for (contributor in allContributors(projectRootDir, additionalClasspathDirs)) {
            KNodeExtensionContributorRegistry.register(contributor)
        }
    }

    fun register(contributor: GenericUiExtensionContributor) {
        if (customContributors.none {
                it.extensionModulePath == contributor.extensionModulePath &&
                    it::class.java == contributor::class.java
            }
        ) {
            customContributors.add(contributor)
        }
        KNodeExtensionContributorRegistry.register(contributor)
    }

    fun unregister(contributor: GenericUiExtensionContributor) {
        customContributors.remove(contributor)
        KNodeExtensionContributorRegistry.unregister(contributor.id)
    }

    fun clearCustomContributors() {
        for (contributor in customContributors) {
            KNodeExtensionContributorRegistry.unregister(contributor.id)
        }
        customContributors.clear()
    }

    fun allDescriptors(
        projectRootDir: File? = null,
        additionalClasspathDirs: Collection<File> = emptyList()
    ): List<GenericUiExtensionDescriptor> =
        resolveCatalog(projectRootDir, additionalClasspathDirs).descriptorsByModulePath.values.toList()

    fun descriptorFor(
        modulePath: String,
        projectRootDir: File? = null,
        additionalClasspathDirs: Collection<File> = emptyList()
    ): GenericUiExtensionDescriptor? {
        val key = modulePath.trim()
        if (key.isEmpty()) return null
        return resolveCatalog(projectRootDir, additionalClasspathDirs).descriptorsByModulePath[key]
    }

    fun allContributors(
        projectRootDir: File? = null,
        additionalClasspathDirs: Collection<File> = emptyList()
    ): List<GenericUiExtensionContributor> =
        resolveCatalog(projectRootDir, additionalClasspathDirs).contributors

    private data class ResolvedCatalog(
        val descriptorsByModulePath: Map<String, GenericUiExtensionDescriptor>,
        val contributors: List<GenericUiExtensionContributor>
    )

    private fun resolveCatalog(
        projectRootDir: File?,
        additionalClasspathDirs: Collection<File>
    ): ResolvedCatalog {
        val classLoader = GenericUiExtensionContributorRegistry::class.java.classLoader
        val descriptors = linkedMapOf<String, GenericUiExtensionDescriptor>()
        val primaryContributors = linkedMapOf<String, GenericUiExtensionContributor>()

        fun addPrimaryEntry(entry: LoadedEntry, overwriteExisting: Boolean) {
            val path = entry.contributor.extensionModulePath.trim()
            if (path.isEmpty()) return
            if (entry.descriptor != null && (overwriteExisting || path !in descriptors)) {
                descriptors[path] = entry.descriptor
            }
            val existing = primaryContributors[path]
            if (existing == null || overwriteExisting ||
                (existing is JsonGenericUiExtensionContributor && entry.contributor !is JsonGenericUiExtensionContributor)
            ) {
                primaryContributors[path] = entry.contributor
            }
        }

        val classpathEntries = cachedClasspathEntries ?: loadClasspathEntries(classLoader).also {
            cachedClasspathEntries = it
        }
        classpathEntries.forEach { addPrimaryEntry(it, overwriteExisting = false) }

        val repoFallbackEntries = cachedRepoFallbackEntries ?: loadRepoFallbackEntries(classLoader).also {
            cachedRepoFallbackEntries = it
        }
        repoFallbackEntries.forEach { addPrimaryEntry(it, overwriteExisting = false) }

        if (projectRootDir != null) {
            val extJsonDir = File(projectRootDir, "META-INF/genericui/extensions")
            if (extJsonDir.isDirectory) {
                loadJsonEntriesFromDirectory(extJsonDir, classLoader).forEach {
                    addPrimaryEntry(it, overwriteExisting = true)
                }
            }
            val srcResExtDir = File(projectRootDir, "src/commonMain/resources/META-INF/genericui/extensions")
            if (srcResExtDir.isDirectory) {
                loadJsonEntriesFromDirectory(srcResExtDir, classLoader).forEach {
                    addPrimaryEntry(it, overwriteExisting = true)
                }
            }
            val projectExtRoot = File(projectRootDir, "extensions")
            if (projectExtRoot.isDirectory) {
                scanRepoExtensionsTree(projectExtRoot, classLoader).forEach {
                    addPrimaryEntry(it, overwriteExisting = true)
                }
            }
        }
        for (dir in additionalClasspathDirs) {
            val sub = File(dir, "META-INF/genericui/extensions")
            if (sub.isDirectory) {
                loadJsonEntriesFromDirectory(sub, classLoader).forEach {
                    addPrimaryEntry(it, overwriteExisting = true)
                }
            } else if (dir.isDirectory && dir.name == "extensions") {
                loadJsonEntriesFromDirectory(dir, classLoader).forEach {
                    addPrimaryEntry(it, overwriteExisting = true)
                }
            }
        }

        val merged = linkedMapOf<String, GenericUiExtensionContributor>()
        for ((modulePath, contributor) in primaryContributors) {
            merged["$modulePath#${contributor::class.java.name}"] = contributor
        }
        for (custom in customContributors) {
            val key = "${custom.extensionModulePath.trim()}#${custom::class.java.name}"
            merged[key] = custom
        }
        return ResolvedCatalog(
            descriptorsByModulePath = descriptors,
            contributors = merged.values.toList()
        )
    }

    fun activeContributors(
        enabledExtensionModulePaths: Set<String>,
        projectRootDir: File? = null,
        additionalClasspathDirs: Collection<File> = emptyList()
    ): List<GenericUiExtensionContributor> {
        if (enabledExtensionModulePaths.isEmpty()) return emptyList()
        val normalized = enabledExtensionModulePaths.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        return allContributors(projectRootDir, additionalClasspathDirs)
            .filter { it.extensionModulePath.trim() in normalized }
    }

    fun allAnnotationScanSpecs(
        enabledExtensionModulePaths: Set<String>,
        projectRootDir: File? = null
    ): List<ExtensionAnnotationScanSpec> =
        activeContributors(enabledExtensionModulePaths, projectRootDir)
            .flatMap { it.annotationScanSpecs }

    fun allBinaryCodecScanSpecs(
        enabledExtensionModulePaths: Set<String>,
        projectRootDir: File? = null,
        additionalClasspathDirs: Collection<File> = emptyList()
    ): List<ExtensionAnnotationScanSpec> =
        activeContributors(enabledExtensionModulePaths, projectRootDir, additionalClasspathDirs)
            .flatMap { it.binaryCodecScanSpecs }

    fun collectProviderInstallerCalls(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<String> =
        activeContributors(context.enabledExtensionModulePaths + context.customExtensionModulePaths, context.projectRootDir)
            .flatMap { it.providerInstallerCalls(backendScope, context) }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    fun collectAndroidContributions(
        context: ExtensionBuildContext,
        fragment: com.nexustools.genericui.plugin.GenericUiDiscoveredFragment?
    ): List<AndroidExtensionContribution> =
        activeContributors(context.enabledExtensionModulePaths + context.customExtensionModulePaths, context.projectRootDir)
            .mapNotNull { it.contributeAndroid(context, fragment) }

    fun collectDesktopContributions(context: ExtensionBuildContext): List<DesktopExtensionContribution> =
        activeContributors(context.enabledExtensionModulePaths + context.customExtensionModulePaths, context.projectRootDir)
            .mapNotNull { it.contributeDesktop(context) }

    fun collectAppleMobileContributions(context: ExtensionBuildContext): List<AppleMobileExtensionContribution> =
        activeContributors(context.enabledExtensionModulePaths + context.customExtensionModulePaths, context.projectRootDir)
            .mapNotNull { it.contributeAppleMobile(context) }

    fun collectWebServiceWorkerContributions(context: ExtensionBuildContext): List<WebServiceWorkerContribution> =
        activeContributors(context.enabledExtensionModulePaths + context.customExtensionModulePaths, context.projectRootDir)
            .mapNotNull { it.contributeWebServiceWorker(context) }

    fun collectThemeScssContributions(context: ExtensionBuildContext): List<Pair<String, String>> =
        activeContributors(context.enabledExtensionModulePaths + context.customExtensionModulePaths, context.projectRootDir)
            .mapNotNull { contributor ->
                val raw = contributor.contributeThemeScss(context)?.trim()?.takeIf { it.isNotEmpty() }
                    ?: return@mapNotNull null
                contributor.extensionModulePath to raw
            }

    fun validateActiveContributors(
        context: ExtensionBuildContext,
        symbols: List<GenericUiDiscoveredSymbol> = context.discoveredSymbols
    ) {
        for (contributor in activeContributors(context.enabledExtensionModulePaths + context.customExtensionModulePaths, context.projectRootDir)) {
            contributor.validate(context, symbols)
        }
    }

    fun collectNativeBundleSpecs(context: ExtensionBuildContext): List<ExtensionNativeBundleSpec> =
        activeContributors(
            context.enabledExtensionModulePaths + context.customExtensionModulePaths,
            context.projectRootDir
        ).flatMap { it.contributeNativeBundles(context) }

    fun collectMavenDependencies(context: ExtensionBuildContext): List<ExtensionMavenDependencySpec> =
        activeContributors(
            context.enabledExtensionModulePaths + context.customExtensionModulePaths,
            context.projectRootDir
        ).flatMap { it.contributeMavenDependencies(context) }

    fun collectCodegenContributions(context: ExtensionBuildContext): List<ExtensionCodegenContribution> =
        activeContributors(
            context.enabledExtensionModulePaths + context.customExtensionModulePaths,
            context.projectRootDir
        ).flatMap { it.contributeCodegen(context) }

    fun collectMainLaunchHooks(
        backendScope: GenericUiVariantScope,
        context: ExtensionBuildContext
    ): List<ExtensionMainLaunchHook> =
        activeContributors(
            context.enabledExtensionModulePaths + context.customExtensionModulePaths,
            context.projectRootDir
        ).flatMap { it.contributeMainLaunchHooks(backendScope, context) }

    fun collectAppDelegateBridgeMethods(
        context: ExtensionBuildContext
    ): List<ExtensionAppDelegateBridgeMethod> =
        activeContributors(
            context.enabledExtensionModulePaths + context.customExtensionModulePaths,
            context.projectRootDir
        ).flatMap { it.contributeAppDelegateBridgeMethods(context) }
            .distinctBy { "${it.kotlinBridgeMethodName}:${it.kotlinParameters}" }

    fun collectIncludedBuildJvmDependencies(
        enabledExtensionModulePaths: Set<String>,
        projectRootDir: File? = null
    ): List<ExtensionIncludedBuildJvmDependency> =
        activeContributors(enabledExtensionModulePaths, projectRootDir)
            .flatMap { it.includedBuildJvmDependencies }
            .distinctBy { "${it.buildName}:${it.mavenGroup}:${it.modulePaths.joinToString(",")}" }

    fun collectRequiredSwingRuntimeClasses(
        enabledExtensionModulePaths: Set<String>,
        projectRootDir: File? = null
    ): List<String> =
        activeContributors(enabledExtensionModulePaths, projectRootDir)
            .flatMap { it.requiredSwingRuntimeClasses + it.includedBuildJvmDependencies.flatMap { dep -> dep.requiredClasses } }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    fun collectSecondaryExecutableNames(
        enabledExtensionModulePaths: Set<String>,
        projectRootDir: File? = null
    ): Set<String> =
        activeContributors(enabledExtensionModulePaths, projectRootDir)
            .flatMap { it.secondaryExecutableNames }
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()

    fun collectSecondaryExecutableSuffixes(
        enabledExtensionModulePaths: Set<String>,
        projectRootDir: File? = null
    ): Set<String> =
        activeContributors(enabledExtensionModulePaths, projectRootDir)
            .flatMap { it.secondaryExecutableSuffixes }
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()

    fun collectTrayIconOptionKeys(
        enabledExtensionModulePaths: Set<String>,
        projectRootDir: File? = null
    ): List<String> =
        activeContributors(enabledExtensionModulePaths, projectRootDir)
            .flatMap { it.trayIconOptionKeys }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    fun collectMacosTrayIconOptionKeys(
        enabledExtensionModulePaths: Set<String>,
        projectRootDir: File? = null
    ): List<String> =
        activeContributors(enabledExtensionModulePaths, projectRootDir)
            .flatMap { it.macosTrayIconOptionKeys }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    fun collectMacosLocalNetworkDescOptionKeys(
        enabledExtensionModulePaths: Set<String>,
        projectRootDir: File? = null
    ): List<String> =
        activeContributors(enabledExtensionModulePaths, projectRootDir)
            .flatMap { it.macosLocalNetworkDescOptionKeys }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    fun collectMacosBonjourServicesOptionKeys(
        enabledExtensionModulePaths: Set<String>,
        projectRootDir: File? = null
    ): List<String> =
        activeContributors(enabledExtensionModulePaths, projectRootDir)
            .flatMap { it.macosBonjourServicesOptionKeys }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    fun companionModulesFor(
        triggerModulePath: String,
        targetScope: GenericUiVariantScope,
        projectRootDir: File? = null
    ): Map<String, String> {
        val trigger = triggerModulePath.trim()
        if (trigger.isEmpty()) return emptyMap()
        val catalog = resolveCatalog(projectRootDir, emptyList())
        val result = linkedMapOf<String, String>()
        for (contributor in catalog.contributors) {
            val ownerPath = contributor.extensionModulePath.trim()
            val ownerDesc = catalog.descriptorsByModulePath[ownerPath]
            if (ownerDesc != null && !ownerDesc.matchesTargetScope(targetScope)) continue
            val companionPath = contributor.companionModules[trigger]?.trim()?.takeIf { it.isNotEmpty() } ?: continue
            val companionDesc = catalog.descriptorsByModulePath[companionPath]
            if (companionDesc != null && !companionDesc.matchesTargetScope(targetScope)) continue
            result[ownerPath] = companionPath
        }
        return result
    }

    private fun loadClasspathEntries(classLoader: ClassLoader?): List<LoadedEntry> {
        val result = mutableListOf<LoadedEntry>()
        val loader = ServiceLoader.load(GenericUiExtensionContributor::class.java, classLoader)
        for (item in loader) {
            result.add(LoadedEntry(descriptor = null, contributor = item))
        }
        val urls = classLoader?.getResources("META-INF/genericui/extensions")
        while (urls != null && urls.hasMoreElements()) {
            val url = urls.nextElement()
            when (url.protocol) {
                "file" -> {
                    val dir = File(URLDecoder.decode(url.path, "UTF-8"))
                    if (dir.isDirectory) {
                        result.addAll(loadJsonEntriesFromDirectory(dir, classLoader))
                    }
                }
                "jar" -> {
                    val rawPath = url.path.substringAfter("file:").substringBefore("!")
                    val jarFile = File(URLDecoder.decode(rawPath, "UTF-8"))
                    if (jarFile.isFile) {
                        JarFile(jarFile).use { jar ->
                            val entries = jar.entries()
                            while (entries.hasMoreElements()) {
                                val e = entries.nextElement()
                                if (!e.isDirectory &&
                                    e.name.startsWith("META-INF/genericui/extensions/") &&
                                    e.name.endsWith(".json", ignoreCase = true)
                                ) {
                                    val json = jar.getInputStream(e).bufferedReader(Charsets.UTF_8).readText()
                                    parseJsonEntry(json, classLoader, "${jarFile.name}!/${e.name}")?.let { result.add(it) }
                                }
                            }
                        }
                    }
                }
            }
        }
        return result
    }

    private fun loadRepoFallbackEntries(classLoader: ClassLoader?): List<LoadedEntry> {
        val roots = linkedSetOf<File>()
        val candidates = mutableListOf<File>()
        System.getProperty("user.dir")?.takeIf { it.isNotBlank() }?.let { candidates.add(File(it)) }
        val codeLocation = GenericUiExtensionContributorRegistry::class.java.protectionDomain?.codeSource?.location
        if (codeLocation != null && codeLocation.protocol == "file") {
            candidates.add(File(URLDecoder.decode(codeLocation.path, "UTF-8")))
        }
        for (start in candidates) {
            var cur: File? = if (start.isDirectory) start else start.parentFile
            repeat(6) {
                if (cur != null) {
                    if (File(cur, "settings.gradle.kts").isFile &&
                        File(cur, "extensions").isDirectory &&
                        File(cur, "gradle-plugin").isDirectory
                    ) {
                        roots.add(cur.canonicalFile)
                    }
                    cur = cur?.parentFile
                }
            }
        }
        val result = mutableListOf<LoadedEntry>()
        for (repoRoot in roots) {
            val gpRes = File(repoRoot, "gradle-plugin/src/main/resources/META-INF/genericui/extensions")
            if (gpRes.isDirectory) {
                result.addAll(loadJsonEntriesFromDirectory(gpRes, classLoader))
            }
            val extsRoot = File(repoRoot, "extensions")
            if (extsRoot.isDirectory) {
                result.addAll(scanRepoExtensionsTree(extsRoot, classLoader))
            }
        }
        return result
    }

    private fun scanRepoExtensionsTree(extensionsRoot: File, classLoader: ClassLoader?): List<LoadedEntry> {
        val result = mutableListOf<LoadedEntry>()
        val files = extensionsRoot.walkTopDown()
            .maxDepth(10)
            .onEnter { dir -> dir.name != "build" && dir.name != ".gradle" }
            .filter { file ->
                file.isFile &&
                    file.extension.equals("json", ignoreCase = true) &&
                    file.parentFile?.name == "extensions" &&
                    file.parentFile?.parentFile?.name == "genericui" &&
                    file.parentFile?.parentFile?.parentFile?.name == "META-INF" &&
                    file.path.replace('\\', '/').contains("/src/commonMain/resources/META-INF/genericui/extensions/")
            }
            .sortedBy { it.path }
            .toList()
        for (file in files) {
            parseJsonEntry(file.readText(Charsets.UTF_8), classLoader, file.absolutePath)?.let { result.add(it) }
        }
        return result
    }

    private fun loadJsonEntriesFromDirectory(dir: File, classLoader: ClassLoader?): List<LoadedEntry> =
        dir.listFiles()
            ?.filter { it.isFile && it.extension.equals("json", ignoreCase = true) }
            ?.sortedBy { it.name }
            ?.mapNotNull { file ->
                parseJsonEntry(file.readText(Charsets.UTF_8), classLoader, file.absolutePath)
            }
            .orEmpty()

    internal fun parseJsonContributor(jsonText: String): GenericUiExtensionContributor? =
        parseJsonEntry(jsonText, GenericUiExtensionContributorRegistry::class.java.classLoader, "inline descriptor JSON")?.contributor

    private fun parseJsonEntry(
        jsonText: String,
        classLoader: ClassLoader?,
        sourceLabel: String
    ): LoadedEntry? {
        val descriptor = GenericUiExtensionDescriptor.parse(jsonText, sourceLabel) ?: return null
        val customClassName = descriptor.contributorClass
        val contributor: GenericUiExtensionContributor = if (customClassName != null) {
            instantiateContributorClass(customClassName, classLoader, sourceLabel)
        } else {
            JsonGenericUiExtensionContributor(descriptor)
        }
        return LoadedEntry(descriptor = descriptor, contributor = contributor)
    }

    private fun instantiateContributorClass(
        className: String,
        classLoader: ClassLoader?,
        sourceLabel: String
    ): GenericUiExtensionContributor {
        val clazz = try {
            Class.forName(className, true, classLoader)
        } catch (e: ClassNotFoundException) {
            throw IllegalStateException("Extension descriptor '$sourceLabel' references missing contributorClass '$className'.", e)
        }
        val instanceField = clazz.fields.firstOrNull { it.name == "INSTANCE" && GenericUiExtensionContributor::class.java.isAssignableFrom(it.type) }
        val resolved = if (instanceField != null) {
            instanceField.get(null)
        } else {
            val ctor = clazz.getDeclaredConstructor()
            ctor.isAccessible = true
            ctor.newInstance()
        }
        return resolved as? GenericUiExtensionContributor
            ?: throw IllegalStateException("contributorClass '$className' from '$sourceLabel' does not implement GenericUiExtensionContributor.")
    }
}
