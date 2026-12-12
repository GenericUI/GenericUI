package com.nexustools.genericui.plugin

import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val phase2CodegenAndAndroidTasksSuite: JestSuiteNode = jestSuite("Phase2CodegenAndAndroidTasksTest") {

    it("single commonMain project generates per-target launchers 1-to-1 Android activities manifest iosApp and multi-backend Resource class", timeoutMs = 60_000L) {

        val project = ProjectBuilder.builder().withName("studio-app").build()
        project.group = "com.example.studio"
        project.version = "1.2.0"
        project.pluginManager.apply("com.nexustools.genericui")

        val ext = project.extensions.getByType(GenericUiExtension::class.java)
        ext.app {
            id = "com.example.studio"
            name = "Studio App"
            version = "1.2.0"
            packageName = "com.example.studio"
        }
        ext.backends {
            all()
        }
        ext.extensions {
            dsl(true)
            canvas2d(true)
            mediaControls(true)
        }
        ext.common {
            window {
                title = "Studio Universal"
                size(1280, 720)
            }
            theme {
                color = "#0d6efd"
            }
        }
        ext.styles {
            globalStyleSheet = "styles/studio.scss"
        }
        ext.windows {
            window {
                title = "Studio Windows"
                size(1600, 900)
            }
        }
        ext.android {
            manifest {
                permissions("android.permission.INTERNET", "android.permission.FOREGROUND_SERVICE")
                activityDefaults {
                    activityAttribute("android:supportsPictureInPicture", "true")
                }
            }
            services {
                service("com.example.studio.BackgroundSyncService") {
                    exported = false
                    foregroundServiceType = "dataSync"
                    intentAction("com.example.studio.ACTION_SYNC")
                }
            }
        }

        // Write single-commonMain fragments (@MainAppFragment for COMMON and MOBILE_COMMON, plus @AppFragment)
        val srcDir = File(project.projectDir, "src/commonMain/kotlin/com/example/studio").apply { mkdirs() }
        File(srcDir, "StudioFragments.kt").writeText(
            """
            package com.example.studio

            import com.nexustools.genericui.component.fragment.AppApplication
            import com.nexustools.genericui.component.fragment.AppFragment
            import com.nexustools.genericui.component.fragment.Fragment
            import com.nexustools.genericui.component.fragment.MainAppFragment
            import com.nexustools.genericui.component.shell.Application
            import com.nexustools.genericui.enums.system.AppTarget

            @AppApplication(targets = [AppTarget.COMMON], label = "Studio Custom App")
            class StudioApplication : Application()

            @MainAppFragment(targets = [AppTarget.COMMON], label = "Studio Desktop & Web")
            class DesktopAndWebMainFragment : Fragment()

            @MainAppFragment(targets = [AppTarget.MOBILE_COMMON], label = "Studio Mobile")
            class MobileMainFragment : Fragment()

            @AppFragment(targets = [AppTarget.COMMON], label = "Preferences", exported = true)
            class PreferencesFragment : Fragment()
            """.trimIndent()
        )

        // Write resources in src/commonMain/resources (drawable, values/strings.xml, xml/app_config.xml)
        val resRoot = File(project.projectDir, "src/commonMain/resources").apply { mkdirs() }
        val drawableDir = File(resRoot, "drawable").apply { mkdirs() }
        File(drawableDir, "logo.png").writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
        val valuesDir = File(resRoot, "values").apply { mkdirs() }
        File(valuesDir, "strings.xml").writeText(
            """
            <resources>
                <string name="app_title">Studio App</string>
                <color name="brand_primary">#0d6efd</color>
                <dimen name="toolbar_height">48dp</dimen>
                <integer name="max_recent_files">10</integer>
                <bool name="enable_grid">true</bool>
            </resources>
            """.trimIndent()
        )
        val xmlDir = File(resRoot, "xml").apply { mkdirs() }
        File(xmlDir, "app_config.xml").writeText("<config version=\"1\"/>")
        val stylesDir = File(resRoot, "styles").apply { mkdirs() }
        File(stylesDir, "studio.scss").writeText(".studio-shell { background-color: @color/brand_primary; }")
        val cursorsDir = File(resRoot, "cursors").apply { mkdirs() }
        File(cursorsDir, "crosshair.svg").writeText("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 24 24\"><path d=\"M12 2L12 22M2 12L22 12\"/></svg>")

        // 1. Validate app
        val validateTask = project.tasks.getByName("genericuiValidateApp") as GenericUiValidateAppTask
        validateTask.validateApp()
        val validationReport = validateTask.validationReportFile.get().asFile.readText()
        expect(validationReport.contains("backend.windows.mainFragment=com.example.studio.DesktopAndWebMainFragment")).toBe(true)
        expect(validationReport.contains("backend.web.mainFragment=com.example.studio.DesktopAndWebMainFragment")).toBe(true)
        expect(validationReport.contains("backend.android.mainFragment=com.example.studio.MobileMainFragment")).toBe(true)
        expect(validationReport.contains("backend.ios.mainFragment=com.example.studio.MobileMainFragment")).toBe(true)

        // 2. Generate launchers for Windows, macOS, GTK, KDE, Swing, iOS, Web
        val launchersTask = project.tasks.getByName("generateGenericUiLaunchers") as GenericUiGenerateLaunchersTask
        launchersTask.generateLaunchers()
        val launchersRoot = launchersTask.outputDirectory.get().asFile

        val winDescriptor = File(launchersRoot, "windows/kotlin/com/example/studio/generated/GeneratedWindowsAppDescriptor.kt")
        val winMain = File(launchersRoot, "windows/kotlin/com/example/studio/generated/GeneratedWindowsLauncherMain.kt")
        expect(winDescriptor.isFile).toBe(true)
        expect(winMain.isFile).toBe(true)
        val winDescriptorText = winDescriptor.readText()
        expect(winDescriptorText.contains("windowTitle = \"Studio Windows\"")).toBe(true)
        expect(winDescriptorText.contains("windowWidth = 1600")).toBe(true)
        expect(winDescriptorText.contains("themeMode = \"auto\"")).toBe(true)
        expect(winDescriptorText.contains("globalStyleSheetPath = \"styles/studio.scss\"")).toBe(true)
        expect(winDescriptorText.contains("app.addStyleSheet(\"styles/studio.scss\")")).toBe(true)
        expect(winDescriptorText.contains("mainFragmentClass = com.example.studio.DesktopAndWebMainFragment::class")).toBe(true)
        expect(winDescriptorText.contains("applicationFactory = { _: com.nexustools.genericui.component.fragment.FragmentBundle? -> com.example.studio.StudioApplication() }")).toBe(true)
        expect(winDescriptorText.contains("WindowsMediaControlsProvider.register()")).toBe(true)
        expect(winMain.readText().contains("app.addStyleSheet(\"styles/studio.scss\")")).toBe(true)
        expect(winMain.readText().contains("WindowsLauncher.launch(args, GeneratedWindowsAppDescriptor.create())")).toBe(true)

        val swingDescriptor = File(launchersRoot, "swing/kotlin/com/example/studio/generated/GeneratedSwingAppDescriptor.kt")
        expect(swingDescriptor.isFile).toBe(true)
        expect(swingDescriptor.readText().contains("applicationFactory = { _: com.nexustools.genericui.component.fragment.FragmentBundle? -> com.example.studio.StudioApplication() }")).toBe(true)

        val kdeDescriptor = File(launchersRoot, "kde/kotlin/com/example/studio/generated/GeneratedKdeAppDescriptor.kt")
        val kdeMain = File(launchersRoot, "kde/kotlin/com/example/studio/generated/GeneratedKdeLauncherMain.kt")
        val kdeBootstrap = File(launchersRoot, "kdeJestElectricRunner/kotlin/com/example/studio/generated/GeneratedKdeTestBootstrap.kt")
        expect(kdeDescriptor.isFile).toBe(true)
        expect(kdeMain.isFile).toBe(true)
        expect(kdeBootstrap.isFile).toBe(true)
        expect(kdeDescriptor.readText().contains("KdeMediaControlsProvider.register()")).toBe(true)
        expect(kdeMain.readText().contains("com.nexustools.genericui.kde.KdeLauncher.launch(args, GeneratedKdeAppDescriptor.create())")).toBe(true)
        expect(kdeBootstrap.readText().contains("KdeJestElectricBootstrap.installIfEnabled()")).toBe(true)

        val webDescriptor = File(launchersRoot, "web/kotlin/com/example/studio/generated/GeneratedWebAppDescriptor.kt")
        val webMain = File(launchersRoot, "web/kotlin/com/example/studio/generated/GeneratedWebLauncherMain.kt")
        expect(webDescriptor.isFile).toBe(true)
        expect(webMain.isFile).toBe(true)
        expect(webDescriptor.readText().contains("WebMediaControlsProvider.register()")).toBe(true)
        expect(!webDescriptor.readText().contains("applicationFactory =")).toBe(true)
        expect(webMain.readText().contains("WebLauncher.launch(GeneratedWebAppDescriptor.create())")).toBe(true)

        val iosDescriptor = File(launchersRoot, "ios/kotlin/com/example/studio/generated/GeneratedIosAppDescriptor.kt")
        val iosMain = File(launchersRoot, "ios/kotlin/com/example/studio/generated/GeneratedIosLauncherMain.kt")
        expect(iosDescriptor.isFile).toBe(true)
        expect(iosMain.isFile).toBe(true)
        expect(iosDescriptor.readText().contains("mainFragmentClass = com.example.studio.MobileMainFragment::class")).toBe(true)
        expect(!iosDescriptor.readText().contains("applicationFactory =")).toBe(true)
        expect(iosMain.readText().contains("fun MainViewController()")).toBe(true)
        expect(iosMain.readText().contains("com.nexustools.genericui.ios.IosLauncher.createRootViewController")).toBe(true)

        val ipadosDescriptor = File(launchersRoot, "ipados/kotlin/com/example/studio/generated/GeneratedIpadosAppDescriptor.kt")
        val ipadosMain = File(launchersRoot, "ipados/kotlin/com/example/studio/generated/GeneratedIpadosLauncherMain.kt")
        val ipadosBootstrap = File(launchersRoot, "ipadosJestElectricRunner/kotlin/com/example/studio/generated/GeneratedIpadosTestBootstrap.kt")
        expect(ipadosDescriptor.isFile).toBe(true)
        expect(ipadosMain.isFile).toBe(true)
        expect(ipadosBootstrap.isFile).toBe(true)
        expect(ipadosDescriptor.readText().contains("mainFragmentClass = com.example.studio.MobileMainFragment::class")).toBe(true)
        expect(ipadosMain.readText().contains("com.nexustools.genericui.ipados.IpadosLauncher.createRootViewController")).toBe(true)
        expect(ipadosBootstrap.readText().contains("IpadosJestElectricBootstrap.installIfEnabled()")).toBe(true)

        // 3. Generate 1:1 Android AppCompatActivity classes + GeneratedAndroidApplication
        val androidActivitiesTask = project.tasks.getByName("generateGenericUiAndroidActivities") as GenericUiGenerateAndroidActivitiesTask
        androidActivitiesTask.generate()
        val androidOutDir = androidActivitiesTask.outputDirectory.get().asFile
        val mobileMainActivityFile = File(androidOutDir, "com/example/studio/MobileMainFragmentActivity.kt")
        val prefsActivityFile = File(androidOutDir, "com/example/studio/PreferencesFragmentActivity.kt")
        val androidAppFile = File(androidOutDir, "com/example/studio/GeneratedAndroidApplication.kt")
        expect(mobileMainActivityFile.isFile).toBe(true)
        expect(prefsActivityFile.isFile).toBe(true)
        expect(androidAppFile.isFile).toBe(true)
        expect(mobileMainActivityFile.readText().contains("class MobileMainFragmentActivity : GenericUiFragmentActivity()")).toBe(true)
        expect(prefsActivityFile.readText().contains("class PreferencesFragmentActivity : GenericUiFragmentActivity()")).toBe(true)
        val androidAppText = androidAppFile.readText()
        expect(androidAppText.contains("themeMode = \"auto\"")).toBe(true)
        expect(androidAppText.contains("globalStyleSheetPath = \"styles/studio.scss\"")).toBe(true)
        expect(androidAppText.contains("com.example.studio.styles.StudioPrecompiledStyleSheet.install(app)")).toBe(true)
        expect(androidAppText.contains("app.addStyleSheet(\"styles/studio.scss\")")).toBe(true)
        expect(androidAppText.contains("AndroidActivityRegistry.register(fragmentClass = com.example.studio.MobileMainFragment::class, activityClass = com.example.studio.MobileMainFragmentActivity::class.java, isMain = true)")).toBe(true)
        expect(androidAppText.contains("AndroidActivityRegistry.register(fragmentClass = com.example.studio.PreferencesFragment::class, activityClass = com.example.studio.PreferencesFragmentActivity::class.java, isMain = false)")).toBe(true)

        // 4. Generate AndroidManifest.xml
        val manifestTask = project.tasks.getByName("generateGenericUiAndroidManifest") as GenericUiGenerateAndroidManifestTask
        manifestTask.generate()
        val manifestXml = manifestTask.outputManifestFile.get().asFile.readText()
        expect(manifestXml.contains("android:name=\"com.example.studio.GeneratedAndroidApplication\"")).toBe(true)
        expect(manifestXml.contains("android:name=\"com.example.studio.MobileMainFragmentActivity\"")).toBe(true)
        expect(manifestXml.contains("android:name=\"com.example.studio.PreferencesFragmentActivity\"")).toBe(true)
        expect(manifestXml.contains("android.intent.action.MAIN")).toBe(true)
        expect(manifestXml.contains("android.intent.category.LAUNCHER")).toBe(true)
        expect(manifestXml.contains("android:name=\"com.example.studio.BackgroundSyncService\"")).toBe(true)
        expect(manifestXml.contains("android:foregroundServiceType=\"dataSync\"")).toBe(true)
        expect(manifestXml.contains("com.example.studio.ACTION_SYNC")).toBe(true)

        // 5. Generate iOS & iPadOS Xcode host projects
        val iosAppTask = project.tasks.getByName("generateGenericUiIosApp") as GenericUiGenerateIosAppTask
        iosAppTask.generateIosApp()
        val iosAppDir = iosAppTask.outputDirectory.get().asFile
        expect(File(iosAppDir, "Info.plist").isFile).toBe(true)
        expect(File(iosAppDir, "Info.plist").readText().contains("<integer>1</integer>")).toBe(true)
        val iosAppSwiftText = File(iosAppDir, "iOSApp.swift").readText()
        expect(iosAppSwiftText.contains("UIApplicationDelegateAdaptor")).toBe(false)
        expect(iosAppSwiftText.contains("GenericUiIosAppDelegateAdaptor")).toBe(false)
        expect(File(iosAppDir, "iOSApp.swift").isFile).toBe(true)
        expect(File(iosAppDir, "ContentView.swift").isFile).toBe(true)
        expect(File(iosAppDir, "Assets.xcassets/AppIcon.appiconset/icon.png").isFile).toBe(true)
        expect(File(iosAppDir, "project.yml").isFile).toBe(true)
        expect(File(iosAppDir, "iosApp.xcodeproj/project.pbxproj").isFile).toBe(true)
        val iosLauncherText = File(
            project.layout.buildDirectory.asFile.get(),
            "generated/genericui/launchers/ios/kotlin/com/example/studio/generated/GeneratedIosLauncherMain.kt"
        ).readText()
        expect(iosLauncherText.contains("GenericUiIosAppDelegateBridge")).toBe(false)

        val ipadosAppTask = project.tasks.getByName("generateGenericUiIpadosApp") as GenericUiGenerateIosAppTask
        ipadosAppTask.generateIosApp()
        val ipadosAppDir = ipadosAppTask.outputDirectory.get().asFile
        expect(File(ipadosAppDir, "Info.plist").isFile).toBe(true)
        expect(File(ipadosAppDir, "Info.plist").readText().contains("<integer>2</integer>")).toBe(true)
        expect(File(ipadosAppDir, "Assets.xcassets/AppIcon.appiconset/icon.png").isFile).toBe(true)
        expect(File(ipadosAppDir, "ipadosApp.xcodeproj/project.pbxproj").isFile).toBe(true)

        // 6. Compile Android-style resources into Resource.kt (Resource.ResourceID), Web assets, and Windows .rc/.res/.o
        val resTask = project.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
        resTask.compileResources()
        val ktResDir = resTask.kotlinOutputDirectory.get().asFile
        val resourceKtFile = File(ktResDir, "com/example/studio/res/Resource.kt")
        expect(resourceKtFile.isFile).toBe(true)
        val resourceKtText = resourceKtFile.readText()
        expect(resourceKtText.contains("import com.nexustools.genericui.resources.*")).toBe(true)
        expect(resourceKtText.contains("object Resource")).toBe(true)
        expect(resourceKtText.contains("val logo: DrawableResourceID")).toBe(true)
        expect(resourceKtText.contains("val app_title: StringResourceID")).toBe(true)
        expect(resourceKtText.contains("val brand_primary: ColorResourceID")).toBe(true)
        expect(resourceKtText.contains("val app_config: XmlResourceID")).toBe(true)
        expect(resourceKtText.contains("object style")).toBe(true)
        expect(resourceKtText.contains("val studio: StyleResourceID")).toBe(true)
        val rKtText = File(ktResDir, "com/example/studio/res/R.kt").readText()
        expect(rKtText.contains("object style")).toBe(true)
        expect(rKtText.contains("val studio: StyleResourceID")).toBe(true)

        val backendResDir = resTask.backendOutputDirectory.get().asFile
        val winCurFile = File(backendResDir, "windows/cursors/crosshair.cur")
        expect(winCurFile.isFile).toBe(true)
        val curBytes = winCurFile.readBytes()
        expect(curBytes.size > 22).toBe(true)
        expect((curBytes[2].toInt() and 0xFF) or ((curBytes[3].toInt() and 0xFF) shl 8)).toEqual(2)
        expect(File(backendResDir, "web/app/drawable/logo.png").isFile).toBe(true)
        expect(File(backendResDir, "web/app/xml/app_config.xml").isFile).toBe(true)
        expect(File(backendResDir, "manifest/genericui-module-resources.json").isFile).toBe(true)
        expect(File(backendResDir, "windows/genericui_resources.rc").isFile).toBe(true)

        val winResCompileTask = project.tasks.getByName("compileGenericUiWindowsResources") as GenericUiCompileWindowsResourcesTask
        winResCompileTask.compileWindowsResources()
        expect(winResCompileTask.outputResFile.get().asFile.exists()).toBe(true)
        expect(winResCompileTask.outputObjectFile.get().asFile.exists()).toBe(true)
        expect(winResCompileTask.outputResFile.get().asFile.length() > 0L).toBe(true)
        expect(winResCompileTask.outputObjectFile.get().asFile.length() > 0L).toBe(true)

    }


    it("validateApp fails when no MainAppFragment is present for enabled backend", timeoutMs = 60_000L) {

        val discovered = GenericUiFragmentScanner.parseKotlinSource(
            """
            package com.example.app
            import com.nexustools.genericui.component.fragment.AppFragment

            @AppFragment
            class SecondaryFragment
            """.trimIndent()
        )

        val ex = (run { var caughtFailure1: IllegalStateException? = null; try { GenericUiValidateAppTask.validateDiscoveredFragments(
                discoveredFragments = discovered,
                enabledBackends = listOf(GenericUiVariantScope.WINDOWS),
                generatedLauncherPackage = "com.example.app.generated",
                requireMainAppFragment = true
            ) } catch (t: IllegalStateException) { caughtFailure1 = t }; expect(caughtFailure1).toBeNotNull(); caughtFailure1!! })
        val msg = (ex.message).also { expect(it).toBeNotNull() }!!
        expect(msg.contains("No @MainAppFragment found matching target backend 'windows'")).toBe(true)

    }


    it("Android APK packager resolves composite GenericUI module jars and verifies manifest and GenericUI classes in merged jar and dex", timeoutMs = 60_000L) {

        val project = ProjectBuilder.builder().withName("handler-app").build()
        project.pluginManager.apply("com.nexustools.genericui")

        val ext = project.extensions.getByType(GenericUiExtension::class.java)
        ext.backends {
            allMobile()
        }

        val apkTask = project.tasks.getByName("packageGenericUiAndroidDevelopmentApk") as GenericUiPackageAndroidApkTask

        // 1. Stage a composite GenericUI root at lib/GenericUI with compiled classes.jar in :common, :system, :jvm, :mobile
        val compositeGenericUiDir = File(project.projectDir, "lib/GenericUI").apply { mkdirs() }
        apkTask.includedBuildRootPaths.set(listOf(compositeGenericUiDir.absolutePath))
        apkTask.enabledGenericUiModulePaths.set(listOf(":common", ":system", ":jvm", ":mobile"))

        fun writeTestJar(jarFile: File, vararg classEntries: String) {
            jarFile.parentFile.mkdirs()
            java.util.jar.JarOutputStream(java.io.FileOutputStream(jarFile)).use { jos ->
                for (cls in classEntries) {
                    val entry = java.util.jar.JarEntry("${cls.replace('.', '/')}.class")
                    jos.putNextEntry(entry)
                    jos.write(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
                    jos.closeEntry()
                }
            }
        }

        writeTestJar(
            File(compositeGenericUiDir, "common/build/intermediates/runtime_library_classes_jar/androidMain/bundleAndroidMainClassesToRuntimeJar/classes.jar"),
            "com.nexustools.genericui.core.GenericUI",
            "com.nexustools.genericui.component.fragment.Fragment"
        )
        writeTestJar(
            File(compositeGenericUiDir, "system/build/intermediates/compile_library_classes_jar/androidMain/bundleAndroidMainClassesToCompileJar/classes.jar"),
            "com.nexustools.genericui.system.SystemRuntime"
        )
        writeTestJar(
            File(compositeGenericUiDir, "jvm/build/intermediates/runtime_library_classes_jar/androidMain/bundleAndroidMainClassesToRuntimeJar/classes.jar"),
            "com.nexustools.genericui.jvm.JvmRuntime"
        )
        writeTestJar(
            File(compositeGenericUiDir, "mobile/build/intermediates/runtime_library_classes_jar/androidMain/bundleAndroidMainClassesToRuntimeJar/classes.jar"),
            "com.nexustools.genericui.android.GenericUiAndroidApplication",
            "com.nexustools.genericui.android.GenericUiFragmentActivity",
            "com.nexustools.genericui.android.AndroidNativeFactory"
        )

        val moduleJarsDir = File(project.projectDir, "build/tmp-module-jars").apply { mkdirs() }
        val resolvedJars = apkTask.resolveModuleAndroidClassesJars(
            modulePaths = listOf(":GenericUI:common", ":GenericUI:system", ":GenericUI:jvm", ":GenericUI:mobile"),
            rootDir = project.projectDir,
            moduleJarsDir = moduleJarsDir
        )
        expect(resolvedJars.size).toEqual(4)

        // 2. Verify extractManifestRequiredClasses
        val manifestFile = File(project.projectDir, "build/AndroidManifest.xml").apply {
            parentFile.mkdirs()
            writeText(
                """
                <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                    package="com.nexustools.handler">
                    <application android:name="com.nexustools.handler.GeneratedAndroidApplication">
                        <activity android:name="com.nexustools.handler.ui.HandlerMainFragmentActivity" android:exported="true" />
                        <service android:name=".android.RequestPollingService" android:exported="false" />
                    </application>
                </manifest>
                """.trimIndent()
            )
        }
        val extractedClasses = apkTask.extractManifestRequiredClasses(manifestFile.readText(), "com.nexustools.handler")
        expect(extractedClasses).toEqual(listOf(
                "com.nexustools.handler.GeneratedAndroidApplication",
                "com.nexustools.handler.ui.HandlerMainFragmentActivity",
                "com.nexustools.handler.android.RequestPollingService"
            ))

        // 3. Verify that missing GenericUiAndroidApplication fails with GradleException
        val incompleteJar = File(project.projectDir, "build/incomplete-merged.jar")
        writeTestJar(
            incompleteJar,
            "com.nexustools.handler.GeneratedAndroidApplication",
            "com.nexustools.handler.ui.HandlerMainFragmentActivity",
            "com.nexustools.handler.android.RequestPollingService"
        )
        val dexDir = File(project.projectDir, "build/dex").apply { mkdirs() }
        File(dexDir, "classes.dex").writeText(
            "dex\n035\u0000" +
                "Lcom/nexustools/handler/GeneratedAndroidApplication;" +
                "Lcom/nexustools/handler/ui/HandlerMainFragmentActivity;" +
                "Lcom/nexustools/handler/android/RequestPollingService;" +
                "Lcom/nexustools/genericui/android/GenericUiAndroidApplication;" +
                "Lcom/nexustools/genericui/android/GenericUiFragmentActivity;" +
                "Lcom/nexustools/genericui/android/AndroidNativeFactory;" +
                "Lcom/nexustools/genericui/core/GenericUI;" +
                "Lcom/nexustools/genericui/component/fragment/Fragment;"
        )

        val missingEx = (run { var caughtFailure2: org.gradle.api.GradleException? = null; try { apkTask.verifyRequiredClassesInMergedJarAndDex(
                manifestFile = manifestFile,
                fallbackAppId = "com.nexustools.handler",
                mergedProgramJar = incompleteJar,
                dexOutDir = dexDir,
                requireGenericUiRuntimeClasses = true
            ) } catch (t: org.gradle.api.GradleException) { caughtFailure2 = t }; expect(caughtFailure2).toBeNotNull(); caughtFailure2!! })
        expect(missingEx.message!!.contains("com.nexustools.genericui.android.GenericUiAndroidApplication")).toBe(true)

        // 4. Verify that complete merged JAR + DEX passes verification
        val completeJar = File(project.projectDir, "build/complete-merged.jar")
        writeTestJar(
            completeJar,
            "com.nexustools.handler.GeneratedAndroidApplication",
            "com.nexustools.handler.ui.HandlerMainFragmentActivity",
            "com.nexustools.handler.android.RequestPollingService",
            "com.nexustools.genericui.android.GenericUiAndroidApplication",
            "com.nexustools.genericui.android.GenericUiFragmentActivity",
            "com.nexustools.genericui.android.AndroidNativeFactory",
            "com.nexustools.genericui.core.GenericUI",
            "com.nexustools.genericui.component.fragment.Fragment"
        )
        apkTask.verifyRequiredClassesInMergedJarAndDex(
            manifestFile = manifestFile,
            fallbackAppId = "com.nexustools.handler",
            mergedProgramJar = completeJar,
            dexOutDir = dexDir,
            requireGenericUiRuntimeClasses = true
        )

    }


    it("Swing fat JAR packager merges app classes composite GenericUI modules and services with Main-Class verification", timeoutMs = 60_000L) {

        val project = ProjectBuilder.builder().withName("counter-app").build()
        project.pluginManager.apply("com.nexustools.genericui")

        val ext = project.extensions.getByType(GenericUiExtension::class.java)
        ext.backends {
            swing {
                enabled = true
            }
        }

        val swingDevTask = project.tasks.getByName("packageGenericUiSwingDevelopmentJar") as GenericUiPackageSwingJarTask
        val swingProdTask = project.tasks.getByName("packageGenericUiSwingProductionJar") as GenericUiPackageSwingJarTask
        expect(swingDevTask).toBeNotNull(); if (swingDevTask == null) throw AssertionError("Expected swingDevTask to be non-null")
        expect(swingProdTask).toBeNotNull(); if (swingProdTask == null) throw AssertionError("Expected swingProdTask to be non-null")

        val compositeGenericUiDir = File(project.projectDir, "lib/GenericUI").apply { mkdirs() }
        swingDevTask.includedBuildRootPaths.set(listOf(compositeGenericUiDir.absolutePath))
        swingDevTask.enabledGenericUiModulePaths.set(listOf(":common", ":system", ":jvm", ":desktop"))

        fun writeModuleClass(modDir: File, fqcn: String) {
            val clsFile = File(modDir, "build/classes/kotlin/jvm/main/${fqcn.replace('.', '/')}.class")
            clsFile.parentFile.mkdirs()
            clsFile.writeBytes(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
        }

        writeModuleClass(File(compositeGenericUiDir, "common"), "com.nexustools.genericui.core.GenericUI")
        writeModuleClass(File(compositeGenericUiDir, "common"), "com.nexustools.genericui.component.fragment.Fragment")
        writeModuleClass(File(compositeGenericUiDir, "system"), "com.nexustools.genericui.system.SystemRuntime")
        writeModuleClass(File(compositeGenericUiDir, "jvm"), "com.nexustools.genericui.jvm.JvmRuntime")
        writeModuleClass(File(compositeGenericUiDir, "desktop"), "com.nexustools.genericui.swing.SwingLauncher")
        writeModuleClass(File(compositeGenericUiDir, "desktop"), "com.nexustools.genericui.swing.SwingNativeFactory")
        writeModuleClass(File(compositeGenericUiDir, "desktop"), "com.nexustools.genericui.swing.SwingApplicationImpl")
        writeModuleClass(File(compositeGenericUiDir, "desktop"), "com.nexustools.genericui.swing.SwingWindowImpl")

        val moduleJarsDir = File(project.projectDir, "build/tmp-swing-module-jars").apply { mkdirs() }
        val resolvedModuleJars = swingDevTask.resolveModuleJvmClassesJars(
            modulePaths = listOf(":common", ":system", ":jvm", ":desktop"),
            rootDir = project.projectDir,
            moduleJarsDir = moduleJarsDir
        )
        expect(resolvedModuleJars.size).toEqual(4)

        // Stage app classes and kotlin stdlib jar
        val appJar = File(project.projectDir, "build/app-classes.jar")
        val stdlibJar = File(project.projectDir, "build/kotlin-stdlib.jar")
        java.util.jar.JarOutputStream(java.io.FileOutputStream(appJar)).use { jos ->
            jos.putNextEntry(java.util.jar.JarEntry("com/example/counter/generated/GeneratedSwingMain.class"))
            jos.write(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
            jos.closeEntry()
            jos.putNextEntry(java.util.jar.JarEntry("META-INF/services/kotlinx.coroutines.internal.MainDispatcherFactory"))
            jos.write("kotlinx.coroutines.swing.SwingDispatcherFactory\n".toByteArray())
            jos.closeEntry()
        }
        java.util.jar.JarOutputStream(java.io.FileOutputStream(stdlibJar)).use { jos ->
            jos.putNextEntry(java.util.jar.JarEntry("kotlin/Unit.class"))
            jos.write(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()))
            jos.closeEntry()
        }

        val resolvedMain = swingDevTask.resolveEffectiveMainClass(File(project.projectDir, "build"), appJar)
        expect(resolvedMain).toEqual("com.example.counter.generated.GeneratedSwingMain")

        // Verify that missing GenericUI Swing runtime classes fails verification
        val incompleteFatJar = File(project.projectDir, "build/incomplete-swing.jar")
        swingDevTask.buildFatSwingJar(
            inputJars = listOf(appJar, stdlibJar),
            mainClass = resolvedMain,
            appTitle = "Counter",
            appVersion = "1.0.0",
            outputJarFile = incompleteFatJar
        )
        val missingEx = (run { var caughtFailure3: org.gradle.api.GradleException? = null; try { swingDevTask.verifySwingFatJar(
                jarFile = incompleteFatJar,
                expectedMainClass = resolvedMain,
                requireGenericUiRuntimeClasses = true
            ) } catch (t: org.gradle.api.GradleException) { caughtFailure3 = t }; expect(caughtFailure3).toBeNotNull(); caughtFailure3!! })
        expect(missingEx.message!!.contains("com.nexustools.genericui.swing.SwingLauncher")).toBe(true)

        // Verify that full fat JAR passes verification and preserves Main-Class + META-INF/services
        val completeFatJar = File(project.projectDir, "build/complete-swing.jar")
        swingDevTask.buildFatSwingJar(
            inputJars = listOf(appJar, stdlibJar) + resolvedModuleJars,
            mainClass = resolvedMain,
            appTitle = "Counter",
            appVersion = "1.0.0",
            outputJarFile = completeFatJar
        )
        swingDevTask.verifySwingFatJar(
            jarFile = completeFatJar,
            expectedMainClass = resolvedMain,
            requireGenericUiRuntimeClasses = true
        )

    }
}
