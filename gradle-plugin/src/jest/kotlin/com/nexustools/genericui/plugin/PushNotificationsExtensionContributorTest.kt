package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry
import com.nexustools.genericui.plugin.spi.PushNotificationsExtensionContributor
import com.nexustools.genericui.plugin.spi.ServiceWorkerExtensionContributor
import com.nexustools.knode.gradle.spi.KNodeExtensionBuildContext
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files

@JestSuite
val pushNotificationsExtensionContributorSuite: JestSuiteNode = jestSuite("PushNotificationsExtensionContributorTest") {

    it("GenericUiExtensionsConfig pushNotifications configures module path, options, and enableAll cleanly", timeoutMs = 30_000L) {
        val cfg = GenericUiExtensionsConfig()
        expect(cfg.pushNotificationsEnabled).toBe(false)
        expect(":extensions:system:pushnotifications" in cfg.enabledExtensionModulePaths()).toBe(false)

        cfg.pushNotifications {
            android {
                googleServicesFile = "config/google-services.json"
            }
            ios {
                apsEnvironment = "production"
            }
            web {
                vapidPublicKey = "BEl62iUYgUivxIkv69yViEuiBIa-Ib9-SkvMeAtA3LFgDzkrxZJjSgSnfckjBJuBkr3qBUYIHBQFLXYp5Nksh8"
            }
        }

        expect(cfg.pushNotificationsEnabled).toBe(true)
        expect(":extensions:system:pushnotifications" in cfg.enabledExtensionModulePaths()).toBe(true)
        expect(com.nexustools.genericui.plugin.spi.GenericUiExtensionContributorRegistry.descriptorFor(":extensions:system:pushnotifications")).toBeNotNull()
        expect(cfg.extensionOptions[GenericUiPushNotificationsExtensionSpec.OPTION_ENABLED]).toEqual("true")
        expect(cfg.extensionOptions[GenericUiPushNotificationsExtensionSpec.OPTION_ANDROID_GOOGLE_SERVICES_FILE])
            .toEqual("config/google-services.json")
        expect(cfg.extensionOptions[GenericUiPushNotificationsExtensionSpec.OPTION_IOS_APS_ENVIRONMENT])
            .toEqual("production")
        expect(cfg.extensionOptions[GenericUiPushNotificationsExtensionSpec.OPTION_WEB_VAPID_PUBLIC_KEY])
            .toEqual("BEl62iUYgUivxIkv69yViEuiBIa-Ib9-SkvMeAtA3LFgDzkrxZJjSgSnfckjBJuBkr3qBUYIHBQFLXYp5Nksh8")

        val allCfg = GenericUiExtensionsConfig().apply { enableAll() }
        expect(allCfg.pushNotificationsEnabled).toBe(true)
        expect(":extensions:system:pushnotifications" in allCfg.enabledExtensionModulePaths()).toBe(true)
    }

    it("GoogleServicesJsonParser parses Firebase google-services.json and fails fast on invalid inputs", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("gs-parser-").toFile()
        try {
            val validFile = File(tempDir, "google-services.json").apply {
                writeText(
                    """
                    {
                      "project_info": {
                        "project_number": "998877665544",
                        "project_id": "handler-push-prod",
                        "storage_bucket": "handler-push-prod.appspot.com"
                      },
                      "client": [
                        {
                          "client_info": {
                            "mobilesdk_app_id": "1:998877665544:android:001122334455",
                            "android_client_info": {
                              "package_name": "com.example.other"
                            }
                          },
                          "api_key": [{ "current_key": "other-key" }]
                        },
                        {
                          "client_info": {
                            "mobilesdk_app_id": "1:998877665544:android:aabbccddeeff",
                            "android_client_info": {
                              "package_name": "com.nexustools.handler"
                            }
                          },
                          "oauth_client": [
                            { "client_id": "998877665544-android.apps.googleusercontent.com", "client_type": 1 },
                            { "client_id": "998877665544-webclient.apps.googleusercontent.com", "client_type": 3 }
                          ],
                          "api_key": [
                            { "current_key": "AIzaSyTestKey&123" }
                          ]
                        }
                      ]
                    }
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }

            val xml = GoogleServicesJsonParser.parseAndRenderValuesXml(validFile, "com.nexustools.handler")
            expect(xml.contains("""<string name="google_app_id" translatable="false">1:998877665544:android:aabbccddeeff</string>""")).toBe(true)
            expect(xml.contains("""<string name="gcm_defaultSenderId" translatable="false">998877665544</string>""")).toBe(true)
            expect(xml.contains("""<string name="google_api_key" translatable="false">AIzaSyTestKey&amp;123</string>""")).toBe(true)
            expect(xml.contains("""<string name="project_id" translatable="false">handler-push-prod</string>""")).toBe(true)
            expect(xml.contains("""<string name="google_storage_bucket" translatable="false">handler-push-prod.appspot.com</string>""")).toBe(true)
            expect(xml.contains("""<string name="default_web_client_id" translatable="false">998877665544-webclient.apps.googleusercontent.com</string>""")).toBe(true)

            var missingThrown: GradleException? = null
            try {
                GoogleServicesJsonParser.parseAndRenderValuesXml(File(tempDir, "missing.json"), "com.nexustools.handler")
            } catch (ex: GradleException) {
                missingThrown = ex
            }
            expect(missingThrown).toBeNotNull()

            val malformedFile = File(tempDir, "bad.json").apply {
                writeText("""{ "project_info": { "project_id": "x" } """, Charsets.UTF_8)
            }
            var malformedThrown: GradleException? = null
            try {
                GoogleServicesJsonParser.parseAndRenderValuesXml(malformedFile, "com.nexustools.handler")
            } catch (ex: GradleException) {
                malformedThrown = ex
            }
            expect(malformedThrown).toBeNotNull()

            var wrongPkgThrown: GradleException? = null
            try {
                GoogleServicesJsonParser.parseAndRenderValuesXml(validFile, "com.example.nonexistent")
            } catch (ex: GradleException) {
                wrongPkgThrown = ex
            }
            expect(wrongPkgThrown).toBeNotNull()

            val missingKeyFile = File(tempDir, "missing-key.json").apply {
                writeText(
                    """
                    {
                      "project_info": { "project_number": "123", "project_id": "pid" },
                      "client": [{
                        "client_info": {
                          "mobilesdk_app_id": "1:123:android:abc",
                          "android_client_info": { "package_name": "com.nexustools.handler" }
                        },
                        "api_key": []
                      }]
                    }
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            var missingKeyThrown: GradleException? = null
            try {
                GoogleServicesJsonParser.parseAndRenderValuesXml(missingKeyFile, "com.nexustools.handler")
            } catch (ex: GradleException) {
                missingKeyThrown = ex
            }
            expect(missingKeyThrown).toBeNotNull()
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("PushNotificationsExtensionContributor validates MainPushHandler and contributes Android, Apple, and Web hooks", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("push-contrib-").toFile()
        try {
            expect(PushNotificationsExtensionContributor in GenericUiExtensionContributorRegistry.allContributors(tempDir)).toBe(true)

            val knodeEnabled = KNodeExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "pushapp",
                appId = "com.example.pushapp",
                appName = "PushApp",
                appVersion = "1.0.0",
                baseName = "pushapp",
                generatedPackageName = "com.example.pushapp.generated",
                enabledExtensionModulePaths = setOf(":extensions:system:pushnotifications")
            )
            val knodeDisabled = KNodeExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "pushapp",
                appId = "com.example.pushapp",
                appName = "PushApp",
                appVersion = "1.0.0",
                baseName = "pushapp",
                generatedPackageName = "com.example.pushapp.generated",
                enabledExtensionModulePaths = emptySet()
            )
            expect(PushNotificationsExtensionContributor.requiredBuiltinModules(knodeEnabled).isNotEmpty()).toBe(true)
            expect(
                PushNotificationsExtensionContributor.requiredBuiltinModules(knodeDisabled)
            ).toEqual(emptyList<String>())

            val srcDir = File(tempDir, "src/commonMain/kotlin/com/example/pushapp").apply { mkdirs() }
            File(srcDir, "MainFragment.kt").writeText(
                """
                package com.example.pushapp
                import com.nexustools.genericui.component.fragment.Fragment
                import com.nexustools.genericui.component.fragment.MainAppFragment
                @MainAppFragment
                class MainFragment : Fragment()
                """.trimIndent(),
                Charsets.UTF_8
            )
            File(srcDir, "AppPushHandler.kt").writeText(
                """
                package com.example.pushapp
                import com.nexustools.genericui.ext.pushnotifications.MainPushHandler
                import com.nexustools.genericui.ext.pushnotifications.PushBackgroundHandler
                import com.nexustools.genericui.ext.pushnotifications.PushMessage
                @MainPushHandler
                class AppPushHandler : PushBackgroundHandler {
                    override fun onPushReceived(message: PushMessage) {}
                }
                """.trimIndent(),
                Charsets.UTF_8
            )
            File(tempDir, "google-services.json").writeText(
                """
                {
                  "project_info": {
                    "project_number": "1122334455",
                    "project_id": "pushapp-proj"
                  },
                  "client": [{
                    "client_info": {
                      "mobilesdk_app_id": "1:1122334455:android:fedcba",
                      "android_client_info": { "package_name": "com.example.pushapp" }
                    },
                    "api_key": [{ "current_key": "test-api-key" }]
                  }]
                }
                """.trimIndent(),
                Charsets.UTF_8
            )

            val ext = GenericUiExtension().apply {
                app.id = "com.example.pushapp"
                app.name = "PushApp"
                app.version = "1.0.0"
                app.packageName = "com.example.pushapp"
                application.baseName = "PushApp"
                backends.androidEnabled = true
                backends.iosEnabled = true
                backends.ipadosEnabled = true
                backends.macosEnabled = true
                backends.webEnabled = true
                extensions.pushNotifications {
                    android { googleServicesFile = "google-services.json" }
                    ios { apsEnvironment = "production" }
                    web { vapidPublicKey = "VAPID_PUB_KEY_123" }
                }
            }

            val extOpts = GenericUiGradlePlugin.buildPluginExtensionOptionsStatic(ext)
            val scanSpecs = GenericUiExtensionContributorRegistry.allAnnotationScanSpecs(
                setOf(":extensions:system:pushnotifications"),
                tempDir
            )
            val symbols = GenericUiFragmentScanner.scanProjectSymbols(tempDir, scanSpecs)
            expect(symbols.map { it.qualifiedName }).toEqual(listOf("com.example.pushapp.AppPushHandler"))

            val fragments = GenericUiFragmentScanner.scanProject(tempDir)
            val manifestOut = GenericUiAndroidManifestXmlGenerator.generate(
                appId = ext.app.id,
                appName = ext.app.name,
                appVersion = ext.app.version,
                model = GenericUiAndroidManifestModel(),
                fragments = fragments,
                enabledExtensionModulePaths = ext.extensions.enabledExtensionModulePaths(),
                projectRootDir = tempDir,
                discoveredSymbols = symbols,
                extensionOptions = extOpts
            )

            expect(manifestOut.manifestXml.contains("android.permission.POST_NOTIFICATIONS")).toBe(true)
            expect(manifestOut.manifestXml.contains("com.nexustools.genericui.ext.pushnotifications.GenericUiFirebaseMessagingService")).toBe(true)
            expect(manifestOut.manifestXml.contains("com.google.firebase.MESSAGING_EVENT")).toBe(true)
            expect(manifestOut.manifestXml.contains("com.nexustools.genericui.ext.pushnotifications.GenericUiPushActionReceiver")).toBe(true)
            expect(manifestOut.manifestXml.contains("com.nexustools.genericui.ext.pushnotifications.ACTION_PUSH_NOTIFICATION_ACTION")).toBe(true)
            expect(manifestOut.manifestXml.contains("""android:name="com.nexustools.genericui.android.AndroidNotificationActionReceiver"""")).toBe(false)
            expect(manifestOut.manifestXml.contains("""android:name="com.nexustools.genericui.push.MAIN_HANDLER"""")).toBe(true)
            expect(manifestOut.manifestXml.contains("""android:value="com.example.pushapp.AppPushHandler"""")).toBe(true)

            val gsRes = manifestOut.generatedResFiles["values/genericui_google_services.xml"]
            expect(gsRes).toBeNotNull()
            expect(gsRes!!.contains("1:1122334455:android:fedcba")).toBe(true)

            val resOutDir = File(tempDir, "build/res")
            manifestOut.writeResFiles(resOutDir)
            expect(File(resOutDir, "values/genericui_google_services.xml").isFile).toBe(true)

            val extCtx = ExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "pushapp",
                appId = ext.app.id,
                appName = ext.app.name,
                appVersion = ext.app.version,
                baseName = "PushApp",
                generatedPackageName = "com.example.pushapp.generated",
                enabledExtensionModulePaths = setOf(":extensions:system:pushnotifications"),
                discoveredFragments = fragments,
                discoveredSymbols = symbols,
                extensionOptions = extOpts
            )

            expect(PushNotificationsExtensionContributor.providerInstallerCalls(GenericUiVariantScope.ANDROID, extCtx))
                .toEqual(
                    listOf(
                        "com.nexustools.genericui.ext.pushnotifications.AndroidPushNotificationsExtension.install()",
                        "com.nexustools.genericui.ext.pushnotifications.PushNotificationsExtension.registerBackgroundHandlerFactory { com.example.pushapp.AppPushHandler() }"
                    )
                )
            expect(PushNotificationsExtensionContributor.providerInstallerCalls(GenericUiVariantScope.IOS, extCtx))
                .toEqual(
                    listOf(
                        "com.nexustools.genericui.ext.pushnotifications.IosPushNotificationsExtension.install()",
                        "com.nexustools.genericui.ext.pushnotifications.PushNotificationsExtension.registerBackgroundHandlerFactory { com.example.pushapp.AppPushHandler() }"
                    )
                )
            expect(PushNotificationsExtensionContributor.providerInstallerCalls(GenericUiVariantScope.MACOS, extCtx))
                .toEqual(
                    listOf(
                        "com.nexustools.genericui.ext.pushnotifications.MacosPushNotificationsExtension.install()",
                        "com.nexustools.genericui.ext.pushnotifications.PushNotificationsExtension.registerBackgroundHandlerFactory { com.example.pushapp.AppPushHandler() }"
                    )
                )
            expect(PushNotificationsExtensionContributor.providerInstallerCalls(GenericUiVariantScope.WEB, extCtx))
                .toEqual(
                    listOf(
                        """com.nexustools.genericui.ext.pushnotifications.WebPushNotificationsExtension.vapidPublicKey = "VAPID_PUB_KEY_123"""",
                        "com.nexustools.genericui.ext.pushnotifications.WebPushNotificationsExtension.install()",
                        "com.nexustools.genericui.ext.pushnotifications.PushNotificationsExtension.registerBackgroundHandlerFactory { com.example.pushapp.AppPushHandler() }"
                    )
                )

            // Verify iOS host project emits entitlements, UIBackgroundModes remote-notification, and UIApplicationDelegateAdaptor
            val iosOutDir = File(tempDir, "build/iosApp")
            GenericUiGenerateIosAppTask.generateIosHostProject(
                outputDir = iosOutDir,
                appName = ext.app.name,
                appId = ext.app.id,
                appVersion = ext.app.version,
                frameworkName = "PushApp",
                enabledExtensionModulePaths = ext.extensions.enabledExtensionModulePathsForTarget(GenericUiVariantScope.IOS),
                extensionOptions = extOpts,
                projectRootDir = tempDir
            )

            val infoPlist = File(iosOutDir, "Info.plist").readText(Charsets.UTF_8)
            expect(infoPlist.contains("<string>remote-notification</string>")).toBe(true)

            val entitlementsFile = File(iosOutDir, "PushApp.entitlements")
            expect(entitlementsFile.isFile).toBe(true)
            val entitlementsText = entitlementsFile.readText(Charsets.UTF_8)
            expect(entitlementsText.contains("<key>aps-environment</key>")).toBe(true)
            expect(entitlementsText.contains("<string>production</string>")).toBe(true)

            val projectYml = File(iosOutDir, "project.yml").readText(Charsets.UTF_8)
            expect(projectYml.contains("""CODE_SIGN_ENTITLEMENTS: "PushApp.entitlements"""")).toBe(true)

            val pbxproj = File(iosOutDir, "iosApp.xcodeproj/project.pbxproj").readText(Charsets.UTF_8)
            expect(pbxproj.contains("/* PushApp.entitlements */ = {isa = PBXFileReference; lastKnownFileType = text.plist.entitlements;")).toBe(true)
            expect(Regex("""CODE_SIGN_ENTITLEMENTS = PushApp\.entitlements;""").findAll(pbxproj).count()).toEqual(2)

            val iosAppSwift = File(iosOutDir, "iOSApp.swift").readText(Charsets.UTF_8)
            expect(iosAppSwift.contains("import PushApp")).toBe(true)
            expect(iosAppSwift.contains("@UIApplicationDelegateAdaptor(GenericUiIosAppDelegateAdaptor.self) var appDelegate")).toBe(true)
            expect(iosAppSwift.contains("didRegisterForRemoteNotificationsWithDeviceToken")).toBe(true)
            expect(iosAppSwift.contains("didFailToRegisterForRemoteNotificationsWithError")).toBe(true)
            expect(iosAppSwift.contains("didReceiveRemoteNotification")).toBe(true)
            expect(iosAppSwift.contains("GenericUiIosAppDelegateBridge.shared")).toBe(true)

            val launchersOut = File(tempDir, "build/launchers")
            GenericUiGenerateLaunchersTask.generateForProject(
                projectDir = tempDir,
                outputRootDir = launchersOut,
                extension = ext
            )
            val iosLauncher = File(launchersOut, "ios/kotlin/com/example/pushapp/generated/GeneratedIosLauncherMain.kt").readText(Charsets.UTF_8)
            expect(iosLauncher.contains("object GenericUiIosAppDelegateBridge")).toBe(true)

            // Verify validation fails when >1 @MainPushHandler exists
            File(srcDir, "DuplicatePushHandler.kt").writeText(
                """
                package com.example.pushapp
                import com.nexustools.genericui.ext.pushnotifications.MainPushHandler
                @MainPushHandler
                class DuplicatePushHandler
                """.trimIndent(),
                Charsets.UTF_8
            )
            val dupSymbols = GenericUiFragmentScanner.scanProjectSymbols(tempDir, scanSpecs)
            var conflictThrown: GradleException? = null
            try {
                PushNotificationsExtensionContributor.validate(extCtx.copy(discoveredSymbols = dupSymbols), dupSymbols)
            } catch (ex: GradleException) {
                conflictThrown = ex
            }
            expect(conflictThrown).toBeNotNull()
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("PushNotificationsExtensionContributor fails fast on non-zero-arg MainPushHandler or missing google-services.json", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("push-invalid-").toFile()
        try {
            val srcDir = File(tempDir, "src/commonMain/kotlin/com/example/bad").apply { mkdirs() }
            File(srcDir, "BadPushHandler.kt").writeText(
                """
                package com.example.bad
                import com.nexustools.genericui.ext.pushnotifications.MainPushHandler
                @MainPushHandler
                class BadPushHandler(val arg: String)
                """.trimIndent(),
                Charsets.UTF_8
            )
            val scanSpecs = GenericUiExtensionContributorRegistry.allAnnotationScanSpecs(
                setOf(":extensions:system:pushnotifications"),
                tempDir
            )
            val syms = GenericUiFragmentScanner.scanProjectSymbols(tempDir, scanSpecs)
            val ctx = ExtensionBuildContext(
                projectRootDir = tempDir,
                projectName = "badapp",
                appId = "com.example.bad",
                appName = "BadApp",
                appVersion = "1.0.0",
                baseName = "BadApp",
                generatedPackageName = "com.example.bad.generated",
                enabledExtensionModulePaths = setOf(":extensions:system:pushnotifications"),
                discoveredSymbols = syms,
                extensionOptions = mapOf(
                    ServiceWorkerExtensionContributor.OPTION_ENABLED_BACKENDS to "android"
                )
            )

            var badCtorEx: GradleException? = null
            try {
                PushNotificationsExtensionContributor.validate(ctx, syms)
            } catch (ex: GradleException) {
                badCtorEx = ex
            }
            expect(badCtorEx).toBeNotNull()

            // Verify missing google-services.json fails validation when Android is enabled
            val gsCtx = ctx.copy(
                discoveredSymbols = emptyList(),
                extensionOptions = mapOf(
                    ServiceWorkerExtensionContributor.OPTION_ENABLED_BACKENDS to "android",
                    GenericUiPushNotificationsExtensionSpec.OPTION_ANDROID_GOOGLE_SERVICES_FILE to "missing-google-services.json"
                )
            )
            var missingGsEx: GradleException? = null
            try {
                PushNotificationsExtensionContributor.validate(gsCtx, emptyList())
            } catch (ex: GradleException) {
                missingGsEx = ex
            }
            expect(missingGsEx).toBeNotNull()
        } finally {
            tempDir.deleteRecursively()
        }
    }

    it("GenericUiValidateAppTask uses real appId for google-services.json validation and ManifestMerger merges AAR library manifests", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("push-validate-merge-").toFile()
        try {
            val srcDir = File(tempDir, "src/commonMain/kotlin/com/nexustools/handler/ui").apply { mkdirs() }
            File(srcDir, "MainFrag.kt").writeText(
                """
                package com.nexustools.handler.ui
                import com.nexustools.genericui.component.fragment.Fragment
                import com.nexustools.genericui.component.fragment.MainAppFragment
                @MainAppFragment
                class MainFrag : Fragment()
                """.trimIndent(),
                Charsets.UTF_8
            )
            File(tempDir, "google-services.json").writeText(
                """
                {
                  "project_info": {
                    "project_number": "998877665544",
                    "project_id": "handler-push-prod",
                    "storage_bucket": "handler-push-prod.appspot.com"
                  },
                  "client": [
                    {
                      "client_info": {
                        "mobilesdk_app_id": "1:998877665544:android:aabbccddeeff",
                        "android_client_info": {
                          "package_name": "com.nexustools.handler"
                        }
                      },
                      "api_key": [{ "current_key": "AIzaSyTestKey123" }]
                    }
                  ]
                }
                """.trimIndent(),
                Charsets.UTF_8
            )

            // 1. Validate succeeds with matching appId ("com.nexustools.handler")
            val validReport = GenericUiValidateAppTask.validateProjectSources(
                projectDir = tempDir,
                enabledBackends = listOf(GenericUiVariantScope.ANDROID),
                generatedLauncherPackage = "com.nexustools.handler.generated",
                enabledExtensionModulePaths = setOf(":extensions:system:pushnotifications"),
                extensionOptions = mapOf(
                    GenericUiPushNotificationsExtensionSpec.OPTION_ANDROID_GOOGLE_SERVICES_FILE to "google-services.json"
                ),
                appId = "com.nexustools.handler",
                appName = "Handler",
                appVersion = "1.0.0",
                baseName = "Handler"
            )
            expect(validReport.any { it.contains("backend.android.mainFragment=com.nexustools.handler.ui.MainFrag") }).toBe(true)

            // 2. Validate still fails fast if appId does not match google-services.json
            var mismatchEx: GradleException? = null
            try {
                GenericUiValidateAppTask.validateProjectSources(
                    projectDir = tempDir,
                    enabledBackends = listOf(GenericUiVariantScope.ANDROID),
                    generatedLauncherPackage = "com.wrong.id.generated",
                    enabledExtensionModulePaths = setOf(":extensions:system:pushnotifications"),
                    extensionOptions = mapOf(
                        GenericUiPushNotificationsExtensionSpec.OPTION_ANDROID_GOOGLE_SERVICES_FILE to "google-services.json"
                    ),
                    appId = "com.wrong.id",
                    appName = "WrongApp",
                    appVersion = "1.0.0",
                    baseName = "WrongApp"
                )
            } catch (ex: GradleException) {
                mismatchEx = ex
            }
            expect(mismatchEx).toBeNotNull()

            // 3. ManifestMerger2 merges AAR library manifests with ${applicationId} expansion
            val baseManifest = File(tempDir, "base-AndroidManifest.xml").apply {
                writeText(
                    """
                    <?xml version="1.0" encoding="utf-8"?>
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.example.pushapp">
                        <application android:label="PushApp" />
                    </manifest>
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            val libManifest = File(tempDir, "lib-AndroidManifest.xml").apply {
                writeText(
                    """
                    <?xml version="1.0" encoding="utf-8"?>
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.google.firebase.test">
                        <uses-sdk android:minSdkVersion="21" />
                        <application>
                            <provider
                                android:name="com.google.firebase.provider.FirebaseInitProvider"
                                android:authorities="${'$'}{applicationId}.firebaseinitprovider"
                                android:exported="false" />
                        </application>
                    </manifest>
                    """.trimIndent(),
                    Charsets.UTF_8
                )
            }
            val merged = GenericUiAndroidManifestMergerRunner.merge(
                baseManifestFile = baseManifest,
                overlayFiles = emptyList(),
                libraryManifestFiles = listOf("firebase-common" to libManifest),
                placeholders = mapOf("applicationId" to "com.example.pushapp"),
                minSdk = 24,
                targetSdk = 35
            )
            expect(merged.contains("""android:name="com.google.firebase.provider.FirebaseInitProvider"""")).toBe(true)
            expect(merged.contains("""android:authorities="com.example.pushapp.firebaseinitprovider"""")).toBe(true)
            expect(merged.contains("""android:minSdkVersion="24"""")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
