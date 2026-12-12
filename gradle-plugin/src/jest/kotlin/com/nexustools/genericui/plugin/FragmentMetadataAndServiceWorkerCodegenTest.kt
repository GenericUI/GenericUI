package com.nexustools.genericui.plugin

import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val fragmentMetadataAndServiceWorkerCodegenSuite: JestSuiteNode = jestSuite("FragmentMetadataAndServiceWorkerCodegenTest") {

    it("codegen emits fragmentIds fragmentRoutes fragmentMetadata Android registerFragmentId and ServiceWorker registerMetadata", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().withName("media-codegen-app").build()
        project.group = "com.example.mediaapp"
        project.version = "1.0.0"
        project.pluginManager.apply("com.nexustools.genericui")

        val ext = project.extensions.getByType(GenericUiExtension::class.java)
        ext.app {
            id = "com.example.mediaapp"
            name = "MediaApp"
            version = "1.0.0"
            packageName = "com.example.mediaapp"
        }
        ext.backends {
            all()
        }
        ext.extensions {
            serviceWorker(true)
        }

        val commonDir = File(project.projectDir, "src/commonMain/kotlin/com/example/mediaapp").apply { mkdirs() }
        File(commonDir, "MainPlayerFragment.kt").writeText(
            """
            package com.example.mediaapp
            import com.nexustools.genericui.component.fragment.Fragment
            import com.nexustools.genericui.component.fragment.MainAppFragment
            @MainAppFragment(route = "/player")
            class MainPlayerFragment : Fragment()
            """.trimIndent()
        )
        File(commonDir, "QueueWindowFragment.kt").writeText(
            """
            package com.example.mediaapp
            import com.nexustools.genericui.component.fragment.AppFragment
            import com.nexustools.genericui.component.fragment.Fragment
            @AppFragment(route = "/queue")
            class QueueWindowFragment : Fragment()
            """.trimIndent()
        )
        File(commonDir, "AppWorker.kt").writeText(
            """
            package com.example.mediaapp
            import com.nexustools.genericui.ext.serviceworker.MainServiceWorker
            import com.nexustools.genericui.ext.serviceworker.ServiceWorker
            @MainServiceWorker
            class AppWorker : ServiceWorker()
            """.trimIndent()
        )

        val launchersTask = project.tasks.getByName("generateGenericUiLaunchers") as GenericUiGenerateLaunchersTask
        launchersTask.generateLaunchers()
        val launcherOut = launchersTask.outputDirectory.get().asFile

        val expectedMainMeta =
            "com.nexustools.genericui.component.fragment.FragmentMetadata(" +
                "fragmentId = \"com.example.mediaapp.MainPlayerFragment\", " +
                "route = \"/player\", label = \"\", isMainFragment = true, " +
                "multipleWindows = false, dialog = false)"
        val expectedQueueMeta =
            "com.nexustools.genericui.component.fragment.FragmentMetadata(" +
                "fragmentId = \"com.example.mediaapp.QueueWindowFragment\", " +
                "route = \"/queue\", label = \"\", isMainFragment = false, " +
                "multipleWindows = false, dialog = false)"

        for (platformDir in listOf("swing", "macos", "windows", "gtk", "kde", "ios", "ipados", "web")) {
            val pascal = platformDir.replaceFirstChar { it.uppercaseChar() }
            val descriptorSrc = File(
                launcherOut,
                "$platformDir/kotlin/com/example/mediaapp/generated/Generated${pascal}AppDescriptor.kt"
            ).readText(Charsets.UTF_8)
            expect(descriptorSrc.contains("fragmentIds = mapOf(")).toBe(true)
            expect(descriptorSrc.contains("com.example.mediaapp.MainPlayerFragment::class to \"com.example.mediaapp.MainPlayerFragment\"")).toBe(true)
            expect(descriptorSrc.contains("com.example.mediaapp.QueueWindowFragment::class to \"com.example.mediaapp.QueueWindowFragment\"")).toBe(true)
            expect(descriptorSrc.contains("fragmentRoutes = mapOf(")).toBe(true)
            expect(descriptorSrc.contains("com.example.mediaapp.QueueWindowFragment::class to \"/queue\"")).toBe(true)
            expect(descriptorSrc.contains("fragmentMetadata = mapOf(")).toBe(true)
            expect(descriptorSrc.contains("com.example.mediaapp.MainPlayerFragment::class to $expectedMainMeta")).toBe(true)
            expect(descriptorSrc.contains("com.example.mediaapp.QueueWindowFragment::class to $expectedQueueMeta")).toBe(true)
        }

        val expectedMainReg =
            "com.nexustools.genericui.component.fragment.FragmentRegistry.registerMetadata(" +
                "fragmentClass = com.example.mediaapp.MainPlayerFragment::class, " +
                "fragmentId = \"com.example.mediaapp.MainPlayerFragment\", " +
                "route = \"/player\", label = \"\", isMainFragment = true, " +
                "multipleWindows = false, dialog = false)"
        val expectedQueueReg =
            "com.nexustools.genericui.component.fragment.FragmentRegistry.registerMetadata(" +
                "fragmentClass = com.example.mediaapp.QueueWindowFragment::class, " +
                "fragmentId = \"com.example.mediaapp.QueueWindowFragment\", " +
                "route = \"/queue\", label = \"\", isMainFragment = false, " +
                "multipleWindows = false, dialog = false)"

        for ((dirName, fileName) in listOf(
            "swing" to "GeneratedSwingServiceWorkerMain.kt",
            "macos" to "GeneratedMacosServiceWorkerMain.kt",
            "windows" to "GeneratedWindowsServiceWorkerMain.kt",
            "gtk" to "GeneratedGtkServiceWorkerMain.kt",
            "kde" to "GeneratedKdeServiceWorkerMain.kt"
        )) {
            val workerMainSrc = File(
                launcherOut,
                "$dirName/kotlin/com/example/mediaapp/generated/$fileName"
            ).readText(Charsets.UTF_8)
            expect(workerMainSrc.contains(expectedMainReg)).toBe(true)
            expect(workerMainSrc.contains(expectedQueueReg)).toBe(true)
            expect(workerMainSrc.indexOf("FragmentRegistry.registerMetadata(") <
                    workerMainSrc.indexOf("runDesktopWorkerMain")).toBe(true)
        }

        val webMainSrc = File(
            launcherOut,
            "web/kotlin/com/example/mediaapp/generated/GeneratedWebLauncherMain.kt"
        ).readText(Charsets.UTF_8)
        expect(webMainSrc.contains(expectedMainReg)).toBe(true)
        expect(webMainSrc.contains(expectedQueueReg)).toBe(true)
        expect(webMainSrc.indexOf("FragmentRegistry.registerMetadata(") <
                webMainSrc.indexOf("ServiceWorkerExtension.ensureStarted()")).toBe(true)

        val androidTask = project.tasks.getByName("generateGenericUiAndroidActivities") as GenericUiGenerateAndroidActivitiesTask
        androidTask.generate()
        val androidOutDir = androidTask.outputDirectory.get().asFile
        val androidAppFile = File(androidOutDir, "com/example/mediaapp/GeneratedAndroidApplication.kt")
        val androidAppSrc = androidAppFile.readText(Charsets.UTF_8)
        expect(androidAppSrc.contains("fragmentIds = mapOf(")).toBe(true)
        expect(androidAppSrc.contains("fragmentRoutes = mapOf(")).toBe(true)
        expect(androidAppSrc.contains("fragmentMetadata = mapOf(")).toBe(true)
        expect(androidAppSrc.contains(expectedMainMeta)).toBe(true)
        expect(androidAppSrc.contains(expectedQueueMeta)).toBe(true)
        expect(androidAppSrc.contains(
                "AndroidActivityRegistry.registerFragmentId(" +
                    "fragmentId = \"com.example.mediaapp.QueueWindowFragment\", " +
                    "activityClass = com.example.mediaapp.QueueWindowFragmentActivity::class.java)"
            )).toBe(true)

        val androidWorkerSrc = File(
            androidOutDir,
            "com/example/mediaapp/GeneratedAndroidServiceWorkerService.kt"
        ).readText(Charsets.UTF_8)
        expect(androidWorkerSrc.contains(expectedMainReg)).toBe(true)
        expect(androidWorkerSrc.contains(expectedQueueReg)).toBe(true)
        expect(androidWorkerSrc.indexOf("FragmentRegistry.registerMetadata(") <
                androidWorkerSrc.indexOf("AndroidServiceWorkerController.onServiceCreated(")).toBe(true)

    }


    it("scanner parses multipleWindows dialog and illegal main dialog flags across named and positional arguments", timeoutMs = 30_000L) {

        val discovered = GenericUiFragmentScanner.parseKotlinSource(
            """
            package com.example.flags

            import com.nexustools.genericui.component.fragment.AppFragment
            import com.nexustools.genericui.component.fragment.Fragment
            import com.nexustools.genericui.component.fragment.MainAppFragment
            import com.nexustools.genericui.enums.system.AppTarget

            @MainAppFragment(
                targets = [AppTarget.DESKTOP_COMMON],
                label = "Named Main",
                route = "/main-named",
                multipleWindows = true
            )
            class NamedMainFragment : Fragment()

            @MainAppFragment([AppTarget.WEB], "Positional Main", "/main-pos", true, "portrait", true)
            class PositionalMainFragment : Fragment()

            @AppFragment(
                targets = [AppTarget.COMMON],
                label = "Named Dialog",
                route = "/dialog-named",
                multipleWindows = true,
                dialog = true
            )
            class NamedDialogFragment : Fragment()

            @AppFragment([AppTarget.ANDROID], "Positional Dialog", "/dialog-pos", false, "unspecified", true, true)
            class PositionalDialogFragment : Fragment()

            @AppFragment(targets = [AppTarget.COMMON], "Mixed Dialog", "/dialog-mixed", multipleWindows = false, dialog = true)
            class MixedDialogFragment : Fragment()

            @MainAppFragment(route = "/bad-main", dialog = true)
            class IllegalNamedMainDialogFragment : Fragment()

            @MainAppFragment(dialog = false)
            class IllegalFalseMainDialogFragment : Fragment()

            @MainAppFragment([AppTarget.COMMON], "Bad Pos", "/bad-pos", true, "", false, true)
            class IllegalPositionalMainDialogFragment : Fragment()
            """.trimIndent()
        )

        expect(discovered.size).toEqual(8)

        val namedMain = discovered.first { it.simpleName == "NamedMainFragment" }
        expect(namedMain.isMainFragment).toBe(true)
        expect(namedMain.multipleWindows).toBe(true)
        expect(namedMain.dialog).toBe(false)
        expect(namedMain.hasIllegalMainDialogFlag).toBe(false)

        val posMain = discovered.first { it.simpleName == "PositionalMainFragment" }
        expect(posMain.isMainFragment).toBe(true)
        expect(posMain.label).toEqual("Positional Main")
        expect(posMain.route).toEqual("/main-pos")
        expect(posMain.screenOrientation).toEqual("portrait")
        expect(posMain.multipleWindows).toBe(true)
        expect(posMain.dialog).toBe(false)
        expect(posMain.hasIllegalMainDialogFlag).toBe(false)

        val namedDialog = discovered.first { it.simpleName == "NamedDialogFragment" }
        expect(namedDialog.isMainFragment).toBe(false)
        expect(namedDialog.multipleWindows).toBe(true)
        expect(namedDialog.dialog).toBe(true)
        expect(namedDialog.hasIllegalMainDialogFlag).toBe(false)

        val posDialog = discovered.first { it.simpleName == "PositionalDialogFragment" }
        expect(posDialog.isMainFragment).toBe(false)
        expect(posDialog.label).toEqual("Positional Dialog")
        expect(posDialog.route).toEqual("/dialog-pos")
        expect(posDialog.multipleWindows).toBe(true)
        expect(posDialog.dialog).toBe(true)
        expect(posDialog.hasIllegalMainDialogFlag).toBe(false)

        val mixedDialog = discovered.first { it.simpleName == "MixedDialogFragment" }
        expect(mixedDialog.label).toEqual("Mixed Dialog")
        expect(mixedDialog.route).toEqual("/dialog-mixed")
        expect(mixedDialog.multipleWindows).toBe(false)
        expect(mixedDialog.dialog).toBe(true)

        for (badName in listOf(
            "IllegalNamedMainDialogFragment",
            "IllegalFalseMainDialogFragment",
            "IllegalPositionalMainDialogFragment"
        )) {
            val bad = discovered.first { it.simpleName == badName }
            expect(bad.isMainFragment).toBe(true)
            expect(bad.dialog).toBe(false)
            expect(bad.hasIllegalMainDialogFlag).toBe(true)
        }

    }


    it("validateApp fails with actionable error when MainAppFragment declares dialog", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().withName("illegal-main-dialog").build()
        project.group = "com.example.bad"
        project.pluginManager.apply("com.nexustools.genericui")
        project.extensions.getByType(GenericUiExtension::class.java).backends {
            all()
        }

        val commonDir = File(project.projectDir, "src/commonMain/kotlin/com/example/bad").apply { mkdirs() }
        File(commonDir, "BadMainFragment.kt").writeText(
            """
            package com.example.bad
            import com.nexustools.genericui.component.fragment.Fragment
            import com.nexustools.genericui.component.fragment.MainAppFragment
            @MainAppFragment(dialog = true)
            class BadMainFragment : Fragment()
            """.trimIndent()
        )

        val validateTask = project.tasks.getByName("genericuiValidateApp") as GenericUiValidateAppTask
        val validateEx = (run { var caughtFailure1: IllegalStateException? = null; try { validateTask.validateApp() } catch (t: IllegalStateException) { caughtFailure1 = t }; expect(caughtFailure1).toBeNotNull(); caughtFailure1!! })
        val msg = validateEx.message.orEmpty()
        expect(msg.contains("com.example.bad.BadMainFragment")).toBe(true)
        expect(msg.contains("@MainAppFragment")).toBe(true)
        expect(msg.contains("@AppFragment")).toBe(true)

        val discovered = GenericUiFragmentScanner.scanProject(project.projectDir)
        var caughtFailure2: Throwable? = null
        try {
            GenericUiMainFragmentResolver.resolveMainFragmentForBackend(discovered, GenericUiVariantScope.WINDOWS)
        } catch (t: Throwable) {
            caughtFailure2 = t
        }
        expect(caughtFailure2 is IllegalStateException).toBe(true)
        var caughtFailure3: Throwable? = null
        try {
            GenericUiGenerateAndroidActivitiesTask.resolveAndroidFragments(discovered)
        } catch (t: Throwable) {
            caughtFailure3 = t
        }
        expect(caughtFailure3 is GradleException).toBe(true)
        var caughtFailure4: Throwable? = null
        try {
            GenericUiAndroidManifestXmlGenerator.generate(
                appId = "com.example.bad",
                appName = "Bad",
                appVersion = "1.0.0",
                model = GenericUiAndroidManifestModel(),
                fragments = discovered
            )
        } catch (t: Throwable) {
            caughtFailure4 = t
        }
        expect(caughtFailure4 is GradleException).toBe(true)

    }


    it("codegen emits full FragmentMetadata, Theme GenericUI Dialog XMLs, and dialog launchMode AndroidManifest attributes", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().withName("dialog-multiwin-app").build()
        project.group = "com.example.dialogapp"
        project.version = "1.0.0"
        project.pluginManager.apply("com.nexustools.genericui")

        val ext = project.extensions.getByType(GenericUiExtension::class.java)
        ext.app {
            id = "com.example.dialogapp"
            name = "DialogApp"
            version = "1.0.0"
            packageName = "com.example.dialogapp"
        }
        ext.backends {
            all()
        }
        ext.extensions {
            serviceWorker(true)
        }
        ext.android {
            manifest {
                activity("CustomThemeDialogFragment") {
                    theme = "@style/CustomDialogTheme"
                }
            }
        }

        val commonDir = File(project.projectDir, "src/commonMain/kotlin/com/example/dialogapp").apply { mkdirs() }
        File(commonDir, "WorkspaceMainFragment.kt").writeText(
            """
            package com.example.dialogapp
            import com.nexustools.genericui.component.fragment.Fragment
            import com.nexustools.genericui.component.fragment.MainAppFragment
            @MainAppFragment(label = "Workspace", route = "/workspace", multipleWindows = true)
            class WorkspaceMainFragment : Fragment()
            """.trimIndent()
        )
        File(commonDir, "InspectorDialogFragment.kt").writeText(
            """
            package com.example.dialogapp
            import com.nexustools.genericui.component.fragment.AppFragment
            import com.nexustools.genericui.component.fragment.Fragment
            @AppFragment(label = "Inspector", route = "/inspector", multipleWindows = false, dialog = true)
            class InspectorDialogFragment : Fragment()
            """.trimIndent()
        )
        File(commonDir, "CustomThemeDialogFragment.kt").writeText(
            """
            package com.example.dialogapp
            import com.nexustools.genericui.component.fragment.AppFragment
            import com.nexustools.genericui.component.fragment.Fragment
            @AppFragment(label = "Custom Dialog", route = "/custom-dialog", multipleWindows = true, dialog = true)
            class CustomThemeDialogFragment : Fragment()
            """.trimIndent()
        )
        File(commonDir, "SettingsPanelFragment.kt").writeText(
            """
            package com.example.dialogapp
            import com.nexustools.genericui.component.fragment.AppFragment
            import com.nexustools.genericui.component.fragment.Fragment
            @AppFragment(label = "Settings", route = "/settings", multipleWindows = false, dialog = false)
            class SettingsPanelFragment : Fragment()
            """.trimIndent()
        )
        File(commonDir, "DialogWorker.kt").writeText(
            """
            package com.example.dialogapp
            import com.nexustools.genericui.ext.serviceworker.MainServiceWorker
            import com.nexustools.genericui.ext.serviceworker.ServiceWorker
            @MainServiceWorker
            class DialogWorker : ServiceWorker()
            """.trimIndent()
        )

        // 1. Validate passes
        val validateTask = project.tasks.getByName("genericuiValidateApp") as GenericUiValidateAppTask
        validateTask.validateApp()

        // 2. Launchers & ServiceWorker codegen (Desktop + Web)
        val launchersTask = project.tasks.getByName("generateGenericUiLaunchers") as GenericUiGenerateLaunchersTask
        launchersTask.generateLaunchers()
        val launcherOut = launchersTask.outputDirectory.get().asFile

        val expectedWorkspaceMeta =
            "com.nexustools.genericui.component.fragment.FragmentMetadata(" +
                "fragmentId = \"com.example.dialogapp.WorkspaceMainFragment\", " +
                "route = \"/workspace\", label = \"Workspace\", isMainFragment = true, " +
                "multipleWindows = true, dialog = false)"
        val expectedInspectorMeta =
            "com.nexustools.genericui.component.fragment.FragmentMetadata(" +
                "fragmentId = \"com.example.dialogapp.InspectorDialogFragment\", " +
                "route = \"/inspector\", label = \"Inspector\", isMainFragment = false, " +
                "multipleWindows = false, dialog = true)"
        val expectedCustomMeta =
            "com.nexustools.genericui.component.fragment.FragmentMetadata(" +
                "fragmentId = \"com.example.dialogapp.CustomThemeDialogFragment\", " +
                "route = \"/custom-dialog\", label = \"Custom Dialog\", isMainFragment = false, " +
                "multipleWindows = true, dialog = true)"
        val expectedSettingsMeta =
            "com.nexustools.genericui.component.fragment.FragmentMetadata(" +
                "fragmentId = \"com.example.dialogapp.SettingsPanelFragment\", " +
                "route = \"/settings\", label = \"Settings\", isMainFragment = false, " +
                "multipleWindows = false, dialog = false)"

        for (target in listOf("windows", "macos", "gtk", "kde", "swing", "ios", "ipados", "web")) {
            val pascal = target.replaceFirstChar { it.uppercaseChar() }
            val descSrc = File(
                launcherOut,
                "$target/kotlin/com/example/dialogapp/generated/Generated${pascal}AppDescriptor.kt"
            ).readText(Charsets.UTF_8)
            expect(descSrc.contains(expectedWorkspaceMeta)).toBe(true)
            expect(descSrc.contains(expectedInspectorMeta)).toBe(true)
            expect(descSrc.contains(expectedCustomMeta)).toBe(true)
            expect(descSrc.contains(expectedSettingsMeta)).toBe(true)
        }

        val expectedInspectorReg =
            "com.nexustools.genericui.component.fragment.FragmentRegistry.registerMetadata(" +
                "fragmentClass = com.example.dialogapp.InspectorDialogFragment::class, " +
                "fragmentId = \"com.example.dialogapp.InspectorDialogFragment\", " +
                "route = \"/inspector\", label = \"Inspector\", isMainFragment = false, " +
                "multipleWindows = false, dialog = true)"
        val expectedWorkspaceReg =
            "com.nexustools.genericui.component.fragment.FragmentRegistry.registerMetadata(" +
                "fragmentClass = com.example.dialogapp.WorkspaceMainFragment::class, " +
                "fragmentId = \"com.example.dialogapp.WorkspaceMainFragment\", " +
                "route = \"/workspace\", label = \"Workspace\", isMainFragment = true, " +
                "multipleWindows = true, dialog = false)"

        for ((dirName, fileName) in listOf(
            "windows" to "GeneratedWindowsServiceWorkerMain.kt",
            "macos" to "GeneratedMacosServiceWorkerMain.kt",
            "swing" to "GeneratedSwingServiceWorkerMain.kt"
        )) {
            val workerSrc = File(
                launcherOut,
                "$dirName/kotlin/com/example/dialogapp/generated/$fileName"
            ).readText(Charsets.UTF_8)
            expect(workerSrc.contains(expectedWorkspaceReg)).toBe(true)
            expect(workerSrc.contains(expectedInspectorReg)).toBe(true)
            expect(workerSrc.indexOf(expectedInspectorReg) < workerSrc.indexOf("runDesktopWorkerMain")).toBe(true)
        }

        val webMainSrc = File(
            launcherOut,
            "web/kotlin/com/example/dialogapp/generated/GeneratedWebLauncherMain.kt"
        ).readText(Charsets.UTF_8)
        expect(webMainSrc.contains(expectedWorkspaceReg)).toBe(true)
        expect(webMainSrc.contains(expectedInspectorReg)).toBe(true)
        expect(webMainSrc.indexOf(expectedInspectorReg) < webMainSrc.indexOf("ServiceWorkerExtension.ensureStarted()")).toBe(true)

        // 3. Android Application + ServiceWorkerService
        val androidActivitiesTask = project.tasks.getByName("generateGenericUiAndroidActivities") as GenericUiGenerateAndroidActivitiesTask
        androidActivitiesTask.generate()
        val androidOut = androidActivitiesTask.outputDirectory.get().asFile
        val androidAppSrc = File(androidOut, "com/example/dialogapp/GeneratedAndroidApplication.kt").readText(Charsets.UTF_8)
        expect(androidAppSrc.contains(expectedWorkspaceMeta)).toBe(true)
        expect(androidAppSrc.contains(expectedInspectorMeta)).toBe(true)
        expect(androidAppSrc.contains(expectedCustomMeta)).toBe(true)
        expect(androidAppSrc.contains(expectedSettingsMeta)).toBe(true)

        val androidWorkerSrc = File(
            androidOut,
            "com/example/dialogapp/GeneratedAndroidServiceWorkerService.kt"
        ).readText(Charsets.UTF_8)
        expect(androidWorkerSrc.contains(expectedWorkspaceReg)).toBe(true)
        expect(androidWorkerSrc.contains(expectedInspectorReg)).toBe(true)
        expect(androidWorkerSrc.indexOf(expectedInspectorReg) <
                androidWorkerSrc.indexOf("AndroidServiceWorkerController.onServiceCreated(")).toBe(true)

        // 4. AndroidManifest.xml dialog theme & singleTop launchMode
        val manifestTask = project.tasks.getByName("generateGenericUiAndroidManifest") as GenericUiGenerateAndroidManifestTask
        manifestTask.generate()
        val manifestXml = manifestTask.outputManifestFile.get().asFile.readText(Charsets.UTF_8)

        fun activityBlock(activityFqn: String): String {
            val marker = """android:name="$activityFqn""""
            val idx = manifestXml.indexOf(marker)
            expect(idx >= 0).toBe(true)
            val tagStart = manifestXml.lastIndexOf("<activity", idx)
            val openEnd = manifestXml.indexOf('>', idx)
            val tagEnd = if (openEnd > 0 && manifestXml[openEnd - 1] == '/') {
                openEnd + 1
            } else {
                val closeTag = manifestXml.indexOf("</activity>", idx)
                if (closeTag >= 0) closeTag + "</activity>".length else manifestXml.length
            }
            return manifestXml.substring(tagStart, tagEnd)
        }

        val workspaceBlock = activityBlock("com.example.dialogapp.WorkspaceMainFragmentActivity")
        expect(workspaceBlock.contains("android:launchMode=\"singleTop\"")).toBe(false)
        expect(workspaceBlock.contains("Theme.GenericUI.Dialog")).toBe(false)

        val inspectorBlock = activityBlock("com.example.dialogapp.InspectorDialogFragmentActivity")
        expect(inspectorBlock.contains("""android:theme="@style/Theme.GenericUI.Dialog"""")).toBe(true)
        expect(inspectorBlock.contains("""android:launchMode="singleTop"""")).toBe(true)

        val customDialogBlock = activityBlock("com.example.dialogapp.CustomThemeDialogFragmentActivity")
        expect(customDialogBlock.contains("""android:theme="@style/CustomDialogTheme"""")).toBe(true)
        expect(customDialogBlock.contains("Theme.GenericUI.Dialog")).toBe(false)
        expect(customDialogBlock.contains("android:launchMode=\"singleTop\"")).toBe(false)

        val settingsBlock = activityBlock("com.example.dialogapp.SettingsPanelFragmentActivity")
        expect(settingsBlock.contains("""android:launchMode="singleTop"""")).toBe(true)
        expect(settingsBlock.contains("Theme.GenericUI.Dialog")).toBe(false)

        // 5. Generated Android themes.xml and values-night/themes.xml include Theme.GenericUI.Dialog
        val resTask = project.tasks.getByName("compileGenericUiResources") as GenericUiResourceCompilerTask
        resTask.compileResources()
        val androidResDir = File(resTask.backendOutputDirectory.get().asFile, "android/res")
        for (relPath in listOf("values/themes.xml", "values-night/themes.xml")) {
            val themeXml = File(androidResDir, relPath).readText(Charsets.UTF_8)
            expect(themeXml.contains("""<style name="Theme.GenericUI.Dialog" parent="Theme.MaterialComponents.DayNight.Dialog">""")).toBe(true)
            expect(themeXml.contains("""<item name="windowNoTitle">true</item>""")).toBe(true)
            expect(themeXml.contains("""<item name="android:windowNoTitle">true</item>""")).toBe(true)
            expect(themeXml.contains("""<item name="android:windowIsFloating">true</item>""")).toBe(true)
            expect(themeXml.contains("""<item name="android:windowCloseOnTouchOutside">true</item>""")).toBe(true)
        }

    }
}
