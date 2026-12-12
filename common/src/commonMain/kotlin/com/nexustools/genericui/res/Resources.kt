package com.nexustools.genericui.res

import com.nexustools.genericui.image.ImageBuffer
import com.nexustools.genericui.image.ImageDecodeOptions
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolver
import com.nexustools.genericui.resources.ResourceTable
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.css.StyleSheetRegistry
import com.nexustools.knode.buffer.KNodeBuffer
import com.nexustools.knode.io.KNodeReadable

/**
 * Global Android-like resource manager (`Resources`) providing unified access to compiled
 * `R` / `RC` / `Resource` resources across all GenericUI backends (`windows`, `macos`, `gtk`, `kde`,
 * `swing`, `android`, `ios`, `web`).
 */
object Resources {
    val activeTable: ResourceTable = ResourceTable()

    val GENERICUI: ResourceID
        get() = Resource.style.genericui
    val BOOTSTRAP: ResourceID
        get() = Resource.style.bootstrap_min
    val BOOTSTRAP_JS: ResourceID
        get() = Resource.raw.bootstrap_bundle_min
    val BOOTSTRAP_ICONS: ResourceID
        get() = Resource.style.bootstrap_icons_min
    val GENERICUI_NAMESPACE: ResourceID
        get() = Resource.xml.genericui_namespace
    val LOADING_IMAGE: ResourceID
        get() = Resource.drawable.loading

    private var cachedCoreDefaultStyleSheet: CssStyleSheet? = null

    /**
     * Returns `:common`'s precompiled core component structural stylesheet (`Resource.style.style` /
     * `GENERICUI`) on `:system` when registered in [StyleSheetRegistry] / [activeTable], or
     * [CssStyleSheet.empty] when no precompiled sheet is registered (such as `:web`).
     */
    fun coreDefaultStyleSheet(): CssStyleSheet {
        cachedCoreDefaultStyleSheet?.let { return it }
        GeneratedResourceRegistry.ensureInitialized(activeTable)
        val precompiled = activeTable.getStyleSheet(Resource.style.style)
            ?: StyleSheetRegistry.resolveByResourceId(Resource.style.style)
            ?: activeTable.getStyleSheet(GENERICUI)?.takeIf { it !== genericUiStyleSheet }
            ?: StyleSheetRegistry.resolveByResourceId(GENERICUI)?.takeIf { it !== genericUiStyleSheet }
        val resolved = precompiled?.styleSheet ?: CssStyleSheet.empty()
        if (resolved.rules.isNotEmpty()) {
            cachedCoreDefaultStyleSheet = resolved
        }
        return resolved
    }

    private val genericUiStyleSheet: PrecompiledStyleSheet = object : PrecompiledStyleSheet {
        override val name: String = "genericui"
        override val sourcePath: String = "gui/genericui.css"
        override val cssResourcePath: String = "gui/genericui.css"
        override val styleSheet: CssStyleSheet
            get() = coreDefaultStyleSheet()
        override val rawCss: String = ""
    }

    private val bootstrapStyleSheet: PrecompiledStyleSheet = object : PrecompiledStyleSheet {
        override val name: String = "bootstrap"
        override val sourcePath: String = "gui/bootstrap.min.css"
        override val cssResourcePath: String = "gui/bootstrap.min.css"
        override val styleSheet: CssStyleSheet = CssStyleSheet.empty()
        override val rawCss: String = ""
    }

    private val bootstrapIconsStyleSheet: PrecompiledStyleSheet = object : PrecompiledStyleSheet {
        override val name: String = "bootstrap_icons"
        override val sourcePath: String = "gui/bootstrap-icons.min.css"
        override val cssResourcePath: String = "gui/bootstrap-icons.min.css"
        override val styleSheet: CssStyleSheet = CssStyleSheet.empty()
        override val rawCss: String = ""
    }

    init {
        ensureBuiltInResourcesRegistered()
    }

