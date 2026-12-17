package com.nexustools.genericui.plugin

import com.nexustools.knode.jest.gradle.KJestCoverageConfigurator
import com.nexustools.knode.jest.gradle.KJestCustomAndroidCompileTask
import com.nexustools.knode.jest.gradle.KJestExecTask
import com.nexustools.knode.jest.gradle.KJestExtension
import com.nexustools.knode.jest.gradle.KJestSourceSetHierarchyConfigurator
import com.nexustools.knode.jest.gradle.KJestTestDiscoveryTask
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.attributes.Attribute
import org.gradle.api.attributes.Category
import org.gradle.api.attributes.LibraryElements
import org.gradle.api.attributes.Usage
import org.gradle.api.attributes.java.TargetJvmEnvironment
import org.gradle.api.file.FileCollection
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.testing.AbstractTestTask
import org.gradle.api.tasks.testing.Test
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType
import org.jetbrains.kotlin.gradle.targets.js.dsl.KotlinJsBinaryMode
import org.jetbrains.kotlin.gradle.targets.js.ir.KotlinJsIrTarget
import java.io.File
import java.time.Duration

/**
 * Configures the canonical `jestElectricRunner(Platform)(Arch)?` execution matrix, discovery tasks,
 * JaCoCo coverage report, Swing WebView browser runners, and legacy test task disabling for projects
 * applying [GenericUiGradlePlugin].
 */
object GenericUiJestRunnerConfigurator {

    private const val VERIFICATION_GROUP = "verification"
    private const val GENERATED_MAIN_CLASS = "com.nexustools.knode.jest.generated.GeneratedKJestMainKt"
    private const val GENERATED_ELECTRIC_MAIN_CLASS =
        "com.nexustools.knode.jest.generated.electric.GeneratedKJestMainKt"
    private const val GENERATED_MAIN_ENTRY = "com.nexustools.knode.jest.generated.main"
    private const val ROBOLECTRIC_BOOTSTRAP_MAIN_CLASS =
        "com.nexustools.genericui.tests.android.RoboElectricBootstrapMain"
    private const val WEB_RUNNER_RUNTIME_CONFIG = "genericUiWebRunnerRuntime"
    private const val KOTLIN_TEST_REPORT_CLASS = "org.jetbrains.kotlin.gradle.testing.internal.KotlinTestReport"

    private val LEGACY_TEST_TASK_NAMES = setOf(
        "test",
        "jvmTest",
        "allTests",
        "checkLegacyTest",
        "androidHostTest",
        "androidConnectedCheck",
        "androidDeviceCheck",
        "testAndroidHostTest",
        "testDebugUnitTest",
        "testReleaseUnitTest",
        "jsTest",
        "jsNodeTest",
        "jsBrowserTest",
        "wasmJsTest",
        "wasmJsNodeTest",
        "wasmJsBrowserTest",
        "mingwX64Test",
        "linuxX64Test",
        "linuxArm64Test",
        "macosArm64Test",
        "macosX64Test",
        "iosSimulatorArm64Test",
        "iosArm64Test",
        "iosX64Test",
        "windowsVisualTest",
        "runJestElectricWindowsVisualTest"
    )

    fun configure(project: Project, extension: GenericUiExtension) {
        disableLegacyTestTasks(project)
        if (extension.testing.forbidLegacyJUnit) {
            GenericUiGradlePlugin.ensureVerifyGenericUiJestOnlyTestsTask(project)
        }
        if (!extension.testing.enabled) {
            rewireCheckLifecycle(project, aggregateTask = null, extension = extension)
            return
        }

        val kjestExtension = project.extensions.findByType(KJestExtension::class.java)
        val aggregateTask = ensureTask(
            project = project,
            name = GenericUiGradlePlugin.GENERICUI_JEST_TASK_PREFIX,
            description = "Runs all host-runnable GenericUI JestElectricRunner tests across enabled backends."
        )
        val cliArgsProvider = buildCliArgsProvider(project, extension, kjestExtension)
        val timeoutSecondsProvider = project.provider { extension.testing.testTimeoutSeconds.coerceAtLeast(10L) }
        val projectDirPath = project.projectDir.absolutePath
        val backends = extension.backends

        val kmp = project.extensions.findByName("kotlin") as? KotlinMultiplatformExtension
        val jvmExecTasks = mutableListOf<TaskProvider<KJestExecTask>>()

        if (kmp != null) {
            configureJvmBackends(
                project = project,
                kmp = kmp,
                extension = extension,
                aggregateTask = aggregateTask,
                cliArgsProvider = cliArgsProvider,
                timeoutSecondsProvider = timeoutSecondsProvider,
                projectDirPath = projectDirPath,
                jvmExecTasks = jvmExecTasks
            )
            if (backends.androidEnabled) {
                configureAndroidBackend(
                    project = project,
                    kmp = kmp,
                    extension = extension,
                    aggregateTask = aggregateTask,
                    cliArgsProvider = cliArgsProvider,
                    timeoutSecondsProvider = timeoutSecondsProvider,
                    projectDirPath = projectDirPath,
                    jvmExecTasks = jvmExecTasks
                )
            }
            configureWindowsBackends(
                project = project,
                kmp = kmp,
                extension = extension,
                aggregateTask = aggregateTask,
                cliArgsProvider = cliArgsProvider,
                timeoutSecondsProvider = timeoutSecondsProvider,
                projectDirPath = projectDirPath
            )
            configureMacosBackends(
                project = project,
                kmp = kmp,
                extension = extension,
                aggregateTask = aggregateTask,
                cliArgsProvider = cliArgsProvider,
                timeoutSecondsProvider = timeoutSecondsProvider,
                projectDirPath = projectDirPath
            )
            configureLinuxBackends(
                project = project,
                kmp = kmp,
                extension = extension,
                aggregateTask = aggregateTask,
                cliArgsProvider = cliArgsProvider,
                timeoutSecondsProvider = timeoutSecondsProvider,
                projectDirPath = projectDirPath
            )
            configureAppleMobileBackends(
                project = project,
                kmp = kmp,
                extension = extension,
                aggregateTask = aggregateTask,
                cliArgsProvider = cliArgsProvider,
                timeoutSecondsProvider = timeoutSecondsProvider,
                projectDirPath = projectDirPath
            )
            configureCursesAggregate(project, extension)
            configureWebAndNodeBackends(
                project = project,
                kmp = kmp,
                extension = extension,
                aggregateTask = aggregateTask,
                cliArgsProvider = cliArgsProvider,
                timeoutSecondsProvider = timeoutSecondsProvider,
                projectDirPath = projectDirPath
            )
        } else {
            val jvmExt = project.extensions.findByType(KotlinJvmProjectExtension::class.java)
            val jvmTarget = jvmExt?.target
            if (jvmTarget != null) {
                val mainComp = jvmTarget.compilations.getByName("main")
                val electricComp = jvmTarget.compilations.maybeCreate("jestElectricRunner").also { c ->
                    if (mainComp !in c.associatedCompilations) {
                        c.associateWith(mainComp)
                    }
                }
                val electricSs = electricComp.defaultSourceSet
                electricSs.kotlin.srcDir("src/jestElectricRunner/kotlin")
                electricSs.resources.srcDir("src/jestElectricRunner/resources")
                if (GenericUiMultiplatformConfigurator.resolveAllowLegacyTestSourceSets(project, extension)) {
                    val testComp = jvmTarget.compilations.findByName("test")
                    if (testComp != null) {
                        val testSs = testComp.defaultSourceSet
                        val ownK = electricSs.kotlin.srcDirs.toSet()
                        val ownR = electricSs.resources.srcDirs.toSet()
                        electricSs.kotlin.srcDirs(testSs.kotlin.srcDirs.filter { it !in ownK })
                        electricSs.resources.srcDirs(testSs.resources.srcDirs.filter { it !in ownR })
                        GenericUiMultiplatformConfigurator.bridgeLegacyConfigurations(
                            project = project,
                            legacySourceSetName = testSs.name,
                            electricSourceSetName = electricSs.name
                        )
                    }
                }
                KJestSourceSetHierarchyConfigurator.registerIdeaTestRoots(
                    project,
                    electricSs.kotlin.srcDirs.toList(),
                    electricSs.resources.srcDirs.toList()
                )
                val discoveryTask = ensureDiscoveryTask(
                    project = project,
                    suffix = "Jvm",
                    targetName = "jvm",
                    sourceCompilation = electricComp,
                    extension = extension,
                    kjestExtension = kjestExtension
                )
                attachDiscoverySourceOnce(electricComp, discoveryTask)
                if (backends.swingConfig.enabled) {
                    registerSwingJvmTask(
                        project = project,
                        extension = extension,
                        testComp = electricComp,
                        aggregateTask = aggregateTask,
                        cliArgsProvider = cliArgsProvider,
                        timeoutSecondsProvider = timeoutSecondsProvider,
                        projectDirPath = projectDirPath,
                        jvmExecTasks = jvmExecTasks
                    )
                }
                if (backends.cursesEnabled && backends.cursesConfig.enableJvm) {
                    registerCursesJvmTask(
                        project = project,
                        extension = extension,
                        testComp = electricComp,
                        aggregateTask = aggregateTask,
                        cliArgsProvider = cliArgsProvider,
                        timeoutSecondsProvider = timeoutSecondsProvider,
                        projectDirPath = projectDirPath,
                        jvmExecTasks = jvmExecTasks
                    )
                }
                configureCursesAggregate(project, extension)
            }
            configureWebAndNodeBackends(
                project = project,
                kmp = null,
                extension = extension,
                aggregateTask = aggregateTask,
                cliArgsProvider = cliArgsProvider,
                timeoutSecondsProvider = timeoutSecondsProvider,
                projectDirPath = projectDirPath
            )
        }

        configureCoverageReportTask(project, kjestExtension, jvmExecTasks)
        rewireCheckLifecycle(project, aggregateTask = aggregateTask, extension = extension)
        disableLegacyTestTasks(project)
    }

    private fun configureJvmBackends(
        project: Project,
        kmp: KotlinMultiplatformExtension,
        extension: GenericUiExtension,
        aggregateTask: TaskProvider<Task>,
        cliArgsProvider: Provider<List<String>>,
        timeoutSecondsProvider: Provider<Long>,
        projectDirPath: String,
        jvmExecTasks: MutableList<TaskProvider<KJestExecTask>>
    ) {
        val backends = extension.backends
        val wantSwing = backends.swingConfig.enabled
        val wantCursesJvm = backends.cursesEnabled && backends.cursesConfig.enableJvm
        if (!wantSwing && !wantCursesJvm) return

        val jvmTarget = kmp.targets.firstOrNull { it.platformType == KotlinPlatformType.jvm } ?: return
        val mainComp = jvmTarget.compilations.getByName("main")
        val electricComp = jvmTarget.compilations.maybeCreate("jestElectricRunner").also { c ->
            if (mainComp !in c.associatedCompilations) {
                c.associateWith(mainComp)
            }
        }
        val kjestExtension = project.extensions.findByType(KJestExtension::class.java)
        val discoveryTask = ensureDiscoveryTask(
            project = project,
            suffix = "Jvm",
            targetName = jvmTarget.name,
            sourceCompilation = electricComp,
            extension = extension,
            kjestExtension = kjestExtension
        )
        attachDiscoverySourceOnce(electricComp, discoveryTask)

        if (wantSwing) {
            registerSwingJvmTask(
                project = project,
                extension = extension,
                testComp = electricComp,
                aggregateTask = aggregateTask,
                cliArgsProvider = cliArgsProvider,
                timeoutSecondsProvider = timeoutSecondsProvider,
                projectDirPath = projectDirPath,
                jvmExecTasks = jvmExecTasks
            )
        }
        if (wantCursesJvm) {
            registerCursesJvmTask(
                project = project,
                extension = extension,
                testComp = electricComp,
                aggregateTask = aggregateTask,
                cliArgsProvider = cliArgsProvider,
                timeoutSecondsProvider = timeoutSecondsProvider,
                projectDirPath = projectDirPath,
                jvmExecTasks = jvmExecTasks
            )
        }
    }

