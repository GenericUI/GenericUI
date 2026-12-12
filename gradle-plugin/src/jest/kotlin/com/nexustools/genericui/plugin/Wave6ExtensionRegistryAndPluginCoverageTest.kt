package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.ExtensionMavenDependencySpec
import com.nexustools.genericui.plugin.spi.ExtensionNativeBundleSpec
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributor
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.genericui.plugin.spi.SecondaryDesktopExecutableContribution
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.Action
import org.gradle.api.DefaultTask
import org.gradle.api.Named
import org.gradle.api.NamedDomainObjectContainer
import org.gradle.api.Project
import org.gradle.api.file.SourceDirectorySet
import org.gradle.api.provider.ListProperty
import org.gradle.api.tasks.Copy
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.testing.Test
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files

private class Wave6FakeKotlinSourceSet(
    private val ssName: String,
    val kotlin: SourceDirectorySet,
    val resources: SourceDirectorySet
) : Named {
    override fun getName(): String = ssName
    val dependsOnSet = linkedSetOf<Any>()
    fun getDependsOn(): Set<Any> = dependsOnSet
    fun dependsOn(parent: Any) {
        dependsOnSet.add(parent)
    }
}

private class Wave6FakeKotlinExtension(
    val sourceSets: NamedDomainObjectContainer<Wave6FakeKotlinSourceSet>
)

private class Wave6FakeJsTarget {
    var browserCalled = false
    var nodejsCalled = false
    var executableCalled = false
    private val fakeBinaries = object {
        fun executable() {
            executableCalled = true
        }
    }

    fun browser() {
        browserCalled = true
    }

    fun nodejs() {
        nodejsCalled = true
    }

    @Suppress("unused")
    fun getBinaries(): Any = fakeBinaries
}

private class Wave6FakeFramework {
    var baseNameValue: String = ""
    var compilationValue: Any? = null
    fun setBaseName(name: String) {
        baseNameValue = name
    }

    fun setCompilation(comp: Any?) {
        compilationValue = comp
    }
}

private class Wave6FakeIosTarget(
    project: Project,
    private val preloadFrameworks: Boolean
) {
    val createdFrameworks = mutableListOf<Wave6FakeFramework>()
    private val compilationsContainer: NamedDomainObjectContainer<Wave6FakeKotlinSourceSet> =
        project.container(Wave6FakeKotlinSourceSet::class.java) { name ->
            Wave6FakeKotlinSourceSet(
                ssName = name,
                kotlin = project.objects.sourceDirectorySet("$name-k", name),
                resources = project.objects.sourceDirectorySet("$name-r", name)
            )
        }.apply {
            create("ipados")
        }

    private val binariesObj = object {
        fun findFramework(buildType: String): Any? {
            if (!preloadFrameworks) return null
            return Wave6FakeFramework().also { createdFrameworks.add(it) }
        }

        fun framework(action: Action<Any>) {
            val fw = Wave6FakeFramework()
            action.execute(fw)
            createdFrameworks.add(fw)
        }
    }

    fun getBinaries(): Any = binariesObj
    fun getCompilations(): NamedDomainObjectContainer<Wave6FakeKotlinSourceSet> = compilationsContainer
}

private class Wave6FakeAndroidHostTestBuilder {
    var includeAndroidResourcesFlag = false
    var returnDefaultValuesFlag = false
    fun setIncludeAndroidResources(v: Boolean) {
        includeAndroidResourcesFlag = v
    }

    fun setReturnDefaultValues(v: Boolean) {
        returnDefaultValuesFlag = v
    }
}

private class Wave6FakeAndroidTargetAction {
    var namespaceValue: String = ""
    var compileSdkValue: Int = 0
    var minSdkValue: Int = 0
    val hostTestBuilder = Wave6FakeAndroidHostTestBuilder()
    fun setNamespace(ns: String) {
        namespaceValue = ns
    }

    fun setCompileSdk(sdk: Int) {
        compileSdkValue = sdk
    }

    fun setMinSdk(sdk: Int) {
        minSdkValue = sdk
    }

    fun withHostTest(action: Action<Any>) {
        action.execute(hostTestBuilder)
    }
}

private class Wave6FakeAndroidTargetFunction1 {
    var namespaceValue: String = ""
    var compileSdkValue: Int = 0
    var minSdkValue: Int = 0
    val hostTestBuilder = Wave6FakeAndroidHostTestBuilder()
    fun setNamespace(ns: String) {
        namespaceValue = ns
    }

    fun setCompileSdk(sdk: Int) {
        compileSdkValue = sdk
    }

    fun setMinSdk(sdk: Int) {
        minSdkValue = sdk
    }

    fun withHostTest(block: (Any?) -> Unit) {
        block(hostTestBuilder)
    }
}

private class Wave6FakeAndroidTargetNoArg {
    var hostTestCalled = false
    fun withHostTest() {
        hostTestCalled = true
    }
}

private fun buildWave6FakeKotlinContainer(project: Project, names: List<String>): Wave6FakeKotlinExtension {
    val container = project.container(Wave6FakeKotlinSourceSet::class.java) { ssName ->
        Wave6FakeKotlinSourceSet(
            ssName = ssName,
            kotlin = project.objects.sourceDirectorySet("$ssName-kt", "$ssName kotlin"),
            resources = project.objects.sourceDirectorySet("$ssName-res", "$ssName resources")
        )
    }
    names.forEach { container.create(it) }
    return Wave6FakeKotlinExtension(container)
}