    fun ensureBuiltInResourcesRegistered() {
        GeneratedResourceRegistry.ensureInitialized(activeTable)
        if (activeTable.getStyleSheet(GENERICUI) == null && StyleSheetRegistry.resolveByResourceId(GENERICUI) == null) {
            activeTable.registerStyleSheet(GENERICUI, genericUiStyleSheet)
        }
        if (StyleSheetRegistry.resolveByPath("gui/genericui.css") == null) {
            val targetSheet = activeTable.getStyleSheet(GENERICUI) ?: genericUiStyleSheet
            StyleSheetRegistry.register("genericui.css", "gui/genericui.css", GENERICUI, targetSheet)
            StyleSheetRegistry.register("gui/genericui.css", "gui/genericui.css", GENERICUI, targetSheet)
            StyleSheetRegistry.register("gui/styles/genericui.css", "gui/styles/genericui.css", GENERICUI, targetSheet)
            StyleSheetRegistry.register("genericui", "styles/genericui.css", GENERICUI, targetSheet)
        }
        if (activeTable.getStyleSheet(BOOTSTRAP) == null && StyleSheetRegistry.resolveByResourceId(BOOTSTRAP) == null) {
            activeTable.registerStyleSheet(BOOTSTRAP, bootstrapStyleSheet)
        }
        if (StyleSheetRegistry.resolveByPath("gui/bootstrap.min.css") == null) {
            val targetSheet = activeTable.getStyleSheet(BOOTSTRAP) ?: bootstrapStyleSheet
            StyleSheetRegistry.register("bootstrap", "gui/bootstrap.min.css", BOOTSTRAP, targetSheet)
            StyleSheetRegistry.register("bootstrap.min", "gui/bootstrap.min.css", BOOTSTRAP, targetSheet)
            StyleSheetRegistry.register("gui/bootstrap.min.css", "gui/bootstrap.min.css", BOOTSTRAP, targetSheet)
            StyleSheetRegistry.register("gui/styles/bootstrap.min.css", "gui/styles/bootstrap.min.css", BOOTSTRAP, targetSheet)
        }
        if (activeTable.getStyleSheet(BOOTSTRAP_ICONS) == null && StyleSheetRegistry.resolveByResourceId(BOOTSTRAP_ICONS) == null) {
            activeTable.registerStyleSheet(BOOTSTRAP_ICONS, bootstrapIconsStyleSheet)
        }
        if (StyleSheetRegistry.resolveByPath("gui/bootstrap-icons.min.css") == null) {
            val targetSheet = activeTable.getStyleSheet(BOOTSTRAP_ICONS) ?: bootstrapIconsStyleSheet
            StyleSheetRegistry.register("bootstrap-icons", "gui/bootstrap-icons.min.css", BOOTSTRAP_ICONS, targetSheet)
            StyleSheetRegistry.register("bootstrap_icons", "gui/bootstrap-icons.min.css", BOOTSTRAP_ICONS, targetSheet)
            StyleSheetRegistry.register("bootstrap-icons.min", "gui/bootstrap-icons.min.css", BOOTSTRAP_ICONS, targetSheet)
            StyleSheetRegistry.register("gui/bootstrap-icons.min.css", "gui/bootstrap-icons.min.css", BOOTSTRAP_ICONS, targetSheet)
            StyleSheetRegistry.register("gui/styles/bootstrap-icons.min.css", "gui/styles/bootstrap-icons.min.css", BOOTSTRAP_ICONS, targetSheet)
        }
        activeTable.registerResourceId(BOOTSTRAP_JS)
        activeTable.registerResourceId(GENERICUI_NAMESPACE)
        if (activeTable.getDrawable(LOADING_IMAGE) == null) {
            activeTable.registerDrawable(
                DrawableResource(
                    resId = LOADING_IMAGE,
                    format = "svg",
                    viewBoxWidth = 48f,
                    viewBoxHeight = 48f
                )
            )
        }
    }

    fun getString(resId: ResourceID): String = ResourceResolver.getString(resId)

    fun getString(resId: ResourceID, vararg formatArgs: Any): String =
        ResourceResolver.getString(resId, *formatArgs)

    fun getColor(resId: ResourceID): RgbaColor = ResourceResolver.getColor(resId)

    fun getDimen(resId: ResourceID): Float = ResourceResolver.getDimenPx(resId)

    fun getDimenPx(resId: ResourceID): Float = ResourceResolver.getDimenPx(resId)

    fun getInteger(resId: ResourceID): Int = activeTable.getInteger(resId)

    fun getBool(resId: ResourceID): Boolean = activeTable.getBool(resId)

    fun getDrawable(resId: ResourceID): DrawableResource? = activeTable.getDrawable(resId)

    fun getDrawable(iconOrUri: String): DrawableResource? =
        activeTable.getDrawableByName(iconOrUri)

    fun getBytes(resId: ResourceID): ByteArray? = ResourceResolver.getBytes(resId)

    fun getBuffer(resId: ResourceID): KNodeBuffer? = ResourceResolver.getBuffer(resId)

    suspend fun openReadable(resId: ResourceID): KNodeReadable? {
        require(resId.type.isReadable) {
            "Resource type ${resId.type} is not Readable-compatible: $resId"
        }
        return ResourceResolver.openReadable(resId)
    }

    suspend fun openStream(resId: ResourceID): KNodeReadable? = openReadable(resId)

    fun getUrl(resId: ResourceID): String = ResourceResolver.getUrl(resId)

    fun getImageBuffer(
        resId: ResourceID,
        options: ImageDecodeOptions = ImageDecodeOptions()
    ): ImageBuffer? = ResourceResolver.getImageBuffer(resId, options)

    fun getFontPath(resId: ResourceID): String = activeTable.getFontPath(resId) ?: resId.relativePath

    fun getStyleSheet(resId: ResourceID): PrecompiledStyleSheet? =
        activeTable.getStyleSheet(resId)

    /**
     * Resolves a string that may be a `@string/name` or `res://string/name` reference.
     */
    fun resolveStringReference(textOrRef: String): String {
        if (textOrRef.startsWith("@string/") || textOrRef.startsWith("res://string/")) {
            return activeTable.getStringByName(textOrRef) ?: textOrRef
        }
        return textOrRef
    }
}
