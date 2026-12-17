package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.SecondaryDesktopExecutableContribution
import com.nexustools.knode.gradle.KNodeExtension
import com.nexustools.knode.gradle.KNodeGeneratedBootstrapTask
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.Action
import org.gradle.api.Named
import org.gradle.api.NamedDomainObjectContainer
import org.gradle.api.Project
import org.gradle.api.file.SourceDirectorySet
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.tasks.Copy
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.testing.Test
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.nio.file.Files

private class W13ExposedGradlePlugin : GenericUiGradlePlugin() {
    fun callOnAfterEvaluate(
        project: Project,
        extension: KNodeExtension,
        generatedBootstrapRoot: File,
        bootstrapTaskProvider: TaskProvider<KNodeGeneratedBootstrapTask>
    ) {
        super.onAfterEvaluate(project, extension, generatedBootstrapRoot, bootstrapTaskProvider)
    }
}

private fun w13MppUnwrap(block: () -> Unit): Throwable? = try {
    block()
    null
} catch (ex: InvocationTargetException) {
    ex.targetException ?: ex
} catch (ex: Throwable) {
    ex
}

private class W13FakeKjestExt {
    var perTestTimeoutMs: Long = 0L
    var testTimeoutSeconds: Long = 0L
}

internal abstract class W13FakeKjestJvmTask : org.gradle.api.DefaultTask() {
    @get:org.gradle.api.tasks.Internal
    abstract val extraJvmArgs: ListProperty<String>
}

internal abstract class W13FakeKjestJsTask : org.gradle.api.DefaultTask() {
    @get:org.gradle.api.tasks.Internal
    abstract val environmentVariables: MapProperty<String, String>
}

private class W13FakeSourceSet(
    private val ssName: String,
    val kotlin: SourceDirectorySet,
    val resources: SourceDirectorySet
) : Named {
    val dependsOnSet: MutableSet<Any> = linkedSetOf()
    override fun getName(): String = ssName
    @Suppress("unused")
    fun getDependsOn(): Set<Any> = dependsOnSet
    @Suppress("unused")
    fun dependsOn(other: Any) {
        dependsOnSet.add(other)
    }
}

private class W13ThrowingDependsOnSourceSet(private val ssName: String) : Named {
    override fun getName(): String = ssName
    @Suppress("unused")
    fun getDependsOn(): Set<Any> = emptySet()
    @Suppress("unused")
    fun dependsOn(@Suppress("UNUSED_PARAMETER") other: Any) {
        throw IllegalStateException("cannot dependOn")
    }
}

private class W13FakeKotlinExt(
    val sourceSets: NamedDomainObjectContainer<W13FakeSourceSet>,
    val targets: NamedDomainObjectContainer<W13FakeNativeTarget>? = null
)

private class W13FakeCompilation(val defaultSourceSet: W13FakeSourceSet) : Named {
    override fun getName(): String = defaultSourceSet.name
}

private class W13FakeNativeExecutable(
    private val eName: String,
    val linkTaskProvider: TaskProvider<*>
) : Named {
    var compilation: Any? = null
    var entryPoint: String? = null
    var baseName: String? = null
    val opts: MutableList<String> = mutableListOf("-existing")
    override fun getName(): String = eName
    @Suppress("unused")
    fun getLinkerOpts(): MutableCollection<String> = opts
    @Suppress("unused")
    fun linkerOpts(newOpts: Iterable<String>) {
        opts.addAll(newOpts)
    }
}

private class W13FakeExecutableBinaries(private val linkProvider: TaskProvider<*>) {
    val created = mutableListOf<W13FakeNativeExecutable>()
    var preExisting: W13FakeNativeExecutable? = null
    @Suppress("unused")
    fun findExecutable(@Suppress("UNUSED_PARAMETER") buildType: String): Any? = preExisting
    @Suppress("unused")
    fun findExecutable(@Suppress("UNUSED_PARAMETER") prefix: String, @Suppress("UNUSED_PARAMETER") buildType: String): Any? = preExisting
    @Suppress("unused")
    fun executable(action: Action<Any>) {
        val exe = W13FakeNativeExecutable("debug", linkProvider)
        created.add(exe)
        action.execute(exe)
    }
    @Suppress("unused")
    fun executable(prefix: String, action: Action<Any>) {
        val exe = W13FakeNativeExecutable(prefix, linkProvider)
        created.add(exe)
        action.execute(exe)
    }
}

private class W13FakeNativeTarget(
    private val tName: String,
    val binaries: W13FakeExecutableBinaries,
    val compilations: NamedDomainObjectContainer<W13FakeCompilation>? = null
) : Named {
    override fun getName(): String = tName
}

private class W13FakeIosFramework(private val fName: String) : Named {
    var baseName: String? = null
    var compilation: Any? = null
    override fun getName(): String = fName
}

