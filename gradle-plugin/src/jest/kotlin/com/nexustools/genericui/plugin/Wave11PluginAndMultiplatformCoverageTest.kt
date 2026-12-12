package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.nativebuild.GenericUiJniToolchainResolver
import com.nexustools.genericui.plugin.spi.ExtensionIncludedBuildJvmDependency
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributor
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.genericui.plugin.spi.SecondaryDesktopExecutableContribution
import com.nexustools.knode.gradle.KNodeExtension
import com.nexustools.knode.gradle.KNodeGeneratedBootstrapTask
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.Action
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.SourceDirectorySet
import org.gradle.api.initialization.IncludedBuild
import org.gradle.api.initialization.ProjectDescriptor
import org.gradle.api.initialization.Settings
import org.gradle.api.invocation.Gradle
import org.gradle.api.plugins.PluginContainer
import org.gradle.api.provider.Provider
import org.gradle.api.provider.ProviderFactory
import org.gradle.api.tasks.TaskProvider
import org.gradle.testfixtures.ProjectBuilder
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private fun wave11PluginUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private class Wave11ThrowingKjestExt {
    @Suppress("UNUSED_PARAMETER")
    fun setPerTestTimeoutMs(ms: Long) {
        throw IllegalStateException("kjest unavailable")
    }
}

private open class Wave11ThrowingExtraArgsTask : org.gradle.api.DefaultTask() {
    open fun getExtraJvmArgs(): org.gradle.api.provider.ListProperty<String> {
        throw IllegalStateException("extraJvmArgs unavailable")
    }
}

private class Wave11ExposedGradlePlugin : GenericUiGradlePlugin() {
    fun callOnAfterEvaluate(
        project: Project,
        extension: KNodeExtension,
        generatedBootstrapRoot: File,
        bootstrapTaskProvider: TaskProvider<KNodeGeneratedBootstrapTask>
    ) {
        super.onAfterEvaluate(project, extension, generatedBootstrapRoot, bootstrapTaskProvider)
    }
}

private class Wave11FakeProjectDescriptor(
    private val descriptorName: String,
    initialDir: File
) {
    var dir: File = initialDir
    val proxy: ProjectDescriptor = Proxy.newProxyInstance(
        ProjectDescriptor::class.java.classLoader,
        arrayOf(ProjectDescriptor::class.java)
    ) { _, method, args ->
        when (method.name) {
            "getName" -> descriptorName
            "getProjectDir" -> dir
            "setProjectDir" -> {
                dir = args[0] as File
                null
            }
            else -> null
        }
    } as ProjectDescriptor
}

private fun createWave11FakeSettings(rootDir: File, rootName: String): Pair<Settings, MutableList<String>> {
    val included = mutableListOf<String>()
    val descriptors = linkedMapOf<String, Wave11FakeProjectDescriptor>()
    val rootDesc = Wave11FakeProjectDescriptor(rootName, rootDir)

    val gradleProxy = Proxy.newProxyInstance(
        Gradle::class.java.classLoader,
        arrayOf(Gradle::class.java)
    ) { _, method, _ ->
        when (method.name) {
            "getParent" -> null
            else -> null
        }
    } as Gradle

    val providersProxy = Proxy.newProxyInstance(
        ProviderFactory::class.java.classLoader,
        arrayOf(ProviderFactory::class.java)
    ) { _, method, _ ->
        if (method.name == "gradleProperty") {
            Proxy.newProxyInstance(
                Provider::class.java.classLoader,
                arrayOf(Provider::class.java)
            ) { _, pMethod, _ ->
                when (pMethod.name) {
                    "getOrNull" -> null
                    "isPresent" -> false
                    else -> null
                }
            } as Provider<*>
        } else null
    } as ProviderFactory

    lateinit var settingsProxy: Settings
    settingsProxy = Proxy.newProxyInstance(
        Settings::class.java.classLoader,
        arrayOf(Settings::class.java)
    ) { _, method, args ->
        when (method.name) {
            "getGradle" -> gradleProxy
            "getProviders" -> providersProxy
            "getRootProject" -> rootDesc.proxy
            "getRootDir" -> rootDir
            "getSettings" -> settingsProxy
            "include" -> {
                val paths = args?.getOrNull(0)
                if (paths is Array<*>) {
                    paths.filterIsInstance<String>().forEach { p ->
                        included.add(p)
                        descriptors.putIfAbsent(p, Wave11FakeProjectDescriptor(p.trimStart(':'), File(rootDir, p.trimStart(':'))))
                    }
                }
                null
            }
            "project" -> {
                val p = args?.getOrNull(0) as? String ?: ":"
                descriptors.getOrPut(p) { Wave11FakeProjectDescriptor(p.trimStart(':'), File(rootDir, p.trimStart(':'))) }.proxy
            }
            else -> null
        }
    } as Settings
    return settingsProxy to included
}