    private fun registerSwingJvmTask(
        project: Project,
        extension: GenericUiExtension,
        testComp: KotlinCompilation<*>,
        aggregateTask: TaskProvider<Task>,
        cliArgsProvider: Provider<List<String>>,
        timeoutSecondsProvider: Provider<Long>,
        projectDirPath: String,
        jvmExecTasks: MutableList<TaskProvider<KJestExecTask>>
    ) {
        val taskName = "jestElectricRunnerSwing"
        val taskProvider = if (project.tasks.findByName(taskName) != null) {
            project.tasks.named(taskName, KJestExecTask::class.java)
        } else {
            project.tasks.register(taskName, KJestExecTask::class.java) {
                group = VERIFICATION_GROUP
                description = "Runs GenericUI JestElectricRunner tests on Java Swing (JVM)."
                executionMode.set(KJestExecTask.MODE_JVM)
                mainClassName.set(GENERATED_MAIN_CLASS)
                bootstrapMainClass.convention(mainClassName.orElse(KJestExecTask.DEFAULT_BOOTSTRAP_MAIN_CLASS))
                jvmClasspath.from(testComp.output.allOutputs)
                jvmClasspath.from(testComp.runtimeDependencyFiles)
                cliArgs.set(cliArgsProvider)
                workingDirPath.set(projectDirPath)
                junitXmlEnabled.set(true)
                junitXmlOutputDir.set(project.layout.buildDirectory.dir("test-results/$taskName"))
                timeout.set(timeoutSecondsProvider.map { Duration.ofSeconds(it) })
                environmentVariables.put("GENERICUI_SWING_BACKEND", "true")
                dependsOn(testComp.compileAllTaskName)
                dependsOn(project.provider {
                    listOf(
                        "generateGenericUiLaunchers",
                        "compileGenericUiResources",
                        "prepareGenericUiDesktopResources",
                        "compileGenericUiJniLibraries"
                    ).mapNotNull { project.tasks.findByName(it) }
                })
                if (extension.backends.windowsEnabled || isWindowsHost()) {
                    dependsOn(project.provider {
                        listOf("bundleGenericUiAngle", "bundleGenericUiVulkan", "bundleGenericUiVlc")
                            .mapNotNull { project.tasks.findByName(it) }
                    })
                }
            }
        }
        jvmExecTasks.add(taskProvider)
        aggregateTask.configure { dependsOn(taskProvider) }
    }

    private fun registerCursesJvmTask(
        project: Project,
        extension: GenericUiExtension,
        testComp: KotlinCompilation<*>,
        aggregateTask: TaskProvider<Task>,
        cliArgsProvider: Provider<List<String>>,
        timeoutSecondsProvider: Provider<Long>,
        projectDirPath: String,
        jvmExecTasks: MutableList<TaskProvider<KJestExecTask>>
    ) {
        val taskName = "jestElectricRunnerCursesJvm"
        val taskProvider = if (project.tasks.findByName(taskName) != null) {
            project.tasks.named(taskName, KJestExecTask::class.java)
        } else {
            project.tasks.register(taskName, KJestExecTask::class.java) {
                group = VERIFICATION_GROUP
                description = "Runs GenericUI JestElectricRunner tests on Curses Terminal UI (JVM)."
                executionMode.set(KJestExecTask.MODE_JVM)
                mainClassName.set(GENERATED_MAIN_CLASS)
                bootstrapMainClass.convention(mainClassName.orElse(KJestExecTask.DEFAULT_BOOTSTRAP_MAIN_CLASS))
                jvmClasspath.from(testComp.output.allOutputs)
                jvmClasspath.from(testComp.runtimeDependencyFiles)
                cliArgs.set(cliArgsProvider)
                workingDirPath.set(projectDirPath)
                junitXmlEnabled.set(true)
                junitXmlOutputDir.set(project.layout.buildDirectory.dir("test-results/$taskName"))
                timeout.set(timeoutSecondsProvider.map { Duration.ofSeconds(it) })
                environmentVariables.put("GENERICUI_CURSES_BACKEND", "true")
                dependsOn(testComp.compileAllTaskName)
                dependsOn(project.provider {
                    listOf(
                        "generateGenericUiLaunchers",
                        "compileGenericUiResources"
                    ).mapNotNull { project.tasks.findByName(it) }
                })
            }
        }
        jvmExecTasks.add(taskProvider)
        aggregateTask.configure { dependsOn(taskProvider) }
    }

    private fun configureAndroidBackend(
        project: Project,
        kmp: KotlinMultiplatformExtension,
        extension: GenericUiExtension,
        aggregateTask: TaskProvider<Task>,
        cliArgsProvider: Provider<List<String>>,
        timeoutSecondsProvider: Provider<Long>,
        projectDirPath: String,
        jvmExecTasks: MutableList<TaskProvider<KJestExecTask>>
    ) {
        val androidTarget = kmp.targets.firstOrNull {
            it.platformType == KotlinPlatformType.androidJvm || it.name == "android"
        } ?: return
        val hostTestComp = androidTarget.compilations.firstOrNull {
            it.name == "hostTest" || it.name == "androidHostTest" || it.name == "jestElectricRunner"
        } ?: return

        val kjestExtension = project.extensions.findByType(KJestExtension::class.java)
        val hasAgpKmpLibrary = project.plugins.hasPlugin("com.android.kotlin.multiplatform.library")
        val taskName = "jestElectricRunnerAndroid"
        val inElectricTree = KJestSourceSetHierarchyConfigurator.isCompilationInTree(hostTestComp, "jestElectricRunner") ||
            KJestSourceSetHierarchyConfigurator.tryReclassifyAndroidHostTestTree(hostTestComp, "jestElectricRunner")

        val androidElectricSs = kmp.sourceSets.maybeCreate("androidJestElectricRunner").apply {
            kotlin.srcDir("src/androidJestElectricRunner/kotlin")
            resources.srcDir("src/androidJestElectricRunner/resources")
        }

        fun findAgpHostTestTask(): Test? =
            (project.tasks.findByName("testAndroidHostTest") as? Test)
                ?: (project.tasks.findByName("testAndroidJestElectricRunner") as? Test)
                ?: (project.tasks.findByName("testAndroidJest") as? Test)

        val taskProvider = if (inElectricTree) {
            val hostDefaultSs = hostTestComp.defaultSourceSet
            if (hostDefaultSs !== androidElectricSs && androidElectricSs !in hostDefaultSs.dependsOn) {
                hostDefaultSs.dependsOn(androidElectricSs)
            }
            val discoveryTask = ensureDiscoveryTask(
                project = project,
                suffix = "Android",
                targetName = androidTarget.name,
                sourceCompilation = hostTestComp,
                extension = extension,
                kjestExtension = kjestExtension
            )
            attachDiscoverySourceOnce(hostTestComp, discoveryTask)

            if (project.tasks.findByName(taskName) != null) {
                project.tasks.named(taskName, KJestExecTask::class.java)
            } else {
                val agpHostTestTask = findAgpHostTestTask()
                project.tasks.register(taskName, KJestExecTask::class.java) {
                    group = VERIFICATION_GROUP
                    description = "Runs GenericUI JestElectricRunner tests on Android (Robolectric 4.18.1 + SDK 37)."
                    executionMode.set(KJestExecTask.MODE_JVM)
                    mainClassName.set(GENERATED_MAIN_CLASS)
                    bootstrapMainClass.set(ROBOLECTRIC_BOOTSTRAP_MAIN_CLASS)
                    if (agpHostTestTask != null) {
                        jvmClasspath.setFrom(agpHostTestTask.classpath)
                    } else {
                        jvmClasspath.from(
                            project.provider {
                                val lateAgpTest = findAgpHostTestTask()
                                when {
                                    lateAgpTest != null -> lateAgpTest.classpath
                                    !hasAgpKmpLibrary -> project.files(
                                        hostTestComp.output.allOutputs,
                                        hostTestComp.runtimeDependencyFiles
                                    )
                                    else -> project.files()
                                }
                            }
                        )
                    }
                    extraJvmArgs.addAll(
                        listOf(
                            "--add-opens=java.base/java.lang=ALL-UNNAMED",
                            "--add-opens=java.base/java.io=ALL-UNNAMED",
                            "--add-opens=java.base/java.util=ALL-UNNAMED",
                            "--add-opens=java.base/java.lang.reflect=ALL-UNNAMED",
                            "-Dorg.robolectric.packagesToNotAcquire=org.jacoco,javax.xml,org.w3c,org.xml",
                            "-Dandroid.sdk=37",
                            "-Drobolectric.logging.enabled=false"
                        )
                    )
                    cliArgs.set(cliArgsProvider)
                    workingDirPath.set(projectDirPath)
                    junitXmlEnabled.set(true)
                    junitXmlOutputDir.set(project.layout.buildDirectory.dir("test-results/$taskName"))
                    timeout.set(timeoutSecondsProvider.map { Duration.ofSeconds(it) })
                    dependsOn(hostTestComp.compileTaskProvider)
                    dependsOn(project.provider {
                        listOf(
                            "generateGenericUiAndroidManifest",
                            "generateGenericUiAndroidActivities",
                            "generateGenericUiLaunchers",
                            "compileGenericUiResources",
                            "compileGenericUiJniLibraries",
                            "packageGenericUiAndroidHostTestRJar"
                        ).mapNotNull { project.tasks.findByName(it) }
                    })
                }
            }
        } else {
            val allowLegacyBridge = GenericUiMultiplatformConfigurator.resolveAllowLegacyTestSourceSets(project, extension)
            val androidMainComp = androidTarget.compilations.firstOrNull {
                it.name == "main" || it.name == "androidMain"
            }
            val commonSsNames = listOf("commonJestElectricRunner") +
                if (allowLegacyBridge) listOf("commonTest") else emptyList()
            val androidOnlySsNames = listOf(
                "systemJestElectricRunner",
                "jvmCommonJestElectricRunner",
                "mobileJestElectricRunner",
                "androidJestElectricRunner"
            ) + if (allowLegacyBridge) {
                listOf("systemTest", "jvmCommonTest", "mobileTest", "androidTest", "androidHostTest", "androidUnitTest")
            } else {
                emptyList()
            }

            val discoveryOutProvider = project.layout.buildDirectory.dir("generated/jestElectricRunner/${androidTarget.name}")
            val customClassesOutProvider = project.layout.buildDirectory.dir("classes/kotlin/android/jestElectricRunner")
            val buildDirProvider = project.layout.buildDirectory.asFile

            fun collectSourceTreesFor(
                ssNames: List<String>,
                includeGeneratedLaunchers: Boolean
            ): Provider<List<Any>> = project.provider {
                val outPath = discoveryOutProvider.get().asFile.canonicalPath
                val buildPath = buildDirProvider.get().canonicalPath
                ssNames.asSequence()
                    .mapNotNull { kmp.sourceSets.findByName(it) }
                    .flatMap { it.kotlin.srcDirs.asSequence() }
                    .filter { dir ->
                        val p = dir.canonicalPath
                        val inDiscovery = p == outPath || p.startsWith(outPath + File.separator)
                        val inBuild = p == buildPath || p.startsWith(buildPath + File.separator)
                        val isLauncherDir = p.contains("launchers")
                        !inDiscovery && (!inBuild || (includeGeneratedLaunchers && isLauncherDir))
                    }
                    .distinct()
                    .map { dir -> project.fileTree(dir) { include("**/*.kt") } }
                    .toList()
            }

            val discoveryTaskName = "discoverJestElectricRunnerAndroid"
            val discoveryTask = if (project.tasks.findByName(discoveryTaskName) != null) {
                project.tasks.named(discoveryTaskName, KJestTestDiscoveryTask::class.java)
            } else {
                val isLibraryModule = GenericUiGradlePlugin.isGenericUiLibraryModule(project)
                val hasBootstrapTask = project.tasks.findByName("generateKNodeBootstrap") != null
                project.tasks.register(discoveryTaskName, KJestTestDiscoveryTask::class.java) {
                    this.targetName.set(androidTarget.name)
                    this.generatedPackage.set("com.nexustools.knode.jest.generated.electric")
                    this.autoDiscoverSuites.set(
                        project.provider { kjestExtension?.autoDiscoverSuites?.getOrElse(true) ?: true }
                    )
                    this.mainPrologueLines.addAll(
                        project.provider {
                            listOfNotNull(
                                resolveKNodeBootstrapPrologueLine(isLibraryModule, hasBootstrapTask, "Android", extension)
                            )
                        }
                    )
                    this.sourceFiles.from(collectSourceTreesFor(commonSsNames + androidOnlySsNames, includeGeneratedLaunchers = false))
                    this.outputDir.set(discoveryOutProvider)
                    this.dependsOn(project.provider {
                        listOf("generateGenericUiLaunchers", "generateKNodeBootstrap").mapNotNull { project.tasks.findByName(it) }
                    })
                }
            }

            val customCompileCfg = resolveOrCreateAndroidElectricCfg(
                project = project,
                configName = "genericUiAndroidJestElectricRunnerCompileClasspath",
                templateConfigName = hostTestComp.compileDependencyConfigurationName,
                extendSourceSetConfigs = listOf(
                    "androidJestElectricRunnerImplementation",
                    "androidJestElectricRunnerCompileOnly",
                    "mobileJestElectricRunnerImplementation",
                    "jvmCommonJestElectricRunnerImplementation",
                    "systemJestElectricRunnerImplementation",
                    "commonJestElectricRunnerImplementation"
                )
            )
            val customRuntimeCfg = resolveOrCreateAndroidElectricCfg(
                project = project,
                configName = "genericUiAndroidJestElectricRunnerRuntimeClasspath",
                templateConfigName = hostTestComp.runtimeDependencyConfigurationName,
                extendSourceSetConfigs = listOf(
                    "androidJestElectricRunnerImplementation",
                    "androidJestElectricRunnerRuntimeOnly",
                    "mobileJestElectricRunnerImplementation",
                    "jvmCommonJestElectricRunnerImplementation",
                    "systemJestElectricRunnerImplementation",
                    "commonJestElectricRunnerImplementation"
                )
            )

            val customCompileTaskName = "compileAndroidJestElectricRunnerCustomKotlin"
            val customCompileTask = if (project.tasks.findByName(customCompileTaskName) != null) {
                project.tasks.named(customCompileTaskName, KJestCustomAndroidCompileTask::class.java)
            } else {
                project.tasks.register(customCompileTaskName, KJestCustomAndroidCompileTask::class.java) {
                    commonSourceFiles.from(collectSourceTreesFor(commonSsNames, includeGeneratedLaunchers = false))
                    androidSourceFiles.from(collectSourceTreesFor(androidOnlySsNames, includeGeneratedLaunchers = true))
                    androidSourceFiles.from(discoveryTask.flatMap { it.outputDir }.map { dir ->
                        project.fileTree(dir) { include("**/*.kt") }
                    })
                    if (androidMainComp != null) {
                        friendPaths.from(androidMainComp.output.classesDirs, androidMainComp.output.allOutputs)
                        compileClasspath.from(androidMainComp.output.allOutputs, androidMainComp.compileDependencyFiles)
                    }
                    compileClasspath.from(customCompileCfg)
                    compileClasspath.from(
                        project.provider {
                            val agpTest = findAgpHostTestTask()
                            agpTest?.classpath?.filter { f ->
                                val p = f.invariantSeparatorsPath
                                !p.contains("classes/kotlin/android/hostTest") &&
                                    !p.contains("classes/kotlin/android/jest")
                            } ?: project.files()
                        }
                    )
                    compilerClasspath.from(KJestCustomAndroidCompileTask.resolveKotlinCompilerClasspath(project))
                    moduleName.set("${project.name}_androidJestElectricRunner")
                    jvmTargetVersion.set("11")
                    outputDir.set(customClassesOutProvider)
                    dependsOn(discoveryTask)
                    if (androidMainComp != null) {
                        dependsOn(androidMainComp.compileTaskProvider)
                    }
                    dependsOn(project.provider {
                        listOf(
                            "generateGenericUiLaunchers",
                            "compileGenericUiResources",
                            "packageGenericUiAndroidHostTestRJar"
                        ).mapNotNull { project.tasks.findByName(it) }
                    })
                }
            }

            if (project.tasks.findByName(taskName) != null) {
                project.tasks.named(taskName, KJestExecTask::class.java)
            } else {
                project.tasks.register(taskName, KJestExecTask::class.java) {
                    group = VERIFICATION_GROUP
                    description = "Runs GenericUI JestElectricRunner tests on Android (Robolectric 4.18.1 + SDK 37)."
                    executionMode.set(KJestExecTask.MODE_JVM)
                    mainClassName.set(GENERATED_ELECTRIC_MAIN_CLASS)
                    bootstrapMainClass.set(ROBOLECTRIC_BOOTSTRAP_MAIN_CLASS)
                    jvmClasspath.from(customCompileTask.flatMap { it.outputDir })
                    jvmClasspath.from(
                        project.provider {
                            androidOnlySsNames.plus(commonSsNames)
                                .distinct()
                                .mapNotNull { kmp.sourceSets.findByName(it) }
                                .flatMap { it.resources.srcDirs }
                                .distinct()
                        }
                    )
                    jvmClasspath.from(customRuntimeCfg)
                    if (androidMainComp != null) {
                        jvmClasspath.from(androidMainComp.output.allOutputs)
                    }
                    jvmClasspath.from(
                        project.provider {
                            val agpTest = findAgpHostTestTask()
                            agpTest?.classpath?.filter { f ->
                                val p = f.invariantSeparatorsPath
                                !p.contains("classes/kotlin/android/hostTest") &&
                                    !p.contains("classes/kotlin/android/jest")
                            } ?: project.files()
                        }
                    )
                    extraJvmArgs.addAll(
                        listOf(
                            "--add-opens=java.base/java.lang=ALL-UNNAMED",
                            "--add-opens=java.base/java.io=ALL-UNNAMED",
                            "--add-opens=java.base/java.util=ALL-UNNAMED",
                            "--add-opens=java.base/java.lang.reflect=ALL-UNNAMED",
                            "-Dorg.robolectric.packagesToNotAcquire=org.jacoco,javax.xml,org.w3c,org.xml",
                            "-Dandroid.sdk=37",
                            "-Drobolectric.logging.enabled=false"
                        )
                    )
                    cliArgs.set(cliArgsProvider)
                    workingDirPath.set(projectDirPath)
                    junitXmlEnabled.set(true)
                    junitXmlOutputDir.set(project.layout.buildDirectory.dir("test-results/$taskName"))
                    timeout.set(timeoutSecondsProvider.map { Duration.ofSeconds(it) })
                    dependsOn(customCompileTask)
                    dependsOn(project.provider {
                        listOf(
                            "generateGenericUiAndroidManifest",
                            "generateGenericUiAndroidActivities",
                            "generateGenericUiLaunchers",
                            "compileGenericUiResources",
                            "compileGenericUiJniLibraries",
                            "packageGenericUiAndroidHostTestRJar"
                        ).mapNotNull { project.tasks.findByName(it) }
                    })
                }
            }
        }
        jvmExecTasks.add(taskProvider)
        aggregateTask.configure { dependsOn(taskProvider) }
    }