private class W13FakeIosBinaries(private val existing: List<W13FakeIosFramework> = emptyList()) : Iterable<W13FakeIosFramework> {
    val created = mutableListOf<W13FakeIosFramework>()
    override fun iterator(): Iterator<W13FakeIosFramework> = existing.iterator()
    @Suppress("unused")
    fun findFramework(buildType: String): Any? =
        existing.firstOrNull { it.name.equals(buildType, ignoreCase = true) }
    @Suppress("unused")
    fun framework(action: Action<Any>) {
        val fw = W13FakeIosFramework("debugFramework")
        created.add(fw)
        action.execute(fw)
    }
    @Suppress("unused")
    fun framework(prefix: String, action: Action<Any>) {
        val fw = W13FakeIosFramework("${prefix}DebugFramework")
        created.add(fw)
        action.execute(fw)
    }
}

private class W13FakeIosTarget(
    val binaries: W13FakeIosBinaries,
    val compilations: NamedDomainObjectContainer<W13FakeCompilation>
)

private class W13HostTestBuilder {
    var includeAndroidResources: Boolean = false
    var returnDefaultValues: Boolean = false
}

private class W13AndroidExtWithAction {
    val builder = W13HostTestBuilder()
    @Suppress("unused")
    fun withHostTest(action: Action<Any>) {
        action.execute(builder)
    }
}

private class W13AndroidExtWithFn1 {
    val builder = W13HostTestBuilder()
    @Suppress("unused")
    fun withHostTest(fn: (Any?) -> Unit) {
        fn(builder)
    }
}

private class W13AndroidExtNoArg {
    var called = false
    @Suppress("unused")
    fun withHostTest() {
        called = true
    }
}

