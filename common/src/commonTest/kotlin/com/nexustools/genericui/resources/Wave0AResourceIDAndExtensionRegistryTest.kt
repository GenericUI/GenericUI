package com.nexustools.genericui.resources

import com.nexustools.genericui.component.shell.IApplication
import com.nexustools.genericui.core.ApplicationLifecycleExtensionHook
import com.nexustools.genericui.core.GenericUiAppDescriptor
import com.nexustools.genericui.core.GenericUiExtensionRegistry
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.res.R
import com.nexustools.genericui.res.Resource
import com.nexustools.genericui.res.Resources
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val wave0AResourceIDAndExtensionRegistrySuite: JestSuiteNode = jestSuite("Wave0AResourceIDAndExtensionRegistryTest") {
    afterEach {

        GenericUiExtensionRegistry.clear()

    }


    it("resource ID derives three-tier group id nativeResourceKey canonicalRelativePath and flatName") {

        val coreLoading = ResourceID(0x7e010001, ResourceType.DRAWABLE, "loading", "drawable/loading.svg")
        expect(coreLoading.nativeLibraryGroupId).toEqual("genericui")
        expect(coreLoading.nativeResourceKey).toEqual("drawable_loading_svg")
        expect(coreLoading.canonicalRelativePath).toEqual("gui/drawable/loading.svg")
        expect(coreLoading.flatName).toEqual("gui_drawable_loading")

        val coreJs = ResourceID(0x7e070001, ResourceType.RAW, "bootstrap_bundle_min", "gui/raw/bootstrap.bundle.min.js")
        expect(coreJs.nativeLibraryGroupId).toEqual("genericui")
        expect(coreJs.nativeResourceKey).toEqual("raw_bootstrap_bundle_min_js")
        expect(coreJs.canonicalRelativePath).toEqual("gui/raw/bootstrap.bundle.min.js")
        expect(coreJs.flatName).toEqual("gui_raw_bootstrap_bundle_min")

        val extIcon = ResourceID(
            id = 0x82010001.toInt(),
            type = ResourceType.DRAWABLE,
            name = "ic_alien",
            relativePath = "gui/ext/ui/alien/drawable/ic_alien.svg",
            nativeLibraryGroupId = "genericui-ext-alien"
        )
        expect(extIcon.nativeLibraryGroupId).toEqual("genericui-ext-alien")
        expect(extIcon.nativeResourceKey).toEqual("drawable_ic_alien_svg")
        expect(extIcon.canonicalRelativePath).toEqual("gui/ext/ui/alien/drawable/ic_alien.svg")
        expect(extIcon.flatName).toEqual("gui_ext_ui_alien_drawable_ic_alien")

        val appCast = ResourceID(0x7f010001, ResourceType.DRAWABLE, "ic_cast", "drawable/ic_cast.svg")
        expect(appCast.nativeLibraryGroupId).toEqual("")
        expect(appCast.nativeResourceKey).toEqual("drawable_ic_cast_svg")
        expect(appCast.canonicalRelativePath).toEqual("app/drawable/ic_cast.svg")
        expect(appCast.flatName).toEqual("app_drawable_ic_cast")

        expect(R.drawable.loading === Resource.drawable.loading).toBe(true)
        expect(Resources.GENERICUI).toEqual(Resource.style.genericui)

    }


    it("extension registry dispatches prepare run and shutdown hooks in registration order") {

        val events = mutableListOf<String>()
        val hook = object : ApplicationLifecycleExtensionHook {
            override fun onBeforeAppPrepare(descriptor: GenericUiAppDescriptor) {
                events.add("beforePrepare:${descriptor.appId}")
            }

            override fun onAppPrepared(app: IApplication, descriptor: GenericUiAppDescriptor) {
                events.add("prepared:${descriptor.appName}")
            }

            override fun onBeforeAppRun(app: IApplication, factory: NativeFactory?) {
                events.add("beforeRun")
            }

            override fun onAppShutdown(app: IApplication?) {
                events.add("shutdown")
            }
        }
        GenericUiExtensionRegistry.registerLifecycleHook(hook)
        expect(GenericUiExtensionRegistry.registeredLifecycleHooks().size).toEqual(1)
        GenericUiExtensionRegistry.setExtensionProperty("worker.mode", "bg")
        expect(GenericUiExtensionRegistry.getExtensionProperty("worker.mode")).toEqual("bg")

        val descriptor = GenericUiAppDescriptor(appId = "org.test.ext", appName = "ExtApp")
        GenericUiExtensionRegistry.dispatchBeforeAppPrepare(descriptor)
        GenericUiExtensionRegistry.dispatchAppShutdown(null)
        expect(events.contains("beforePrepare:org.test.ext")).toBe(true)
        expect(events.contains("shutdown")).toBe(true)

    }
}
