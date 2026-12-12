package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.nativebuild.GenericUiAndroidToolchain
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import javax.imageio.ImageIO
import javax.tools.ToolProvider

private fun compileFakeManifestMergerJar(cacheRoot: File, version: String, isErrorMode: Boolean): File {
    val srcDir = Files.createTempDirectory("fake-manif-merger-src").toFile()
    val clsDir = File(srcDir, "classes").apply { mkdirs() }
    try {
        val pkgUtils = File(srcDir, "com/android/utils").apply { mkdirs() }
        File(pkgUtils, "ILogger.java").writeText(
            """
            package com.android.utils;
            public interface ILogger {
                void error(Throwable t, String msgFormat, Object... args);
                void warning(String msgFormat, Object... args);
                void info(String msgFormat, Object... args);
                void verbose(String msgFormat, Object... args);
            }
            """.trimIndent()
        )

        val pkgMm = File(srcDir, "com/android/manifmerger").apply { mkdirs() }
        File(pkgMm, "ManifestSystemProperty.java").writeText(
            """
            package com.android.manifmerger;
            public enum ManifestSystemProperty {
                MIN_SDK_VERSION,
                TARGET_SDK_VERSION
            }
            """.trimIndent()
        )
        File(pkgMm, "MergingReport.java").writeText(
            """
            package com.android.manifmerger;
            import com.android.utils.ILogger;
            import java.util.Collections;
            import java.util.List;
            public class MergingReport {
                public enum MergedManifestKind { MERGED }
                public static class Result {
                    private final boolean err;
                    public Result(boolean err) { this.err = err; }
                    public boolean isError() { return err; }
                }
                public static class Record {
                    private final String sev;
                    private final String msg;
                    public Record(String sev, String msg) { this.sev = sev; this.msg = msg; }
                    public String getSeverity() { return sev; }
                    public String getMessage() { return msg; }
                    public String toString() { return sev + ": " + msg; }
                }
                private final boolean errorMode;
                private final String mergedXml;
                public MergingReport(boolean errorMode, String mergedXml) {
                    this.errorMode = errorMode;
                    this.mergedXml = mergedXml;
                }
                public void log(ILogger logger) {
                    logger.verbose("verbose-check %s", "v");
                    logger.info("info-check %s", "i");
                    logger.warning("warn-check %s", "w");
                    if (errorMode) {
                        logger.error(new RuntimeException("boom"), "error-check %s", "e");
                    }
                }
                public Result getResult() { return new Result(errorMode); }
                public String getReportString() { return errorMode ? "ReportFailure" : "ReportSuccess"; }
                public List<Record> getLoggingRecords() {
                    return errorMode
                        ? Collections.singletonList(new Record("ERROR", "Synthetic merge conflict"))
                        : Collections.emptyList();
                }
                public String getMergedDocument(MergedManifestKind kind) { return mergedXml; }
            }
            """.trimIndent()
        )
        File(pkgMm, "ManifestMerger2.java").writeText(
            """
            package com.android.manifmerger;
            import com.android.utils.ILogger;
            import java.io.File;
            import java.nio.charset.StandardCharsets;
            import java.nio.file.Files;
            import java.util.HashMap;
            import java.util.Map;
            public class ManifestMerger2 {
                public enum MergeType { APPLICATION }
                public static class Invoker {
                    public enum Feature {
                        REMOVE_TOOLS_DECLARATIONS,
                        SUPPRESS_MANIFEST_PACKAGE_WARNING
                    }
                    private final File mainManifest;
                    private File[] overlays = new File[0];
                    private final Map<String, String> overrides = new HashMap<>();
                    private final Map<String, Object> placeholders = new HashMap<>();
                    public Invoker(File mainManifest) { this.mainManifest = mainManifest; }
                    public Invoker addFlavorAndBuildTypeManifests(File... files) { this.overlays = files; return this; }
                    public Invoker setPlaceHolderValues(Map<String, Object> map) { this.placeholders.putAll(map); return this; }
                    public Invoker setOverride(ManifestSystemProperty prop, String val) { this.overrides.put(prop.name(), val); return this; }
                    public Invoker withFeatures(Feature... features) { return this; }
                    public MergingReport merge() throws Exception {
                        boolean err = ${isErrorMode};
                        if (err) {
                            return new MergingReport(true, "");
                        }
                        String base = new String(Files.readAllBytes(mainManifest.toPath()), StandardCharsets.UTF_8);
                        StringBuilder ov = new StringBuilder();
                        for (File f : overlays) {
                            ov.append("<!-- overlay:").append(f.getName()).append(" -->");
                        }
                        String out = base.replace("</manifest>", ov.toString() + "<!-- min=" + overrides.get("MIN_SDK_VERSION") + ",target=" + overrides.get("TARGET_SDK_VERSION") + " --></manifest>");
                        return new MergingReport(false, out);
                    }
                }
                public static Invoker newMerger(File main, ILogger logger, MergeType type) {
                    return new Invoker(main);
                }
            }
            """.trimIndent()
        )

        val compiler = ToolProvider.getSystemJavaCompiler()
        val javaFiles = srcDir.walkTopDown().filter { it.isFile && it.extension == "java" }.map { it.absolutePath }.toList()
        val exit = compiler.run(null, null, null, *listOf("-d", clsDir.absolutePath).plus(javaFiles).toTypedArray())
        check(exit == 0) { "javac failed compiling fake manifest-merger jar with exit code $exit" }

        val jarFile = File(cacheRoot, "caches/modules-2/files-2.1/com.android.tools.build/manifest-merger/$version/hash1/manifest-merger-$version.jar")
        jarFile.parentFile.mkdirs()
        JarOutputStream(jarFile.outputStream().buffered()).use { jos ->
            clsDir.walkTopDown().filter { it.isFile }.forEach { cls ->
                val rel = cls.relativeTo(clsDir).invariantSeparatorsPath
                jos.putNextEntry(JarEntry(rel))
                jos.write(cls.readBytes())
                jos.closeEntry()
            }
        }
        return jarFile
    } finally {
        srcDir.deleteRecursively()
    }
}

