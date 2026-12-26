package com.nexustools.genericui.plugin

import com.nexustools.knode.gradle.KNodeDynamicSharedLinker
import com.nexustools.knode.gradle.KNodeKlibManifestInfo
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import java.io.File
import java.nio.file.Files

@JestSuite
val nodeBridgeCatalogAndLinkerSuite: JestSuiteNode = jestSuite("NodeBridgeCatalogAndLinkerTest") {
    it("classifies node bridge-core and disambiguates sub-extension shared library stems", timeoutMs = 30_000L) {
        expect(
            GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                "com.nexustools.genericui.nodejs:bridge-core",
                "mingw_x64",
                "windows"
            )
        ).toBe("genericui-nodebridge-core")
        expect(
            GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                "com.nexustools.genericui.nodejs:bridge-core-cinterop-napi",
                "macos_arm64",
                "macos"
            )
        ).toBe("genericui-nodebridge-core")

        // Verify tier ordering: genericui-ext-sub (47) < genericui-nodebridge-core (48) < knode-jest (50)
        val extPlan = GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
            KNodeKlibManifestInfo(File("ext"), "com.nexustools.genericui.extensions.media.media:overlay", "overlay"),
            "linux_x64"
        )
        val bridgeCorePlan = GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
            KNodeKlibManifestInfo(File("bridge"), "com.nexustools.genericui.nodejs:bridge-core", "bridge-core"),
            "linux_x64"
        )
        val jestPlan = GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
            KNodeKlibManifestInfo(File("jest"), "com.nexustools.knode.jest:core", "core"),
            "linux_x64"
        )
        expect(extPlan?.stem).toBe("genericui-ext-media-overlay")
        expect(bridgeCorePlan?.stem).toBe("genericui-nodebridge-core")
        expect(jestPlan?.stem).toBe("knode-jest")
        expect(extPlan!!.tierOrder < bridgeCorePlan!!.tierOrder).toBe(true)
        expect(bridgeCorePlan.tierOrder < jestPlan!!.tierOrder).toBe(true)

        // Sub-extension disambiguation
        expect(
            GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                "com.nexustools.genericui.extensions.ui:overlay",
                "linux_x64",
                "gtk"
            )
        ).toBe("genericui-ext-overlay")
        expect(
            GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                "com.nexustools.genericui.extensions.media.media:overlay",
                "linux_x64",
                "gtk"
            )
        ).toBe("genericui-ext-media-overlay")

        for (cap in listOf("webrtc", "location", "bluetooth", "usb", "webauthn")) {
            expect(
                GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
                    "com.nexustools.genericui.extensions.ui.webview:$cap",
                    "macos_arm64",
                    "macos"
                )
            ).toBe("genericui-ext-webview-$cap")
        }
    }

    it("resolveBackendVariant detects curses before macOS and Windows", timeoutMs = 30_000L) {
        val ext = GenericUiExtension()
        expect(
            GenericUiBuildNativeSharedLibsTask.resolveBackendVariant(
                linkTaskName = "linkCursesDebugSharedLibraryMacosArm64",
                binaryName = "cursesDebugShared",
                kindName = "DYNAMIC",
                targetName = "macos_arm64",
                extension = ext
            )
        ).toBe("curses")
        expect(
            GenericUiBuildNativeSharedLibsTask.resolveBackendVariant(
                linkTaskName = "linkCursesReleaseExecutableMingwX64",
                binaryName = "curses",
                kindName = "EXECUTABLE",
                targetName = "mingw_x64",
                extension = ext
            )
        ).toBe("curses")

        val cursesOnlyExt = GenericUiExtension().apply {
            backends { curses(true) }
        }
        expect(
            GenericUiBuildNativeSharedLibsTask.resolveBackendVariant(
                linkTaskName = "linkDebugSharedLibraryMingwX64",
                binaryName = "debugShared",
                kindName = "DYNAMIC",
                targetName = "mingw_x64",
                extension = cursesOnlyExt
            )
        ).toBe("curses")

        val winExt = GenericUiExtension()
        expect(
            GenericUiBuildNativeSharedLibsTask.resolveBackendVariant(
                linkTaskName = "linkDebugSharedLibraryMingwX64",
                binaryName = "debugShared",
                kindName = "DYNAMIC",
                targetName = "mingw_x64",
                extension = winExt
            )
        ).toBe("windows")
    }

    it("KNodeDynamicSharedLinker emits -install_name @rpath for macOS dynamic libraries alongside @loader_path", timeoutMs = 30_000L) {
        val tempDir = Files.createTempDirectory("knode-dyn-install-name").toFile()
        try {
            val manifest = File(tempDir, "cached-libraries.txt").apply { writeText("") }
            val konanHome = File(tempDir, "konanHome").apply { mkdirs() }
            val linker = KNodeDynamicSharedLinker()
            val args = linker.buildDynamicLinkArgs(
                baseArgs = listOf("-produce", "dynamic"),
                externalArgs = emptyList(),
                targetName = "macos_arm64",
                isOptimized = false,
                konanHomeDir = konanHome,
                manifestFile = manifest,
                overrideOutputFile = File(tempDir, "libgenericui-nodebridge-macos.dylib"),
                installName = "@rpath/libgenericui-nodebridge-macos.dylib"
            )
            val joined = args.joinToString("\n")
            expect(joined.contains("-install_name @rpath/libgenericui-nodebridge-macos.dylib")).toBe(true)
            expect(joined.contains("-rpath @loader_path")).toBe(true)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