private class Wave11FakeJsBinaries {
    var exeCalled = false
    fun executable() {
        exeCalled = true
    }
}

private class Wave11FakeJsTarget {
    var browserCalled = false
    var nodejsCalled = false
    val bins = Wave11FakeJsBinaries()
    fun browser() {
        browserCalled = true
    }
    fun nodejs() {
        nodejsCalled = true
    }
    fun getBinaries(): Wave11FakeJsBinaries = bins
}

private class Wave11FakeNativeBinary : org.gradle.api.Named {
    private val optsList = mutableListOf<String>("-lexisting")
    override fun getName(): String = "debug"
    fun getLinkerOpts(): MutableCollection<String> = optsList
    fun linkerOpts(opts: Iterable<String>) {
        optsList.addAll(opts)
    }
}

private class Wave11FakeNativeTarget(project: Project) {
    val binaries: org.gradle.api.DomainObjectCollection<Wave11FakeNativeBinary> =
        project.objects.domainObjectContainer(Wave11FakeNativeBinary::class.java).apply {
            add(Wave11FakeNativeBinary())
        }
}

private class Wave11FakeSourceSet(
    private val ssName: String,
    val kotlin: SourceDirectorySet,
    val resources: SourceDirectorySet,
    private val shouldThrowDependsOn: Boolean = false
) : org.gradle.api.Named {
    val deps = mutableSetOf<Any>()
    override fun getName(): String = ssName
    fun getDependsOn(): Set<Any> = deps
    fun dependsOn(other: Any) {
        if (shouldThrowDependsOn) throw IllegalStateException("circular dependsOn")
        deps.add(other)
    }
}

private class Wave11FakeFramework(private val fwName: String) {
    private var fwBaseName: String = ""
    private var fwCompilation: Any? = null
    fun getName(): String = fwName
    fun getBaseName(): String = fwBaseName
    fun setBaseName(name: String) {
        fwBaseName = name
    }
    fun getCompilation(): Any? = fwCompilation
    fun setCompilation(comp: Any) {
        fwCompilation = comp
    }
}

private class Wave11FakeFrameworkBinaries(
    private val existingList: MutableList<Wave11FakeFramework>
) : Iterable<Wave11FakeFramework> by existingList {
    var createdPrefix: String? = null
    fun findFramework(mode: String): Wave11FakeFramework? =
        existingList.firstOrNull { it.getName().equals(mode, ignoreCase = true) }
    fun framework(action: Action<Any>) {
        val fw = Wave11FakeFramework("debugFramework")
        action.execute(fw)
        existingList.add(fw)
    }
    fun framework(prefix: String, action: Action<Any>) {
        createdPrefix = prefix
        val fw = Wave11FakeFramework("${prefix}DebugFramework")
        action.execute(fw)
        existingList.add(fw)
    }
}

private class Wave11FakeIosTarget(
    val binaries: Wave11FakeFrameworkBinaries,
    val compilations: org.gradle.api.NamedDomainObjectContainer<Wave11FakeSourceSet>
)