    private fun resolveOrCreateAndroidElectricCfg(
        project: Project,
        configName: String,
        templateConfigName: String?,
        extendSourceSetConfigs: List<String>
    ): org.gradle.api.artifacts.Configuration {
        project.configurations.findByName(configName)?.let { return it }
        return project.configurations.create(configName).apply {
            isCanBeConsumed = false
            isCanBeResolved = true
            isVisible = false
            val templateCfg = templateConfigName?.let { project.configurations.findByName(it) }
            if (templateCfg != null) {
                for (attrKey in templateCfg.attributes.keySet()) {
                    @Suppress("UNCHECKED_CAST")
                    val typedKey = attrKey as Attribute<Any>
                    val attrVal = templateCfg.attributes.getAttribute(typedKey)
                    if (attrVal != null) {
                        attributes.attribute(typedKey, attrVal)
                    }
                }
            }
            for (srcCfgName in extendSourceSetConfigs) {
                project.configurations.findByName(srcCfgName)?.let { extendsFrom(it) }
            }
        }
    }

    private fun configureWindowsBackends(
        project: Project,
        kmp: KotlinMultiplatformExtension,
        extension: GenericUiExtension,
        aggregateTask: TaskProvider<Task>,
        cliArgsProvider: Provider<List<String>>,
        timeoutSecondsProvider: Provider<Long>,
        projectDirPath: String
    ) {
        val backends = extension.backends
        val wantWinX64 = backends.windowsEnabled && backends.windowsX64
        val wantCursesWinX64 = backends.cursesEnabled && backends.cursesConfig.enableMingwX64
        if (!wantWinX64 && !wantCursesWinX64) return

        val mingwTarget = kmp.targets.findByName("mingwX64") as? KotlinNativeTarget ?: return
        val kjestExtension = project.extensions.findByType(KJestExtension::class.java)
        val runnerBinName = nativeRunnerBinaryName(extension)
        val linkTaskProvider = ensureNativeJestRunnerBinary(
            project = project,
            target = mingwTarget,
            suffix = "WindowsX64",
            extension = extension,
            kjestExtension = kjestExtension,
            binaryBaseName = "jestRunner"
        )
        val jestBinary = mingwTarget.binaries.getExecutable(runnerBinName, NativeBuildType.DEBUG)
        if (GenericUiDesktopResourceTask.findWindresExecutable() != null) {
            val buildDirFile = project.layout.buildDirectory.asFile.get()
            if (extension.application.desktop.embedWindowsResources &&
                project.tasks.findByName("prepareGenericUiDesktopResources") != null
            ) {
                val resFile = File(
                    buildDirFile,
                    "generated/genericui/desktop-resources/windows/app_resources.res"
                )
                if (resFile.absolutePath !in jestBinary.linkerOpts) {
                    jestBinary.linkerOpts.add(resFile.absolutePath)
                }
            }
            if (project.tasks.findByName("compileGenericUiWindowsResources") != null) {
                val appResourcesObj = File(
                    buildDirFile,
                    "generated/genericui/resources/backends/windows/compiled/genericui_resources.o"
                )
                if (appResourcesObj.absolutePath !in jestBinary.linkerOpts) {
                    jestBinary.linkerOpts.add(appResourcesObj.absolutePath)
                }
            }
        }
        val isWinHost = isWindowsHost()
        val buildDirProvider = project.layout.buildDirectory.asFile
        val mediaEnabled = GenericUiMultiplatformConfigurator.isMediaExtensionEnabled(extension)
        val gpuEnabled = GenericUiMultiplatformConfigurator.isGpuExtensionEnabled(extension)
        val secondaryExeSpecs: List<Pair<String, String>> = if (
            !GenericUiGradlePlugin.isGenericUiLibraryModule(project) &&
            extension.application.createExecutableBinaries
        ) {
            GenericUiMultiplatformConfigurator.collectDesktopContextAndSecondaryExecutables(project, extension)
                .second
                .map { sec ->
                    val safePrefix = GenericUiMultiplatformConfigurator.sanitizeBinaryNamePrefix(sec.binaryBaseName)
                    val safeCap = safePrefix.replaceFirstChar { it.uppercaseChar() }
                    safePrefix to "link${safeCap}DebugExecutableMingwX64"
                }
                .distinct()
        } else {
            emptyList()
        }
        val secondarySafePrefixes: List<String> = secondaryExeSpecs.map { it.first }.distinct()
        val secondaryLinkTaskNames: List<String> = secondaryExeSpecs.map { it.second }.distinct()

        linkTaskProvider.configure {
            dependsOn(project.provider {
                buildList {
                    add("prepareGenericUiDesktopResources")
                    add("compileGenericUiResources")
                    add("compileGenericUiWindowsResources")
                    add("generateGenericUiLaunchers")
                    if (mediaEnabled) add("bundleGenericUiVlc")
                    if (gpuEnabled) {
                        add("bundleGenericUiAngle")
                        add("bundleGenericUiVulkan")
                    }
                    addAll(secondaryLinkTaskNames)
                }.mapNotNull { project.tasks.findByName(it) }
            })
            doLast {
                val bDir = buildDirProvider.get()
                val binDir = File(bDir, "bin/mingwX64/${runnerBinName}DebugExecutable")
                GenericUiMultiplatformConfigurator.stageWindowsNativeExtensionBundles(
                    buildDir = bDir,
                    distDir = binDir,
                    candidateBinDirs = listOf(File(bDir, "bin/mingwX64/debugExecutable"), binDir),
                    mode = "development",
                    mediaEnabled = mediaEnabled,
                    gpuEnabled = gpuEnabled
                )
                stageSecondaryWindowsExecutables(bDir, binDir, secondarySafePrefixes)
            }
        }

        if (wantWinX64) {
            val taskName = "jestElectricRunnerWindowsX64"
            val winExecTask = registerNativeJestExecTask(
                project = project,
                taskName = taskName,
                description = "Runs GenericUI JestElectricRunner tests on Windows x64.",
                linkTaskProvider = linkTaskProvider,
                cliArgsProvider = cliArgsProvider,
                timeoutSecondsProvider = timeoutSecondsProvider,
                projectDirPath = projectDirPath,
                hostRunnable = isWinHost,
                envVars = mapOf(
                    "GENERICUI_VISUAL_STEP_DELAY_MS" to extension.testing.visualStepDelayMs.toString()
                )
            )
            winExecTask.configure {
                val visualProvider = project.provider {
                    val prop = project.providers.gradleProperty("visualOnWindows").orNull?.trim()
                    val visualEnabled = if (!prop.isNullOrEmpty()) {
                        prop.equals("true", ignoreCase = true)
                    } else {
                        extension.testing.visualOnWindows
                    }
                    if (visualEnabled) "1" else "0"
                }
                environmentVariables.put("GENERICUI_VISUAL_TEST", visualProvider)
                dependsOn(project.provider {
                    buildList {
                        add("prepareGenericUiDesktopResources")
                        add("compileGenericUiResources")
                        add("generateGenericUiLaunchers")
                        if (mediaEnabled) add("bundleGenericUiVlc")
                        if (gpuEnabled) {
                            add("bundleGenericUiAngle")
                            add("bundleGenericUiVulkan")
                        }
                        addAll(secondaryLinkTaskNames)
                    }.mapNotNull { project.tasks.findByName(it) }
                })
                doFirst {
                    val bDir = buildDirProvider.get()
                    val binDir = File(bDir, "bin/mingwX64/${runnerBinName}DebugExecutable")
                    GenericUiMultiplatformConfigurator.stageWindowsNativeExtensionBundles(
                        buildDir = bDir,
                        distDir = binDir,
                        candidateBinDirs = listOf(File(bDir, "bin/mingwX64/debugExecutable"), binDir),
                        mode = "development",
                        mediaEnabled = mediaEnabled,
                        gpuEnabled = gpuEnabled
                    )
                    stageSecondaryWindowsExecutables(bDir, binDir, secondarySafePrefixes)
                }
            }
            val groupTask = ensureTask(
                project = project,
                name = "jestElectricRunnerWindows",
                description = "Runs GenericUI JestElectricRunner tests across enabled Windows targets."
            )
            groupTask.configure { dependsOn(winExecTask) }
            if (isWinHost) {
                aggregateTask.configure { dependsOn(winExecTask) }
            }
        }

        if (wantCursesWinX64) {
            val cursesTask = registerNativeJestExecTask(
                project = project,
                taskName = "jestElectricRunnerCursesWindowsX64",
                description = "Runs GenericUI Curses JestElectricRunner tests on Windows x64.",
                linkTaskProvider = linkTaskProvider,
                cliArgsProvider = cliArgsProvider,
                timeoutSecondsProvider = timeoutSecondsProvider,
                projectDirPath = projectDirPath,
                hostRunnable = isWinHost,
                envVars = mapOf("GENERICUI_CURSES_BACKEND" to "true")
            )
            if (isWinHost) {
                aggregateTask.configure { dependsOn(cursesTask) }
            }
        }
    }

