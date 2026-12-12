package com.nexustools.genericui.plugin

import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val phase2ModelAndResolutionSuite: JestSuiteNode = jestSuite("Phase2ModelAndResolutionTest") {

    it("scanner parses MainAppFragment and AppFragment from Kotlin sources and files", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().build()
        val commonDir = File(project.projectDir, "src/commonMain/kotlin/com/example/studio").apply { mkdirs() }
        File(commonDir, "Fragments.kt").writeText(
            """
            package com.example.studio

            import com.nexustools.genericui.component.fragment.AppFragment
            import com.nexustools.genericui.component.fragment.Fragment
            import com.nexustools.genericui.component.fragment.MainAppFragment
            import com.nexustools.genericui.enums.system.AppTarget

            // @MainAppFragment(targets = [AppTarget.WEB]) ignored in comment
            @MainAppFragment(
                targets = [AppTarget.COMMON],
                label = "Studio Home",
                route = "home",
                screenOrientation = "landscape"
            )
            class HomeFragment : Fragment()

            @AppFragment(
                targets = [AppTarget.ANDROID, AppTarget.DESKTOP_COMMON],
                label = "Settings",
                route = "settings",
                exported = true
            )
            class SettingsActivity(val showAdvanced: Boolean = true) : Fragment()
            """.trimIndent()
        )

        val discovered = GenericUiFragmentScanner.scanProject(project.projectDir)
        expect(discovered.size).toEqual(2)

        val home = discovered.first { it.simpleName == "HomeFragment" }
        expect(home.isMainFragment).toBe(true)
        expect(home.qualifiedName).toEqual("com.example.studio.HomeFragment")
        expect(home.targets).toEqual(listOf(GenericUiVariantScope.COMMON))
        expect(home.label).toEqual("Studio Home")
        expect(home.route).toEqual("home")
        expect(home.exported).toBe(true)
        expect(home.screenOrientation).toEqual("landscape")
        expect(home.hasNoArgConstructor).toBe(true)
        expect(home.generatedActivitySimpleName).toEqual("HomeFragmentActivity")
        expect(home.generatedActivityQualifiedName).toEqual("com.example.studio.HomeFragmentActivity")

        val settings = discovered.first { it.simpleName == "SettingsActivity" }
        expect(settings.isMainFragment).toBe(false)
        expect(settings.targets).toEqual(listOf(GenericUiVariantScope.ANDROID, GenericUiVariantScope.DESKTOP_COMMON))
        expect(settings.label).toEqual("Settings")
        expect(settings.route).toEqual("settings")
        expect(settings.exported).toBe(true)
        expect(settings.hasNoArgConstructor).toBe(true)
        expect(settings.generatedActivitySimpleName).toEqual("SettingsActivityHostActivity")

    }


    it("resolver resolves single COMMON MainAppFragment across all 9 backends", timeoutMs = 30_000L) {

        val discovered = GenericUiFragmentScanner.parseKotlinSource(
            """
            package com.example.app
            import com.nexustools.genericui.component.fragment.MainAppFragment

            @MainAppFragment
            class UniversalMainFragment
            """.trimIndent()
        )

        val resolvedByBackend = GenericUiMainFragmentResolver.resolveAllBackends(discovered)
        expect(resolvedByBackend.size).toEqual(10)
        for (backend in GenericUiVariantScope.ALL_BACKENDS) {
            expect(resolvedByBackend[backend]?.qualifiedName).toEqual("com.example.app.UniversalMainFragment")
        }

    }


    it("resolver picks most specific MainAppFragment per backend across COMMON MOBILE_COMMON and WINDOWS", timeoutMs = 30_000L) {

        val discovered = GenericUiFragmentScanner.parseKotlinSource(
            """
            package com.example.app

            @MainAppFragment(targets = [AppTarget.COMMON])
            class CommonMainFragment

            @MainAppFragment(targets = [AppTarget.MOBILE_COMMON])
            class MobileMainFragment

            @MainAppFragment(targets = [AppTarget.WINDOWS])
            class WindowsMainFragment
            """.trimIndent()
        )

        expect(GenericUiMainFragmentResolver.resolveMainFragmentForBackend(discovered, GenericUiVariantScope.WINDOWS).qualifiedName).toEqual("com.example.app.WindowsMainFragment")
        expect(GenericUiMainFragmentResolver.resolveMainFragmentForBackend(discovered, GenericUiVariantScope.ANDROID).qualifiedName).toEqual("com.example.app.MobileMainFragment")
        expect(GenericUiMainFragmentResolver.resolveMainFragmentForBackend(discovered, GenericUiVariantScope.IOS).qualifiedName).toEqual("com.example.app.MobileMainFragment")
        expect(GenericUiMainFragmentResolver.resolveMainFragmentForBackend(discovered, GenericUiVariantScope.IPADOS).qualifiedName).toEqual("com.example.app.MobileMainFragment")
        for (backend in listOf(
            GenericUiVariantScope.WEB,
            GenericUiVariantScope.MACOS,
            GenericUiVariantScope.GTK,
            GenericUiVariantScope.KDE,
            GenericUiVariantScope.SWING
        )) {
            expect(GenericUiMainFragmentResolver.resolveMainFragmentForBackend(discovered, backend).qualifiedName).toEqual("com.example.app.CommonMainFragment")
        }

    }


    it("resolver fails with descriptive error when two MainAppFragment classes tie at highest specificity rank", timeoutMs = 30_000L) {

        val discovered = GenericUiFragmentScanner.parseKotlinSource(
            """
            package com.example.conflict

            @MainAppFragment(targets = [AppTarget.DESKTOP_COMMON])
            class FirstDesktopFragment

            @MainAppFragment(targets = [AppTarget.DESKTOP_COMMON, AppTarget.COMMON])
            class SecondDesktopFragment
            """.trimIndent()
        )

        val ex = (run { var caughtFailure1: IllegalStateException? = null; try { GenericUiMainFragmentResolver.resolveMainFragmentForBackend(discovered, GenericUiVariantScope.WINDOWS) } catch (t: IllegalStateException) { caughtFailure1 = t }; expect(caughtFailure1).toBeNotNull(); caughtFailure1!! })
        val msg = ex.message.orEmpty()
        expect(msg.contains("com.example.conflict.FirstDesktopFragment")).toBe(true)
        expect(msg.contains("com.example.conflict.SecondDesktopFragment")).toBe(true)
        expect(msg.contains("windows")).toBe(true)

    }


    it("resolver fails when MainAppFragment or AppFragment lacks no-arg constructor", timeoutMs = 30_000L) {

        val discovered = GenericUiFragmentScanner.parseKotlinSource(
            """
            package com.example.invalid

            @MainAppFragment(targets = [AppTarget.COMMON])
            class ParameterizedMainFragment(val requiredToken: String)
            """.trimIndent()
        )

        expect(discovered.single().hasNoArgConstructor).toBe(false)
        val ex = (run { var caughtFailure2: IllegalStateException? = null; try { GenericUiMainFragmentResolver.resolveMainFragmentForBackend(discovered, GenericUiVariantScope.WEB) } catch (t: IllegalStateException) { caughtFailure2 = t }; expect(caughtFailure2).toBeNotNull(); caughtFailure2!! })
        expect(ex.message.orEmpty().contains("com.example.invalid.ParameterizedMainFragment")).toBe(true)
        expect(ex.message.orEmpty().contains("no-arg constructor")).toBe(true)

    }


    it("variant resolver cascades overrides along specificity chain and enforces android-only services and manifest", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("com.nexustools.genericui")
        val ext = project.extensions.getByType(GenericUiExtension::class.java)

        ext.app {
            id = "com.example.cascade"
            name = "Cascade App"
            version = "2.4.0"
        }
        ext.common {
            window {
                title = "Cascade Common"
                size(1024, 600)
                minSize(400, 300)
                resizable = true
            }
            theme {
                mode = "dark"
                color = "#112233"
            }
            icon("common-icon.png")
        }
        ext.desktopCommon {
            window {
                title = "Cascade Desktop"
                size(1440, 900)
            }
            theme {
                color = "#445566"
            }
            icon("desktop-icon.png")
        }
        ext.windows {
            window {
                title = "Cascade Windows Pro"
                size(1920, 1080)
                fullscreen = true
            }
            theme {
                mode = "light"
                color = "#778899"
            }
            icon("win-icon.ico")
        }
        ext.android {
            manifest {
                permissions("android.permission.INTERNET", "android.permission.POST_NOTIFICATIONS")
                activityDefaults {
                    activityAttribute("android:supportsPictureInPicture", "true")
                }
            }
            services {
                service("com.example.cascade.PlaybackService") {
                    exported = false
                    foregroundServiceType = "mediaPlayback"
                    intentAction("com.example.cascade.ACTION_PLAY")
                }
            }
        }

        val webResolved = GenericUiVariantResolver.resolve(ext, GenericUiVariantScope.WEB)
        expect(webResolved.appId).toEqual("com.example.cascade")
        expect(webResolved.appName).toEqual("Cascade App")
        expect(webResolved.appVersion).toEqual("2.4.0")
        expect(webResolved.windowTitle).toEqual("Cascade Common")
        expect(webResolved.windowWidth).toEqual(1024)
        expect(webResolved.windowHeight).toEqual(600)
        expect(webResolved.themeMode).toEqual("dark")
        expect(webResolved.themeColor).toEqual("#112233")
        expect(webResolved.iconPath).toEqual("common-icon.png")

        val macResolved = GenericUiVariantResolver.resolve(ext, GenericUiVariantScope.MACOS)
        expect(macResolved.windowTitle).toEqual("Cascade Desktop")
        expect(macResolved.windowWidth).toEqual(1440)
        expect(macResolved.windowHeight).toEqual(900)
        expect(macResolved.minWindowWidth).toEqual(400)
        expect(macResolved.minWindowHeight).toEqual(300)
        expect(macResolved.themeMode).toEqual("dark")
        expect(macResolved.themeColor).toEqual("#445566")
        expect(macResolved.iconPath).toEqual("desktop-icon.png")

        val winResolved = GenericUiVariantResolver.resolve(ext, GenericUiVariantScope.WINDOWS)
        expect(winResolved.windowTitle).toEqual("Cascade Windows Pro")
        expect(winResolved.windowWidth).toEqual(1920)
        expect(winResolved.windowHeight).toEqual(1080)
        expect(winResolved.fullscreen).toBe(true)
        expect(winResolved.themeMode).toEqual("light")
        expect(winResolved.themeColor).toEqual("#778899")
        expect(winResolved.iconPath).toEqual("win-icon.ico")

        expect(ext.android.manifestConfig.permissions.size).toEqual(2)
        expect(ext.android.manifestConfig.activityDefaults.rawAttributes["android:supportsPictureInPicture"]).toEqual("true")
        expect(ext.android.servicesConfig.services.size).toEqual(1)
        expect(ext.android.servicesConfig.services.single().className).toEqual("com.example.cascade.PlaybackService")
        expect(ext.android.servicesConfig.services.single().foregroundServiceType).toEqual("mediaPlayback")

        val winServicesEx = (run { var caughtFailure3: GradleException? = null; try { ext.windows {
                services {
                    service("com.example.InvalidWinService")
                }
            } } catch (t: GradleException) { caughtFailure3 = t }; expect(caughtFailure3).toBeNotNull(); caughtFailure3!! })
        expect(winServicesEx.message.orEmpty().contains("Android-only")).toBe(true)
        expect(winServicesEx.message.orEmpty().contains("windows")).toBe(true)

        val commonServicesEx = (run { var caughtFailure4: GradleException? = null; try { ext.common {
                services {
                    service("com.example.InvalidCommonService")
                }
            } } catch (t: GradleException) { caughtFailure4 = t }; expect(caughtFailure4).toBeNotNull(); caughtFailure4!! })
        expect(commonServicesEx.message.orEmpty().contains("Android-only")).toBe(true)
        expect(commonServicesEx.message.orEmpty().contains("common")).toBe(true)

        val winManifestEx = (run { var caughtFailure5: GradleException? = null; try { ext.windows {
                manifest {
                    permission("android.permission.CAMERA")
                }
            } } catch (t: GradleException) { caughtFailure5 = t }; expect(caughtFailure5).toBeNotNull(); caughtFailure5!! })
        expect(winManifestEx.message.orEmpty().contains("Android-only")).toBe(true)

    }


    it("variant resolver defaults themeMode to auto and cascades globalStyleSheet across styles app and variants", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("com.nexustools.genericui")
        val ext = project.extensions.getByType(GenericUiExtension::class.java)

        // Default unconfigured themeMode must be "auto"
        val defaultWeb = GenericUiVariantResolver.resolve(ext, GenericUiVariantScope.WEB)
        val defaultWin = GenericUiVariantResolver.resolve(ext, GenericUiVariantScope.WINDOWS)
        expect(defaultWeb.themeMode).toEqual("auto")
        expect(defaultWin.themeMode).toEqual("auto")

        ext.styles {
            globalStyleSheet = "styles/global.scss"
        }
        expect(GenericUiVariantResolver.resolve(ext, GenericUiVariantScope.WEB).globalStyleSheet).toEqual("styles/global.scss")

        ext.desktopCommon {
            styleSheet("styles/desktop.scss")
        }
        ext.windows {
            styleSheet = "styles/windows.scss"
        }
        expect(GenericUiVariantResolver.resolve(ext, GenericUiVariantScope.WEB).globalStyleSheet).toEqual("styles/global.scss")
        expect(GenericUiVariantResolver.resolve(ext, GenericUiVariantScope.MACOS).globalStyleSheet).toEqual("styles/desktop.scss")
        expect(GenericUiVariantResolver.resolve(ext, GenericUiVariantScope.WINDOWS).globalStyleSheet).toEqual("styles/windows.scss")

    }
}