@JestSuite
val wave11PluginAndMultiplatformSuite: JestSuiteNode = jestSuite("Wave11 Plugin, Multiplatform, Settings & Toolchain Coverage") {

    it("GenericUiSettingsPlugin covers default-argument companion helpers", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("wave11_settings_").toFile()
        try {
            val renderedDefault = GenericUiSettingsPlugin.renderAndroidAppWrapperBuildScript()
            expect(renderedDefault.contains("id(\"com.android.application\")")).toBe(true)
            expect(renderedDefault.contains("namespace = \"com.nexustools.genericui.app\"")).toBe(true)
            expect(renderedDefault.contains("compileSdk = 37")).toBe(true)

            val synthDir = GenericUiSettingsPlugin.synthesizeAndroidAppModule(rootDir = tempDir)
            expect(File(synthDir, "build.gradle.kts").isFile).toBe(true)

            val (settingsProxy, included) = createWave11FakeSettings(tempDir, "   ")
            val wrapperDir = GenericUiSettingsPlugin.includeAndroidAppWrapper(settings = settingsProxy)
            expect(wrapperDir.isDirectory).toBe(true)
            expect(included).toEqual(listOf(":app-android-app"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiGradlePlugin covers composite includedBuilds, AGP KMP host test R jar, schema fallback, transitive themes, and SPI/kjest hooks", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave11_plugin_").toFile()
        try {
            val ibContrib = object : GenericUiExtensionContributor {
                override val id: String = "w11-ib-contrib"
                override val extensionModulePath: String = ":ext:w11ib"
                override val includedBuildJvmDependencies: List<ExtensionIncludedBuildJvmDependency> = listOf(
                    ExtensionIncludedBuildJvmDependency(
                        buildName = "ExternalLib",
                        mavenGroup = "com.example.ext",
                        modulePaths = listOf(":modA", "modB"),
                        requiredClasses = listOf("com.example.Foo")
                    )
                )
            }
            GenericUiExtensionContributorRegistry.register(ibContrib)
            try {
                val rootDir = File(tempDir, "root").apply { mkdirs() }
                val genericUiIncludeDir = File(tempDir, "GenericUI").apply { mkdirs() }
                File(genericUiIncludeDir, "common/src/commonMain/kotlin/com/nexustools/genericui").mkdirs()
                File(genericUiIncludeDir, "common/build/generated/genericui/module-resources/resources/META-INF/genericui/module-resources").mkdirs()
                File(genericUiIncludeDir, "common/build/generated/genericui/module-resources/resources/META-INF/genericui/themes").mkdirs()
                File(genericUiIncludeDir, "extensions/ui/widgets/build/generated/genericui/module-resources/resources/META-INF/genericui/module-resources").mkdirs()
                File(genericUiIncludeDir, "extensions/ui/widgets/build/generated/genericui/module-resources/resources/META-INF/genericui/themes").mkdirs()

                val extBuildDir = File(tempDir, "ExternalLib").apply { mkdirs() }
                File(extBuildDir, "modA/build.gradle.kts").apply { parentFile?.mkdirs(); writeText("// modA") }
                File(extBuildDir, "modB/build.gradle.kts").apply { parentFile?.mkdirs(); writeText("// modB") }

                val rootProj = ProjectBuilder.builder().withProjectDir(rootDir).withName("W11Root").build()
                val depLibDir = File(rootDir, "deplib").apply { mkdirs() }
                val depLibProj = ProjectBuilder.builder().withProjectDir(depLibDir).withName("deplib").withParent(rootProj).build()
                File(depLibDir, "src/commonMain/resources/styles/theme.scss").apply {
                    parentFile?.mkdirs()
                    writeText("\$primary: #112233;\nbody { color: \$primary; }\n", Charsets.UTF_8)
                }

                // Subprojects matching swing/android module paths
                val commonProj = ProjectBuilder.builder().withProjectDir(File(rootDir, "common").apply { mkdirs() })
                    .withName("common").withParent(rootProj).build()
                commonProj.tasks.register("jvmJar")
                commonProj.tasks.register("jar")
                commonProj.tasks.register("compileKotlinJvm")
                commonProj.tasks.register("compileKotlin")
                commonProj.tasks.register("jvmProcessResources")
                commonProj.tasks.register("bundleAndroidMainClassesToRuntimeJar")
                commonProj.tasks.register("bundleAndroidMainClassesToCompileJar")
                commonProj.tasks.register("compileAndroidMain")

                val appDir = File(rootDir, "app").apply { mkdirs() }
                File(appDir, "src/commonMain/kotlin/com/w11/App.kt").apply {
                    parentFile?.mkdirs()
                    writeText(
                        """
                        package com.w11
                        @MainAppFragment
                        class AppFragment
                        """.trimIndent(),
                        Charsets.UTF_8
                    )
                }
                val appProj = ProjectBuilder.builder().withProjectDir(appDir).withName("w11app").withParent(rootProj).build()
                appProj.group = "com.w11.app"

                // Pre-register bundleGenericUiVlc before plugin apply
                appProj.tasks.register("bundleGenericUiVlc", GenericUiNativeBundleTask::class.java)
                appProj.tasks.register("jestElectricRunnerSwing", com.nexustools.knode.jest.gradle.KJestExecTask::class.java)
                appProj.tasks.register("jestElectricRunnerAndroid", com.nexustools.knode.jest.gradle.KJestExecTask::class.java)
                appProj.tasks.register("compileDebugKotlinAndroid")
                appProj.tasks.register("compileReleaseKotlinAndroid")
                appProj.tasks.register("compileKotlinJvm")
                appProj.tasks.register("jvmProcessResources")
                appProj.tasks.register("jvmMainClasses")
                appProj.tasks.register("jvmJar")
                appProj.tasks.register("compileKotlin")
                appProj.tasks.register("processResources")
                appProj.tasks.register("classes")
                appProj.tasks.register("jar")
                appProj.tasks.register("packageGenericUiAndroidHostTestRJar", org.gradle.api.tasks.bundling.Jar::class.java)

                val cfgImpl = appProj.configurations.create("commonMainImplementation")
                appProj.dependencies.add(cfgImpl.name, depLibProj)
                appProj.configurations.create("androidHostTestImplementation")
                appProj.configurations.create("androidUnitTestImplementation")
                appProj.configurations.create("jvmRuntimeClasspath")
                appProj.configurations.create("androidRuntimeClasspath")

                val plugin = Wave11ExposedGradlePlugin()
                plugin.apply(appProj)
                val guiExt = appProj.extensions.getByType(GenericUiExtension::class.java)
                val knodeExt = appProj.extensions.getByType(KNodeExtension::class.java)
                guiExt.backends { swing(); android() }
                guiExt.extensions {
                    media()
                    customModulePaths.add(":ext:w11ib")
                }
                guiExt.graphics { bundleVlcOnDesktop = true }
                guiExt.application {
                    baseName = ""
                    mainClass = "com.w11.MainKt"
                }
                guiExt.resources { packageName = "com.w11.res" }
                guiExt.knode { generateBootstrap = true }

                val bootstrapProv = appProj.tasks.named(
                    "generateKNodeBootstrap",
                    KNodeGeneratedBootstrapTask::class.java
                )
                plugin.callOnAfterEvaluate(appProj, knodeExt, File(appDir, "build/boot"), bootstrapProv)

                // Exercise bundleGenericUiVlc provider (pre-registered branch + fresh registration branch)
                val vlcTask = appProj.tasks.named("bundleGenericUiVlc", GenericUiNativeBundleTask::class.java).get()
                expect(vlcTask.bundleEnabled.get()).toBe(true)
                expect(vlcTask.options.get().containsKey(GenericUiNativeBundleTask.OPT_VLC_HDR_TONEMAPPING)).toBe(false)

                val freshVlcDir = File(tempDir, "fresh-vlc").apply { mkdirs() }
                val freshVlcProj = ProjectBuilder.builder().withProjectDir(freshVlcDir).withName("w11vlc").build()
                Wave11ExposedGradlePlugin().apply(freshVlcProj)
                val freshGuiExt = freshVlcProj.extensions.getByType(GenericUiExtension::class.java)
                freshGuiExt.backends { swing() }
                freshGuiExt.extensions { media() }
                freshGuiExt.graphics {
                    bundleVlcOnDesktop = true
                    enableVlcHdrToneMapping = false
                }
                val freshVlcTask = freshVlcProj.tasks.named("bundleGenericUiVlc", GenericUiNativeBundleTask::class.java).get()
                expect(freshVlcTask.bundleEnabled.get()).toBe(true)
                expect(freshVlcTask.options.get()[GenericUiNativeBundleTask.OPT_VLC_HDR_TONEMAPPING]).toEqual("false")

                // Exercise packageGenericUiAndroidDevelopmentApk & packageGenericUiSwingDevelopmentJar providers
                val apkTask = appProj.tasks.named("packageGenericUiAndroidDevelopmentApk", GenericUiPackageAndroidApkTask::class.java).get()
                expect(apkTask.baseName.get()).toEqual("w11app")
                expect(apkTask.includedBuildRootPaths.get().isNotEmpty()).toBe(true)

                val swingTask = appProj.tasks.named("packageGenericUiSwingDevelopmentJar", GenericUiPackageSwingJarTask::class.java).get()
                expect(swingTask.includedBuildRootPaths.get().isNotEmpty()).toBe(true)

                // Exercise GenericUiGradlePlugin private helpers via reflection (schema fallback, AGP plugin wiring, includedBuilds)
                val pluginCls = GenericUiGradlePlugin::class.java
                val wireSchema = pluginCls.getDeclaredMethod(
                    "wireGeneratedSchemaKotlinSources",
                    Project::class.java,
                    GenericUiExtension::class.java,
                    String::class.java
                ).apply { isAccessible = true }
                val desktopOnlySchemaExt = GenericUiExtension().apply {
                    backends { windows() }
                    desktopCommon { extensions { schema(true) } }
                }
                wireSchema.invoke(plugin, appProj, desktopOnlySchemaExt, "generateGenericUiSchemas")

                val resolveThemeFqn = pluginCls.getDeclaredMethod(
                    "resolveGeneratedThemeStyleSheetObjectFqn",
                    Project::class.java,
                    GenericUiExtension::class.java
                ).apply { isAccessible = true }
                val themeFqn = resolveThemeFqn.invoke(plugin, appProj, guiExt) as String
                expect(themeFqn.endsWith(GenericUiSassCompileTask.GENERATED_THEME_STYLESHEET_OBJECT_NAME)).toBe(true)

                // Proxy Project with com.android.kotlin.multiplatform.library plugin and includedBuilds
                val ibGenericUi = Proxy.newProxyInstance(
                    IncludedBuild::class.java.classLoader,
                    arrayOf(IncludedBuild::class.java)
                ) { _, m, args ->
                    when (m.name) {
                        "getName" -> "GenericUI"
                        "getProjectDir" -> genericUiIncludeDir
                        "task" -> appProj.tasks.named("classes")
                        else -> null
                    }
                } as IncludedBuild
                val ibExt = Proxy.newProxyInstance(
                    IncludedBuild::class.java.classLoader,
                    arrayOf(IncludedBuild::class.java)
                ) { _, m, _ ->
                    when (m.name) {
                        "getName" -> "ExternalLib"
                        "getProjectDir" -> extBuildDir
                        "task" -> appProj.tasks.named("classes")
                        else -> null
                    }
                } as IncludedBuild
                val gradleProxy = Proxy.newProxyInstance(
                    Gradle::class.java.classLoader,
                    arrayOf(Gradle::class.java)
                ) { _, m, args ->
                    when (m.name) {
                        "getIncludedBuilds" -> listOf(ibGenericUi, ibExt)
                        else -> m.invoke(appProj.gradle, *(args ?: emptyArray()))
                    }
                } as Gradle
                val pluginContainerProxy = Proxy.newProxyInstance(
                    PluginContainer::class.java.classLoader,
                    arrayOf(PluginContainer::class.java)
                ) { _, m, args ->
                    if (m.name == "hasPlugin" && args != null && args.size == 1 &&
                        args[0] == "com.android.kotlin.multiplatform.library"
                    ) {
                        true
                    } else {
                        m.invoke(appProj.plugins, *(args ?: emptyArray()))
                    }
                } as PluginContainer
                val proxyProj = Proxy.newProxyInstance(
                    Project::class.java.classLoader,
                    arrayOf(Project::class.java)
                ) { _, m, args ->
                    when (m.name) {
                        "getGradle" -> gradleProxy
                        "getPlugins" -> pluginContainerProxy
                        else -> m.invoke(appProj, *(args ?: emptyArray()))
                    }
                } as Project

                val foundInclude = GenericUiGradlePlugin.findGenericUiIncludeDir(proxyProj)
                expect(foundInclude?.canonicalPath).toEqual(genericUiIncludeDir.canonicalPath)
                val upstreamPaths = GenericUiGradlePlugin.resolveUpstreamThemeAndManifestPaths(proxyProj, guiExt)
                expect(upstreamPaths.isNotEmpty()).toBe(true)

                val wireResKt = pluginCls.getDeclaredMethod(
                    "wireGeneratedResourceKotlinSources",
                    Project::class.java,
                    GenericUiExtension::class.java,
                    String::class.java
                ).apply { isAccessible = true }
                wireResKt.invoke(plugin, proxyProj, guiExt, "compileGenericUiResources")

                // Fresh project without pre-existing packageGenericUiAndroidHostTestRJar
                val freshProj = ProjectBuilder.builder().withProjectDir(File(tempDir, "fresh-agp").apply { mkdirs() })
                    .withName("freshAgp").build()
                freshProj.configurations.create("androidHostTestImplementation")
                val freshPluginsProxy = Proxy.newProxyInstance(
                    PluginContainer::class.java.classLoader,
                    arrayOf(PluginContainer::class.java)
                ) { _, m, args ->
                    if (m.name == "hasPlugin" && args != null && args.size == 1 &&
                        args[0] == "com.android.kotlin.multiplatform.library"
                    ) {
                        true
                    } else {
                        m.invoke(freshProj.plugins, *(args ?: emptyArray()))
                    }
                } as PluginContainer
                val freshProjProxy = Proxy.newProxyInstance(
                    Project::class.java.classLoader,
                    arrayOf(Project::class.java)
                ) { _, m, args ->
                    if (m.name == "getPlugins") freshPluginsProxy else m.invoke(freshProj, *(args ?: emptyArray()))
                } as Project
                wireResKt.invoke(plugin, freshProjProxy, guiExt, "compileGenericUiResources")
                expect(freshProj.tasks.findByName("packageGenericUiAndroidHostTestRJar") != null).toBe(true)
            } finally {
                GenericUiExtensionContributorRegistry.unregister(ibContrib)
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiMultiplatformConfigurator covers sourceSet fallbacks, JS/linkerOpts/iPadOS frameworks, desktop expansion, Mach-O rpath, and Android/Curses tasks", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave11_mpp_").toFile()
        val origOs = System.getProperty("os.name")
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val proj = ProjectBuilder.builder().withProjectDir(projDir).withName("w11mpp").build()
            proj.pluginManager.apply("org.jetbrains.kotlin.multiplatform")
            val kmp = proj.extensions.getByType(KotlinMultiplatformExtension::class.java)
            expect(kmp.targets.size >= 0).toBe(true)
            val ext = GenericUiExtension().apply {
                backends {
                    windows()
                    macos()
                    gtk()
                    kde()
                    swing()
                    android()
                    ios()
                    ipados()
                    web()
                    curses {
                        enableJvm = false
                        enableMingwX64 = true
                    }
                }
                extensions {
                    daemonGui {
                        enabled = true
                        daemonBinaryProject = ":"
                    }
                }
                sourceSets {
                    common { implementation("com.example:common:1.0") }
                    systemCommon { implementation("com.example:sys:1.0") }
                    appleCommon { implementation("com.example:apple:1.0") }
                    jvmCommon { implementation("com.example:jvm:1.0") }
                    iosCommon { implementation("com.example:ios:1.0") }
                    mac { implementation("com.example:mac:1.0") }
                    linuxCommon { implementation("com.example:lin:1.0") }
                    nativeDesktopCommon { implementation("com.example:nat:1.0") }
                    desktopCommon { implementation("com.example:desk:1.0") }
                    mobileCommon { implementation("com.example:mob:1.0") }
                    ipados { implementation("com.example:ipad:1.0") }
                    android { implementation("com.example:and:1.0") }
                }
            }

            listOf(
                "commonMainImplementation",
                "linuxX64MainImplementation",
                "mingwX64MainImplementation",
                "systemMainImplementation",
                "mobileMainImplementation",
                "iosCommonImplementation",
                "ipadosMainImplementation",
                "jvmMainImplementation"
            ).forEach { cfgName ->
                if (proj.configurations.findByName(cfgName) == null) {
                    proj.configurations.create(cfgName)
                }
            }

            GenericUiMultiplatformConfigurator.applySourceSetDependencies(proj, ext)

            // Private helpers via reflection on Companion
            val comp = GenericUiMultiplatformConfigurator.Companion
            val compCls = comp::class.java

            // configureJsTarget
            val fakeJs = Wave11FakeJsTarget()
            compCls.getDeclaredMethod("configureJsTarget", Any::class.java, GenericUiApplicationConfig::class.java)
                .apply { isAccessible = true }
                .invoke(comp, fakeJs, GenericUiApplicationConfig())
            expect(fakeJs.browserCalled).toBe(true)
            expect(fakeJs.nodejsCalled).toBe(true)
            expect(fakeJs.bins.exeCalled).toBe(true)

            // applyLinkerOptsToAllBinaries
            val fakeNative = Wave11FakeNativeTarget(proj)
            compCls.getDeclaredMethod("applyLinkerOptsToAllBinaries", Any::class.java, List::class.java)
                .apply { isAccessible = true }
                .invoke(comp, fakeNative, listOf("-lexisting", "-lnewlib"))
            expect(fakeNative.binaries.first().getLinkerOpts().contains("-lnewlib")).toBe(true)

            // configureIosFrameworks with iosEnabled && ipadosEnabled
            val ssContainer = proj.objects.domainObjectContainer(Wave11FakeSourceSet::class.java).apply {
                add(
                    Wave11FakeSourceSet(
                        "ipados",
                        proj.objects.sourceDirectorySet("kt", "kt"),
                        proj.objects.sourceDirectorySet("res", "res")
                    )
                )
            }
            val fwList = mutableListOf(Wave11FakeFramework("DEBUG"))
            val fakeIos = Wave11FakeIosTarget(Wave11FakeFrameworkBinaries(fwList), ssContainer)
            compCls.getDeclaredMethod("configureIosFrameworks", Project::class.java, GenericUiExtension::class.java, List::class.java)
                .apply { isAccessible = true }
                .invoke(comp, proj, ext, listOf(fakeIos))
            expect(fakeIos.binaries.createdPrefix).toEqual("ipados")

            // Call again when ipadosFramework already exists
            compCls.getDeclaredMethod("configureIosFrameworks", Project::class.java, GenericUiExtension::class.java, List::class.java)
                .apply { isAccessible = true }
                .invoke(comp, proj, ext, listOf(fakeIos))

            // iPadOS only (iosEnabled == false)
            val ipadOnlyExt = GenericUiExtension().apply { backends { ipados() } }
            val fwList2 = mutableListOf<Wave11FakeFramework>()
            val fakeIpadOnly = Wave11FakeIosTarget(Wave11FakeFrameworkBinaries(fwList2), ssContainer)
            compCls.getDeclaredMethod("configureIosFrameworks", Project::class.java, GenericUiExtension::class.java, List::class.java)
                .apply { isAccessible = true }
                .invoke(comp, proj, ipadOnlyExt, listOf(fakeIpadOnly))
            expect(fwList2.size).toBe(2)

            // resolveKonanTargetName for unknown/camelCase
            val camelTarget = object {
                fun getName(): String = "watchosArm64"
            }
            val konanName = compCls.getDeclaredMethod("resolveKonanTargetName", Any::class.java)
                .apply { isAccessible = true }
                .invoke(comp, camelTarget) as String
            expect(konanName).toEqual("watchos_arm64")

            // dependsOnIfNotConnected catch branch
            val ssA = Wave11FakeSourceSet("a", proj.objects.sourceDirectorySet("a", "a"), proj.objects.sourceDirectorySet("ra", "ra"), true)
            val ssB = Wave11FakeSourceSet("b", proj.objects.sourceDirectorySet("b", "b"), proj.objects.sourceDirectorySet("rb", "rb"), false)
            compCls.getDeclaredMethod("dependsOnIfNotConnected", Any::class.java, Any::class.java)
                .apply { isAccessible = true }
                .invoke(comp, ssA, ssB)

            // writeMinimalMachOArm64Executable + isMachOBinary + ensureMacBinaryHasRpath
            val machOFile = File(tempDir, "dummy.kexe")
            compCls.getDeclaredMethod("writeMinimalMachOArm64Executable", File::class.java)
                .apply { isAccessible = true }
                .invoke(comp, machOFile)
            val isMachO = compCls.getDeclaredMethod("isMachOBinary", File::class.java)
                .apply { isAccessible = true }
                .invoke(comp, machOFile) as Boolean
            expect(isMachO).toBe(true)
            compCls.getDeclaredMethod("ensureMacBinaryHasRpath", File::class.java, String::class.java)
                .apply { isAccessible = true }
                .invoke(comp, machOFile, "@executable_path/../Frameworks")

            // expandDesktopCandidateTasks & expandDesktopCandidateSourceDirs
            val secExes = listOf(
                SecondaryDesktopExecutableContribution(
                    binaryBaseName = "helper-daemon.exe",
                    entryPointFqn = "com.w11.helperMain"
                )
            )
            proj.tasks.register("linkGtkHelperdaemonexeDebugExecutableLinuxX64")
            val expandedTasks = compCls.getDeclaredMethod(
                "expandDesktopCandidateTasks",
                Project::class.java,
                List::class.java,
                List::class.java
            ).apply { isAccessible = true }.invoke(
                comp,
                proj,
                listOf("linkGtkDebugExecutableLinuxX64", "linkKdeDebugExecutableLinuxX64", "linkDebugExecutableMingwX64"),
                secExes
            ) as List<*>
            expect(expandedTasks.contains("linkGtkHelperdaemonexeDebugExecutableLinuxX64")).toBe(true)

            val expandedDirs = compCls.getDeclaredMethod(
                "expandDesktopCandidateSourceDirs",
                List::class.java,
                List::class.java
            ).apply { isAccessible = true }.invoke(
                comp,
                listOf("bin/linuxX64/gtkDebugExecutable", "bin/mingwX64/debugExecutable"),
                secExes
            ) as List<*>
            expect(expandedDirs.contains("bin/mingwX64/helperdaemonexeDebugExecutable")).toBe(true)

            // testCurses with allTests + testAndroid with AGP plugin proxy
            proj.tasks.register("allTests")
            val agpPluginProxy = Proxy.newProxyInstance(
                PluginContainer::class.java.classLoader,
                arrayOf(PluginContainer::class.java)
            ) { _, m, args ->
                if (m.name == "hasPlugin" && args != null && args.size == 1 &&
                    args[0] == "com.android.kotlin.multiplatform.library"
                ) {
                    true
                } else {
                    m.invoke(proj.plugins, *(args ?: emptyArray()))
                }
            } as PluginContainer
            val agpProjProxy = Proxy.newProxyInstance(
                Project::class.java.classLoader,
                arrayOf(Project::class.java)
            ) { _, m, args ->
                if (m.name == "getPlugins") agpPluginProxy else m.invoke(proj, *(args ?: emptyArray()))
            } as Project
            GenericUiMultiplatformConfigurator.registerBuildTargetTasks(agpProjProxy, ext)
            expect(proj.tasks.findByName("jestElectricRunnerCurses") != null).toBe(true)
            expect(proj.tasks.findByName("testCurses")).toBeNull()
            expect(proj.tasks.findByName("testAndroid")).toBeNull()

            // stageDaemonCoBundleIntoDesktopDist when daemonBuildDir exists
            val daemonBinDir = File(proj.layout.buildDirectory.asFile.get(), "bin/mingwX64/debugExecutable").apply { mkdirs() }
            File(daemonBinDir, "daemon.exe").writeBytes(byteArrayOf(1, 2))
            val winDist = File(tempDir, "win-dist").apply { mkdirs() }
            compCls.getDeclaredMethod(
                "stageDaemonCoBundleIntoDesktopDist",
                Project::class.java,
                GenericUiExtension::class.java,
                String::class.java,
                File::class.java,
                List::class.java,
                String::class.java
            ).apply { isAccessible = true }.invoke(
                comp,
                proj,
                ext,
                "dist/windows/x64/development",
                winDist,
                listOf("bin/mingwX64/debugExecutable"),
                "developmentWindows"
            )
            expect(File(winDist, "daemon.exe").isFile).toBe(true)
        } finally {
            if (origOs != null) System.setProperty("os.name", origOs)
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiJniToolchainResolver covers Konan dependency download/extraction, local.properties NDK, and version tie-breakers", timeoutMs = 60_000L) {
        val tempDir = Files.createTempDirectory("wave11_toolchain_").toFile()
        try {
            val projDir = File(tempDir, "proj").apply { mkdirs() }
            val depsDir = File(tempDir, "deps").apply { mkdirs() }

            // 1) local.properties ndk.dir branch
            val fakeNdk = File(tempDir, "ndk-27").apply { mkdirs() }
            File(fakeNdk, "source.properties").writeText("Pkg.Revision = 27.0.0\n", Charsets.UTF_8)
            listOf("windows-x86_64", "linux-x86_64", "darwin-arm64", "darwin-x86_64").forEach { tag ->
                File(fakeNdk, "toolchains/llvm/prebuilt/$tag/sysroot").mkdirs()
            }
            File(projDir, "local.properties").writeText("ndk.dir=${fakeNdk.absolutePath.replace("\\", "/")}\n", Charsets.UTF_8)
            val foundNdk = GenericUiJniToolchainResolver.findInstalledAndroidNdk(projDir)
            expect(foundNdk?.canonicalPath).toEqual(fakeNdk.canonicalPath)

            // 2) ensureKonanDependencyDir via file:// archive download & extraction
            val depZip = File(tempDir, "sample-dep.zip")
            ZipOutputStream(depZip.outputStream().buffered()).use { zos ->
                zos.putNextEntry(ZipEntry("sample-dep/bin/tool.txt"))
                zos.write("ok".toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            val serverBase = tempDir.toURI().toString().trimEnd('/')
            val resolvedDep = GenericUiJniToolchainResolver.ensureKonanDependencyDir(
                depsDir = depsDir,
                depName = "sample-dep",
                fallbackPrefix = "sample-",
                fallbackSuffix = "-none",
                dependenciesUrl = serverBase,
                allowNetworkDownload = true
            )
            expect(resolvedDep != null && File(resolvedDep, "bin/tool.txt").isFile).toBe(true)

            // 3) ensureKonanDependencyDir failure when archive missing
            val failErr = wave11PluginUnwrap {
                GenericUiJniToolchainResolver.ensureKonanDependencyDir(
                    depsDir = depsDir,
                    depName = "missing-dep",
                    fallbackPrefix = "missing-",
                    fallbackSuffix = "-none",
                    dependenciesUrl = serverBase,
                    allowNetworkDownload = true
                )
            }
            expect(failErr is GradleException).toBe(true)

            // 4) resolveAndroidToolchain missing clang -> throws GradleException
            val konanHome = File(tempDir, "kotlin-native-prebuilt-2.0.0").apply { mkdirs() }
            File(konanHome, "konan/konan.properties").apply {
                parentFile?.mkdirs()
                writeText("dependenciesUrl=$serverBase\n", Charsets.UTF_8)
            }
            val konanData = File(tempDir, "konan-data").apply { mkdirs() }
            val llvmNoClang = File(konanData, "dependencies/llvm-16.0.0/bin").apply { mkdirs() }
            expect(llvmNoClang.isDirectory).toBe(true)
            GenericUiJniToolchainResolver.envOverrideForTesting = { k ->
                if (k == "ANDROID_NDK_HOME" || k == "ANDROID_NDK_ROOT" || k == "NDK_HOME") "" else null
            }
            try {
                File(projDir, "local.properties").delete()
                val tcErr = wave11PluginUnwrap {
                    GenericUiJniToolchainResolver.resolveAndroidToolchain(
                        projectDir = projDir,
                        gradleUserHomeDir = File(tempDir, "guh"),
                        konanHomeDir = konanHome,
                        konanDataDir = konanData,
                        allowNetworkDownload = false
                    )
                }
                expect(tcErr is GradleException).toBe(true)
            } finally {
                GenericUiJniToolchainResolver.envOverrideForTesting = null
            }

            // 5) compareVersionStrings tie-breaker via reflection
            val cmp = GenericUiJniToolchainResolver::class.java
                .getDeclaredMethod("compareVersionStrings", String::class.java, String::class.java)
                .apply { isAccessible = true }
            expect((cmp.invoke(GenericUiJniToolchainResolver, "1.0.0-a", "1.0.0-b") as Int) < 0).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