    private fun configureMacosBackends(
        project: Project,
        kmp: KotlinMultiplatformExtension,
        extension: GenericUiExtension,
        aggregateTask: TaskProvider<Task>,
        cliArgsProvider: Provider<List<String>>,
        timeoutSecondsProvider: Provider<Long>,
        projectDirPath: String
    ) {
        val backends = extension.backends
        val isMacHost = isMacosHost()
        val arch = hostArch()
        val kjestExtension = project.extensions.findByType(KJestExtension::class.java)
        val buildDirProvider = project.layout.buildDirectory.asFile
        val mediaEnabled = GenericUiMultiplatformConfigurator.isMediaExtensionEnabled(extension)
        val macTasks = mutableListOf<TaskProvider<KJestExecTask>>()

        val armTarget = kmp.targets.findByName("macosArm64") as? KotlinNativeTarget
        val runnerBinName = nativeRunnerBinaryName(extension)
        if (armTarget != null &&
            ((backends.macosEnabled && backends.macosArm64) ||
                (backends.cursesEnabled && backends.cursesConfig.enableMacosArm64))
        ) {
            val linkTaskProvider = ensureNativeJestRunnerBinary(
                project = project,
                target = armTarget,
                suffix = "MacosArm64",
                extension = extension,
                kjestExtension = kjestExtension,
                binaryBaseName = "jestRunnerTest"
            )
            val secondarySpecs = collectSecondaryPosixExecutableSpecs(
                project = project,
                extension = extension,
                targetName = "macosArm64",
                targetSuffix = "MacosArm64"
            )
            linkTaskProvider.configure {
                dependsOn(project.provider {
                    buildList {
                        add("prepareGenericUiDesktopResources")
                        add("compileGenericUiResources")
                        add("generateGenericUiLaunchers")
                        if (mediaEnabled) add("bundleGenericUiVlc")
                        addAll(secondarySpecs.map { it.linkTaskName })
                    }.mapNotNull { project.tasks.findByName(it) }
                })
                doLast {
                    val bDir = buildDirProvider.get()
                    val binDir = File(bDir, "bin/macosArm64/${runnerBinName}DebugExecutable")
                    stageSecondaryPosixExecutables(bDir, binDir, secondarySpecs)
                }
            }
            wirePosixAppResourcesForJestRunner(
                project = project,
                target = armTarget,
                platformDirName = "macos",
                runnerBinName = runnerBinName,
                linkTaskProvider = linkTaskProvider,
                mediaEnabled = mediaEnabled
            )
            val runnableArm64 = isMacHost && arch == "arm64"
            if (backends.macosEnabled && backends.macosArm64) {
                val execTask = registerNativeJestExecTask(
                    project = project,
                    taskName = "jestElectricRunnerMacosArm64",
                    description = "Runs GenericUI JestElectricRunner tests on macOS Arm64 with accessory dock isolation.",
                    linkTaskProvider = linkTaskProvider,
                    cliArgsProvider = cliArgsProvider,
                    timeoutSecondsProvider = timeoutSecondsProvider,
                    projectDirPath = projectDirPath,
                    hostRunnable = runnableArm64,
                    envVars = mapOf(
                        "GENERICUI_MACOS_ACTIVATION_POLICY" to "accessory",
                        "GENERICUI_VISUAL_TEST" to "0"
                    )
                )
                execTask.configure {
                    dependsOn(project.provider {
                        secondarySpecs.mapNotNull { project.tasks.findByName(it.linkTaskName) }
                    })
                    doFirst {
                        val bDir = buildDirProvider.get()
                        val binDir = File(bDir, "bin/macosArm64/${runnerBinName}DebugExecutable")
                        stageSecondaryPosixExecutables(bDir, binDir, secondarySpecs)
                    }
                }
                macTasks.add(execTask)
                if (runnableArm64) {
                    aggregateTask.configure { dependsOn(execTask) }
                }
            }
            if (backends.cursesEnabled && backends.cursesConfig.enableMacosArm64) {
                val cursesTask = registerNativeJestExecTask(
                    project = project,
                    taskName = "jestElectricRunnerCursesMacosArm64",
                    description = "Runs GenericUI Curses JestElectricRunner tests on macOS Arm64.",
                    linkTaskProvider = linkTaskProvider,
                    cliArgsProvider = cliArgsProvider,
                    timeoutSecondsProvider = timeoutSecondsProvider,
                    projectDirPath = projectDirPath,
                    hostRunnable = runnableArm64,
                    envVars = mapOf("GENERICUI_CURSES_BACKEND" to "true")
                )
                if (runnableArm64) {
                    aggregateTask.configure { dependsOn(cursesTask) }
                }
            }
        }

        val x64Target = kmp.targets.findByName("macosX64") as? KotlinNativeTarget
        if (x64Target != null && backends.macosEnabled && backends.macosX64) {
            val linkTaskProvider = ensureNativeJestRunnerBinary(
                project = project,
                target = x64Target,
                suffix = "MacosX64",
                extension = extension,
                kjestExtension = kjestExtension,
                binaryBaseName = "jestRunnerTest"
            )
            val secondarySpecsX64 = collectSecondaryPosixExecutableSpecs(
                project = project,
                extension = extension,
                targetName = "macosX64",
                targetSuffix = "MacosX64"
            )
            linkTaskProvider.configure {
                dependsOn(project.provider {
                    buildList {
                        add("prepareGenericUiDesktopResources")
                        add("compileGenericUiResources")
                        add("generateGenericUiLaunchers")
                        if (mediaEnabled) add("bundleGenericUiVlc")
                        addAll(secondarySpecsX64.map { it.linkTaskName })
                    }.mapNotNull { project.tasks.findByName(it) }
                })
                doLast {
                    val bDir = buildDirProvider.get()
                    val binDir = File(bDir, "bin/macosX64/${runnerBinName}DebugExecutable")
                    stageSecondaryPosixExecutables(bDir, binDir, secondarySpecsX64)
                }
            }
            wirePosixAppResourcesForJestRunner(
                project = project,
                target = x64Target,
                platformDirName = "macos",
                runnerBinName = runnerBinName,
                linkTaskProvider = linkTaskProvider,
                mediaEnabled = mediaEnabled
            )
            val runnableX64 = isMacHost && arch == "x64"
            val execTask = registerNativeJestExecTask(
                project = project,
                taskName = "jestElectricRunnerMacosX64",
                description = "Runs GenericUI JestElectricRunner tests on macOS x64 with accessory dock isolation.",
                linkTaskProvider = linkTaskProvider,
                cliArgsProvider = cliArgsProvider,
                timeoutSecondsProvider = timeoutSecondsProvider,
                projectDirPath = projectDirPath,
                hostRunnable = runnableX64,
                envVars = mapOf(
                    "GENERICUI_MACOS_ACTIVATION_POLICY" to "accessory",
                    "GENERICUI_VISUAL_TEST" to "0"
                )
            )
            execTask.configure {
                dependsOn(project.provider {
                    secondarySpecsX64.mapNotNull { project.tasks.findByName(it.linkTaskName) }
                })
                doFirst {
                    val bDir = buildDirProvider.get()
                    val binDir = File(bDir, "bin/macosX64/${runnerBinName}DebugExecutable")
                    stageSecondaryPosixExecutables(bDir, binDir, secondarySpecsX64)
                }
            }
            macTasks.add(execTask)
            if (runnableX64) {
                aggregateTask.configure { dependsOn(execTask) }
            }
        }

        if (backends.macosEnabled && macTasks.isNotEmpty()) {
            val groupTask = ensureTask(
                project = project,
                name = "jestElectricRunnerMacos",
                description = "Runs GenericUI JestElectricRunner tests across enabled macOS targets."
            )
            groupTask.configure { dependsOn(macTasks) }
        }
    }