private fun wave6WriteMinimalPe(bytesSize: Int = 512): ByteArray = ByteArray(bytesSize).apply {
    this[0] = 'M'.code.toByte()
    this[1] = 'Z'.code.toByte()
}

@JestSuite
val wave6ExtensionRegistryAndPluginSuite: JestSuiteNode = jestSuite("Wave6 Extension Registry, Plugin & Multiplatform Configurator") {

    it("GenericUiExtensionContributorRegistry discovers both depth-8 1-level and depth-9 2-level category extensions while skipping build/.gradle", timeoutMs = 30_000L) {
        val tempRoot = Files.createTempDirectory("wave6-ext-depth9").toFile()
        try {
            val oneLevelDir = File(tempRoot, "extensions/onelevel/src/commonMain/resources/META-INF/genericui/extensions").apply {
                mkdirs()
            }
            File(oneLevelDir, "onelevel.json").writeText(
                """
                {
                  "id": "wave6-onelevel",
                  "extensionModulePath": ":extensions:onelevel",
                  "targetScopes": ["common"]
                }
                """.trimIndent(),
                Charsets.UTF_8
            )

            // Depth 9 from extensions/: extensions/<category>/<module>/src/commonMain/resources/META-INF/genericui/extensions/<id>.json
            val twoLevelDir = File(tempRoot, "extensions/graphics/wave6deep/src/commonMain/resources/META-INF/genericui/extensions").apply {
                mkdirs()
            }
            File(twoLevelDir, "wave6deep.json").writeText(
                """
                {
                  "id": "wave6-deep-cat",
                  "extensionModulePath": ":extensions:graphics:wave6deep",
                  "targetScopes": ["common", "desktopCommon"],
                  "providerInstallers": {"common": "com.example.DeepProvider.install()"}
                }
                """.trimIndent(),
                Charsets.UTF_8
            )

            val buildIgnoredDir = File(tempRoot, "extensions/graphics/build/src/commonMain/resources/META-INF/genericui/extensions").apply {
                mkdirs()
            }
            File(buildIgnoredDir, "ignored.json").writeText(
                """{"id":"wave6-ignored-build","extensionModulePath":":extensions:graphics:ignored","targetScopes":["common"]}""",
                Charsets.UTF_8
            )
            val gradleIgnoredDir = File(tempRoot, "extensions/.gradle/hidden/src/commonMain/resources/META-INF/genericui/extensions").apply {
                mkdirs()
            }
            File(gradleIgnoredDir, "ignored2.json").writeText(
                """{"id":"wave6-ignored-gradle","extensionModulePath":":extensions:ignored2","targetScopes":["common"]}""",
                Charsets.UTF_8
            )

            val allDescs = GenericUiExtensionContributorRegistry.allDescriptors(tempRoot)
            expect(allDescs.any { it.id == "wave6-onelevel" }).toBe(true)
            expect(allDescs.any { it.id == "wave6-deep-cat" }).toBe(true)
            expect(allDescs.any { it.id == "wave6-ignored-build" }).toBe(false)
            expect(allDescs.any { it.id == "wave6-ignored-gradle" }).toBe(false)

            val deepDesc = GenericUiExtensionContributorRegistry.descriptorFor(":extensions:graphics:wave6deep", tempRoot)
            expect(deepDesc?.id).toBe("wave6-deep-cat")
            val active = GenericUiExtensionContributorRegistry.activeContributors(
                setOf(":extensions:graphics:wave6deep"),
                tempRoot
            )
            expect(active.any { it.id == "wave6-deep-cat" }).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    it("GenericUiGradlePlugin wires testing timeouts, MainFragment descriptor args, backends, LWJGL/Vulkan, Sass/Web CSS, and lifecycle tasks", timeoutMs = 60_000L) {
        val tempRoot = Files.createTempDirectory("wave6-gradle-plugin").toFile()
        val contrib = object : GenericUiExtensionContributor {
            override val id: String = "wave6-plugin-contrib"
            override val extensionModulePath: String = ":extensions:custom:wave6plug"
            override fun contributeMavenDependencies(context: ExtensionBuildContext): List<ExtensionMavenDependencySpec> = listOf(
                ExtensionMavenDependencySpec(GenericUiVariantScope.COMMON, "com.w6", "common-lib", "1.0.0"),
                ExtensionMavenDependencySpec(GenericUiVariantScope.DESKTOP_COMMON, "com.w6", "desk-lib", "1.0.0", classifier = "natives-linux"),
                ExtensionMavenDependencySpec(GenericUiVariantScope.ANDROID, "com.w6", "android-lib", "1.0.0"),
                ExtensionMavenDependencySpec(GenericUiVariantScope.COMMON, "com.w6", "explicit-lib", "1.0.0", configurationName = "customExplicitImpl")
            )
            override fun contributeNativeBundles(context: ExtensionBuildContext): List<ExtensionNativeBundleSpec> = listOf(
                ExtensionNativeBundleSpec("w6bundle", "w6kind", "bundleGenericUiWave6", "Wave6 custom bundle", "generated/genericui/nativeBundle/w6")
            )
            override fun contributeThemeScss(context: ExtensionBuildContext): String = ".w6-theme { color: #123456; }"
        }
        GenericUiExtensionContributorRegistry.register(contrib)
        try {
            val rootDir = File(tempRoot, "root").apply { mkdirs() }
            val appDir = File(rootDir, "app").apply { mkdirs() }
            File(appDir, "src/commonMain/kotlin/com/w6/AppMain.kt").apply {
                parentFile.mkdirs()
                writeText(
                    """
                    package com.w6
                    @com.nexustools.genericui.component.fragment.MainAppFragment
                    class AppMain
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            File(appDir, "src/commonMain/resources/styles/theme.scss").apply {
                parentFile.mkdirs()
                writeText(".w6-root { color: red; }", Charsets.UTF_8)
            }
            val commonModDir = File(rootDir, "common").apply {
                mkdirs()
                File(this, "build.gradle.kts").writeText("// synthetic common module", Charsets.UTF_8)
                File(this, "build/generated/genericui/module-resources/resources/META-INF/genericui/module-resources").mkdirs()
            }
            val dslModDir = File(rootDir, "extensions/ui/dsl").apply { mkdirs() }
            val extDslDir = File(rootDir, "extensions/custom/wave6plug").apply {
                mkdirs()
                File(this, "META-INF/genericui/extensions").mkdirs()
            }
            File(rootDir, "extensions/graphics/sample/build/generated/genericui/module-resources/resources/META-INF/genericui/module-resources").mkdirs()
            expect(commonModDir.isDirectory && dslModDir.isDirectory && extDslDir.isDirectory).toBe(true)

            val rootProject = ProjectBuilder.builder().withProjectDir(rootDir).withName("GenericUI").build()
            val commonProj = ProjectBuilder.builder().withParent(rootProject).withName("common").withProjectDir(commonModDir).build()
            val dslProj = ProjectBuilder.builder().withParent(rootProject).withName("dsl").withProjectDir(dslModDir).build()
            val appProject = ProjectBuilder.builder().withParent(rootProject).withName("app").withProjectDir(appDir).build()
            appProject.group = "com.w6.app"
            appProject.version = "2.5.0"

            // Register configurations simulating KMP + Android + Swing + Web
            val configNames = listOf(
                "commonMainImplementation", "commonTestImplementation",
                "desktopCommonImplementation", "desktopMainImplementation",
                "nativeDesktopMainImplementation", "swingMainImplementation",
                "jvmMainImplementation", "jvmMainRuntimeOnly",
                "androidMainImplementation", "androidHostTestImplementation",
                "jsMainImplementation", "wasmJsMainImplementation",
                "customExplicitImpl"
            )
            configNames.forEach { appProject.configurations.create(it) }
            appProject.dependencies.add("commonMainImplementation", commonProj)
            appProject.dependencies.add("commonMainImplementation", dslProj)

            // Lifecycle tasks that plugin hooks into
            appProject.tasks.register("jsProcessResources", Copy::class.java)
            appProject.tasks.register("wasmJsProcessResources", Copy::class.java)
            appProject.tasks.register("jsBrowserDevelopmentWebpack")
            appProject.tasks.register("compileKotlinJvm")
            appProject.tasks.register("processResources")
            appProject.tasks.register("linkDebugExecutableLinuxX64")
            appProject.tasks.register("jvmTest", Test::class.java)
            val swingJestTask = appProject.tasks.register(
                "jestElectricRunnerSwing",
                com.nexustools.knode.jest.gradle.KJestExecTask::class.java
            ).get()

            // Apply plugin and configure genericUi
            val plugin = GenericUiGradlePlugin()
            plugin.apply(appProject)
            val guiExt = appProject.extensions.getByType(GenericUiExtension::class.java)
            guiExt.includeCommon = true
            guiExt.backends {
                swing {
                    useLwjglGL = true
                    useVulkan = true
                    targetClassifiers.clear()
                    targetClassifiers.addAll(listOf(OsArchClassifier.MACOS_ARM64, OsArchClassifier.WINDOWS_X64))
                }
                android()
                web()
                linux()
                gtk()
            }
            guiExt.graphics {
                bundleAngleOnWindows = true
                bundleMoltenVkOnApple = true
                bundleShaderc = true
                bundleVlcOnDesktop = true
            }
            guiExt.styles {
                compileSass = true
                precompileToKotlin = true
                generateWebCss = true
                sourceDir = "src/commonMain/resources/styles"
            }
            guiExt.testing {
                enabled = true
                perTestTimeoutMs = 15_000L
                testTimeoutSeconds = 90L
            }
            guiExt.knode {
                generateBootstrap = true
            }
            guiExt.extensions {
                custom(":extensions:custom:wave6plug")
                schema()
                serviceWorker()
            }

            // Trigger KNode/GenericUI afterEvaluate lifecycle
            val knodeExt = appProject.extensions.getByType(com.nexustools.knode.gradle.KNodeExtension::class.java)
            val bootstrapTaskProvider = appProject.tasks.named("generateKNodeBootstrap", com.nexustools.knode.gradle.KNodeGeneratedBootstrapTask::class.java)

            val onAfterEvalMethod = GenericUiGradlePlugin::class.java.getDeclaredMethod(
                "onAfterEvaluate",
                Project::class.java,
                com.nexustools.knode.gradle.KNodeExtension::class.java,
                File::class.java,
                org.gradle.api.tasks.TaskProvider::class.java
            ).apply { isAccessible = true }
            onAfterEvalMethod.invoke(
                plugin,
                appProject,
                knodeExt,
                File(appDir, "build/generated/knode/bootstrap"),
                bootstrapTaskProvider
            )
            val kjestExt = appProject.extensions.getByType(com.nexustools.knode.jest.gradle.KJestExtension::class.java)
            expect(kjestExt.timeoutMs.get()).toBe(15_000L)
            expect(kjestExt.taskTimeoutSeconds.get()).toBe(90L)
            expect(kjestExt.taskPrefix.get()).toBe("jestElectricRunner")
            expect(appProject.tasks.findByName("verifyGenericUiJestOnlyTests") != null).toBe(true)

            // Wire generated sources/resources onto the real KMP 'kotlin' extension registered by ensureKotlinMultiplatformApplied
            val realKotlinExt = appProject.extensions.getByName("kotlin")
            val realSsContainer = realKotlinExt.javaClass.getMethod("getSourceSets")
                .invoke(realKotlinExt) as org.gradle.api.NamedDomainObjectContainer<*>
            val wireResMethod = GenericUiGradlePlugin::class.java.getDeclaredMethod(
                "wireGeneratedResourceKotlinSources",
                Project::class.java,
                GenericUiExtension::class.java,
                String::class.java
            ).apply { isAccessible = true }
            wireResMethod.invoke(plugin, appProject, guiExt, "compileGenericUiResources")

            val wireSassMethod = GenericUiGradlePlugin::class.java.getDeclaredMethod(
                "wirePrecompiledSassKotlinSources",
                Project::class.java,
                GenericUiExtension::class.java,
                String::class.java
            ).apply { isAccessible = true }
            wireSassMethod.invoke(plugin, appProject, guiExt, "compileGenericUiSass")

            val wireWebCssMethod = GenericUiGradlePlugin::class.java.getDeclaredMethod(
                "wireGeneratedWebCssResources",
                Project::class.java,
                GenericUiExtension::class.java,
                String::class.java
            ).apply { isAccessible = true }
            wireWebCssMethod.invoke(plugin, appProject, guiExt, "compileGenericUiSass")

            val commonMainSs = realSsContainer.getByName("commonMain")
            val systemMainSs = realSsContainer.getByName("systemMain")
            val jsMainSs = realSsContainer.getByName("jsMain")
            val commonKotlinDirs = (commonMainSs.javaClass.getMethod("getKotlin").invoke(commonMainSs) as org.gradle.api.file.SourceDirectorySet).srcDirs
            val systemKotlinDirs = (systemMainSs.javaClass.getMethod("getKotlin").invoke(systemMainSs) as org.gradle.api.file.SourceDirectorySet).srcDirs
            val jsResourceDirs = (jsMainSs.javaClass.getMethod("getResources").invoke(jsMainSs) as org.gradle.api.file.SourceDirectorySet).srcDirs
            expect(commonKotlinDirs.any { it.invariantSeparatorsPath.contains("generated/genericui/resources/kotlin/commonMain") }).toBe(true)
            expect(systemKotlinDirs.isNotEmpty()).toBe(true)
            expect(jsResourceDirs.any { it.invariantSeparatorsPath.contains("generated/genericui") }).toBe(true)

            // Verify generated tasks & provider evaluations
            val printTask = appProject.tasks.getByName("printGenericUiConfig")
            printTask.actions.forEach { it.execute(printTask) }

            val angleTask = appProject.tasks.getByName("bundleGenericUiAngle") as GenericUiNativeBundleTask
            expect(angleTask.bundleEnabled.get()).toBe(true)
            expect(angleTask.options.get().isNotEmpty()).toBe(true)
            expect(angleTask.targetClassifiers.get().size).toBe(2)

            val vulkanTask = appProject.tasks.getByName("bundleGenericUiVulkan") as GenericUiNativeBundleTask
            expect(vulkanTask.bundleEnabled.get()).toBe(true)
            expect(vulkanTask.options.get().isNotEmpty()).toBe(true)

            val vlcTask = appProject.tasks.getByName("bundleGenericUiVlc") as GenericUiNativeBundleTask
            expect(vlcTask.options.get().containsKey(GenericUiNativeBundleTask.OPT_VLC_HDR_TONEMAPPING)).toBe(true)

            val genBinCodecs = appProject.tasks.getByName("generateGenericUiBinaryCodecs") as GenericUiGenerateBinaryCodecsTask
            expect(genBinCodecs.sourceDirectories.get().isNotEmpty()).toBe(true)
            expect(genBinCodecs.sourceFiles.files.any { it.name == "AppMain.kt" }).toBe(true)

            val genSchemas = appProject.tasks.getByName("generateGenericUiSchemas") as GenericUiCodegenTask
            expect(genSchemas.codegenEnabled.get()).toBe(true)
            expect(genSchemas.sourceDirectories.get().isNotEmpty()).toBe(true)
            expect(genSchemas.configuredRegistrarPackage.get()).toBe("")

            val genSw = appProject.tasks.getByName("generateGenericUiServiceWorkerCodecs") as GenericUiCodegenTask
            expect(genSw.codegenEnabled.get()).toBe(true)
            expect(genSw.configuredRegistrarPackage.get()).toBe("")

            // Verify LWJGL + Maven deps wired
            val jvmImplDeps = appProject.configurations.getByName("jvmMainImplementation").dependencies.map { "${it.group}:${it.name}" }
            expect(jvmImplDeps.contains("org.lwjgl:lwjgl")).toBe(true)
            expect(jvmImplDeps.contains("org.lwjgl:lwjgl-vulkan")).toBe(true)
            expect(jvmImplDeps.contains("org.lwjgl:lwjgl-shaderc")).toBe(true)
            expect(jvmImplDeps.contains("org.lwjgl:lwjgl-vma")).toBe(true)
            val explicitDeps = appProject.configurations.getByName("customExplicitImpl").dependencies.map { "${it.group}:${it.name}" }
            expect(explicitDeps.contains("com.w6:explicit-lib")).toBe(true)

            // Verify resolveModuleDependency branches
            expect(plugin.resolveModuleDependency(appProject, ":app", "1.0")).toBeNull()
            expect(plugin.resolveModuleDependency(appProject, ":extensions:missing:dsl", "1.0")).toBeNull()
            expect(plugin.resolveModuleDependency(appProject, ":extensions:custom:other", "1.0")).toEqual("com.nexustools.genericui.extensions.custom:other:1.0")

            // Exercise private helper methods on GenericUiGradlePlugin
            val resolveUpstreamMethod = GenericUiGradlePlugin::class.java.getDeclaredMethod("resolveUpstreamResourceManifestPaths", Project::class.java)
                .apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val upstreamPaths = resolveUpstreamMethod.invoke(plugin, appProject) as List<String>
            expect(upstreamPaths.isNotEmpty()).toBe(true)

            val themeFqnMethod = GenericUiGradlePlugin::class.java.getDeclaredMethod(
                "resolveGeneratedThemeStyleSheetObjectFqn",
                Project::class.java,
                GenericUiExtension::class.java
            ).apply { isAccessible = true }
            val themeFqn = themeFqnMethod.invoke(plugin, appProject, guiExt) as String
            expect(themeFqn.endsWith(GenericUiSassCompileTask.GENERATED_THEME_STYLESHEET_OBJECT_NAME)).toBe(true)

            val wireSchemaMethod = GenericUiGradlePlugin::class.java.getDeclaredMethod(
                "wireGeneratedSchemaKotlinSources",
                Project::class.java,
                GenericUiExtension::class.java,
                String::class.java
            ).apply { isAccessible = true }
            val desktopSchemaExt = GenericUiExtension().apply {
                backends.linux()
                extensions.webView()
            }
            wireSchemaMethod.invoke(plugin, appProject, desktopSchemaExt, "generateGenericUiSchemas")

            val jvmTestTask = appProject.tasks.getByName("jvmTest") as Test
            expect(jvmTestTask.enabled).toBe(false)
            expect(swingJestTask.extraJvmArgs.get().any { it.startsWith("-Dgenericui.appDescriptorClass=") }).toBe(true)
        } finally {
            GenericUiExtensionContributorRegistry.unregister(contrib)
            tempRoot.deleteRecursively()
        }
    }

    it("GenericUiMultiplatformConfigurator covers sourceSet fallbacks, macOS .app assembly, Windows/Linux staging, iOS/Android/JS reflection, and Daemon co-bundling", timeoutMs = 60_000L) {
        val tempRoot = Files.createTempDirectory("wave6-kmp-configurator").toFile()
        try {
            val rootDir = File(tempRoot, "root").apply { mkdirs() }
            val appDir = File(rootDir, "app").apply { mkdirs() }
            val daemonDir = File(rootDir, "daemon").apply { mkdirs() }
            val rootProj = ProjectBuilder.builder().withProjectDir(rootDir).withName("root").build()
            val appProj = ProjectBuilder.builder().withParent(rootProj).withName("app").withProjectDir(appDir).build()
            val daemonProj = ProjectBuilder.builder().withParent(rootProj).withName("daemon").withProjectDir(daemonDir).build()
            appProj.group = "com.w6"
            appProj.version = "1.2.3"

            // Create configurations & kotlin container for applySourceSetDependencies fallback paths
            val cfgNames = listOf(
                "commonMainImplementation", "commonTestImplementation",
                "linuxMainImplementation", "nativeDesktopMainImplementation",
                "desktopMainImplementation", "systemMainImplementation",
                "mobileMainImplementation", "appleMainImplementation",
                "iosCommonImplementation", "ipadosMainImplementation",
                "jvmCommonImplementation", "jvmMainImplementation"
            )
            cfgNames.forEach { appProj.configurations.create(it) }
            val kotlinExt = buildWave6FakeKotlinContainer(
                appProj,
                listOf("commonMain", "systemMain", "appleMain", "jvmCommon", "iosCommon", "macosMain", "linuxMain", "nativeDesktopMain", "desktopMain", "mobileMain")
            )
            appProj.extensions.add("kotlin", kotlinExt)

            // Populate extraProperties for EXTRA_GENERATED_KOTLIN_DIRS, EXTRA_EXTERNAL_DEPENDENCIES, EXTRA_DEPENDENCY_BUILD_TASKS
            val genExtraDir = File(appDir, "build/gen-extra").apply { mkdirs() }
            appProj.extensions.extraProperties.set(
                GenericUiMultiplatformConfigurator.EXTRA_GENERATED_KOTLIN_DIRS,
                listOf("commonMain" to genExtraDir)
            )
            appProj.extensions.extraProperties.set(
                GenericUiMultiplatformConfigurator.EXTRA_EXTERNAL_DEPENDENCIES,
                listOf("commonMain" to "com.w6:extra-ext:1.0.0")
            )
            val depBuildTask = appProj.tasks.register("wave6DepBuild").get()
            appProj.extensions.extraProperties.set(
                GenericUiMultiplatformConfigurator.EXTRA_DEPENDENCY_BUILD_TASKS,
                listOf("wave6DepBuild", depBuildTask)
            )

            val ext = GenericUiExtension().apply {
                includeCoroutines = true
                testing.enabled = true
                application {
                    baseName = "Wave6App"
                    desktop {
                        appName = "Wave6App"
                        appId = "com.w6.app"
                        macLocalNetworkUsageDescription = "LAN discovery"
                        macBonjourServices.clear()
                        macBonjourServices.add("_w6._tcp")
                    }
                }
                backends {
                    windows()
                    macos()
                    linux()
                    gtk()
                    kde()
                    web()
                }
                extensions {
                    media()
                    gpu()
                    daemonGui {
                        daemonBinaryProject = ":daemon"
                        daemonId = "w6daemon"
                        daemonExecutableName = "w6daemon"
                        daemonDisplayName = "W6 Daemon"
                        coBundleDaemon = true
                        autoStartOnLogin = true
                    }
                }
                sourceSets {
                    common { kotlinSrcDir("src/c/kt"); resourcesSrcDir("src/c/res"); implementation("com.w6:c:1") }
                    systemCommon { implementation("com.w6:sys:1") }
                    appleCommon { implementation("com.w6:app:1") }
                    jvmCommon { implementation("com.w6:jvmc:1") }
                    iosCommon { implementation("com.w6:iosc:1") }
                    macMain { implementation("com.w6:mac:1") }
                    linuxCommon { implementation("com.w6:lin:1") }
                    nativeDesktopCommon { implementation("com.w6:nd:1") }
                    desktopCommon { implementation("com.w6:dc:1") }
                    mobileCommon { implementation("com.w6:mob:1") }
                    ipados { implementation("com.w6:ipad:1") }
                    maybeCreate("unknownCustomSet").apply { implementation("com.w6:unk:1") }
                }
            }

            GenericUiMultiplatformConfigurator.applySourceSetDependencies(appProj, ext)
            expect(GenericUiMultiplatformConfigurator.resolveCompanionDependencyBuildTasks(appProj, ext).isNotEmpty()).toBe(true)

            // Daemon co-bundle tasks & staging
            daemonProj.tasks.register("linkDebugExecutableLinuxX64")
            daemonProj.tasks.register("assemble")
            val daemonBinDir = File(daemonProj.layout.buildDirectory.asFile.get(), "bin/linuxX64/debugExecutable").apply {
                mkdirs()
                File(this, "w6daemon.kexe").writeBytes(byteArrayOf(0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte()))
            }
            expect(daemonBinDir.isDirectory).toBe(true)

            val compCls = GenericUiMultiplatformConfigurator.Companion::class.java
            val resolveDaemonTasksMethod = compCls.getDeclaredMethod(
                "resolveDaemonCoBundleTasks",
                Project::class.java,
                GenericUiExtension::class.java,
                List::class.java
            ).apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val daemonTasks = resolveDaemonTasksMethod.invoke(
                GenericUiMultiplatformConfigurator.Companion,
                appProj,
                ext,
                listOf("linkDebugExecutableLinuxX64")
            ) as List<Any>
            expect(daemonTasks.size).toBe(1)

            val stageDaemonMethod = compCls.getDeclaredMethod(
                "stageDaemonCoBundleIntoDesktopDist",
                Project::class.java,
                GenericUiExtension::class.java,
                String::class.java,
                File::class.java,
                List::class.java,
                String::class.java
            ).apply { isAccessible = true }
            val distDir = File(tempRoot, "dist-daemon").apply { mkdirs() }
            stageDaemonMethod.invoke(
                GenericUiMultiplatformConfigurator.Companion,
                appProj,
                ext,
                "linux/x64/development",
                distDir,
                listOf("bin/linuxX64/debugExecutable"),
                "developmentLinuxX64"
            )
            expect(File(distDir, "w6daemon").isFile).toBe(true)
            expect(File(distDir, "daemongui-autostart.json").isFile).toBe(true)
            expect(File(appProj.layout.buildDirectory.asFile.get(), "generated/genericui/daemongui/linux/x64/development/daemongui-bundle.properties").isFile).toBe(true)

            // registerBuildTargetTasks across Windows/macOS/Linux/GTK/KDE/Web
            appProj.tasks.register("bundleGenericUiVlc")
            appProj.tasks.register("bundleGenericUiAngle")
            appProj.tasks.register("bundleGenericUiVulkan")
            appProj.tasks.register("prepareGenericUiDesktopResources")
            appProj.tasks.register("compileGenericUiResources")
            GenericUiMultiplatformConfigurator.registerBuildTargetTasks(appProj, ext)
            expect(appProj.tasks.findByName("developmentWindowsX64")).toBeNotNull()
            expect(appProj.tasks.findByName("developmentMacArm64")).toBeNotNull()
            expect(appProj.tasks.findByName("developmentLinuxGtkX64")).toBeNotNull()
            expect(appProj.tasks.findByName("developmentLinuxKdeX64")).toBeNotNull()
            expect(appProj.tasks.findByName("developmentWeb")).toBeNotNull()
            expect(appProj.tasks.findByName("packageGenericUiWebJsTestDistribution")).toBeNotNull()
            expect(appProj.tasks.findByName("packageGenericUiWebWasmJsTestDistribution")).toBeNotNull()

            // Reflection exercises for configureJsTarget, configureIosFrameworks, configureAndroidTargetIfPresent, configureHostTest, invokeNoArg
            val cfgJsMethod = compCls.getDeclaredMethod("configureJsTarget", Any::class.java, GenericUiApplicationConfig::class.java)
                .apply { isAccessible = true }
            val fakeJs = Wave6FakeJsTarget()
            cfgJsMethod.invoke(GenericUiMultiplatformConfigurator.Companion, fakeJs, ext.application)
            expect(fakeJs.browserCalled && fakeJs.nodejsCalled && fakeJs.executableCalled).toBe(true)

            val cfgIosMethod = compCls.getDeclaredMethod("configureIosFrameworks", Project::class.java, GenericUiExtension::class.java, List::class.java)
                .apply { isAccessible = true }
            val iosNew = Wave6FakeIosTarget(appProj, preloadFrameworks = false)
            val iosPre = Wave6FakeIosTarget(appProj, preloadFrameworks = true)
            ext.backends.iosEnabled = true
            ext.backends.ipadosEnabled = true
            cfgIosMethod.invoke(GenericUiMultiplatformConfigurator.Companion, appProj, ext, listOf(iosNew, iosPre))
            expect(iosNew.createdFrameworks.isNotEmpty()).toBe(true)
            expect(iosPre.createdFrameworks.isNotEmpty()).toBe(true)

            val cfgHostTestMethod = compCls.getDeclaredMethod("configureHostTest", Any::class.java).apply { isAccessible = true }
            val androidAction = Wave6FakeAndroidTargetAction()
            val androidFn1 = Wave6FakeAndroidTargetFunction1()
            val androidNoArg = Wave6FakeAndroidTargetNoArg()
            cfgHostTestMethod.invoke(GenericUiMultiplatformConfigurator.Companion, androidAction)
            cfgHostTestMethod.invoke(GenericUiMultiplatformConfigurator.Companion, androidFn1)
            cfgHostTestMethod.invoke(GenericUiMultiplatformConfigurator.Companion, androidNoArg)
            expect(androidAction.hostTestBuilder.includeAndroidResourcesFlag).toBe(true)
            expect(androidFn1.hostTestBuilder.returnDefaultValuesFlag).toBe(true)
            expect(androidNoArg.hostTestCalled).toBe(true)

            val dependsOnIfNotMethod = compCls.getDeclaredMethod("dependsOnIfNotConnected", Any::class.java, Any::class.java)
                .apply { isAccessible = true }
            val ssChild = kotlinExt.sourceSets.getByName("commonMain")
            val ssParent = kotlinExt.sourceSets.getByName("systemMain")
            dependsOnIfNotMethod.invoke(GenericUiMultiplatformConfigurator.Companion, ssChild, ssParent)
            dependsOnIfNotMethod.invoke(GenericUiMultiplatformConfigurator.Companion, ssChild, ssParent)
            dependsOnIfNotMethod.invoke(GenericUiMultiplatformConfigurator.Companion, ssChild, ssChild)
            expect(ssChild.dependsOnSet.size).toBe(1)

            // stageWindowsNativeExtensionBundles & stageLinuxNativeExtensionBundles
            val bDir = File(tempRoot, "fake-build").apply { mkdirs() }
            File(bDir, "generated/genericui/nativeBundle/vlc/windows/plugins").mkdirs()
            File(bDir, "generated/genericui/nativeBundle/gpu/windows").mkdirs()
            File(bDir, "generated/genericui/nativeBundle/vlc/linux").mkdirs()
            File(bDir, "generated/genericui/nativeBundle/gpu/linux").mkdirs()
            File(bDir, "generated/genericui/nativeBundle/vlc/windows/libvlc.dll").writeBytes(wave6WriteMinimalPe())
            File(bDir, "generated/genericui/nativeBundle/gpu/windows/libEGL.dll").writeBytes(wave6WriteMinimalPe())
            File(bDir, "generated/genericui/nativeBundle/vlc/linux/libvlc.so.5").writeBytes(byteArrayOf(0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte()))
            File(bDir, "generated/genericui/nativeBundle/gpu/linux/libEGL.so").writeBytes(byteArrayOf(0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte()))

            val winDist = File(tempRoot, "win-dist").apply {
                mkdirs()
                File(this, "stale.dll.a").writeText("stale")
                File(this, "legacyHelper.exe").writeText("legacy")
                File(this, "gui").mkdirs()
            }
            GenericUiMultiplatformConfigurator.stageWindowsNativeExtensionBundles(
                buildDir = bDir,
                distDir = winDist,
                candidateBinDirs = emptyList(),
                mode = "development",
                mediaEnabled = true,
                gpuEnabled = true,
                legacySecondaryBinaryNames = setOf("legacyHelper")
            )
            expect(File(winDist, "libvlc.dll").isFile).toBe(true)
            expect(File(winDist, "stale.dll.a").exists()).toBe(false)
            expect(File(winDist, "legacyHelper.exe").exists()).toBe(false)

            val linuxDist = File(tempRoot, "linux-dist").apply { mkdirs() }
            val stageLinuxMethod = compCls.getDeclaredMethod(
                "stageLinuxNativeExtensionBundles",
                File::class.java, File::class.java, List::class.java, String::class.java,
                Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType, Set::class.java
            ).apply { isAccessible = true }
            stageLinuxMethod.invoke(
                GenericUiMultiplatformConfigurator.Companion,
                bDir, linuxDist, emptyList<File>(), "development", true, true, emptySet<String>()
            )
            expect(File(linuxDist, "libvlc.so.5").isFile).toBe(true)
            expect(File(linuxDist, "libEGL.so").isFile).toBe(true)

            // assembleMacosAppBundle (missing primaryExe -> placeholder MachO + Info.plist + helper .app + VLC + GPU + icns)
            File(bDir, "generated/genericui/desktop-resources/macos").mkdirs()
            File(bDir, "generated/genericui/desktop-resources/macos/icon.icns").writeBytes(byteArrayOf(1, 2, 3, 4))
            File(bDir, "generated/genericui/nativeBundle/vlc/macos/opus_fix_plugins").mkdirs()
            File(bDir, "generated/genericui/nativeBundle/vlc/macos/opus_fix_plugins/fix.dylib").writeBytes(byteArrayOf(1, 2))
            File(bDir, "generated/genericui/nativeBundle/vlc/macos/libvlc.5.dylib").writeBytes(byteArrayOf(1, 2))
            File(bDir, "generated/genericui/nativeBundle/gpu/macos").mkdirs()
            File(bDir, "generated/genericui/nativeBundle/gpu/macos/MoltenVK_icd.json").writeText("{}")
            File(bDir, "generated/genericui/nativeBundle/gpu/macos/libMoltenVK.dylib").writeBytes(byteArrayOf(1, 2))

            val macBinDir = File(bDir, "bin/macosArm64/debugExecutable").apply {
                mkdirs()
                File(this, "w6-helper.kexe").writeBytes(byteArrayOf(0xCF.toByte(), 0xFA.toByte(), 0xED.toByte(), 0xFE.toByte()))
                File(this, "w6-sidecar.kexe").writeBytes(byteArrayOf(1, 2, 3))
            }
            val macDist = File(tempRoot, "mac-dist").apply {
                mkdirs()
                File(this, "stale.dylib").writeBytes(byteArrayOf(1))
            }
            val assembleMacMethod = compCls.getDeclaredMethod(
                "assembleMacosAppBundle",
                Project::class.java, GenericUiExtension::class.java, File::class.java, File::class.java,
                List::class.java, String::class.java, Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType, List::class.java
            ).apply { isAccessible = true }
            val secExes = listOf(
                SecondaryDesktopExecutableContribution(
                    binaryBaseName = "w6-helper",
                    entryPointFqn = "com.w6.Helper.main",
                    macosHelperBundleSuffix = "Helper",
                    macosHelperBundleIdSuffix = "helper",
                    macosHelperLsUiElement = true,
                    legacyBinaryBaseNames = listOf("old-helper")
                ),
                SecondaryDesktopExecutableContribution(
                    binaryBaseName = "w6-sidecar",
                    entryPointFqn = "com.w6.Sidecar.main"
                )
            )
            assembleMacMethod.invoke(
                GenericUiMultiplatformConfigurator.Companion,
                appProj, ext, bDir, macDist, listOf(macBinDir), "development", true, true, secExes
            )
            val appBundle = File(macDist, "Wave6App.app")
            expect(File(appBundle, "Contents/MacOS/Wave6App").isFile).toBe(true)
            expect(File(appBundle, "Contents/Info.plist").readText().contains("NSBonjourServices")).toBe(true)
            expect(File(appBundle, "Contents/Helpers/Wave6App Helper.app/Contents/Info.plist").isFile).toBe(true)
            expect(File(appBundle, "Contents/Resources/vulkan/icd.d/MoltenVK_icd.json").isFile).toBe(true)
            expect(File(appBundle, "Contents/Resources/icon.icns").isFile).toBe(true)
            expect(File(macDist, "stale.dylib").exists()).toBe(false)

            val isMachOMethod = compCls.getDeclaredMethod("isMachOBinary", File::class.java).apply { isAccessible = true }
            expect(isMachOMethod.invoke(GenericUiMultiplatformConfigurator.Companion, File(appBundle, "Contents/MacOS/Wave6App"))).toBe(true)
            expect(isMachOMethod.invoke(GenericUiMultiplatformConfigurator.Companion, File(appBundle, "Contents/Info.plist"))).toBe(false)
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
