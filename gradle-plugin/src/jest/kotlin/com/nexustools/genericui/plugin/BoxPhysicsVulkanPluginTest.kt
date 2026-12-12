package com.nexustools.genericui.plugin

import com.nexustools.genericui.plugin.spi.Box2dExtensionContributor
import com.nexustools.genericui.plugin.spi.Box3dExtensionContributor
import com.nexustools.genericui.plugin.spi.ExtensionBuildContext
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import java.io.File

@JestSuite
val boxPhysicsVulkanPluginSuite: JestSuiteNode = jestSuite("BoxPhysicsVulkanPluginTest") {

    it("Box2d and Box3d extension specs default enableVulkan to true and export option keys", timeoutMs = 30_000L) {
        val box2dSpec = GenericUiBox2dExtensionSpec()
        expect(box2dSpec.enabled).toBe(true)
        expect(box2dSpec.enableVulkan).toBe(true)
        expect(box2dSpec.preferGpuProcess).toBe(false)
        expect(GenericUiBox2dExtensionSpec.OPTION_ENABLE_VULKAN).toEqual("box2d.enableVulkan")
        expect(GenericUiBox2dExtensionSpec.OPTION_PREFER_GPU_PROCESS).toEqual("box2d.preferGpuProcess")

        val box2dOpts = box2dSpec.toOptionsMap()
        expect(box2dOpts["box2d.enableVulkan"]).toEqual("true")
        expect(box2dOpts["box2d.preferGpuProcess"]).toEqual("false")

        val box3dSpec = GenericUiBox3dExtensionSpec()
        expect(box3dSpec.enabled).toBe(true)
        expect(box3dSpec.enableVulkan).toBe(true)
        expect(box3dSpec.preferGpuProcess).toBe(false)
        expect(GenericUiBox3dExtensionSpec.OPTION_ENABLE_VULKAN).toEqual("box3d.enableVulkan")
        expect(GenericUiBox3dExtensionSpec.OPTION_PREFER_GPU_PROCESS).toEqual("box3d.preferGpuProcess")

        val box3dOpts = box3dSpec.toOptionsMap()
        expect(box3dOpts["box3d.enableVulkan"]).toEqual("true")
        expect(box3dOpts["box3d.preferGpuProcess"]).toEqual("false")
    }

    it("Box2dExtensionContributor and Box3dExtensionContributor emit GenericUiExtensionRegistry properties", timeoutMs = 30_000L) {
        val rootDir = File(".")
        val emptyContext = ExtensionBuildContext(
            projectRootDir = rootDir,
            projectName = "physics-demo",
            appId = "com.example.physics",
            appName = "PhysicsDemo",
            appVersion = "1.0.0",
            baseName = "physics",
            generatedPackageName = "com.example.physics.generated",
            enabledExtensionModulePaths = emptySet()
        )
        expect(
            Box2dExtensionContributor.providerInstallerCalls(GenericUiVariantScope.WINDOWS, emptyContext).isEmpty()
        ).toBe(true)
        expect(
            Box3dExtensionContributor.providerInstallerCalls(GenericUiVariantScope.WINDOWS, emptyContext).isEmpty()
        ).toBe(true)

        val defaultEnabledContext = emptyContext.copy(
            enabledExtensionModulePaths = setOf(
                Box2dExtensionContributor.BOX2D_MODULE_PATH,
                Box3dExtensionContributor.BOX3D_MODULE_PATH
            )
        )
        val defaultBox2dCalls = Box2dExtensionContributor.providerInstallerCalls(
            GenericUiVariantScope.SWING,
            defaultEnabledContext
        )
        expect(defaultBox2dCalls).toEqual(
            listOf(
                "com.nexustools.genericui.core.GenericUiExtensionRegistry.setExtensionProperty(\"box2d.enableVulkan\", true)",
                "com.nexustools.genericui.core.GenericUiExtensionRegistry.setExtensionProperty(\"box2d.preferGpuProcess\", false)"
            )
        )

        val defaultBox3dCalls = Box3dExtensionContributor.providerInstallerCalls(
            GenericUiVariantScope.WINDOWS,
            defaultEnabledContext
        )
        expect(defaultBox3dCalls).toEqual(
            listOf(
                "com.nexustools.genericui.core.GenericUiExtensionRegistry.setExtensionProperty(\"box3d.enableVulkan\", true)",
                "com.nexustools.genericui.core.GenericUiExtensionRegistry.setExtensionProperty(\"box3d.preferGpuProcess\", false)"
            )
        )

        val overriddenBox2d = GenericUiBox2dExtensionSpec().apply {
            enableVulkan = false
            preferGpuProcess = true
        }
        val overriddenBox3d = GenericUiBox3dExtensionSpec().apply {
            enableVulkan = false
            preferGpuProcess = true
        }
        val customContext = defaultEnabledContext.copy(
            extensionOptions = overriddenBox2d.toOptionsMap() + overriddenBox3d.toOptionsMap()
        )
        val customBox2dCalls = Box2dExtensionContributor.providerInstallerCalls(GenericUiVariantScope.MACOS, customContext)
        expect(customBox2dCalls).toEqual(
            listOf(
                "com.nexustools.genericui.core.GenericUiExtensionRegistry.setExtensionProperty(\"box2d.enableVulkan\", false)",
                "com.nexustools.genericui.core.GenericUiExtensionRegistry.setExtensionProperty(\"box2d.preferGpuProcess\", true)"
            )
        )
        val customBox3dCalls = Box3dExtensionContributor.providerInstallerCalls(GenericUiVariantScope.LINUX_COMMON, customContext)
        expect(customBox3dCalls).toEqual(
            listOf(
                "com.nexustools.genericui.core.GenericUiExtensionRegistry.setExtensionProperty(\"box3d.enableVulkan\", false)",
                "com.nexustools.genericui.core.GenericUiExtensionRegistry.setExtensionProperty(\"box3d.preferGpuProcess\", true)"
            )
        )
    }
}