    private fun configureLinuxBackends(
        project: Project,
        kmp: KotlinMultiplatformExtension,
        extension: GenericUiExtension,
        aggregateTask: TaskProvider<Task>,
        cliArgsProvider: Provider<List<String>>,
        timeoutSecondsProvider: Provider<Long>,
        projectDirPath: String
    ) {
        val backends = extension.backends
        val wantGtk = backends.gtkEnabled
        val wantKde = backends.kdeEnabled
        val wantCursesX64 = backends.cursesEnabled && backends.cursesConfig.enableLinuxX64
        val wantCursesArm64 = backends.cursesEnabled && backends.cursesConfig.enableLinuxArm64
        if (!wantGtk && !wantKde && !wantCursesX64 && !wantCursesArm64) return

        val isLinHost = isLinuxHost()
        val arch = hostArch()
        val kjestExtension = project.extensions.findByType(KJestExtension::class.java)
        val buildDirProvider = project.layout.buildDirectory.asFile
        val mediaEnabled = GenericUiMultiplatformConfigurator.isMediaExtensionEnabled(extension)
        val runnerBinName = nativeRunnerBinaryName(extension)
        val gtkTasks = mutableListOf<TaskProvider<KJestExecTask>>()
        val kdeTasks = mutableListOf<TaskProvider<KJestExecTask>>()

        val x64Target = kmp.targets.findByName("linuxX64") as? KotlinNativeTarget
        if (x64Target != null && ((wantGtk && backends.linuxX64) || (wantKde && backends.linuxX64) || wantCursesX64)) {
            val linkX64 = ensureNativeJestRunnerBinary(
                project = project,
                target = x64Target,
                suffix = "LinuxX64",
                extension = extension,
                kjestExtension = kjestExtension,
                binaryBaseName = "jestRunner"
            )
            val x64GtkSpecs = collectSecondaryPosixExecutableSpecs(
                project = project,
                extension = extension,
                targetName = "linuxX64",
                targetSuffix = "LinuxX64",
                toolkitPrefix = "gtk"
            )
            val x64KdeSpecs = collectSecondaryPosixExecutableSpecs(
                project = project,
                extension = extension,
                targetName = "linuxX64",
                targetSuffix = "LinuxX64",
                toolkitPrefix = "kde"
            )
            val x64BaseSpecs = collectSecondaryPosixExecutableSpecs(
                project = project,
                extension = extension,
                targetName = "linuxX64",
                targetSuffix = "LinuxX64"
            )
            linkX64.configure {
                dependsOn(project.provider {
                    x64BaseSpecs.mapNotNull { project.tasks.findByName(it.linkTaskName) }
                })
                doLast {
                    val bDir = buildDirProvider.get()
                    val binDir = File(bDir, "bin/linuxX64/${runnerBinName}DebugExecutable")
                    stageSecondaryPosixExecutables(bDir, binDir, x64BaseSpecs)
                }
            }
            wirePosixAppResourcesForJestRunner(
                project = project,
                target = x64Target,
                platformDirName = "linux",
                runnerBinName = runnerBinName,
                linkTaskProvider = linkX64,
                mediaEnabled = mediaEnabled
            )
            val runnableX64 = isLinHost && arch == "x64"
            if (wantGtk && backends.linuxX64) {
                val t = registerNativeJestExecTask(
                    project = project,
                    taskName = "jestElectricRunnerLinuxGtkX64",
                    description = "Runs GenericUI JestElectricRunner tests on Linux GTK x64.",
                    linkTaskProvider = linkX64,
                    cliArgsProvider = cliArgsProvider,
                    timeoutSecondsProvider = timeoutSecondsProvider,
                    projectDirPath = projectDirPath,
                    hostRunnable = runnableX64,
                    envVars = mapOf("GENERICUI_LINUX_BACKEND" to "gtk")
                )
                t.configure {
                    dependsOn(project.provider {
                        x64GtkSpecs.mapNotNull { project.tasks.findByName(it.linkTaskName) }
                    })
                    doFirst {
                        val bDir = buildDirProvider.get()
                        val binDir = File(bDir, "bin/linuxX64/${runnerBinName}DebugExecutable")
                        stageSecondaryPosixExecutables(bDir, binDir, x64GtkSpecs)
                    }
                }
                gtkTasks.add(t)
                if (runnableX64) aggregateTask.configure { dependsOn(t) }
            }
            if (wantKde && backends.linuxX64) {
                val t = registerNativeJestExecTask(
                    project = project,
                    taskName = "jestElectricRunnerLinuxKdeX64",
                    description = "Runs GenericUI JestElectricRunner tests on Linux KDE x64.",
                    linkTaskProvider = linkX64,
                    cliArgsProvider = cliArgsProvider,
                    timeoutSecondsProvider = timeoutSecondsProvider,
                    projectDirPath = projectDirPath,
                    hostRunnable = runnableX64,
                    envVars = mapOf("GENERICUI_LINUX_BACKEND" to "kde")
                )
                t.configure {
                    dependsOn(project.provider {
                        x64KdeSpecs.mapNotNull { project.tasks.findByName(it.linkTaskName) }
                    })
                    doFirst {
                        val bDir = buildDirProvider.get()
                        val binDir = File(bDir, "bin/linuxX64/${runnerBinName}DebugExecutable")
                        stageSecondaryPosixExecutables(bDir, binDir, x64KdeSpecs)
                    }
                }
                kdeTasks.add(t)
                if (runnableX64) aggregateTask.configure { dependsOn(t) }
            }
            if (wantCursesX64) {
                val t = registerNativeJestExecTask(
                    project = project,
                    taskName = "jestElectricRunnerCursesLinuxX64",
                    description = "Runs GenericUI Curses JestElectricRunner tests on Linux x64.",
                    linkTaskProvider = linkX64,
                    cliArgsProvider = cliArgsProvider,
                    timeoutSecondsProvider = timeoutSecondsProvider,
                    projectDirPath = projectDirPath,
                    hostRunnable = runnableX64,
                    envVars = mapOf("GENERICUI_CURSES_BACKEND" to "true")
                )
                if (runnableX64) aggregateTask.configure { dependsOn(t) }
            }
        }

        val arm64Target = kmp.targets.findByName("linuxArm64") as? KotlinNativeTarget
        if (arm64Target != null && ((wantGtk && backends.linuxArm64) || (wantKde && backends.linuxArm64) || wantCursesArm64)) {
            val linkArm64 = ensureNativeJestRunnerBinary(
                project = project,
                target = arm64Target,
                suffix = "LinuxArm64",
                extension = extension,
                kjestExtension = kjestExtension,
                binaryBaseName = "jestRunner"
            )
            val arm64GtkSpecs = collectSecondaryPosixExecutableSpecs(
                project = project,
                extension = extension,
                targetName = "linuxArm64",
                targetSuffix = "LinuxArm64",
                toolkitPrefix = "gtk"
            )
            val arm64KdeSpecs = collectSecondaryPosixExecutableSpecs(
                project = project,
                extension = extension,
                targetName = "linuxArm64",
                targetSuffix = "LinuxArm64",
                toolkitPrefix = "kde"
            )
            val arm64BaseSpecs = collectSecondaryPosixExecutableSpecs(
                project = project,
                extension = extension,
                targetName = "linuxArm64",
                targetSuffix = "LinuxArm64"
            )
            linkArm64.configure {
                dependsOn(project.provider {
                    arm64BaseSpecs.mapNotNull { project.tasks.findByName(it.linkTaskName) }
                })
                doLast {
                    val bDir = buildDirProvider.get()
                    val binDir = File(bDir, "bin/linuxArm64/${runnerBinName}DebugExecutable")
                    stageSecondaryPosixExecutables(bDir, binDir, arm64BaseSpecs)
                }
            }
            wirePosixAppResourcesForJestRunner(
                project = project,
                target = arm64Target,
                platformDirName = "linux",
                runnerBinName = runnerBinName,
                linkTaskProvider = linkArm64,
                mediaEnabled = mediaEnabled
            )
            val runnableArm64 = isLinHost && arch == "arm64"
            if (wantGtk && backends.linuxArm64) {
                val t = registerNativeJestExecTask(
                    project = project,
                    taskName = "jestElectricRunnerLinuxGtkArm64",
                    description = "Runs GenericUI JestElectricRunner tests on Linux GTK Arm64.",
                    linkTaskProvider = linkArm64,
                    cliArgsProvider = cliArgsProvider,
                    timeoutSecondsProvider = timeoutSecondsProvider,
                    projectDirPath = projectDirPath,
                    hostRunnable = runnableArm64,
                    envVars = mapOf("GENERICUI_LINUX_BACKEND" to "gtk")
                )
                t.configure {
                    dependsOn(project.provider {
                        arm64GtkSpecs.mapNotNull { project.tasks.findByName(it.linkTaskName) }
                    })
                    doFirst {
                        val bDir = buildDirProvider.get()
                        val binDir = File(bDir, "bin/linuxArm64/${runnerBinName}DebugExecutable")
                        stageSecondaryPosixExecutables(bDir, binDir, arm64GtkSpecs)
                    }
                }
                gtkTasks.add(t)
                if (runnableArm64) aggregateTask.configure { dependsOn(t) }
            }
            if (wantKde && backends.linuxArm64) {
                val t = registerNativeJestExecTask(
                    project = project,
                    taskName = "jestElectricRunnerLinuxKdeArm64",
                    description = "Runs GenericUI JestElectricRunner tests on Linux KDE Arm64.",
                    linkTaskProvider = linkArm64,
                    cliArgsProvider = cliArgsProvider,
                    timeoutSecondsProvider = timeoutSecondsProvider,
                    projectDirPath = projectDirPath,
                    hostRunnable = runnableArm64,
                    envVars = mapOf("GENERICUI_LINUX_BACKEND" to "kde")
                )
                t.configure {
                    dependsOn(project.provider {
                        arm64KdeSpecs.mapNotNull { project.tasks.findByName(it.linkTaskName) }
                    })
                    doFirst {
                        val bDir = buildDirProvider.get()
                        val binDir = File(bDir, "bin/linuxArm64/${runnerBinName}DebugExecutable")
                        stageSecondaryPosixExecutables(bDir, binDir, arm64KdeSpecs)
                    }
                }
                kdeTasks.add(t)
                if (runnableArm64) aggregateTask.configure { dependsOn(t) }
            }
            if (wantCursesArm64) {
                val t = registerNativeJestExecTask(
                    project = project,
                    taskName = "jestElectricRunnerCursesLinuxArm64",
                    description = "Runs GenericUI Curses JestElectricRunner tests on Linux Arm64.",
                    linkTaskProvider = linkArm64,
                    cliArgsProvider = cliArgsProvider,
                    timeoutSecondsProvider = timeoutSecondsProvider,
                    projectDirPath = projectDirPath,
                    hostRunnable = runnableArm64,
                    envVars = mapOf("GENERICUI_CURSES_BACKEND" to "true")
                )
                if (runnableArm64) aggregateTask.configure { dependsOn(t) }
            }
        }

        val linuxAggregates = mutableListOf<TaskProvider<Task>>()
        if (wantGtk && gtkTasks.isNotEmpty()) {
            val gtkGroup = ensureTask(
                project = project,
                name = "jestElectricRunnerLinuxGtk",
                description = "Runs GenericUI JestElectricRunner tests across enabled Linux GTK targets."
            )
            gtkGroup.configure { dependsOn(gtkTasks) }
            linuxAggregates.add(gtkGroup)
        }
        if (wantKde && kdeTasks.isNotEmpty()) {
            val kdeGroup = ensureTask(
                project = project,
                name = "jestElectricRunnerLinuxKde",
                description = "Runs GenericUI JestElectricRunner tests across enabled Linux KDE targets."
            )
            kdeGroup.configure { dependsOn(kdeTasks) }
            linuxAggregates.add(kdeGroup)
        }
        if (linuxAggregates.isNotEmpty()) {
            val linuxGroup = ensureTask(
                project = project,
                name = "jestElectricRunnerLinux",
                description = "Runs GenericUI JestElectricRunner tests across all enabled Linux targets."
            )
            linuxGroup.configure { dependsOn(linuxAggregates) }
        }
    }

    private fun configureAppleMobileBackends(
        project: Project,
        kmp: KotlinMultiplatformExtension,
        extension: GenericUiExtension,
        aggregateTask: TaskProvider<Task>,
        cliArgsProvider: Provider<List<String>>,
        timeoutSecondsProvider: Provider<Long>,
        projectDirPath: String
    ) {
        val backends = extension.backends
        if (!backends.iosEnabled && !backends.ipadosEnabled) return

        val isMacHost = isMacosHost()
        val arch = hostArch()
        val kjestExtension = project.extensions.findByType(KJestExtension::class.java)

        val simArm64Target = kmp.targets.findByName("iosSimulatorArm64") as? KotlinNativeTarget
        val devArm64Target = kmp.targets.findByName("iosArm64") as? KotlinNativeTarget
        val x64Target = kmp.targets.findByName("iosX64") as? KotlinNativeTarget

        val linkSimArm64 = simArm64Target?.let {
            ensureNativeJestRunnerBinary(project, it, "IosSimulatorArm64", extension, kjestExtension, "jestRunner")
        }
        val linkArm64 = devArm64Target?.let {
            ensureNativeJestRunnerBinary(project, it, "IosArm64", extension, kjestExtension, "jestRunner")
        }
        val linkX64 = x64Target?.let {
            ensureNativeJestRunnerBinary(project, it, "IosX64", extension, kjestExtension, "jestRunner")
        }

        if (backends.iosEnabled) {
            val iosTasks = mutableListOf<TaskProvider<KJestExecTask>>()
            if (linkSimArm64 != null) {
                val runnable = isMacHost && arch == "arm64"
                val t = registerNativeJestExecTask(
                    project = project,
                    taskName = "jestElectricRunnerIosSimulatorArm64",
                    description = "Runs GenericUI JestElectricRunner tests on iOS Simulator Arm64.",
                    linkTaskProvider = linkSimArm64,
                    cliArgsProvider = cliArgsProvider,
                    timeoutSecondsProvider = timeoutSecondsProvider,
                    projectDirPath = projectDirPath,
                    hostRunnable = runnable,
                    envVars = mapOf("GENERICUI_APPLE_MOBILE_TARGET" to "ios")
                )
                iosTasks.add(t)
                if (runnable) aggregateTask.configure { dependsOn(t) }
            }
            if (linkArm64 != null) {
                val t = registerNativeJestExecTask(
                    project = project,
                    taskName = "jestElectricRunnerIosArm64",
                    description = "Links and stages iOS Arm64 device JestElectricRunner test binary.",
                    linkTaskProvider = linkArm64,
                    cliArgsProvider = cliArgsProvider,
                    timeoutSecondsProvider = timeoutSecondsProvider,
                    projectDirPath = projectDirPath,
                    hostRunnable = false,
                    envVars = mapOf("GENERICUI_APPLE_MOBILE_TARGET" to "ios")
                )
                iosTasks.add(t)
            }
            if (linkX64 != null) {
                val runnable = isMacHost && arch == "x64"
                val t = registerNativeJestExecTask(
                    project = project,
                    taskName = "jestElectricRunnerIosX64",
                    description = "Runs GenericUI JestElectricRunner tests on iOS Simulator x64.",
                    linkTaskProvider = linkX64,
                    cliArgsProvider = cliArgsProvider,
                    timeoutSecondsProvider = timeoutSecondsProvider,
                    projectDirPath = projectDirPath,
                    hostRunnable = runnable,
                    envVars = mapOf("GENERICUI_APPLE_MOBILE_TARGET" to "ios")
                )
                iosTasks.add(t)
                if (runnable) aggregateTask.configure { dependsOn(t) }
            }
            if (iosTasks.isNotEmpty()) {
                val groupTask = ensureTask(
                    project = project,
                    name = "jestElectricRunnerIos",
                    description = "Runs GenericUI JestElectricRunner tests across enabled iOS targets."
                )
                groupTask.configure { dependsOn(iosTasks) }
            }
        }

        if (backends.ipadosEnabled) {
            val ipadosTasks = mutableListOf<TaskProvider<KJestExecTask>>()
            if (linkSimArm64 != null) {
                val runnable = isMacHost && arch == "arm64"
                val t = registerNativeJestExecTask(
                    project = project,
                    taskName = "jestElectricRunnerIpadosSimulatorArm64",
                    description = "Runs GenericUI JestElectricRunner tests on iPadOS Simulator Arm64.",
                    linkTaskProvider = linkSimArm64,
                    cliArgsProvider = cliArgsProvider,
                    timeoutSecondsProvider = timeoutSecondsProvider,
                    projectDirPath = projectDirPath,
                    hostRunnable = runnable,
                    envVars = mapOf("GENERICUI_APPLE_MOBILE_TARGET" to "ipados")
                )
                ipadosTasks.add(t)
                if (runnable) aggregateTask.configure { dependsOn(t) }
            }
            if (linkArm64 != null) {
                val t = registerNativeJestExecTask(
                    project = project,
                    taskName = "jestElectricRunnerIpadosArm64",
                    description = "Links and stages iPadOS Arm64 device JestElectricRunner test binary.",
                    linkTaskProvider = linkArm64,
                    cliArgsProvider = cliArgsProvider,
                    timeoutSecondsProvider = timeoutSecondsProvider,
                    projectDirPath = projectDirPath,
                    hostRunnable = false,
                    envVars = mapOf("GENERICUI_APPLE_MOBILE_TARGET" to "ipados")
                )
                ipadosTasks.add(t)
            }
            if (ipadosTasks.isNotEmpty()) {
                val groupTask = ensureTask(
                    project = project,
                    name = "jestElectricRunnerIpados",
                    description = "Runs GenericUI JestElectricRunner tests across enabled iPadOS targets."
                )
                groupTask.configure { dependsOn(ipadosTasks) }
            }
        }
    }