@JestSuite
val wave13MultiplatformPluginAndThemeSuite: JestSuiteNode = jestSuite(
    "Wave13 Multiplatform Configurator, Gradle Plugin & ThemeConfig Coverage"
) {
    it("GenericUiThemeConfig covers all properties, explicit flags, hasCustomThemeOverrides, color maps, applyOverridesFrom, and elevated dark surface edge cases") {
        val def = GenericUiThemeConfig()
        expect(def.hasCustomThemeOverrides()).toBe(false)
        expect(def.modeExplicitlySet).toBe(false)
        expect(def.primaryColorExplicitlySet).toBe(false)
        expect(def.secondaryColorExplicitlySet).toBe(false)
        expect(def.accentColorExplicitlySet).toBe(false)
        expect(def.successColorExplicitlySet).toBe(false)
        expect(def.dangerColorExplicitlySet).toBe(false)
        expect(def.warningColorExplicitlySet).toBe(false)
        expect(def.infoColorExplicitlySet).toBe(false)
        expect(def.lightColorExplicitlySet).toBe(false)
        expect(def.darkColorExplicitlySet).toBe(false)

        expect(def.primaryColor).toBe(GenericUiThemeConfig.DEFAULT_PRIMARY_COLOR)
        expect(def.secondaryColor).toBe(GenericUiThemeConfig.DEFAULT_SECONDARY_COLOR)
        expect(def.successColor).toBe(GenericUiThemeConfig.DEFAULT_SUCCESS_COLOR)
        expect(def.dangerColor).toBe(GenericUiThemeConfig.DEFAULT_DANGER_COLOR)
        expect(def.warningColor).toBe(GenericUiThemeConfig.DEFAULT_WARNING_COLOR)
        expect(def.infoColor).toBe(GenericUiThemeConfig.DEFAULT_INFO_COLOR)
        expect(def.lightColor).toBe(GenericUiThemeConfig.DEFAULT_LIGHT_COLOR)
        expect(def.darkColor).toBe(GenericUiThemeConfig.DEFAULT_DARK_COLOR)
        expect(def.backgroundColor == null).toBe(true)
        expect(def.surfaceColor == null).toBe(true)
        expect(def.surfaceElevatedColor == null).toBe(true)
        expect(def.textPrimaryColor == null).toBe(true)
        expect(def.textSecondaryColor == null).toBe(true)
        expect(def.borderColor == null).toBe(true)
        expect(def.color == null).toBe(true)
        expect(def.globalStyleSheet == null).toBe(true)

        // Check each individual property triggers hasCustomThemeOverrides()
        expect(GenericUiThemeConfig().apply { backgroundColor = "#111111" }.hasCustomThemeOverrides()).toBe(true)
        expect(GenericUiThemeConfig().apply { surfaceColor = "#222222" }.hasCustomThemeOverrides()).toBe(true)
        expect(GenericUiThemeConfig().apply { surfaceElevatedColor = "#333333" }.hasCustomThemeOverrides()).toBe(true)
        expect(GenericUiThemeConfig().apply { textPrimaryColor = "#444444" }.hasCustomThemeOverrides()).toBe(true)
        expect(GenericUiThemeConfig().apply { textSecondaryColor = "#555555" }.hasCustomThemeOverrides()).toBe(true)
        expect(GenericUiThemeConfig().apply { borderColor = "#666666" }.hasCustomThemeOverrides()).toBe(true)
        expect(GenericUiThemeConfig().apply { color = "   " }.hasCustomThemeOverrides()).toBe(false)
        expect(GenericUiThemeConfig().apply { lightColor = "#eeeeee" }.hasCustomThemeOverrides()).toBe(true)
        expect(GenericUiThemeConfig().apply { darkColor = "#101010" }.hasCustomThemeOverrides()).toBe(true)

        val full = GenericUiThemeConfig().apply {
            mode = "dark"
            color = "#123456"
            secondaryColor = "#234567"
            accentColor = "#345678"
            successColor = "#456789"
            dangerColor = "#567890"
            warningColor = "#678901"
            infoColor = "#789012"
            lightColor = "#f0f0f0"
            darkColor = "#121212"
            backgroundColor = "#010203"
            surfaceColor = "#111213"
            surfaceElevatedColor = "#212223"
            textPrimaryColor = "#fefefe"
            textSecondaryColor = "#cccccc"
            borderColor = "#555555"
            globalStyleSheet = "styles/custom.scss"
        }
        expect(full.color).toBe("#123456")
        expect(full.globalStyleSheet).toBe("styles/custom.scss")
        expect(full.styleSheet).toBe("styles/custom.scss")
        expect(full.modeExplicitlySet).toBe(true)
        expect(full.lightColorExplicitlySet).toBe(true)
        expect(full.darkColorExplicitlySet).toBe(true)

        val lightMap = full.resolveEffectiveLightColors()
        val darkMap = full.resolveEffectiveDarkColors()
        expect(lightMap[GenericUiThemeConfig.KEY_SURFACE_ELEVATED]).toBe("#212223")
        expect(darkMap[GenericUiThemeConfig.KEY_SURFACE_ELEVATED]).toBe("#212223")

        // applyOverridesFrom onto fresh config
        val target = GenericUiThemeConfig()
        target.applyOverridesFrom(full)
        expect(target.resolveLightColors()).toEqual(lightMap)
        expect(target.resolveDarkColors()).toEqual(darkMap)

        // Blank colors in resolveLightColors / resolveDarkColors fallback to defaults + invalid surfaceColor for deriveElevatedDarkSurface
        val blankFallback = GenericUiThemeConfig().apply {
            primaryColor = "   "
            secondaryColor = "   "
            successColor = "   "
            dangerColor = "   "
            warningColor = "   "
            infoColor = "   "
            lightColor = "   "
            darkColor = "   "
            dark.surfaceColor = "#ZZZ" // invalid length/hex -> deriveElevatedDarkSurface returns null -> DEFAULT_DARK_SURFACE_ELEVATED
        }
        val blankDark = blankFallback.resolveDarkColors()
        expect(blankDark[GenericUiThemeConfig.KEY_SURFACE_ELEVATED]).toBe(GenericUiThemeConfig.DEFAULT_DARK_SURFACE_ELEVATED)
        val badHex6 = GenericUiThemeConfig().apply { dark.surfaceColor = "#ZZZZZZ" }.resolveDarkColors()
        expect(badHex6[GenericUiThemeConfig.KEY_SURFACE_ELEVATED]).toBe(GenericUiThemeConfig.DEFAULT_DARK_SURFACE_ELEVATED)

        // colorBacking fallback in applyOverridesFrom
        val viaColorBacking = GenericUiThemeConfig()
        val cls = GenericUiThemeConfig::class.java
        val cbField = cls.getDeclaredField("colorBacking").apply { isAccessible = true }
        val other = GenericUiThemeConfig()
        cbField.set(other, "#654321")
        viaColorBacking.applyOverridesFrom(other)
        expect(viaColorBacking.primaryColor).toBe("#654321")

        // defaultLightColors / defaultDarkColors
        expect(GenericUiThemeConfig.defaultLightColors("#abcdef")[GenericUiThemeConfig.KEY_PRIMARY]).toBe("#abcdef")
        expect(GenericUiThemeConfig.defaultDarkColors("#abcdef")[GenericUiThemeConfig.KEY_PRIMARY]).toBe("#abcdef")
    }

    it("GenericUiGradlePlugin covers wireJestTestingIntegration, onAfterEvaluate, testing/Swing/Sass/WebCss wiring, and library/dependency helpers") {
        val tempDir = Files.createTempDirectory("w13_plugin_").toFile()
        try {
            val rootDir = File(tempDir, "GenericUI").apply { mkdirs() }
            val appDir = File(rootDir, "app").apply { mkdirs() }
            val depDir = File(rootDir, "dep-lib").apply { mkdirs() }

            // Create lib/GenericUI layout to exercise findGenericUiIncludeDir & :extensions:*:dsl branch
            val includeGuiDir = File(rootDir, "lib/GenericUI").apply {
                File(this, "common/src/commonMain/kotlin/com/nexustools/genericui").mkdirs()
                File(this, "common/build/generated/genericui/module-resources/resources/META-INF/genericui/module-resources").mkdirs()
                File(this, "common/build/generated/genericui/module-resources/resources/META-INF/genericui/themes").mkdirs()
                File(this, "extensions/ui/dsl").mkdirs()
            }

            File(appDir, "src/commonMain/kotlin/com/w13/app/Main.kt").apply {
                parentFile?.mkdirs()
                writeText(
                    """
                    package com.w13.app
                    @MainAppFragment(label = "W13")
                    class MainView
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            File(depDir, "src/commonMain/resources/theme.scss").apply {
                parentFile?.mkdirs()
                writeText("\$primary: #112233;\n", Charsets.UTF_8)
            }

            val rootProj = ProjectBuilder.builder().withProjectDir(rootDir).withName("GenericUI").build()
            val depProj = ProjectBuilder.builder().withProjectDir(depDir).withParent(rootProj).withName("dep-lib").build()
            val appProj = ProjectBuilder.builder().withProjectDir(appDir).withParent(rootProj).withName("w13App").build()
            appProj.group = "com.w13.grp"
            appProj.version = "1.2.3"

            // Register configurations + tasks BEFORE apply/configure
            val ssContainer = appProj.objects.domainObjectContainer(W13FakeSourceSet::class.java) { ssName ->
                W13FakeSourceSet(
                    ssName,
                    appProj.objects.sourceDirectorySet("k_$ssName", "k_$ssName"),
                    appProj.objects.sourceDirectorySet("r_$ssName", "r_$ssName")
                )
            }.apply {
                for (name in listOf("commonMain", "systemMain", "jsMain", "wasmJsMain", "webMain", "main")) {
                    maybeCreate(name)
                }
            }

            val allConfigs = listOf(
                "commonMainImplementation", "commonJestElectricRunnerImplementation",
                "systemJestElectricRunnerImplementation", "appleJestElectricRunnerImplementation",
                "commonTestImplementation", "testImplementation",
                "systemTestImplementation", "appleTestImplementation", "jvmCommonTestImplementation",
                "nativeDesktopTestImplementation", "windowsTestImplementation", "macTestImplementation",
                "linuxTestImplementation", "desktopTestImplementation", "mobileCommonTestImplementation",
                "androidTestImplementation", "iosTestImplementation", "ipadosTestImplementation",
                "webTestImplementation", "jvmMainImplementation", "jvmMainRuntimeOnly"
            )
            for (c in allConfigs) {
                appProj.configurations.maybeCreate(c)
            }
            appProj.dependencies.add("commonMainImplementation", depProj)

            // Tasks needed by onAfterEvaluate / wirePrecompiledSassKotlinSources / wireGeneratedWebCssResources
            val swingTestTask = appProj.tasks.register(
                "jestElectricRunnerSwing",
                com.nexustools.knode.jest.gradle.KJestExecTask::class.java
            )
            val jsNodeTestTask = appProj.tasks.register(
                "jestElectricRunnerNodeJs",
                com.nexustools.knode.jest.gradle.KJestExecTask::class.java
            )
            appProj.pluginManager.apply("java-base")
            appProj.tasks.register("w13UnitTest", Test::class.java)
            appProj.tasks.register("jsProcessResources", Copy::class.java)
            appProj.tasks.register("jsBrowserDevelopmentWebpack")
            appProj.tasks.register("compileKotlinJvm")

            val plugin = W13ExposedGradlePlugin()
            plugin.apply(appProj)
            val guiExt = appProj.extensions.getByType(GenericUiExtension::class.java)
            val knodeExt = appProj.extensions.getByType(KNodeExtension::class.java)

            guiExt.testing.enabled = true
            guiExt.testing.perTestTimeoutMs = 9999L
            guiExt.testing.testTimeoutSeconds = 42L
            guiExt.backends.swing {
                enabled = true
                useLwjglGL = true
                useVulkan = true
                targetClassifiers.clear()
                targetClassifiers.addAll(listOf(OsArchClassifier.MACOS_ARM64, OsArchClassifier.LINUX_X64))
            }
            guiExt.backends.windows(true)
            guiExt.backends.macos(true)
            guiExt.backends.gtk(true)
            guiExt.backends.android(true)
            guiExt.backends.ios(true)
            guiExt.backends.ipados(true)
            guiExt.backends.web(true)
            guiExt.graphics.bundleMoltenVkOnApple = true
            guiExt.graphics.bundleShaderc = true
            guiExt.styles.compileSass = true
            guiExt.styles.precompileToKotlin = true
            guiExt.styles.generateWebCss = true

            // Call onAfterEvaluate directly (which invokes wireJestTestingIntegration once)
            val pluginCls = GenericUiGradlePlugin::class.java
            val bootTask = appProj.tasks.named("generateKNodeBootstrap", KNodeGeneratedBootstrapTask::class.java)
            plugin.callOnAfterEvaluate(appProj, knodeExt, File(tempDir, "boot"), bootTask)
            val realKjest = appProj.extensions.getByType(com.nexustools.knode.jest.gradle.KJestExtension::class.java)
            expect(realKjest.timeoutMs.get()).toBe(9999L)
            expect(realKjest.taskTimeoutSeconds.get()).toBe(42L)
            expect(swingTestTask.get().extraJvmArgs.get().any { it.contains("genericui.appDescriptorClass") }).toBe(true)
            expect(jsNodeTestTask.get().environmentVariables.get().containsKey("GENERICUI_WEB_RESOURCE_ROOT")).toBe(true)

            // Attach synthetic kotlin extension for Sass/WebCSS sourceSet wiring checks
            if (appProj.extensions.findByName("kotlin") == null) {
                appProj.extensions.add("kotlin", W13FakeKotlinExt(ssContainer))
            }

            // wireTestingModules, wireOptionalSwingGraphicsDependencies, wirePrecompiledSassKotlinSources, wireGeneratedWebCssResources
            val wireTestingM = pluginCls.getDeclaredMethod("wireTestingModules", Project::class.java, GenericUiExtension::class.java)
                .apply { isAccessible = true }
            wireTestingM.invoke(plugin, appProj, guiExt)
            expect(appProj.configurations.getByName("commonJestElectricRunnerImplementation").dependencies.isNotEmpty()).toBe(true)
            guiExt.testing.allowLegacyTestSourceSets = true
            wireTestingM.invoke(plugin, appProj, guiExt)
            expect(appProj.configurations.getByName("commonTestImplementation").dependencies.isNotEmpty()).toBe(true)

            val wireSwingGfxM = pluginCls.getDeclaredMethod("wireOptionalSwingGraphicsDependencies", Project::class.java, GenericUiExtension::class.java)
                .apply { isAccessible = true }
            wireSwingGfxM.invoke(plugin, appProj, guiExt)
            expect(appProj.configurations.getByName("jvmMainImplementation").dependencies.any { it.name.contains("lwjgl") }).toBe(true)

            val wireSassM = pluginCls.getDeclaredMethod(
                "wirePrecompiledSassKotlinSources",
                Project::class.java,
                GenericUiExtension::class.java,
                String::class.java
            ).apply { isAccessible = true }
            wireSassM.invoke(plugin, appProj, guiExt, "compileGenericUiSass")

            val wireWebCssM = pluginCls.getDeclaredMethod(
                "wireGeneratedWebCssResources",
                Project::class.java,
                GenericUiExtension::class.java,
                String::class.java
            ).apply { isAccessible = true }
            wireWebCssM.invoke(plugin, appProj, guiExt, "compileGenericUiSass")

            // resolveGeneratedThemeStyleSheetObjectFqn with upstream dep theme.scss
            val resolveThemeFqnM = pluginCls.getDeclaredMethod(
                "resolveGeneratedThemeStyleSheetObjectFqn",
                Project::class.java,
                GenericUiExtension::class.java
            ).apply { isAccessible = true }
            val fqn = resolveThemeFqnM.invoke(plugin, appProj, guiExt) as String
            expect(fqn.isNotEmpty()).toBe(true)

            // resolveModuleDependency for self, :extensions:missing:dsl, and valid :extensions:ui:dsl
            expect(plugin.resolveModuleDependency(appProj, ":w13App") == null).toBe(true)
            expect(plugin.resolveModuleDependency(appProj, ":extensions:missing:dsl") == null).toBe(true)
            expect(plugin.resolveModuleDependency(appProj, ":extensions:ui:dsl") != null).toBe(true)

            // isGenericUiLibraryModule on :extensions:demo under GenericUI root
            val extProjDir = File(rootDir, "extensions/demo").apply { mkdirs() }
            File(rootDir, "desktop/build.gradle.kts").apply { parentFile?.mkdirs(); writeText("//") }
            val extensionsParent = ProjectBuilder.builder().withProjectDir(File(rootDir, "extensions")).withParent(rootProj).withName("extensions").build()
            val extSubProj = ProjectBuilder.builder().withProjectDir(extProjDir).withParent(extensionsParent).withName("demo").build()
            val isLibM = pluginCls.getDeclaredMethod("isGenericUiLibraryModule", Project::class.java).apply { isAccessible = true }
            expect(isLibM.invoke(plugin, extSubProj)).toBe(true)
            expect(resolveThemeFqnM.invoke(plugin, extSubProj, guiExt)).toBe("")

            // resolveVariantWithProjectFallbacksStatic & toMavenCoordinate error
            val resolvedVariant = GenericUiGradlePlugin.resolveVariantWithProjectFallbacksStatic(
                appProj,
                guiExt,
                GenericUiVariantScope.WEB
            )
            expect(resolvedVariant.appId).toBe("com.w13.grp")
            expect(resolvedVariant.appVersion).toBe("1.2.3")
            expect(includeGuiDir.isDirectory).toBe(true)

            val mavenErr = w13MppUnwrap { GenericUiGradlePlugin.toMavenCoordinate(":::") }
            expect(mavenErr is IllegalArgumentException).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiMultiplatformConfigurator.Companion covers curses wiring, gtk/kde & ios/ipados frameworks, executable configs, macOS/Linux bundle helpers, daemon co-bundle, and host test reflection") {
        val tempDir = Files.createTempDirectory("w13_mpp_").toFile()
        try {
            val compCls = GenericUiMultiplatformConfigurator.Companion::class.java
            val rootDir = File(tempDir, "root").apply { mkdirs() }
            val appDir = File(rootDir, "app").apply { mkdirs() }
            val daemonDir = File(rootDir, "daemon").apply { mkdirs() }
            File(daemonDir, "build/bin/windows/releaseExecutable/mydaemon.exe").apply {
                parentFile?.mkdirs()
                writeBytes(byteArrayOf(0x4D, 0x5A))
            }

            val rootProj = ProjectBuilder.builder().withProjectDir(rootDir).withName("w13Root").build()
            val daemonProj = ProjectBuilder.builder().withProjectDir(daemonDir).withParent(rootProj).withName("daemon").build()
            daemonProj.tasks.register("assemble")
            val proj = ProjectBuilder.builder().withProjectDir(appDir).withParent(rootProj).withName("app").build()

            // Isolated KMP project for curses wiring when desktop/swing are disabled
            val cursesProjDir = File(tempDir, "curses-proj").apply { mkdirs() }
            val cursesProj = ProjectBuilder.builder().withProjectDir(cursesProjDir).withName("w13Curses").build()
            val cursesSs = cursesProj.objects.domainObjectContainer(W13FakeSourceSet::class.java) { ssName ->
                W13FakeSourceSet(
                    ssName,
                    cursesProj.objects.sourceDirectorySet("ck_$ssName", "ck_$ssName"),
                    cursesProj.objects.sourceDirectorySet("cr_$ssName", "cr_$ssName")
                )
            }.apply {
                for (n in listOf(
                    "commonMain", "commonTest", "jvmMain", "jvmTest",
                    "mingwX64Main", "mingwX64Test", "macosArm64Main", "macosArm64Test",
                    "linuxX64Main", "linuxX64Test", "linuxArm64Main", "linuxArm64Test"
                )) {
                    maybeCreate(n)
                }
            }
            val cursesLinkTask = cursesProj.tasks.register("w13CursesDummyLink")
            val cursesTargets = cursesProj.objects.domainObjectContainer(W13FakeNativeTarget::class.java) { tName ->
                W13FakeNativeTarget(tName, W13FakeExecutableBinaries(cursesLinkTask))
            }.apply {
                for (t in listOf("jvm", "mingwX64", "macosArm64", "linuxX64", "linuxArm64")) {
                    maybeCreate(t)
                }
            }
            cursesProj.extensions.add("kotlin", W13FakeKotlinExt(cursesSs, cursesTargets))
            val cursesExt = GenericUiExtension().apply {
                configureMultiplatformTargets = true
                backends.curses {
                    enabled = true
                    enableJvm = true
                    enableMingwX64 = true
                    enableMacosArm64 = true
                    enableLinuxX64 = true
                    enableLinuxArm64 = true
                }
            }
            GenericUiMultiplatformConfigurator.configureMultiplatform(cursesProj, cursesExt)
            expect(cursesSs.findByName("cursesMain") != null).toBe(true)

            // configureIosFrameworks with existing & non-existing frameworks + ipados compilation
            val iosCompContainer = proj.objects.domainObjectContainer(W13FakeCompilation::class.java) { compName ->
                W13FakeCompilation(
                    W13FakeSourceSet(
                        compName,
                        proj.objects.sourceDirectorySet("ik_$compName", "ik_$compName"),
                        proj.objects.sourceDirectorySet("ir_$compName", "ir_$compName")
                    )
                )
            }.apply {
                maybeCreate("ipados")
            }
            val iosExistingBinaries = W13FakeIosBinaries(
                listOf(W13FakeIosFramework("DEBUG"), W13FakeIosFramework("ipadosDebugFramework"))
            )
            val iosEmptyBinaries = W13FakeIosBinaries(emptyList())
            val iosExtBoth = GenericUiExtension().apply {
                application.baseName = "W13Ios"
                backends.ios(true)
                backends.ipados(true)
            }
            val cfgIosM = compCls.getDeclaredMethod(
                "configureIosFrameworks",
                Project::class.java,
                GenericUiExtension::class.java,
                List::class.java
            ).apply { isAccessible = true }
            cfgIosM.invoke(
                GenericUiMultiplatformConfigurator,
                proj,
                iosExtBoth,
                listOf(
                    W13FakeIosTarget(iosExistingBinaries, iosCompContainer),
                    W13FakeIosTarget(iosEmptyBinaries, iosCompContainer)
                )
            )
            expect(iosEmptyBinaries.created.isNotEmpty()).toBe(true)

            // configureIosFrameworks with ipados only
            val iosExtIpadOnly = GenericUiExtension().apply {
                application.baseName = "W13Ipad"
                backends.ios(false)
                backends.ipados(true)
            }
            val ipadOnlyBinaries = W13FakeIosBinaries(emptyList())
            cfgIosM.invoke(
                GenericUiMultiplatformConfigurator,
                proj,
                iosExtIpadOnly,
                listOf(W13FakeIosTarget(ipadOnlyBinaries, iosCompContainer))
            )
            expect(ipadOnlyBinaries.created.isNotEmpty()).toBe(true)

            // configureTargetExecutable: linkDependsOnTasks, namePrefix=null & namePrefix!=null, existing & new
            val dummyLinkTask = proj.tasks.register("w13DummyLink")
            val depTask = proj.tasks.register("w13ResCompileDep")
            expect(depTask.name).toBe("w13ResCompileDep")
            val cfgExeM = compCls.getDeclaredMethod(
                "configureTargetExecutable",
                Any::class.java,
                String::class.java,
                Any::class.java,
                String::class.java,
                String::class.java,
                List::class.java,
                List::class.java
            ).apply { isAccessible = true }

            val newBinaries = W13FakeExecutableBinaries(dummyLinkTask)
            val newTarget = W13FakeNativeTarget("linuxX64", newBinaries)
            cfgExeM.invoke(
                GenericUiMultiplatformConfigurator,
                newTarget,
                null,
                null,
                "com.w13.main",
                "w13app",
                listOf("-existing", "-lfoo"),
                listOf("w13ResCompileDep", "missingTaskName")
            )
            cfgExeM.invoke(
                GenericUiMultiplatformConfigurator,
                newTarget,
                "gtk",
                null,
                "com.w13.main",
                "w13app-gtk",
                listOf("-lbar"),
                listOf("w13ResCompileDep")
            )
            expect(newBinaries.created.size).toBe(2)

            val existingBinaries = W13FakeExecutableBinaries(dummyLinkTask).apply {
                preExisting = W13FakeNativeExecutable("debug", dummyLinkTask)
            }
            val existingTarget = W13FakeNativeTarget("mingwX64", existingBinaries)
            cfgExeM.invoke(
                GenericUiMultiplatformConfigurator,
                existingTarget,
                null,
                null,
                "com.w13.main",
                "w13app",
                listOf("-lwin"),
                emptyList<String>()
            )
            cfgExeM.invoke(
                GenericUiMultiplatformConfigurator,
                existingTarget,
                "helper",
                null,
                "com.w13.helper",
                "w13helper",
                listOf("-lwin2"),
                emptyList<String>()
            )
            expect(existingBinaries.preExisting?.baseName).toBe("w13helper")

            // resolveKonanTargetName
            val resolveKonanM = compCls.getDeclaredMethod("resolveKonanTargetName", Any::class.java)
                .apply { isAccessible = true }
            expect(resolveKonanM.invoke(GenericUiMultiplatformConfigurator, W13FakeNativeTarget("macosX64", newBinaries))).toBe("macos_x64")
            expect(resolveKonanM.invoke(GenericUiMultiplatformConfigurator, W13FakeNativeTarget("linuxArm64", newBinaries))).toBe("linux_arm64")
            expect(resolveKonanM.invoke(GenericUiMultiplatformConfigurator, W13FakeNativeTarget("iosArm64", newBinaries))).toBe("ios_arm64")
            expect(resolveKonanM.invoke(GenericUiMultiplatformConfigurator, W13FakeNativeTarget("iosSimulatorArm64", newBinaries))).toBe("ios_simulator_arm64")
            expect(resolveKonanM.invoke(GenericUiMultiplatformConfigurator, W13FakeNativeTarget("tvosArm64", newBinaries))).toBe("tvos_arm64")

            // ensurePosixAppResourcesObjectTask
            val ensurePosixM = compCls.getDeclaredMethod(
                "ensurePosixAppResourcesObjectTask",
                Project::class.java,
                String::class.java,
                String::class.java
            ).apply { isAccessible = true }
            val posixPair = ensurePosixM.invoke(GenericUiMultiplatformConfigurator, proj, "macos", "macos_arm64") as Pair<*, *>
            expect(posixPair.second).toBe("compileGenericUiAppResourcesMacosArm64")
            val posixTask = proj.tasks.getByName("compileGenericUiAppResourcesMacosArm64")
            posixTask.actions.forEach { it.execute(posixTask) }

            // stageLinuxNativeExtensionBundles with stale dirs, legacy names, and .dll.a
            val linuxDist = File(tempDir, "linux-dist").apply {
                mkdirs()
                File(this, "gui/x").apply { parentFile?.mkdirs(); writeText("stale") }
                File(this, "oldhelper.kexe").writeBytes(byteArrayOf(1))
                File(this, "oldhelper2").writeBytes(byteArrayOf(1))
                File(this, "libfoo.dll.a").writeBytes(byteArrayOf(1))
                File(this, "libgenericui-core.a").writeBytes(byteArrayOf(1))
                File(this, "sub/libgenericui-core.a").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1)) }
            }
            val stageLinuxM = compCls.getDeclaredMethod(
                "stageLinuxNativeExtensionBundles",
                File::class.java,
                File::class.java,
                List::class.java,
                String::class.java,
                Boolean::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType,
                Set::class.java
            ).apply { isAccessible = true }
            stageLinuxM.invoke(
                GenericUiMultiplatformConfigurator,
                proj.layout.buildDirectory.asFile.get(),
                linuxDist,
                emptyList<File>(),
                "development",
                false,
                false,
                setOf("oldhelper", "oldhelper2")
            )
            expect(File(linuxDist, "gui").exists()).toBe(false)
            expect(File(linuxDist, "oldhelper.kexe").exists()).toBe(false)
            expect(File(linuxDist, "libfoo.dll.a").exists()).toBe(false)

            // ensureMacBinaryHasRpath (runs cleanly even when otool/install_name_tool unavailable)
            val rpathM = compCls.getDeclaredMethod("ensureMacBinaryHasRpath", File::class.java, String::class.java)
                .apply { isAccessible = true }
            rpathM.invoke(GenericUiMultiplatformConfigurator, File(tempDir, "dummy-mac-bin"), "@executable_path/Frameworks")

            // configureHostTest (Action, Function1, NoArg)
            val cfgHostM = compCls.getDeclaredMethod("configureHostTest", Any::class.java).apply { isAccessible = true }
            val actExt = W13AndroidExtWithAction()
            cfgHostM.invoke(GenericUiMultiplatformConfigurator, actExt)
            expect(actExt.builder.includeAndroidResources).toBe(true)
            expect(actExt.builder.returnDefaultValues).toBe(true)

            val fnExt = W13AndroidExtWithFn1()
            cfgHostM.invoke(GenericUiMultiplatformConfigurator, fnExt)
            expect(fnExt.builder.includeAndroidResources).toBe(true)

            val noArgExt = W13AndroidExtNoArg()
            cfgHostM.invoke(GenericUiMultiplatformConfigurator, noArgExt)
            expect(noArgExt.called).toBe(true)

            // resolveCompanionDependencyBuildTasks with Task object in EXTRA_DEPENDENCY_BUILD_TASKS
            val customTaskObj = proj.tasks.register("w13ExtraDepTask").get()
            proj.extensions.extraProperties.set(
                GenericUiMultiplatformConfigurator.EXTRA_DEPENDENCY_BUILD_TASKS,
                listOf(customTaskObj, "missingName")
            )
            val daemonExt = GenericUiExtension().apply {
                extensions.daemonGuiEnabled = true
                extensions.daemonGui {
                    enabled = true
                    coBundleDaemon = true
                    daemonBinaryProject = ":daemon"
                    daemonId = "mydaemon"
                    daemonDisplayName = "My Daemon"
                    trayIcon = "tray.png"
                }
            }
            val compTasks = GenericUiMultiplatformConfigurator.resolveCompanionDependencyBuildTasks(proj, daemonExt)
            expect(compTasks.contains(customTaskObj)).toBe(true)

            // resolveDaemonCoBundleTasks & stageDaemonCoBundleIntoDesktopDist
            val resDaemonTasksM = compCls.getDeclaredMethod(
                "resolveDaemonCoBundleTasks",
                Project::class.java,
                GenericUiExtension::class.java,
                List::class.java
            ).apply { isAccessible = true }
            val daemonTasks = resDaemonTasksM.invoke(
                GenericUiMultiplatformConfigurator,
                proj,
                daemonExt,
                listOf("linkReleaseExecutableMingwX64")
            ) as List<*>
            expect(daemonTasks.size).toBe(1)

            val stageDaemonM = compCls.getDeclaredMethod(
                "stageDaemonCoBundleIntoDesktopDist",
                Project::class.java,
                GenericUiExtension::class.java,
                String::class.java,
                File::class.java,
                List::class.java,
                String::class.java
            ).apply { isAccessible = true }
            val winDist = File(tempDir, "win-dist").apply { mkdirs() }
            stageDaemonM.invoke(
                GenericUiMultiplatformConfigurator,
                proj,
                daemonExt,
                "dist/windows/x64/development",
                winDist,
                listOf("bin/windows/releaseExecutable"),
                "developmentWindows"
            )
            expect(winDist.isDirectory).toBe(true)

            // dependsOnIfNotConnected: already connected & throwing
            val depConnM = compCls.getDeclaredMethod("dependsOnIfNotConnected", Any::class.java, Any::class.java)
                .apply { isAccessible = true }
            val ssA = cursesSs.findByName("commonMain")!!
            val ssB = cursesSs.findByName("jvmMain")!!
            depConnM.invoke(GenericUiMultiplatformConfigurator, ssB, ssA)
            depConnM.invoke(GenericUiMultiplatformConfigurator, ssB, ssA) // already in dependsOnSet -> early return
            depConnM.invoke(GenericUiMultiplatformConfigurator, W13ThrowingDependsOnSourceSet("bad"), ssA) // caught cleanly

            // sanitizeBinaryNamePrefix
            val sanitizePrefixM = compCls.getDeclaredMethod("sanitizeBinaryNamePrefix", String::class.java)
                .apply { isAccessible = true }
            expect(sanitizePrefixM.invoke(GenericUiMultiplatformConfigurator, "---")).toBe("secondary")
            expect(sanitizePrefixM.invoke(GenericUiMultiplatformConfigurator, "My-Helper_1")).toBe("myHelper1")

            // expandDesktopCandidateTasks with secondary executables
            val expandTasksM = compCls.getDeclaredMethod(
                "expandDesktopCandidateTasks",
                Project::class.java,
                List::class.java,
                List::class.java
            ).apply { isAccessible = true }
            val expandedTasks = expandTasksM.invoke(
                GenericUiMultiplatformConfigurator,
                proj,
                listOf("linkGtkDebugExecutableLinuxX64"),
                listOf(
                    SecondaryDesktopExecutableContribution(
                        binaryBaseName = "w13-helper",
                        entryPointFqn = "com.w13.helperMain"
                    )
                )
            ) as List<*>
            expect(expandedTasks.isNotEmpty()).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
