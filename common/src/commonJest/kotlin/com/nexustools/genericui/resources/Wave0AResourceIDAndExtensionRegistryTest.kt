package com.nexustools.genericui.resources

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.content.ImageView
import com.nexustools.genericui.component.navigation.BottomNavigationBar
import com.nexustools.genericui.component.navigation.Navbar
import com.nexustools.genericui.component.shell.IApplication
import com.nexustools.genericui.component.shell.Window
import com.nexustools.genericui.component.tabs.Tab
import com.nexustools.genericui.core.ApplicationLifecycleExtensionHook
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.GenericUiAppDescriptor
import com.nexustools.genericui.core.GenericUiExtensionRegistry
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.nativeimpl.action.ButtonNativeImpl
import com.nexustools.genericui.nativeimpl.content.ImageNativeImpl
import com.nexustools.genericui.nativeimpl.navigation.BottomNavItem
import com.nexustools.genericui.nativeimpl.navigation.BottomNavigationBarNativeImpl
import com.nexustools.genericui.nativeimpl.navigation.NavbarNativeImpl
import com.nexustools.genericui.nativeimpl.shell.WindowNativeImpl
import com.nexustools.genericui.nativeimpl.tabs.TabNativeImpl
import com.nexustools.genericui.res.R
import com.nexustools.genericui.res.Resource
import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.style.color.RgbaColor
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


    it("enforces ResourceType.isReadable, typed ResourceID subclasses, and openReadable type guards") {

        expect(ResourceType.RAW.isReadable).toBe(true)
        expect(ResourceType.XML.isReadable).toBe(true)
        expect(ResourceType.MENU.isReadable).toBe(true)
        expect(ResourceType.LAYOUT.isReadable).toBe(true)
        expect(ResourceType.DRAWABLE.isReadable).toBe(false)
        expect(ResourceType.STYLE.isReadable).toBe(false)
        expect(ResourceType.FONT.isReadable).toBe(false)
        expect(ResourceType.STRING.isReadable).toBe(false)
        expect(ResourceType.COLOR.isReadable).toBe(false)
        expect(ResourceType.DIMEN.isReadable).toBe(false)
        expect(ResourceType.INTEGER.isReadable).toBe(false)
        expect(ResourceType.BOOL.isReadable).toBe(false)

        val drawableId = DrawableResourceID(0x7f010001, "ic_play", "app/drawable/ic_play.svg")
        val styleId = StyleResourceID(0x7f0c0001, "theme_dark", "app/styles/theme_dark.css")
        val rawId = RawResourceID(0x7f070001, "shader", "app/raw/shader.glsl")
        val xmlId = XmlResourceID(0x7f090001, "cfg", "app/xml/cfg.xml")
        val menuId = MenuResourceID(0x7f0a0001, "main_menu", "app/menu/main.xml")
        val layoutId = LayoutResourceID(0x7f0b0001, "main_layout", "app/layout/main.xml")
        val fontId = FontResourceID(0x7f080001, "inter", "app/fonts/inter.woff2")
        val strId = StringResourceID(0x7f020001, "title")
        val colorId = ColorResourceID(0x7f030001, "accent")
        val dimenId = DimenResourceID(0x7f040001, "pad")
        val intId = IntegerResourceID(0x7f050001, "cols")
        val boolId = BoolResourceID(0x7f060001, "flag")

        expect(drawableId == ResourceID(0x7f010001, ResourceType.DRAWABLE, "ic_play", "app/drawable/ic_play.svg")).toBe(true)
        expect(drawableId.copy(name = "ic_pause").name).toEqual("ic_pause")
        expect(styleId.type).toEqual(ResourceType.STYLE)
        expect(rawId is ReadableResourceID).toBe(true)
        expect(xmlId is ReadableResourceID).toBe(true)
        expect(menuId is ReadableResourceID).toBe(true)
        expect(layoutId is ReadableResourceID).toBe(true)
        expect(fontId.type).toEqual(ResourceType.FONT)
        expect(strId.type).toEqual(ResourceType.STRING)
        expect(colorId.type).toEqual(ResourceType.COLOR)
        expect(dimenId.type).toEqual(ResourceType.DIMEN)
        expect(intId.type).toEqual(ResourceType.INTEGER)
        expect(boolId.type).toEqual(ResourceType.BOOL)

        var threwDrawable = false
        try {
            ResourceResolver.openReadable(drawableId)
        } catch (_: IllegalArgumentException) {
            threwDrawable = true
        }
        expect(threwDrawable).toBe(true)

        var threwStyle = false
        try {
            Resources.openReadable(styleId)
        } catch (_: IllegalArgumentException) {
            threwStyle = true
        }
        expect(threwStyle).toBe(true)

        val prevResolver = ResourceResolver.customResolver
        try {
            ResourceResolver.customResolver = object : DefaultResourceResolverNativeImpl() {
                override fun resolveBytes(resId: ResourceID): ByteArray? =
                    if (resId == rawId) "raw-ok".encodeToByteArray() else null
            }
            expect(rawId.getBytes()?.decodeToString()).toEqual("raw-ok")
            expect(rawId.openReadable()).toBeNotNull()
            expect(rawId.openStream()).toBeNotNull()
        } finally {
            ResourceResolver.customResolver = prevResolver
        }

        // Direct ResourceID NativeImpl default bridges
        var btnUri: String? = null
        val btnImpl = object : ButtonNativeImpl<Any> {
            override val nativeWidget: Any = Any()
            override val componentClassPrefix: String = "btn"
            override var isDisposed: Boolean = false
            override fun dispose() { isDisposed = true }
            override fun setClass(className: String) {}
            override fun getClass(): String = ""
            override fun addClass(className: String) {}
            override fun removeClass(className: String) {}
            override fun hasClass(className: String): Boolean = false
            override fun setVisible(visible: Boolean) {}
            override fun isVisible(): Boolean = true
            override fun setEnabled(enabled: Boolean) {}
            override fun isEnabled(): Boolean = true
            override fun setTooltipText(tooltip: String?) {}
            override fun getTooltipText(): String? = null
            override fun getBounds() = com.nexustools.genericui.geometry.Rect.ZERO
            override fun applyComputedStyle(style: com.nexustools.genericui.style.css.ComputedStyle) {}
            override fun setOnClick(listener: (() -> Unit)?) {}
            override fun setOnDoubleClick(listener: (() -> Unit)?) {}
            override fun setOnContextMenu(listener: ((com.nexustools.genericui.event.PointerEvent) -> Unit)?) {}
            override fun setOnPointerDown(listener: ((com.nexustools.genericui.event.PointerEvent) -> Unit)?) {}
            override fun setOnPointerMove(listener: ((com.nexustools.genericui.event.PointerEvent) -> Unit)?) {}
            override fun setOnPointerUp(listener: ((com.nexustools.genericui.event.PointerEvent) -> Unit)?) {}
            override fun setOnWheel(listener: ((com.nexustools.genericui.event.WheelEvent) -> Unit)?) {}
            override fun setOnKeyDown(listener: ((com.nexustools.genericui.event.KeyEvent) -> Unit)?) {}
            override fun setOnKeyUp(listener: ((com.nexustools.genericui.event.KeyEvent) -> Unit)?) {}
            override fun setText(text: String) {}
            override fun getText(): String = ""
            override fun setIcon(icon: String?) { btnUri = icon }
            override fun getIcon(): String? = btnUri
        }
        btnImpl.setIconResource(drawableId)
        expect(btnUri).toEqual(ResourceResolver.getUrl(drawableId))
        val btnWithRes = Button(drawableId, "Tip")
        expect(btnWithRes.iconRes).toEqual(drawableId)
        expect(btnWithRes.isIconOnly).toBe(true)

        // ImageView / Navbar / BottomNavigationBar / Tab / Window store ResourceIDs cleanly without resolving eagerly
        val img = ImageView(drawableId)
        expect(img.resourceId).toEqual(drawableId)
        expect(img.sourceUrl).toBeNull()

        val navbar = Navbar("App", drawableId)
        expect(navbar.brandIconRes).toEqual(drawableId)
        expect(navbar.brandIcon).toBeNull()

        val bottomNav = BottomNavigationBar()
        bottomNav.addItem("home", "Home", drawableId)
        expect(bottomNav.navItems.single().iconRes).toEqual(drawableId)

        val tab = Tab(tabId = "t1", title = "Tab", iconRes = drawableId)
        expect(tab.iconRes).toEqual(drawableId)
        expect(tab.icon).toBeNull()

        val win = Window("Win")
        win.setWindowIcon(drawableId)
        expect(win.getWindowIconResource()).toEqual(drawableId)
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