    private fun configureCursesAggregate(project: Project, extension: GenericUiExtension) {
        if (!extension.backends.cursesEnabled) return
        val arch = hostArch()
        val cursesTasks = buildList {
            add("jestElectricRunnerCursesJvm")
            if (isWindowsHost()) add("jestElectricRunnerCursesWindowsX64")
            if (isLinuxHost() && arch == "x64") add("jestElectricRunnerCursesLinuxX64")
            if (isLinuxHost() && arch == "arm64") add("jestElectricRunnerCursesLinuxArm64")
            if (isMacosHost() && arch == "arm64") add("jestElectricRunnerCursesMacosArm64")
        }
        val groupTask = ensureTask(
            project = project,
            name = "jestElectricRunnerCurses",
            description = "Runs GenericUI JestElectricRunner tests across all host-runnable enabled Curses Terminal UI targets."
        )
        groupTask.configure {
            dependsOn(project.provider { cursesTasks.mapNotNull { project.tasks.findByName(it) } })
        }
    }

    private fun configureWebAndNodeBackends(
        project: Project,
        kmp: KotlinMultiplatformExtension?,
        extension: GenericUiExtension,
        aggregateTask: TaskProvider<Task>,
        cliArgsProvider: Provider<List<String>>,
        timeoutSecondsProvider: Provider<Long>,
        projectDirPath: String
    ) {
        val backends = extension.backends
        val kjestExtension = project.extensions.findByType(KJestExtension::class.java)
        val disambiguate = backends.requiresDualWebAndNodeDisambiguation()

        if (backends.webEnabled) {
            val webTasks = mutableListOf<TaskProvider<GenericUiSwingWebViewTestTask>>()
            val webRunnerClasspath = resolveOrCreateWebRunnerClasspath(project, extension)
            val jsPerTestMsProvider = project.provider { maxOf(extension.testing.perTestTimeoutMs.coerceAtLeast(100L), 60_000L) }
            val wasmPerTestMsProvider = project.provider { maxOf(extension.testing.perTestTimeoutMs.coerceAtLeast(100L), 150_000L) }
            val globalMsProvider = timeoutSecondsProvider.map { maxOf(it, 600L) * 1_000L }
            val visualWebProvider = project.provider { resolveVisualWebTests(project, extension) }
            val suiteFilterProvider = project.provider {
                project.providers.gradleProperty("kjestTestName").orNull?.takeIf { it.isNotBlank() }
                    ?: project.providers.gradleProperty("kjest.filter").orNull?.takeIf { it.isNotBlank() }
                    ?: kjestExtension?.testNamePattern?.orNull?.takeIf { it.isNotBlank() }
            }

            if (backends.jsWebEnabled) {
                val jsTargetName = if (disambiguate) "jsWeb" else "js"
                val jsTarget = kmp?.let {
                    (it.targets.findByName(jsTargetName) ?: it.targets.findByName("js")) as? KotlinJsIrTarget
                }
                val jsTestDist = ensureSeparatedWebTestDistributionTask(
                    project = project,
                    extension = extension,
                    taskName = "packageGenericUiWebJsTestDistribution",
                    outputRelPath = "distributions/web/test-js",
                    runtime = GenericUiSwingWebViewTestTask.RUNTIME_JS,
                    target = jsTarget,
                    kjestExtension = kjestExtension
                )
                val jsRunnerTask = registerSwingWebViewTask(
                    project = project,
                    taskName = "jestElectricRunnerWebJs",
                    description = "Runs GenericUI Web JestElectricRunner JS-IR browser tests via Swing WebView.",
                    runtime = GenericUiSwingWebViewTestTask.RUNTIME_JS,
                    distTaskProvider = jsTestDist,
                    webRunnerClasspath = webRunnerClasspath,
                    perTestMsProvider = jsPerTestMsProvider,
                    globalMsProvider = globalMsProvider,
                    visualProvider = visualWebProvider,
                    suiteFilterProvider = suiteFilterProvider
                )
                webTasks.add(jsRunnerTask)
                aggregateTask.configure { dependsOn(jsRunnerTask) }
            }

            if (backends.wasmJsWebEnabled) {
                val wasmTargetName = if (disambiguate) "wasmJsWeb" else "wasmJs"
                val wasmTarget = kmp?.let {
                    (it.targets.findByName(wasmTargetName) ?: it.targets.findByName("wasmJs")) as? KotlinJsIrTarget
                }
                val wasmTestDist = ensureSeparatedWebTestDistributionTask(
                    project = project,
                    extension = extension,
                    taskName = "packageGenericUiWebWasmJsTestDistribution",
                    outputRelPath = "distributions/web/test-wasm",
                    runtime = GenericUiSwingWebViewTestTask.RUNTIME_WASM_JS,
                    target = wasmTarget,
                    kjestExtension = kjestExtension
                )
                val wasmRunnerTask = registerSwingWebViewTask(
                    project = project,
                    taskName = "jestElectricRunnerWebWasmJs",
                    description = "Runs GenericUI Web JestElectricRunner WasmJS browser tests via Swing WebView (strict Wasm mode, zero JS fallback).",
                    runtime = GenericUiSwingWebViewTestTask.RUNTIME_WASM_JS,
                    distTaskProvider = wasmTestDist,
                    webRunnerClasspath = webRunnerClasspath,
                    perTestMsProvider = wasmPerTestMsProvider,
                    globalMsProvider = globalMsProvider,
                    visualProvider = visualWebProvider,
                    suiteFilterProvider = suiteFilterProvider
                )
                webTasks.add(wasmRunnerTask)
                aggregateTask.configure { dependsOn(wasmRunnerTask) }
            }

            if (webTasks.isNotEmpty()) {
                val webGroup = ensureTask(
                    project = project,
                    name = "jestElectricRunnerWeb",
                    description = "Runs BOTH GenericUI Web JS-IR (jestElectricRunnerWebJs) and WasmJS (jestElectricRunnerWebWasmJs) browser suites."
                )
                webGroup.configure { dependsOn(webTasks) }
            }
        }

        if (kmp != null && backends.nodejsEnabled) {
            val nodeTasks = mutableListOf<TaskProvider<KJestExecTask>>()
            if (backends.jsNodeEnabled) {
                val targetName = if (disambiguate) "jsNode" else "js"
                val target = kmp.targets.findByName(targetName) as? KotlinJsIrTarget
                if (target != null && target.isNodejsConfigured) {
                    val t = registerNodeJestTask(
                        project = project,
                        target = target,
                        taskName = "jestElectricRunnerNodeJs",
                        flavor = "Js",
                        extension = extension,
                        kjestExtension = kjestExtension,
                        cliArgsProvider = cliArgsProvider,
                        timeoutSecondsProvider = timeoutSecondsProvider,
                        projectDirPath = projectDirPath
                    )
                    nodeTasks.add(t)
                    aggregateTask.configure { dependsOn(t) }
                }
            }
            if (backends.wasmJsNodeEnabled) {
                val targetName = if (disambiguate) "wasmJsNode" else "wasmJs"
                val target = kmp.targets.findByName(targetName) as? KotlinJsIrTarget
                if (target != null && target.isNodejsConfigured) {
                    val t = registerNodeJestTask(
                        project = project,
                        target = target,
                        taskName = "jestElectricRunnerNodeWasmJs",
                        flavor = "WasmJs",
                        extension = extension,
                        kjestExtension = kjestExtension,
                        cliArgsProvider = cliArgsProvider,
                        timeoutSecondsProvider = timeoutSecondsProvider,
                        projectDirPath = projectDirPath
                    )
                    nodeTasks.add(t)
                    aggregateTask.configure { dependsOn(t) }
                }
            }
            if (nodeTasks.isNotEmpty()) {
                val nodeGroup = ensureTask(
                    project = project,
                    name = "jestElectricRunnerNode",
                    description = "Runs GenericUI Node.js JestElectricRunner tests across enabled JS/WasmJS Node targets."
                )
                nodeGroup.configure { dependsOn(nodeTasks) }
            }
        }
    }

    private fun ensureSeparatedWebTestDistributionTask(
        project: Project,
        extension: GenericUiExtension,
        taskName: String,
        outputRelPath: String,
        runtime: String,
        target: KotlinJsIrTarget?,
        kjestExtension: KJestExtension?
    ): TaskProvider<GenericUiWebDistributionTask> {
        if (project.tasks.findByName(taskName) != null) {
            return project.tasks.named(taskName, GenericUiWebDistributionTask::class.java)
        }
        val isJs = runtime == GenericUiSwingWebViewTestTask.RUNTIME_JS
        val flavor = if (isJs) "Js" else "WasmJs"
        val testDistInfo = target?.let { t ->
            val mainComp = t.compilations.getByName("main")
            val electricComp = t.compilations.maybeCreate("jestElectricRunner").also { c ->
                if (mainComp !in c.associatedCompilations) {
                    c.associateWith(mainComp)
                }
            }
            val discoveryTask = ensureDiscoveryTask(
                project = project,
                suffix = "Web$flavor",
                targetName = t.name,
                sourceCompilation = electricComp,
                extension = extension,
                kjestExtension = kjestExtension
            )
            attachDiscoverySourceOnce(electricComp, discoveryTask)
            val binaries = t.binaries.executable(electricComp)
            val devBinary = binaries.first { it.mode == KotlinJsBinaryMode.DEVELOPMENT }
            Triple(t.name, devBinary.linkSyncTask, devBinary.mainFile)
        }

        return project.tasks.register(taskName, GenericUiWebDistributionTask::class.java) {
            GenericUiGradlePlugin.configureWebDistributionTaskInstance(
                project = project,
                extension = extension,
                task = this,
                variant = "development",
                outputRelPath = outputRelPath
            )
            includeTestScripts.set(true)
            enableJsRuntime.set(isJs)
            enableWasmRuntime.set(!isJs)
            if (testDistInfo != null) {
                val (targetDirName, syncTask, _) = testDistInfo
                val candidateDirs = listOf(
                    project.layout.buildDirectory.dir("compileSync/$targetDirName/jestElectricRunner/jestElectricRunnerDevelopmentExecutable/kotlin"),
                    project.layout.buildDirectory.dir("compileSync/$targetDirName/jestElectricRunner/developmentExecutable/kotlin"),
                    project.layout.buildDirectory.dir("dist/$targetDirName/jestElectricRunnerDevelopmentExecutable")
                )
                if (isJs) {
                    candidateDirs.forEach { jsTestOutputDirs.from(it) }
                } else {
                    candidateDirs.forEach { wasmJsTestOutputDirs.from(it) }
                }
                dependsOn(syncTask)
            }
            dependsOn(project.provider {
                val baseDeps = if (isJs) {
                    listOf(
                        "generateGenericUiLaunchers",
                        "compileGenericUiResources",
                        "compileGenericUiSass",
                        "jsProcessResources",
                        "compileDevelopmentExecutableKotlinJs",
                        "jsDevelopmentExecutableCompileSync",
                        "compileKotlinJs",
                        "compileJestElectricRunnerDevelopmentExecutableKotlinJs",
                        "jsJestElectricRunnerDevelopmentExecutableCompileSync",
                        "compileJestElectricRunnerKotlinJs"
                    )
                } else {
                    listOf(
                        "generateGenericUiLaunchers",
                        "compileGenericUiResources",
                        "compileGenericUiSass",
                        "wasmJsProcessResources",
                        "compileDevelopmentExecutableKotlinWasmJs",
                        "wasmJsDevelopmentExecutableCompileSync",
                        "compileKotlinWasmJs",
                        "compileJestElectricRunnerDevelopmentExecutableKotlinWasmJs",
                        "wasmJsJestElectricRunnerDevelopmentExecutableCompileSync",
                        "compileJestElectricRunnerKotlinWasmJs"
                    )
                }
                baseDeps.mapNotNull { project.tasks.findByName(it) } +
                    GenericUiMultiplatformConfigurator.resolveCompanionDependencyBuildTasks(project, extension)
            })
        }
    }

    private fun registerSwingWebViewTask(
        project: Project,
        taskName: String,
        description: String,
        runtime: String,
        distTaskProvider: TaskProvider<GenericUiWebDistributionTask>,
        webRunnerClasspath: FileCollection,
        perTestMsProvider: Provider<Long>,
        globalMsProvider: Provider<Long>,
        visualProvider: Provider<Boolean>,
        suiteFilterProvider: Provider<String>
    ): TaskProvider<GenericUiSwingWebViewTestTask> {
        if (project.tasks.findByName(taskName) != null) {
            return project.tasks.named(taskName, GenericUiSwingWebViewTestTask::class.java)
        }
        return project.tasks.register(taskName, GenericUiSwingWebViewTestTask::class.java) {
            this.group = VERIFICATION_GROUP
            this.description = description
            this.runtime.set(runtime)
            this.bundleDir.set(distTaskProvider.flatMap { it.outputDirectory })
            this.junitXmlDir.set(project.layout.buildDirectory.dir("test-results/$taskName"))
            this.perTestTimeoutMs.convention(perTestMsProvider)
            this.globalTimeoutMs.convention(globalMsProvider)
            this.visual.set(visualProvider)
            this.suiteFilter.set(suiteFilterProvider)
            this.classpath = webRunnerClasspath
            dependsOn(distTaskProvider)
        }
    }