@JestSuite
val androidConfigAndCodegenDepthSuite: JestSuiteNode = jestSuite("AndroidConfigAndCodegenDepthTest") {

    it("GenericUiAndroidPermissionGroupConfig expands all presets overlays and copies cleanly", timeoutMs = 60_000L) {
        val empty = GenericUiAndroidPermissionGroupConfig()
        expect(empty.resolvePermissions().isEmpty()).toBe(true)

        val full = GenericUiAndroidPermissionGroupConfig().apply {
            network()
            mediaPlayback()
            notifications()
            bluetooth(nearbyDevicesOnly = true)
            location(precise = true)
            camera()
            microphone()
            storageMedia(images = true, video = false, audio = true)
        }
        val perms = full.resolvePermissions().associateBy { it.name }
        expect("android.permission.INTERNET" in perms).toBe(true)
        expect("android.permission.ACCESS_NETWORK_STATE" in perms).toBe(true)
        expect("android.permission.ACCESS_WIFI_STATE" in perms).toBe(true)
        expect("android.permission.FOREGROUND_SERVICE" in perms).toBe(true)
        expect("android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" in perms).toBe(true)
        expect("android.permission.WAKE_LOCK" in perms).toBe(true)
        expect("android.permission.POST_NOTIFICATIONS" in perms).toBe(true)
        expect(perms["android.permission.BLUETOOTH"]?.maxSdkVersion).toBe(30)
        expect(perms["android.permission.BLUETOOTH_ADMIN"]?.maxSdkVersion).toBe(30)
        expect(perms["android.permission.BLUETOOTH_SCAN"]?.usesPermissionFlags).toEqual("neverForLocation")
        expect("android.permission.ACCESS_COARSE_LOCATION" in perms).toBe(true)
        expect("android.permission.ACCESS_FINE_LOCATION" in perms).toBe(true)
        expect("android.permission.CAMERA" in perms).toBe(true)
        expect("android.permission.RECORD_AUDIO" in perms).toBe(true)
        expect(perms["android.permission.READ_EXTERNAL_STORAGE"]?.maxSdkVersion).toBe(32)
        expect("android.permission.READ_MEDIA_IMAGES" in perms).toBe(true)
        expect("android.permission.READ_MEDIA_VIDEO" in perms).toBe(false)
        expect("android.permission.READ_MEDIA_AUDIO" in perms).toBe(true)

        val base = GenericUiAndroidPermissionGroupConfig().apply { network() }
        val overlay = GenericUiAndroidPermissionGroupConfig().apply {
            bluetooth(nearbyDevicesOnly = false)
            location(precise = false)
            camera()
            microphone()
            notifications()
            mediaPlayback()
            storageMedia(images = false, video = true, audio = false)
        }
        val merged = base.overlayWith(overlay)
        val mergedPerms = merged.resolvePermissions().associateBy { it.name }
        expect("android.permission.INTERNET" in mergedPerms).toBe(true)
        expect(mergedPerms["android.permission.BLUETOOTH_SCAN"]?.usesPermissionFlags).toBeNull()
        expect("android.permission.ACCESS_COARSE_LOCATION" in mergedPerms).toBe(true)
        expect("android.permission.ACCESS_FINE_LOCATION" in mergedPerms).toBe(false)
        expect("android.permission.READ_MEDIA_VIDEO" in mergedPerms).toBe(true)
        expect("android.permission.READ_MEDIA_IMAGES" in mergedPerms).toBe(false)

        val copy = merged.copySpec()
        copy.cameraEnabled = false
        expect(merged.cameraEnabled).toBe(true)
    }

    it("GenericUiAndroidVariantOverrideConfig overlays all scalar fields collections and nested specs", timeoutMs = 60_000L) {
        val base = GenericUiAndroidManifestConfig().apply {
            versionCode = 1
            versionName = "1.0"
            minSdk = 24
            compileSdk = 34
            targetSdk = 34
            permission("android.permission.INTERNET")
            usesFeature("android.hardware.camera", required = false)
            usesFeature(glEsVersion = 0x00030000, required = true)
            activity("PlayerFragment") { launchMode = "singleTop" }
            locales("en")
            applicationMetaData("k1", value = "v1")
            manifestAttribute("installLocation", "auto")
            applicationAttribute("allowClearUserData", "true")
            placeholder("host", "prod.example.com")
            mergeManifest("a.xml")
        }

        val variant = GenericUiAndroidVariantOverrideConfig("debug").apply {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            debuggable = true
            manifest {
                versionCode = 2
                versionName = "2.0"
                minSdk = 26
                compileSdk = 35
                targetSdk = 35
                screenOrientation = "portrait"
                configChanges = "orientation|screenSize"
                activityDefaults {
                    activityAttribute("android:supportsPictureInPicture", "true")
                }
                applicationClass = "com.example.DebugApp"
                theme = "@style/Theme.Debug"
                usesCleartextTraffic = true
                allowBackup = false
                fullBackupContent = "@xml/fb"
                dataExtractionRules = "@xml/der"
                largeHeap = true
                hardwareAccelerated = true
                supportsRtl = false
                icon = "@mipmap/ic_debug"
                roundIcon = "@mipmap/ic_debug_round"
                banner = "@drawable/tv_banner"
                logo = "@drawable/app_logo"
                appCategory = "video"
                localeConfig = "@xml/locales"
                enableOnBackInvokedCallback = true
                resizeableActivity = true
                extractNativeLibs = false
                requestLegacyExternalStorage = true
                allowNativeHeapPointerTagging = false
                isGame = true
                networkSecurityConfig = "@xml/nsc"
                permission("android.permission.INTERNET")
                permission("android.permission.POST_NOTIFICATIONS", maxSdkVersion = 34)
                permissionGroup {
                    network()
                    mediaPlayback()
                    notifications()
                    bluetooth(false)
                    location(true)
                    camera()
                    microphone()
                    storageMedia(true, true, false)
                }
                usesFeature("android.hardware.camera", required = true)
                usesFeature(glEsVersion = 0x00030000, required = false)
                foregroundService("com.example.MediaSvc", "mediaPlayback")
                networkSecurity { cleartextPermittedByDefault = true }
                activityDefaults { exported = false }
                mainActivity { launchMode = "singleTask" }
                activity("PlayerFragment") { activityAttribute("android:supportsPictureInPicture", "true") }
                activity("NewFragment") { exported = true }
                queries { packageName("com.other.app") }
                androidTv { required = true; banner = "@drawable/b" }
                androidAuto { capabilities("media"); mediaBrowserService = "com.example.AutoSvc" }
                shortcuts { shortcut("play", "Play", "action.PLAY") }
                locales("en", "fr")
                backupRules { include("file", "prefs.xml") }
                fileProvider { path("files", ".", name = "files") }
                widget("com.example.WidgetProvider") { minWidthDp = 180 }
                receiver("com.example.BootReceiver") { exported = false }
                provider("com.example.DataProvider") { authorities = "com.example.provider" }
                applicationMetaData("k1", value = "v1-override")
                manifestAttribute("installLocation", "preferExternal")
                applicationAttribute("allowClearUserData", "false")
                placeholder("host", "debug.example.com")
                mergeManifest("b.xml")
            }
        }

        val overlaid = variant.overlayFrom(base)
        expect(overlaid.versionCode).toBe(2)
        expect(overlaid.versionName).toEqual("2.0")
        expect(overlaid.minSdk).toBe(26)
        expect(overlaid.compileSdk).toBe(35)
        expect(overlaid.targetSdk).toBe(35)
        expect(overlaid.screenOrientation).toEqual("portrait")
        expect(overlaid.activityDefaults.rawAttributes["android:supportsPictureInPicture"]).toEqual("true")
        expect(overlaid.applicationClass).toEqual("com.example.DebugApp")
        expect(overlaid.usesCleartextTraffic).toBe(true)
        expect(overlaid.allowBackup).toBe(false)
        expect(overlaid.debuggable).toBe(true)
        expect(overlaid.isGame).toBe(true)
        expect(overlaid.activityOverrides["PlayerFragment"]?.launchMode).toEqual("singleTop")
        expect(overlaid.activityOverrides["PlayerFragment"]?.rawAttributes?.get("android:supportsPictureInPicture")).toEqual("true")
        expect(overlaid.activityOverrides["NewFragment"]?.exported).toBe(true)
        expect(overlaid.locales).toEqual(listOf("en", "fr"))
        expect(overlaid.placeholders["host"]).toEqual("debug.example.com")
        expect(overlaid.mergeManifestPaths).toEqual(listOf("a.xml", "b.xml"))
        expect(overlaid.widgets.size).toBe(1)
        expect(overlaid.receivers.size).toBe(1)
        expect(overlaid.providers.size).toBe(1)
        expect(overlaid.applicationMetaData.first { it.name == "k1" }.value).toEqual("v1-override")

        // Verify manifestConfig.debuggable takes precedence over variant.debuggable
        val overrideWithManifestDebug = GenericUiAndroidVariantOverrideConfig("staging").apply {
            debuggable = true
            manifest { debuggable = false }
        }
        expect(overrideWithManifestDebug.overlayFrom(base).debuggable).toBe(false)
    }

    it("GenericUiAndroidManifestModelSerializer round-trips full models merges services and rejects malformed JSON", timeoutMs = 60_000L) {
        expect(GenericUiAndroidManifestModelSerializer.fromJson("   ")).toEqual(GenericUiAndroidManifestModel())

        val cfg = GenericUiAndroidManifestConfig().apply {
            versionCode = 42
            versionName = "4.2.0"
            usesCleartextTraffic = false
            allowBackup = true
            largeHeap = true
            hardwareAccelerated = true
            enableOnBackInvokedCallback = true
            resizeableActivity = true
            extractNativeLibs = false
            requestLegacyExternalStorage = false
            allowNativeHeapPointerTagging = false
            isGame = false
            debuggable = true
            banner = "@drawable/banner"
            logo = "@drawable/logo"
            appCategory = "productivity"
            localeConfig = "@xml/locales_config"
            networkSecurityConfig = "@xml/network_security_config"
            permission("android.permission.CAMERA", maxSdkVersion = 34, usesPermissionFlags = "none")
            usesFeature("android.hardware.bluetooth", required = false, glEsVersion = 0x00020000)
            foregroundService("com.example.SyncService", "dataSync")
            networkSecurity {
                cleartextPermittedByDefault = false
                trustUserCertificates = true
                baseConfig {
                    cleartextPermitted = false
                    trustAnchors {
                        system(true)
                        certificates("@raw/root_ca")
                    }
                }
                domainConfig("api.example.com", includeSubdomains = true) {
                    cleartextPermitted = false
                    pinSet(expiration = "2027-01-01") {
                        pin(digest = "SHA-256", value = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
                    }
                    trustAnchors { certificates("@raw/api_ca") }
                }
                debugOverrides { user(true) }
            }
            activity("MediaActivity") {
                activityClass = "com.example.MediaHostActivity"
                launcher = false
                launchMode = "singleInstance"
                windowSoftInputMode = "adjustResize"
                configChanges = "orientation|screenSize"
                screenOrientation = "sensor"
                activityAttribute("android:supportsPictureInPicture", "true")
                resizeableActivity = true
                showWhenLocked = true
                turnScreenOn = true
                excludeFromRecents = true
                taskAffinity = ""
                theme = "@style/Theme.Media"
                exported = true
                noHistory = false
                documentLaunchMode = "intoExisting"
                maxRecents = 3
                hardwareAccelerated = true
                lockTaskMode = "if_whitelisted"
                property("propA", "valA")
                activityAttribute("customAttr", "123")
                metaData("metaA", value = "mVal", resource = "@xml/meta")
                intentFilter {
                    action("android.intent.action.VIEW")
                    category("android.intent.category.DEFAULT")
                    autoVerify = true
                    priority = 10
                    label = "Open Media"
                    data {
                        scheme = "https"
                        host = "example.com"
                        port = "443"
                        path = "/watch"
                        mimeType = "video/*"
                    }
                }
            }
            queries {
                packageName("com.example.helper")
                providerAuthority("com.example.helper.provider")
                intent {
                    action("android.intent.action.SEND")
                    data { mimeType = "text/plain" }
                }
            }
            androidTv { enabled = true; required = true; banner = "@drawable/tv" }
            androidAuto { enabled = true; mediaBrowserService = "com.example.Auto"; capabilities("media", "notification") }
            shortcuts {
                enabled = true
                inheritFromWebManifest = true
                shortcut("new_doc", "New Doc", longLabel = "Create New Document", icon = "@drawable/ic_new", urlOrAction = "action.NEW", targetFragment = "EditorFragment")
            }
            locales("en-US", "ja-JP")
            backupRules {
                include("sharedpref", "prefs.xml")
                deviceTransferExclude("database", "cache.db")
            }
            fileProvider {
                enabled = true
                providerClass = "androidx.core.content.FileProvider"
                authorities = "\${applicationId}.fileprovider"
                path("cache", "exports/", name = "cache")
            }
            widget("com.example.ClockWidget") {
                minWidthDp = 250
                minHeightDp = 110
                updatePeriodMillis = 1800000
                previewImage = "@drawable/widget_preview"
                initialLayout = "@layout/widget_clock"
                resizeMode = "horizontal|vertical"
                widgetCategory = "home_screen"
                descriptionRes = "@string/widget_desc"
            }
            receiver("com.example.BootReceiver") {
                exported = true
                enabled = true
                permission = "android.permission.RECEIVE_BOOT_COMPLETED"
                process = ":bg"
                metaData("rMeta", value = "ok")
                intentFilter { action("android.intent.action.BOOT_COMPLETED") }
            }
            provider("com.example.CustomProvider") {
                authorities = "com.example.auth"
                exported = false
                enabled = true
                grantUriPermissions = true
                initOrder = 50
                metaData("pMeta", resource = "@xml/paths")
            }
            applicationMetaData("quoteTest", value = "line1\n\"quoted\"\t\\slash\u0007")
        }

        val extService = GenericUiAndroidServiceSpec("com.example.SyncService").apply {
            permission = "android.permission.BIND_JOB_SERVICE"
            process = ":sync"
            stopWithTask = false
            isolatedProcess = false
            intentAction("com.example.SYNC")
        }
        val variant = GenericUiAndroidVariantOverrideConfig("prod").apply {
            applicationIdSuffix = ""
            versionNameSuffix = "-prod"
            manifest { debuggable = false }
        }
        val webShortcuts = listOf(GenericUiWebManifestShortcutSpec("Web Shortcut", "Web", "Desc", "/open"))

        val json = GenericUiAndroidManifestModelSerializer.toJson(
            manifestConfig = cfg,
            services = listOf(extService),
            variantOverrides = mapOf("prod" to variant),
            inheritedWebShortcuts = webShortcuts
        )
        val restored = GenericUiAndroidManifestModelSerializer.fromJson(json)
        expect(restored.versionCode).toBe(42)
        expect(restored.versionName).toEqual("4.2.0")
        expect(restored.services.size).toBe(1)
        expect(restored.services[0].foregroundServiceType).toEqual("dataSync")
        expect(restored.services[0].process).toEqual(":sync")
        expect(restored.services[0].stopWithTask).toBe(false)
        expect(restored.services[0].isolatedProcess).toBe(false)
        expect(restored.networkSecurity.domainConfigs[0].pinSet?.pins?.get(0)?.digest).toEqual("SHA-256")
        expect(restored.activityOverrides["MediaActivity"]?.maxRecents).toBe(3)
        expect(restored.widgets[0].widgetCategory).toEqual("home_screen")
        expect(restored.receivers[0].process).toEqual(":bg")
        expect(restored.providers[0].initOrder).toBe(50)
        expect(restored.variantOverrides["prod"]?.versionNameSuffix).toEqual("-prod")
        expect(restored.variantOverrides["prod"]?.manifest?.debuggable).toBe(false)
        expect(restored.inheritedWebShortcuts.size).toBe(1)
        expect(restored.applicationMetaData.first { it.name == "quoteTest" }.value).toEqual("line1\n\"quoted\"\t\\slash\u0007")
        // Re-serializing produces byte-for-byte identical deterministic JSON
        expect(GenericUiAndroidManifestModelSerializer.toJson(restored)).toEqual(json)

        // Malformed JSON inputs must fail fast with GradleException
        for (badJson in listOf(
            "{\"a\":1} trailing",
            "{",
            "{\"a\":",
            "{\"a\":[1 2]}",
            "{\"a\":\"unterminated}",
            "{\"a\":\"\\x\"}",
            "{\"a\":\"\\u12\"}",
            "{\"a\":tru}",
            "{\"a\":nul}",
            "{\"a\":@}"
        )) {
            var caught: GradleException? = null
            try {
                GenericUiAndroidManifestModelSerializer.fromJson(badJson)
            } catch (ex: GradleException) {
                caught = ex
            }
            expect(caught).toBeNotNull()
        }
    }

    it("GenericUiAndroidManifestMergerRunner resolves isolated merger JAR handles overlays errors and empty fallback", timeoutMs = 60_000L) {
        val tempRoot = Files.createTempDirectory("genericui-merger-runner-test").toFile()
        try {
            val baseManifest = File(tempRoot, "AndroidManifest.xml").apply {
                writeText("""<manifest package="com.example.app"><application android:label="${'$'}{appLabel}"/></manifest>""")
            }

            // 1. Empty overlays -> pure placeholder expansion without resolving merger JAR
            val noOverlayXml = GenericUiAndroidManifestMergerRunner.merge(
                baseManifestFile = baseManifest,
                overlayFiles = emptyList(),
                placeholders = mapOf("appLabel" to "Demo App")
            )
            expect(noOverlayXml.contains("android:label=\"Demo App\"")).toBe(true)

            // 2. Missing merger JAR -> fails fast with GradleException
            val emptyHome = File(tempRoot, "empty-gradle-home").apply { mkdirs() }
            val emptyProj = ProjectBuilder.builder().withProjectDir(tempRoot).withGradleUserHomeDir(emptyHome).build()
            var missingErr: GradleException? = null
            val overlayFile = File(tempRoot, "overlay.xml").apply { writeText("<manifest/>") }
            try {
                GenericUiAndroidManifestMergerRunner.merge(
                    baseManifestFile = baseManifest,
                    overlayFiles = listOf(overlayFile),
                    mergerVersion = "99.0.0",
                    project = emptyProj
                )
            } catch (ex: GradleException) {
                missingErr = ex
            }
            expect(missingErr).toBeNotNull()

            // 3. Synthetic manifest-merger JAR success path
            val okHome = File(tempRoot, "ok-gradle-home").apply { mkdirs() }
            compileFakeManifestMergerJar(okHome, "99.0.0", isErrorMode = false)
            val okProj = ProjectBuilder.builder().withProjectDir(tempRoot).withGradleUserHomeDir(okHome).build()
            val merged = GenericUiAndroidManifestMergerRunner.merge(
                baseManifestFile = baseManifest,
                overlayFiles = listOf(overlayFile),
                placeholders = mapOf("appLabel" to "Merged App"),
                mergerVersion = "99.0.0",
                minSdk = 24,
                targetSdk = 35,
                project = okProj,
                logger = okProj.logger
            )
            expect(merged.contains("overlay:overlay.xml")).toBe(true)
            expect(merged.contains("min=24,target=35")).toBe(true)
            expect(merged.contains("android:label=\"Merged App\"")).toBe(true)

            // 4. Synthetic manifest-merger JAR error path (isError == true -> GradleException with details)
            val errHome = File(tempRoot, "err-gradle-home").apply { mkdirs() }
            compileFakeManifestMergerJar(errHome, "99.0.0", isErrorMode = true)
            val errProj = ProjectBuilder.builder().withProjectDir(tempRoot).withGradleUserHomeDir(errHome).build()
            var mergeErr: GradleException? = null
            try {
                GenericUiAndroidManifestMergerRunner.merge(
                    baseManifestFile = baseManifest,
                    overlayFiles = listOf(overlayFile),
                    mergerVersion = "99.0.0",
                    project = errProj,
                    logger = errProj.logger
                )
            } catch (ex: GradleException) {
                mergeErr = ex
            }
            expect(mergeErr).toBeNotNull()
            expect(mergeErr!!.message.orEmpty().contains("Synthetic merge conflict")).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    it("GenericUiAndroidLauncherIconGenerator covers disabled mode raster sources custom bg night color monochrome and XML normalization", timeoutMs = 60_000L) {
        val tempRoot = Files.createTempDirectory("genericui-launcher-gen-test").toFile()
        try {
            val resDir = File(tempRoot, "res")
            val pngIconFile = File(tempRoot, "icon.png").apply {
                val img = BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB)
                val g = img.createGraphics()
                g.color = Color(30, 120, 220)
                g.fillRect(8, 8, 48, 48)
                g.dispose()
                ImageIO.write(img, "PNG", this)
            }

            // 1. Disabled launcher icon -> only base drawable/icon.png is produced
            GenericUiAndroidLauncherIconGenerator.generate(
                projDir = tempRoot,
                androidResDir = resDir,
                launcherConfig = GenericUiAndroidLauncherIconConfig().apply {
                    enabled = false
                    source = "icon.png"
                },
                fallbackSourceIconFile = null
            )
            expect(File(resDir, "drawable/icon.png").isFile).toBe(true)
            expect(File(resDir, "mipmap-anydpi-v26/ic_launcher.xml").exists()).toBe(false)

            // 2. Enabled with raster foreground + raster bg + night color + explicit raster monochrome + no roundIcon + no legacyPngs
            val bgPng = File(tempRoot, "bg.png").apply {
                val img = BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB)
                val g = img.createGraphics()
                g.color = Color(20, 20, 40)
                g.fillRect(0, 0, 64, 64)
                g.dispose()
                ImageIO.write(img, "PNG", this)
            }
            GenericUiAndroidLauncherIconGenerator.generate(
                projDir = tempRoot,
                androidResDir = resDir,
                launcherConfig = GenericUiAndroidLauncherIconConfig().apply {
                    enabled = true
                    source = "icon.png"
                    backgroundDrawable = bgPng.absolutePath
                    monochrome = true
                    monochromeSource = "icon.png"
                    roundIcon = false
                    legacyPngs = false
                },
                fallbackSourceIconFile = null
            )
            expect(File(resDir, "drawable/ic_launcher_background_layer.png").isFile).toBe(true)
            expect(File(resDir, "drawable/ic_launcher_monochrome.png").isFile).toBe(true)
            expect(File(resDir, "mipmap-anydpi-v26/ic_launcher.xml").isFile).toBe(true)
            expect(File(resDir, "mipmap-anydpi-v26/ic_launcher_round.xml").exists()).toBe(false)

            // 3. @color/ ref + night hex + derived monochrome from raster
            GenericUiAndroidLauncherIconGenerator.generate(
                projDir = tempRoot,
                androidResDir = resDir,
                launcherConfig = GenericUiAndroidLauncherIconConfig().apply {
                    enabled = true
                    source = "icon.png"
                    backgroundColor = "112233"
                    backgroundColorNight = "0A0B0C"
                    monochrome = true
                    roundIcon = true
                    legacyPngs = true
                },
                fallbackSourceIconFile = null
            )
            expect(File(resDir, "values/ic_launcher_background.xml").readText().contains("#112233")).toBe(true)
            expect(File(resDir, "values-night/ic_launcher_background.xml").readText().contains("#0A0B0C")).toBe(true)
            expect(File(resDir, "mipmap-xxxhdpi/ic_launcher_round.png").isFile).toBe(true)

            // 4. normalizeVectorXmlToMonochrome branches: explicit vs derived, fill+stroke, stroke-only, fill-only, aapt:attr, non-vector
            val complexVec = """
                <vector xmlns:android="http://schemas.android.com/apk/res/android"
                        xmlns:aapt="http://schemas.android.com/aapt"
                        android:viewportWidth="108"
                        android:viewportHeight="108">
                    <path android:pathData="M0,0 L10,10" android:fillColor="#FF0000" android:strokeColor="#00FF00" android:fillAlpha="0.5"/>
                    <path android:pathData="M1,1 L9,9" android:fillColor="none" android:strokeColor="#0000FF"/>
                    <path android:pathData="M2,2 L8,8" android:fillColor="#123456">
                        <aapt:attr name="android:fillColor"><gradient/></aapt:attr>
                    </path>
                </vector>
            """.trimIndent()
            val derived = GenericUiAndroidLauncherIconGenerator.normalizeVectorXmlToMonochrome(complexVec, fromExplicitSource = false, insetPercent = 16)
            expect(derived.contains("aapt:attr")).toBe(false)
            expect(derived.contains("#00000000")).toBe(true)
            expect(derived.contains("#FFFFFFFF")).toBe(true)
            expect(derived.contains("<group")).toBe(true)

            val explicitMono = GenericUiAndroidLauncherIconGenerator.normalizeVectorXmlToMonochrome(complexVec, fromExplicitSource = true, insetPercent = 16)
            expect(explicitMono.contains("<group")).toBe(false)
            expect(GenericUiAndroidLauncherIconGenerator.normalizeVectorXmlToMonochrome("<notVector/>", false, 10)).toEqual("<notVector/>")

            // 5. Missing configured source throws GradleException
            var missingErr: GradleException? = null
            try {
                GenericUiAndroidLauncherIconGenerator.generate(
                    projDir = tempRoot,
                    androidResDir = resDir,
                    launcherConfig = GenericUiAndroidLauncherIconConfig().apply { source = "does-not-exist.svg" },
                    fallbackSourceIconFile = null
                )
            } catch (ex: GradleException) {
                missingErr = ex
            }
            expect(missingErr).toBeNotNull()
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    it("GenericUiAndroidToolchain builds compile and link commands for full NDK and zero-NDK Konan sysroots", timeoutMs = 60_000L) {
        val tempRoot = Files.createTempDirectory("genericui-toolchain-test").toFile()
        try {
            val sysroot = File(tempRoot, "sysroot").apply {
                File(this, "usr/include/c++/v1").mkdirs()
                File(this, "usr/include/aarch64-linux-android").mkdirs()
                File(this, "usr/lib/aarch64-linux-android/24").mkdirs()
                File(this, "usr/lib/aarch64-linux-android/29").mkdirs()
                File(this, "usr/lib/aarch64-linux-android/24/crtbegin_so.o").writeText("crtbegin")
                File(this, "usr/lib/aarch64-linux-android/24/crtend_so.o").writeText("crtend")
                File(this, "usr/lib/aarch64-linux-android/24/libcompiler_rt-extras.a").writeText("extras")
                File(this, "usr/lib/arm-linux-androideabi").mkdirs()
                File(this, "usr/lib/arm-linux-androideabi/libandroid_support.a").writeText("support")
                File(this, "usr/lib/arm-linux-androideabi/libunwind.a").writeText("unwind")
            }
            val konanSysroot = File(tempRoot, "konan-sysroot").apply {
                File(this, "android-21/arch-arm/usr/lib").mkdirs()
                File(this, "android-21/arch-arm/usr/lib/crtbegin_so.o").writeText("crtb")
                File(this, "android-21/arch-arm/usr/lib/crtend_so.o").writeText("crte")
                File(this, "android-30").mkdirs()
            }
            val konanToolchain = File(tempRoot, "konan-toolchain").apply {
                File(this, "lib/clang/17/lib/linux").mkdirs()
                File(this, "lib/clang/17/lib/linux/libclang_rt.builtins-aarch64-android.a").writeText("builtins")
            }
            val jniHeaders = File(tempRoot, "jni-headers").apply {
                File(this, "linux").mkdirs()
            }

            val konanTc = GenericUiAndroidToolchain(
                isFullNdk = false,
                clang = File(tempRoot, "clang"),
                clangPlusPlus = File(tempRoot, "clang++"),
                lld = File(tempRoot, "ld.lld"),
                archiver = File(tempRoot, "llvm-ar"),
                sysrootDir = sysroot,
                konanSysrootRoot = konanSysroot,
                konanAndroidToolchainRoot = konanToolchain,
                fallbackJniHeadersDir = jniHeaders
            )

            expect(konanTc.resolveAvailableApiLevel(26)).toBe(24)
            expect(konanTc.resolveAvailableApiLevel(19)).toBe(21)
            expect(konanTc.targetTriple("arm64-v8a", 24)).toEqual("aarch64-linux-android24")
            expect(konanTc.targetTriple("armeabi-v7a", 19)).toEqual("armv7a-linux-androideabi21")
            expect(konanTc.targetTriple("x86_64", 24)).toEqual("x86_64-linux-android24")
            expect(konanTc.targetTriple("x86", 24)).toEqual("i686-linux-android24")
            expect(konanTc.archTripleDirName("armeabi-v7a")).toEqual("arm-linux-androideabi")
            expect(konanTc.archTripleDirName("x86_64")).toEqual("x86_64-linux-android")
            expect(konanTc.archTripleDirName("x86")).toEqual("i686-linux-android")

            var badAbiErr: IllegalArgumentException? = null
            try {
                konanTc.targetTriple("mips64", 24)
            } catch (ex: IllegalArgumentException) {
                badAbiErr = ex
            }
            expect(badAbiErr).toBeNotNull()

            val cppArgs = konanTc.buildCompileArgs("arm64-v8a", 24, isCpp = true)
            expect("-isystem" in cppArgs).toBe(true)
            expect(cppArgs.any { it.endsWith("v1") }).toBe(true)
            expect(cppArgs.contains("-D__ANDROID_API__=24")).toBe(true)
            expect(cppArgs.contains("-fPIC")).toBe(true)

            val linkArm64 = konanTc.buildLinkCommand(
                abi = "arm64-v8a",
                minApiLevel = 24,
                soName = "libdemo.so",
                pageSize16Kb = true,
                hasCpp = true,
                objectFiles = listOf(File(tempRoot, "a.o")),
                userLinkerFlags = listOf("-Wl,--gc-sections"),
                userLinkLibraries = listOf("log"),
                outputSo = File(tempRoot, "libdemo.so")
            )
            expect("-nostdlib" in linkArm64).toBe(true)
            expect("-lc++_static" in linkArm64).toBe(true)
            expect("-lcompiler_rt-extras" in linkArm64).toBe(true)
            expect("-Wl,-z,max-page-size=16384" in linkArm64).toBe(true)
            expect(linkArm64.any { it.endsWith("libclang_rt.builtins-aarch64-android.a") }).toBe(true)

            val linkArm32 = konanTc.buildLinkCommand(
                abi = "armeabi-v7a",
                minApiLevel = 21,
                soName = "libdemo32.so",
                pageSize16Kb = false,
                hasCpp = true,
                objectFiles = listOf(File(tempRoot, "b.o")),
                userLinkerFlags = emptyList(),
                userLinkLibraries = emptyList(),
                outputSo = File(tempRoot, "libdemo32.so")
            )
            expect("-landroid_support" in linkArm32).toBe(true)
            expect("-lunwind" in linkArm32).toBe(true)

            val fullNdkTc = konanTc.copy(isFullNdk = true)
            val linkNdk = fullNdkTc.buildLinkCommand(
                abi = "x86_64",
                minApiLevel = 24,
                soName = "libndk.so",
                pageSize16Kb = true,
                hasCpp = false,
                objectFiles = listOf(File(tempRoot, "c.o")),
                userLinkerFlags = listOf("-Wl,-O1"),
                userLinkLibraries = listOf("android"),
                outputSo = File(tempRoot, "libndk.so")
            )
            expect("-nostdlib" in linkNdk).toBe(false)
            expect("-Wl,-soname,libndk.so" in linkNdk).toBe(true)
            expect("-landroid" in linkNdk).toBe(true)
            expect("-Wl,-z,common-page-size=16384" in linkNdk).toBe(true)
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
