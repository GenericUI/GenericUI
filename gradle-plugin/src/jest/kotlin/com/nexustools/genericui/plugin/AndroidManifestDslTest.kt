package com.nexustools.genericui.plugin

import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val androidManifestDslSuite: JestSuiteNode = jestSuite("AndroidManifestDslTest") {

    it("default manifest omits optional attributes while setting adaptive icons", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().withName("minimal-manifest-app").build()
        project.group = "com.example.minimal"
        project.version = "1.2.3"
        project.pluginManager.apply("com.nexustools.genericui")
        project.extensions.getByType(GenericUiExtension::class.java).backends {
            android()
        }

        File(project.projectDir, "src/commonMain/kotlin/com/example/minimal/MainFragment.kt").apply {
            parentFile.mkdirs()
            writeText(
                """
                package com.example.minimal
                import com.nexustools.genericui.component.fragment.Fragment
                import com.nexustools.genericui.component.fragment.MainAppFragment
                @MainAppFragment
                class MainFragment : Fragment()
                """.trimIndent()
            )
        }

        val manifestTask = project.tasks.getByName("generateGenericUiAndroidManifest") as GenericUiGenerateAndroidManifestTask
        manifestTask.generate()

        val xml = manifestTask.outputManifestFile.get().asFile.readText()
        expect(xml.contains("""android:icon="@mipmap/ic_launcher"""")).toBe(true)
        expect(xml.contains("""android:roundIcon="@mipmap/ic_launcher_round"""")).toBe(true)
        expect(xml.contains("""android:supportsRtl="true"""")).toBe(true)
        expect(xml.contains("android:usesCleartextTraffic=")).toBe(false)
        expect(xml.contains("android:allowBackup=")).toBe(false)
        expect(xml.contains("android:largeHeap=")).toBe(false)
        expect(xml.contains("android:networkSecurityConfig=")).toBe(false)
        expect(GenericUiAndroidManifestXmlGenerator.deriveVersionCode("1.2.3")).toEqual(10203)

    }


    it("full manifest DSL generates network security config, rich components, activity precedence, and variants", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().withName("full-dsl-app").build()
        project.group = "com.example.fulldsl"
        project.version = "2.4.5"
        project.pluginManager.apply("com.nexustools.genericui")

        val srcDir = File(project.projectDir, "src/commonMain/kotlin/com/example/fulldsl").apply { mkdirs() }
        File(srcDir, "ConnectFragment.kt").writeText(
            """
            package com.example.fulldsl
            import com.nexustools.genericui.component.fragment.Fragment
            import com.nexustools.genericui.component.fragment.MainAppFragment
            @MainAppFragment
            class ConnectFragment : Fragment()
            """.trimIndent()
        )
        File(srcDir, "PlayerFragment.kt").writeText(
            """
            package com.example.fulldsl
            import com.nexustools.genericui.component.fragment.Fragment
            import com.nexustools.genericui.component.fragment.AppFragment
            @AppFragment(screenOrientation = "sensorLandscape", label = "Annotation Player")
            class PlayerFragment : Fragment()
            """.trimIndent()
        )

        val ext = project.extensions.getByType(GenericUiExtension::class.java)
        ext.app {
            id = "com.example.fulldsl"
            name = "Full DSL App"
            version = "2.4.5"
            packageName = "com.example.fulldsl"
        }
        ext.backends {
            android()
        }
        ext.application.desktop.webManifest.shortcut(
            name = "Web Shortcut",
            shortName = "WebShort",
            description = "Inherited shortcut",
            url = "./?tab=web"
        )

        ext.android {
            manifest {
                versionCode = 42
                versionName = "2.4.5"
                usesCleartextTraffic = true
                allowBackup = false
                largeHeap = true
                hardwareAccelerated = true
                enableOnBackInvokedCallback = false
                appCategory = "video"
                placeholder("CUSTOM_KEY", "hello-world")
                applicationMetaData("com.example.META", value = "\${CUSTOM_KEY}-\${applicationId}")
                applicationAttribute("android:requestRawExternalStorageAccess", "true")
                manifestAttribute("tools:ignore", "LockedOrientationActivity")

                networkSecurity {
                    cleartextPermittedByDefault = false
                    cleartextDomain("10.0.0.233")
                    domainConfig("api.example.com", includeSubdomains = true) {
                        cleartextPermitted = false
                        pinSet("2027-12-31") {
                            pin("SHA-256", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
                        }
                    }
                    debugOverrides {
                        trustAnchors {
                            user()
                        }
                    }
                }

                activityDefaults {
                    launchMode = "singleTop"
                    windowSoftInputMode = "adjustResize"
                    configChanges = "orientation|screenSize|smallestScreenSize|keyboardHidden"
                    resizeableActivity = true
                    property("android.window.PROPERTY_COMPAT_ALLOW_RESTRICTED_RESIZABILITY", "true")
                }

                deepLink("episodecaster://connect", autoVerify = false)

                activity("PlayerFragment") {
                    screenOrientation = "portrait" // @AppFragment annotation ("sensorLandscape") must win
                    showWhenLocked = true
                    windowSoftInputMode = "adjustNothing"
                }

                permissionGroup {
                    network()
                    bluetooth(nearbyDevicesOnly = true)
                    storageMedia(images = true, video = true, audio = true)
                }
                permission("android.permission.CAMERA", maxSdkVersion = 34)
                usesFeature("android.hardware.touchscreen", required = false)
                foregroundService("com.example.fulldsl.PlaybackService", "mediaPlayback")

                androidTv {
                    enabled = true
                    banner = "@drawable/tv_banner"
                }
                androidAuto {
                    mediaBrowserService = "com.example.fulldsl.MusicBrowserService"
                }
                shortcuts {
                    shortcut("music", "Music Mode", longLabel = "Open Music Mode", urlOrAction = "episodecaster://music")
                }
                locales("en", "fr")
                backupRules {
                    include("sharedpref", "settings.xml")
                    exclude("file", "cache/")
                }
                fileProvider {
                    path("cache", "offline-music/", name = "offline_music")
                }
                widget("com.example.fulldsl.NowPlayingWidgetProvider") {
                    minWidthDp = 250
                    minHeightDp = 110
                }
                queries {
                    packageName("com.google.android.youtube")
                    intentAction("android.media.browse.MediaBrowserService")
                }
                receiver("androidx.media.session.MediaButtonReceiver") {
                    exported = true
                    intentAction("android.intent.action.MEDIA_BUTTON")
                }
            }

            variant("development") {
                applicationIdSuffix = ".dev"
                versionNameSuffix = "-dev"
                debuggable = true
                manifest {
                    usesCleartextTraffic = true
                }
            }
        }

        val manifestTask = project.tasks.getByName("generateGenericUiAndroidManifest") as GenericUiGenerateAndroidManifestTask
        manifestTask.generate()

        val manifestXml = manifestTask.outputManifestFile.get().asFile.readText()
        val resDir = manifestTask.outputResDirectory.get().asFile

        expect(manifestXml.contains("""xmlns:tools="http://schemas.android.com/tools"""")).toBe(true)
        expect(manifestXml.contains("""tools:ignore="LockedOrientationActivity"""")).toBe(true)
        expect(manifestXml.contains("""android:usesCleartextTraffic="true"""")).toBe(true)
        expect(manifestXml.contains("""android:allowBackup="false"""")).toBe(true)
        expect(manifestXml.contains("""android:largeHeap="true"""")).toBe(true)
        expect(manifestXml.contains("""android:networkSecurityConfig="@xml/network_security_config"""")).toBe(true)
        expect(manifestXml.contains("""android:fullBackupContent="@xml/backup_rules"""")).toBe(true)
        expect(manifestXml.contains("""android:dataExtractionRules="@xml/data_extraction_rules"""")).toBe(true)
        expect(manifestXml.contains("""android:localeConfig="@xml/locales_config"""")).toBe(true)
        expect(manifestXml.contains("""android:banner="@drawable/tv_banner"""")).toBe(true)
        expect(manifestXml.contains("""android:value="hello-world-com.example.fulldsl"""")).toBe(true)
        expect(manifestXml.contains("""android:requestRawExternalStorageAccess="true"""")).toBe(true)
        expect(manifestXml.contains("""android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK"""")).toBe(true)
        expect(manifestXml.contains("""android:maxSdkVersion="30"""")).toBe(true)
        expect(manifestXml.contains("""android:usesPermissionFlags="neverForLocation"""")).toBe(true)
        expect(manifestXml.contains("""android.hardware.touchscreen""")).toBe(true)
        expect(manifestXml.contains("""android.software.leanback""")).toBe(true)
        expect(manifestXml.contains("""android:launchMode="singleTop"""")).toBe(true)
        expect(manifestXml.contains("""PROPERTY_COMPAT_ALLOW_RESTRICTED_RESIZABILITY""")).toBe(true)
        expect(manifestXml.contains("""android:scheme="episodecaster"""")).toBe(true)
        expect(manifestXml.contains("""android:host="connect"""")).toBe(true)
        expect(manifestXml.contains("""android.intent.category.LEANBACK_LAUNCHER""")).toBe(true)
        expect(manifestXml.contains("""android:showWhenLocked="true"""")).toBe(true)
        expect(manifestXml.contains("""android:label="Annotation Player"""")).toBe(true)
        expect(manifestXml.contains("""android:screenOrientation="sensorLandscape"""")).toBe(true)
        expect(manifestXml.contains("""com.google.android.gms.car.application""")).toBe(true)
        expect(manifestXml.contains("""android.media.browse.MediaBrowserService""")).toBe(true)
        expect(manifestXml.contains("""android.app.shortcuts""")).toBe(true)
        expect(manifestXml.contains("""androidx.core.content.FileProvider""")).toBe(true)
        expect(manifestXml.contains("""android.appwidget.action.APPWIDGET_UPDATE""")).toBe(true)
        expect(manifestXml.contains("""androidx.media.session.MediaButtonReceiver""")).toBe(true)

        val netSecXml = File(resDir, "xml/network_security_config.xml").readText()
        expect(netSecXml.contains("""<domain>10.0.0.233</domain>""")).toBe(true)
        expect(netSecXml.contains("""<domain includeSubdomains="true">api.example.com</domain>""")).toBe(true)
        expect(netSecXml.contains("""<pin-set expiration="2027-12-31">""")).toBe(true)
        expect(netSecXml.contains("""<debug-overrides>""")).toBe(true)
        expect(File(resDir, "xml/automotive_app_desc.xml").readText().contains("""<uses name="media" />""")).toBe(true)
        expect(File(resDir, "xml/locales_config.xml").readText().contains("""android:name="fr"""")).toBe(true)
        expect(File(resDir, "xml/backup_rules.xml").readText().contains("""sharedpref""")).toBe(true)
        expect(File(resDir, "xml/data_extraction_rules.xml").readText().contains("""cloud-backup""")).toBe(true)
        expect(File(resDir, "xml/file_paths.xml").readText().contains("""<cache-path name="offline_music" path="offline-music/" />""")).toBe(true)
        expect(File(resDir, "xml/shortcuts.xml").readText().contains("""android:shortcutId="music"""")).toBe(true)

        // Variant output
        val devManifest = File(manifestTask.outputDirectory.get().asFile, "variants/development/AndroidManifest.xml").readText()
        expect(devManifest.contains("""package="com.example.fulldsl.dev"""")).toBe(true)
        expect(devManifest.contains("""android:value="hello-world-com.example.fulldsl.dev"""")).toBe(true)

    }


    it("manifest validation rejects CIDR domains, invalid versionCode, launchMode, and softInputMode", timeoutMs = 30_000L) {

        val cidrEx = (run { var caughtFailure1: GradleException? = null; try { GenericUiAndroidManifestConfig().apply {
                networkSecurity {
                    cleartextDomain("10.0.0.0/8")
                }
            } } catch (t: GradleException) { caughtFailure1 = t }; expect(caughtFailure1).toBeNotNull(); caughtFailure1!! })
        expect(cidrEx.message!!.contains("CIDR")).toBe(true)

        val cidrFromModelEx = (run { var caughtFailure2: GradleException? = null; try { GenericUiAndroidNetworkSecurityConfig().apply {
                domainConfigs.add(
                    GenericUiAndroidNetworkDomainConfigSpec().apply {
                        domains.add("10.0.0.0/8")
                    }
                )
            }.validate() } catch (t: GradleException) { caughtFailure2 = t }; expect(caughtFailure2).toBeNotNull(); caughtFailure2!! })
        expect(cidrFromModelEx.message!!.contains("CIDR")).toBe(true)

        val badVersion = GenericUiAndroidManifestModel(versionCode = 0)
        var caughtFailure3: Throwable? = null
        try {
            GenericUiAndroidManifestXmlGenerator.validate(badVersion, "1.0.0")
        } catch (t: Throwable) {
            caughtFailure3 = t
        }
        expect(caughtFailure3 is GradleException).toBe(true)

        val badLaunchMode = GenericUiAndroidManifestModel(
            activityDefaults = GenericUiAndroidActivityDefaultsSpec().apply { launchMode = "invalidMode" }
        )
        var caughtFailure4: Throwable? = null
        try {
            GenericUiAndroidManifestXmlGenerator.validate(badLaunchMode, "1.0.0")
        } catch (t: Throwable) {
            caughtFailure4 = t
        }
        expect(caughtFailure4 is GradleException).toBe(true)

        val badSoftInput = GenericUiAndroidManifestModel(
            activityDefaults = GenericUiAndroidActivityDefaultsSpec().apply { windowSoftInputMode = "stateHidden|adjustBogus" }
        )
        var caughtFailure5: Throwable? = null
        try {
            GenericUiAndroidManifestXmlGenerator.validate(badSoftInput, "1.0.0")
        } catch (t: Throwable) {
            caughtFailure5 = t
        }
        expect(caughtFailure5 is GradleException).toBe(true)

    }


    it("ManifestMerger2 merges src androidMain AndroidManifest overlay with tools replace and meta-data", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().withName("overlay-app").build()
        project.group = "com.example.overlay"
        project.pluginManager.apply("com.nexustools.genericui")
        project.extensions.getByType(GenericUiExtension::class.java).backends {
            android()
        }

        File(project.projectDir, "src/commonMain/kotlin/com/example/overlay/MainFragment.kt").apply {
            parentFile.mkdirs()
            writeText(
                """
                package com.example.overlay
                import com.nexustools.genericui.component.fragment.Fragment
                import com.nexustools.genericui.component.fragment.MainAppFragment
                @MainAppFragment
                class MainFragment : Fragment()
                """.trimIndent()
            )
        }

        File(project.projectDir, "src/androidMain/AndroidManifest.xml").apply {
            parentFile.mkdirs()
            writeText(
                """
                <?xml version="1.0" encoding="utf-8"?>
                <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                    xmlns:tools="http://schemas.android.com/tools"
                    package="com.example.overlay">
                    <application
                        android:theme="@style/CustomOverlayTheme"
                        tools:replace="android:theme">
                        <meta-data
                            android:name="com.example.overlay.EXTRA"
                            android:value="from-overlay" />
                    </application>
                </manifest>
                """.trimIndent()
            )
        }

        val manifestTask = project.tasks.getByName("generateGenericUiAndroidManifest") as GenericUiGenerateAndroidManifestTask
        manifestTask.generate()

        val mergedXml = manifestTask.outputManifestFile.get().asFile.readText()
        expect(mergedXml.contains("""android:theme="@style/CustomOverlayTheme"""")).toBe(true)
        expect(mergedXml.contains("""com.example.overlay.EXTRA""")).toBe(true)
        expect(mergedXml.contains("""from-overlay""")).toBe(true)

    }


    it("mainActivity custom activityClass emits single LAUNCHER activity and non-exported fallback", timeoutMs = 30_000L) {

        val project = ProjectBuilder.builder().withName("custom-main-activity-app").build()
        project.group = "com.example.custommain"
        project.version = "1.0.0"
        project.pluginManager.apply("com.nexustools.genericui")

        File(project.projectDir, "src/commonMain/kotlin/com/example/custommain/HostFragment.kt").apply {
            parentFile.mkdirs()
            writeText(
                """
                package com.example.custommain
                import com.nexustools.genericui.component.fragment.Fragment
                import com.nexustools.genericui.component.fragment.MainAppFragment
                @MainAppFragment
                class HostFragment : Fragment()
                """.trimIndent()
            )
        }

        val ext = project.extensions.getByType(GenericUiExtension::class.java)
        ext.app {
            id = "com.example.custommain"
            name = "Custom Main App"
            version = "1.0.0"
            packageName = "com.example.custommain"
        }
        ext.backends {
            android()
        }
        ext.android {
            manifest {
                activityDefaults {
                    launchMode = "singleTop"
                    windowSoftInputMode = "adjustResize"
                    property("android.window.PROPERTY_COMPAT_ALLOW_RESTRICTED_RESIZABILITY", "true")
                }
                mainActivity {
                    activityClass = "com.example.custommain.CustomMainActivity"
                }
            }
        }

        val manifestTask = project.tasks.getByName("generateGenericUiAndroidManifest") as GenericUiGenerateAndroidManifestTask
        manifestTask.generate()

        val xml = manifestTask.outputManifestFile.get().asFile.readText()
        expect(xml.contains("""android:name="com.example.custommain.CustomMainActivity"""")).toBe(true)
        expect(xml.contains("""android:name="com.example.custommain.HostFragmentActivity"""")).toBe(true)
        expect(xml.contains("""android:exported="false"""")).toBe(true)
        expect(Regex("""android\.intent\.category\.LAUNCHER""").findAll(xml).count()).toEqual(1)
        expect(Regex("""android:launchMode="singleTop"""").findAll(xml).count()).toEqual(1)
        expect(Regex("""android:windowSoftInputMode="adjustResize"""").findAll(xml).count()).toEqual(1)

    }
}