    private fun registerNodeJestTask(
        project: Project,
        target: KotlinJsIrTarget,
        taskName: String,
        flavor: String,
        extension: GenericUiExtension,
        kjestExtension: KJestExtension?,
        cliArgsProvider: Provider<List<String>>,
        timeoutSecondsProvider: Provider<Long>,
        projectDirPath: String
    ): TaskProvider<KJestExecTask> {
        if (project.tasks.findByName(taskName) != null) {
            return project.tasks.named(taskName, KJestExecTask::class.java)
        }
        val mainComp = target.compilations.getByName("main")
        val electricComp = target.compilations.maybeCreate("jestElectricRunner").also { c ->
            if (mainComp !in c.associatedCompilations) {
                c.associateWith(mainComp)
            }
        }
        val discoveryTask = ensureDiscoveryTask(
            project = project,
            suffix = "Node$flavor",
            targetName = target.name,
            sourceCompilation = electricComp,
            extension = extension,
            kjestExtension = kjestExtension
        )
        attachDiscoverySourceOnce(electricComp, discoveryTask)
        val binaries = target.binaries.executable(electricComp)
        val devBinary = binaries.first { it.mode == KotlinJsBinaryMode.DEVELOPMENT }
        val syncTaskProvider = devBinary.linkSyncTask
        val mainFileProvider = devBinary.mainFile
        val nodeExeProvider = resolveNodeExecutableProvider(project)

        return project.tasks.register(taskName, KJestExecTask::class.java) {
            group = VERIFICATION_GROUP
            description = "Runs GenericUI JestElectricRunner tests on ${target.name} (Node.js)."
            executionMode.set(KJestExecTask.MODE_NODE)
            executableFile.set(mainFileProvider)
            nodeExecutable.set(nodeExeProvider)
            cliArgs.set(cliArgsProvider)
            workingDirPath.set(projectDirPath)
            junitXmlEnabled.set(true)
            junitXmlOutputDir.set(project.layout.buildDirectory.dir("test-results/$taskName"))
            timeout.set(timeoutSecondsProvider.map { Duration.ofSeconds(it) })
            dependsOn(syncTaskProvider)
        }
    }

    private fun resolveOrCreateWebRunnerClasspath(
        project: Project,
        extension: GenericUiExtension
    ): FileCollection {
        val existing = project.configurations.findByName(WEB_RUNNER_RUNTIME_CONFIG)
        if (existing != null) return existing
        return project.configurations.create(WEB_RUNNER_RUNTIME_CONFIG).apply {
            isCanBeConsumed = false
            isCanBeResolved = true
            isVisible = false
            attributes {
                attribute(Usage.USAGE_ATTRIBUTE, project.objects.named(Usage::class.java, Usage.JAVA_RUNTIME))
                attribute(Category.CATEGORY_ATTRIBUTE, project.objects.named(Category::class.java, Category.LIBRARY))
                attribute(
                    LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE,
                    project.objects.named(LibraryElements::class.java, LibraryElements.JAR)
                )
                attribute(
                    TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE,
                    project.objects.named(TargetJvmEnvironment::class.java, TargetJvmEnvironment.STANDARD_JVM)
                )
                attribute(KotlinPlatformType.attribute, KotlinPlatformType.jvm)
            }
            val dep = if (project.findProject(":tests:web-runner") != null) {
                project.dependencies.project(mapOf("path" to ":tests:web-runner"))
            } else {
                project.dependencies.create("com.nexustools.genericui.tests:web-runner:${extension.version}")
            }
            dependencies.add(dep)
        }
    }

    private fun ensureNativeJestRunnerBinary(
        project: Project,
        target: KotlinNativeTarget,
        suffix: String,
        extension: GenericUiExtension,
        kjestExtension: KJestExtension?,
        binaryBaseName: String
    ): TaskProvider<out org.jetbrains.kotlin.gradle.tasks.KotlinNativeLink> {
        val mainComp = target.compilations.getByName("main")
        val electricComp = target.compilations.maybeCreate("jestElectricRunner").also { c ->
            if (mainComp !in c.associatedCompilations) {
                c.associateWith(mainComp)
            }
        }
        val discoveryTask = ensureDiscoveryTask(
            project = project,
            suffix = suffix,
            targetName = target.name,
            sourceCompilation = electricComp,
            extension = extension,
            kjestExtension = kjestExtension
        )
        attachDiscoverySourceOnce(electricComp, discoveryTask)

        val runnerBinName = nativeRunnerBinaryName(extension)
        val existingBin = target.binaries.findExecutable(runnerBinName, NativeBuildType.DEBUG)
        val jestBinary = existingBin ?: target.binaries.executable(runnerBinName, listOf(NativeBuildType.DEBUG)) {
            compilation = electricComp
            entryPoint = GENERATED_MAIN_ENTRY
            baseName = binaryBaseName
        }.let { target.binaries.getExecutable(runnerBinName, NativeBuildType.DEBUG) }
        return jestBinary.linkTaskProvider
    }

    private fun nativeRunnerBinaryName(extension: GenericUiExtension): String =
        if (extension.testing.enableRawJestTasks) "jestRunnerElectric" else "jestRunner"

    private fun registerNativeJestExecTask(
        project: Project,
        taskName: String,
        description: String,
        linkTaskProvider: TaskProvider<out org.jetbrains.kotlin.gradle.tasks.KotlinNativeLink>,
        cliArgsProvider: Provider<List<String>>,
        timeoutSecondsProvider: Provider<Long>,
        projectDirPath: String,
        hostRunnable: Boolean,
        envVars: Map<String, String> = emptyMap()
    ): TaskProvider<KJestExecTask> {
        if (project.tasks.findByName(taskName) != null) {
            return project.tasks.named(taskName, KJestExecTask::class.java)
        }
        return project.tasks.register(taskName, KJestExecTask::class.java) {
            this.group = VERIFICATION_GROUP
            this.description = description
            this.executionMode.set(KJestExecTask.MODE_NATIVE)
            this.executableFile.fileProvider(linkTaskProvider.flatMap { it.outputFile })
            this.cliArgs.set(cliArgsProvider)
            this.workingDirPath.set(projectDirPath)
            this.junitXmlEnabled.set(true)
            this.junitXmlOutputDir.set(project.layout.buildDirectory.dir("test-results/$taskName"))
            this.timeout.set(timeoutSecondsProvider.map { Duration.ofSeconds(it) })
            for ((k, v) in envVars) {
                this.environmentVariables.put(k, v)
            }
            this.dependsOn(linkTaskProvider)
            this.onlyIf { hostRunnable }
        }
    }

    private fun resolveKNodeBootstrapPrologueLine(
        isLibraryModule: Boolean,
        hasBootstrapTask: Boolean,
        suffix: String,
        extension: GenericUiExtension
    ): String? {
        if (isLibraryModule) return null
        if (!hasBootstrapTask) return null
        if (!extension.knode.generateBootstrap) return null
        val knodePkg = extension.knode.app.resolveGeneratedPackageName().trim()
        if (knodePkg.isEmpty()) return null
        return when (suffix) {
            "Android" -> if (extension.backends.androidEnabled) {
                "run { val _ctx = try { org.robolectric.RuntimeEnvironment.getApplication() } catch (_: Throwable) { null }; " +
                    "if (_ctx != null) $knodePkg.KNodeGeneratedBootstrap.install(_ctx) }"
            } else {
                null
            }
            "WindowsX64" -> if (extension.backends.windowsEnabled ||
                (extension.backends.cursesEnabled && extension.backends.cursesConfig.enableMingwX64)
            ) {
                "$knodePkg.KNodeGeneratedBootstrap.install()"
            } else {
                null
            }
            "MacosArm64", "MacosX64" -> if (extension.backends.macosEnabled) {
                "$knodePkg.KNodeGeneratedBootstrap.install()"
            } else {
                null
            }
            "LinuxX64", "LinuxArm64", "GtkX64", "GtkArm64", "KdeX64", "KdeArm64" -> if (
                extension.backends.gtkEnabled || extension.backends.kdeEnabled || extension.backends.cursesEnabled
            ) {
                "$knodePkg.KNodeGeneratedBootstrap.install()"
            } else {
                null
            }
            "IosArm64", "IosSimulatorArm64" -> if (extension.backends.iosEnabled) {
                "$knodePkg.KNodeGeneratedBootstrap.install()"
            } else {
                null
            }
            "IpadosArm64", "IpadosSimulatorArm64" -> if (extension.backends.ipadosEnabled) {
                "$knodePkg.KNodeGeneratedBootstrap.install()"
            } else {
                null
            }
            "WebJs", "WebWasmJs" -> if (extension.backends.webEnabled) {
                "$knodePkg.KNodeGeneratedBootstrap.install()"
            } else {
                null
            }
            "Jvm" -> if (extension.backends.swingConfig.enabled || extension.knode.backends.desktopJvmEnabled) {
                "$knodePkg.KNodeGeneratedBootstrap.install()"
            } else {
                null
            }
            else -> null
        }
    }

    private fun ensureDiscoveryTask(
        project: Project,
        suffix: String,
        targetName: String,
        sourceCompilation: KotlinCompilation<*>,
        extension: GenericUiExtension,
        kjestExtension: KJestExtension?
    ): TaskProvider<KJestTestDiscoveryTask> {
        val taskName = "discoverJestElectricRunner$suffix"
        if (project.tasks.findByName(taskName) != null) {
            return project.tasks.named(taskName, KJestTestDiscoveryTask::class.java)
        }
        val discoveryOutProvider = project.layout.buildDirectory.dir("generated/jestElectricRunner/$targetName")
        val buildDirProvider = project.layout.buildDirectory.asFile
        val isLibraryModule = GenericUiGradlePlugin.isGenericUiLibraryModule(project)
        val hasBootstrapTask = project.tasks.findByName("generateKNodeBootstrap") != null
        return project.tasks.register(taskName, KJestTestDiscoveryTask::class.java) {
            this.targetName.set(targetName)
            this.autoDiscoverSuites.set(
                project.provider { kjestExtension?.autoDiscoverSuites?.getOrElse(true) ?: true }
            )
            this.mainPrologueLines.addAll(
                project.provider {
                    listOfNotNull(
                        resolveKNodeBootstrapPrologueLine(isLibraryModule, hasBootstrapTask, suffix, extension)
                    )
                }
            )
            if (suffix == "WebJs" || suffix == "WebWasmJs") {
                this.mainPrologueLines.add("com.nexustools.genericui.tests.web.WebJestElectricBootstrap.installIfEnabled()")
            } else if (!GenericUiGradlePlugin.isGenericUiLibraryModule(project)) {
                val nativeDescriptorTargetCap = when (suffix) {
                    "WindowsX64" -> if (extension.backends.windowsEnabled) "Windows" else null
                    "MacosArm64", "MacosX64" -> if (extension.backends.macosEnabled) "Macos" else null
                    "LinuxX64", "LinuxArm64" -> when {
                        extension.backends.gtkEnabled -> "Gtk"
                        extension.backends.kdeEnabled -> "Kde"
                        else -> null
                    }
                    "GtkX64", "GtkArm64" -> if (extension.backends.gtkEnabled) "Gtk" else null
                    "KdeX64", "KdeArm64" -> if (extension.backends.kdeEnabled) "Kde" else null
                    "IosArm64", "IosSimulatorArm64" -> if (extension.backends.iosEnabled) "Ios" else null
                    "IpadosArm64", "IpadosSimulatorArm64" -> if (extension.backends.ipadosEnabled) "Ipados" else null
                    else -> null
                }
                if (nativeDescriptorTargetCap != null) {
                    val discovered = GenericUiFragmentScanner.scanProject(project.projectDir)
                    if (discovered.any { it.isMainFragment && !it.isApplicationClass }) {
                        val generatedPkg = GenericUiGenerateLaunchersTask.resolveGeneratedLauncherPackage(
                            extension = extension,
                            projectGroup = project.group.toString(),
                            discoveredFragments = discovered
                        )
                        this.mainPrologueLines.add(
                            "run { val _d = $generatedPkg.Generated${nativeDescriptorTargetCap}AppDescriptor.create(); " +
                                "_d.providerInstallers.forEach { it.invoke() }; _d.resourceRegistryInstaller?.invoke() }"
                        )
                    }
                }
            }
            this.sourceFiles.from(
                project.provider {
                    val outPath = discoveryOutProvider.get().asFile.canonicalPath
                    val buildPath = buildDirProvider.get().canonicalPath
                    sourceCompilation.allKotlinSourceSets
                        .asSequence()
                        .flatMap { it.kotlin.srcDirs.asSequence() }
                        .filter { dir ->
                            val p = dir.canonicalPath
                            p != outPath &&
                                !p.startsWith(outPath + File.separator) &&
                                p != buildPath &&
                                !p.startsWith(buildPath + File.separator)
                        }
                        .distinct()
                        .map { dir ->
                            project.fileTree(dir) {
                                include("**/*.kt")
                            }
                        }
                        .toList()
                }
            )
            this.outputDir.set(discoveryOutProvider)
            this.dependsOn(project.provider {
                listOf("generateGenericUiLaunchers", "generateKNodeBootstrap").mapNotNull { project.tasks.findByName(it) }
            })
        }
    }

    private fun attachDiscoverySourceOnce(
        compilation: KotlinCompilation<*>,
        discoveryTask: TaskProvider<KJestTestDiscoveryTask>
    ) {
        val key = "com.nexustools.genericui.discoveryAttached.${compilation.target.name}.${compilation.name}"
        val extras = compilation.target.project.extensions.extraProperties
        if (extras.has(key)) return
        extras.set(key, true)
        compilation.defaultSourceSet.kotlin.srcDir(discoveryTask.flatMap { it.outputDir })
    }

    private fun configureCoverageReportTask(
        project: Project,
        kjestExtension: KJestExtension?,
        jvmExecTasks: List<TaskProvider<KJestExecTask>>
    ) {
        if (jvmExecTasks.isEmpty()) return
        KJestCoverageConfigurator.configureJvmAndAndroidJacoco(
            project,
            GenericUiGradlePlugin.GENERICUI_JEST_TASK_PREFIX
        )
        if (kjestExtension != null) {
            KJestCoverageConfigurator.configureJsAndNativeCoverage(project, kjestExtension)
        }
    }

    private fun buildCliArgsProvider(
        project: Project,
        extension: GenericUiExtension,
        kjestExtension: KJestExtension?
    ): Provider<List<String>> = project.provider {
        val args = mutableListOf<String>()
        val namePattern = project.providers.gradleProperty("kjestTestName").orNull
            ?: kjestExtension?.testNamePattern?.orNull
        if (!namePattern.isNullOrBlank()) {
            args.add("-t")
            args.add(namePattern)
        }
        val pathPattern = project.providers.gradleProperty("kjestTestPath").orNull
            ?: kjestExtension?.testPathPattern?.orNull
        if (!pathPattern.isNullOrBlank()) {
            args.add("--testPathPattern=$pathPattern")
        }
        val updateSnap = project.providers.gradleProperty("kjestUpdateSnapshots").orNull?.equals("true", ignoreCase = true) == true ||
            (kjestExtension?.updateSnapshots?.getOrElse(false) == true)
        if (updateSnap) args.add("-u")
        val bailCount = project.providers.gradleProperty("kjestBail").orNull
            ?.let { if (it.equals("true", ignoreCase = true)) 1 else it.toIntOrNull() }
            ?: kjestExtension?.bail?.getOrElse(0)
            ?: 0
        if (bailCount > 0) args.add("--bail=$bailCount")
        val verbose = project.providers.gradleProperty("kjestVerbose").orNull?.equals("true", ignoreCase = true) == true ||
            (kjestExtension?.verbose?.getOrElse(false) == true)
        if (verbose) args.add("--verbose")
        val timeoutMs = project.providers.gradleProperty("kjestTimeoutMs").orNull?.toLongOrNull()
            ?: extension.testing.perTestTimeoutMs.coerceAtLeast(100L)
        args.add("--testTimeout=$timeoutMs")
        args
    }

    private fun disableLegacyTestTasks(project: Project) {
        val hideLegacyTask: (Task) -> Unit = { task ->
            if (isLegacyTestTask(task)) {
                task.enabled = false
                task.group = null
            }
        }
        project.tasks.configureEach {
            hideLegacyTask(this)
        }
        project.tasks.withType(AbstractTestTask::class.java).configureEach {
            hideLegacyTask(this)
        }
        project.gradle.projectsEvaluated {
            project.tasks.withType(AbstractTestTask::class.java).configureEach {
                hideLegacyTask(this)
            }
            for (taskName in project.tasks.names.toList()) {
                if (taskName in LEGACY_TEST_TASK_NAMES) {
                    project.tasks.named(taskName).configure {
                        hideLegacyTask(this)
                    }
                }
            }
        }
    }

    private fun rewireCheckLifecycle(
        project: Project,
        aggregateTask: TaskProvider<Task>?,
        extension: GenericUiExtension
    ) {
        project.tasks.matching { it.name == "check" }.configureEach {
            val keptDeps = dependsOn.filterNot { dep -> isLegacyTestDependency(dep) }
            setDependsOn(keptDeps)
            if (aggregateTask != null) {
                dependsOn(aggregateTask)
            }
            if (extension.testing.forbidLegacyJUnit) {
                project.tasks.findByName(GenericUiGradlePlugin.TASK_VERIFY_GENERICUI_JEST_ONLY_TESTS)?.let {
                    dependsOn(it)
                }
            }
        }
    }

    private fun isLegacyTestDependency(dep: Any): Boolean = when (dep) {
        is Task -> isLegacyTestTask(dep)
        is TaskProvider<*> -> dep.name in LEGACY_TEST_TASK_NAMES
        is String -> dep in LEGACY_TEST_TASK_NAMES
        else -> false
    }

    private fun isLegacyTestTask(task: Task): Boolean {
        if (task is KJestExecTask || task is KJestTestDiscoveryTask || task is GenericUiSwingWebViewTestTask) {
            return false
        }
        if (task is AbstractTestTask) return true
        if (task.name in LEGACY_TEST_TASK_NAMES) return true
        return task.javaClass.name == KOTLIN_TEST_REPORT_CLASS
    }

    private fun ensureTask(
        project: Project,
        name: String,
        description: String
    ): TaskProvider<Task> {
        if (project.tasks.findByName(name) != null) {
            return project.tasks.named(name)
        }
        return project.tasks.register(name) {
            this.group = VERIFICATION_GROUP
            this.description = description
        }
    }

    private fun resolveVisualWebTests(project: Project, extension: GenericUiExtension): Boolean {
        val visualWebProp = project.providers.gradleProperty("visualWebTests").orNull?.trim()
        if (!visualWebProp.isNullOrEmpty()) return visualWebProp.equals("true", ignoreCase = true)
        val visualWinProp = project.providers.gradleProperty("visualOnWindows").orNull?.trim()
        if (!visualWinProp.isNullOrEmpty()) return visualWinProp.equals("true", ignoreCase = true)
        return extension.testing.visualWebTests
    }

    private fun wirePosixAppResourcesForJestRunner(
        project: Project,
        target: KotlinNativeTarget,
        platformDirName: String,
        runnerBinName: String,
        linkTaskProvider: TaskProvider<out org.jetbrains.kotlin.gradle.tasks.KotlinNativeLink>,
        mediaEnabled: Boolean
    ) {
        if (GenericUiGradlePlugin.isGenericUiLibraryModule(project)) return
        val konanName = GenericUiMultiplatformConfigurator.resolveKonanTargetName(target)
        val (appResObj, compileTaskName) =
            GenericUiMultiplatformConfigurator.ensurePosixAppResourcesObjectTask(project, platformDirName, konanName)
        val jestBinary = target.binaries.getExecutable(runnerBinName, NativeBuildType.DEBUG)
        val exportOpt = if (platformDirName == "macos") {
            "-Wl,-export_dynamic"
        } else {
            "-Wl,--export-dynamic-symbol=genericui_res_lookup_app"
        }
        if (exportOpt !in jestBinary.linkerOpts) {
            jestBinary.linkerOpts.add(exportOpt)
        }
        if (appResObj.absolutePath !in jestBinary.linkerOpts) {
            jestBinary.linkerOpts.add(appResObj.absolutePath)
        }
        linkTaskProvider.configure {
            dependsOn(project.provider {
                listOfNotNull(
                    compileTaskName,
                    "prepareGenericUiDesktopResources",
                    "compileGenericUiResources",
                    "generateGenericUiLaunchers",
                    if (mediaEnabled) "bundleGenericUiVlc" else null
                ).mapNotNull { project.tasks.findByName(it) }
            })
        }
    }

    private data class SecondaryPosixExecutableSpec(
        val binaryBaseName: String,
        val sourceDirRelative: String,
        val linkTaskName: String
    )

    private fun collectSecondaryPosixExecutableSpecs(
        project: Project,
        extension: GenericUiExtension,
        targetName: String,
        targetSuffix: String,
        toolkitPrefix: String = ""
    ): List<SecondaryPosixExecutableSpec> {
        if (GenericUiGradlePlugin.isGenericUiLibraryModule(project) || !extension.application.createExecutableBinaries) {
            return emptyList()
        }
        val secondaryExes = GenericUiMultiplatformConfigurator
            .collectDesktopContextAndSecondaryExecutables(project, extension)
            .second
        if (secondaryExes.isEmpty()) return emptyList()
        val toolkitCap = toolkitPrefix.replaceFirstChar { it.uppercaseChar() }
        return buildList {
            for (sec in secondaryExes) {
                val safePrefix = GenericUiMultiplatformConfigurator.sanitizeBinaryNamePrefix(sec.binaryBaseName)
                val safeCap = safePrefix.replaceFirstChar { it.uppercaseChar() }
                if (toolkitPrefix.isNotEmpty()) {
                    add(
                        SecondaryPosixExecutableSpec(
                            binaryBaseName = sec.binaryBaseName,
                            sourceDirRelative = "bin/$targetName/$toolkitPrefix${safeCap}DebugExecutable",
                            linkTaskName = "link$toolkitCap${safeCap}DebugExecutable$targetSuffix"
                        )
                    )
                }
                add(
                    SecondaryPosixExecutableSpec(
                        binaryBaseName = sec.binaryBaseName,
                        sourceDirRelative = "bin/$targetName/${safePrefix}DebugExecutable",
                        linkTaskName = "link${safeCap}DebugExecutable$targetSuffix"
                    )
                )
            }
        }.distinct()
    }

    private fun stageSecondaryPosixExecutables(
        buildDir: File,
        destDir: File,
        specs: List<SecondaryPosixExecutableSpec>
    ) {
        if (specs.isEmpty()) return
        destDir.mkdirs()
        for (spec in specs) {
            val secBinDir = File(buildDir, spec.sourceDirRelative)
            if (!secBinDir.isDirectory) continue
            val candidate = listOf(
                File(secBinDir, "${spec.binaryBaseName}.kexe"),
                File(secBinDir, spec.binaryBaseName)
            ).firstOrNull { it.isFile } ?: continue
            val targetFile = File(destDir, spec.binaryBaseName)
            if (!targetFile.exists() ||
                targetFile.length() != candidate.length() ||
                targetFile.lastModified() != candidate.lastModified()
            ) {
                candidate.copyTo(targetFile, overwrite = true)
            }
            targetFile.setExecutable(true, false)
            secBinDir.listFiles()?.forEach { lib ->
                val name = lib.name
                val isSharedLib = lib.isFile && (
                    name.endsWith(".dylib") ||
                        name.endsWith(".so") ||
                        name.contains(".so.")
                    )
                if (isSharedLib) {
                    val destLib = File(destDir, name)
                    if (!destLib.exists()) {
                        lib.copyTo(destLib, overwrite = false)
                    }
                }
            }
        }
    }

    private fun stageSecondaryWindowsExecutables(
        buildDir: File,
        destDir: File,
        secondarySafePrefixes: List<String>
    ) {
        if (secondarySafePrefixes.isEmpty()) return
        destDir.mkdirs()
        for (safePrefix in secondarySafePrefixes) {
            val secBinDir = File(buildDir, "bin/mingwX64/${safePrefix}DebugExecutable")
            if (!secBinDir.isDirectory) continue
            secBinDir.listFiles()?.forEach { candidate ->
                if (candidate.isFile && candidate.extension.equals("exe", ignoreCase = true)) {
                    val targetFile = File(destDir, candidate.name)
                    if (!targetFile.exists() ||
                        targetFile.length() != candidate.length() ||
                        targetFile.lastModified() != candidate.lastModified()
                    ) {
                        candidate.copyTo(targetFile, overwrite = true)
                    }
                }
            }
        }
    }

    private fun resolveNodeExecutableProvider(project: Project): Provider<String> = project.provider {
        val gradleProp = project.providers.gradleProperty("knode.nodeExecutable").orNull
        if (!gradleProp.isNullOrBlank()) return@provider gradleProp
        val isWin = isWindowsHost()
        val exeName = if (isWin) "node.exe" else "node"
        val userHome = File(System.getProperty("user.home"), ".gradle/nodejs")
        if (userHome.isDirectory) {
            val found = userHome.walkTopDown()
                .maxDepth(4)
                .firstOrNull { it.isFile && it.name.equals(exeName, ignoreCase = isWin) }
            if (found != null) return@provider found.absolutePath
        }
        "node"
    }

    private fun isWindowsHost(): Boolean =
        System.getProperty("os.name").orEmpty().lowercase().contains("win")

    private fun isMacosHost(): Boolean =
        System.getProperty("os.name").orEmpty().lowercase().let { it.contains("mac") || it.contains("darwin") }

    private fun isLinuxHost(): Boolean =
        System.getProperty("os.name").orEmpty().lowercase().contains("linux")

    private fun hostArch(): String {
        val raw = System.getProperty("os.arch").orEmpty().lowercase()
        return when {
            raw.contains("aarch64") || raw.contains("arm64") -> "arm64"
            raw.contains("x86_64") || raw.contains("amd64") -> "x64"
            raw.contains("x86") || raw.contains("i386") || raw.contains("i686") -> "x32"
            else -> raw
        }
    }
}
