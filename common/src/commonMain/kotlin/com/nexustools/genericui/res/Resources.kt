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

    val GENERICUI: ResourceID by lazy {
        Resource.style.genericui.also { ensureGenericUiRegistered(it) }
    }
    val BOOTSTRAP: ResourceID by lazy {
        Resource.style.bootstrap_min.also { ensureBootstrapRegistered(it) }
    }
    val BOOTSTRAP_JS: ResourceID by lazy {
        Resource.raw.bootstrap_bundle_min.also { activeTable.registerResourceId(it) }
    }
    val BOOTSTRAP_ICONS: ResourceID by lazy {
        Resource.style.bootstrap_icons_min.also { ensureBootstrapIconsRegistered(it) }
    }
    val GENERICUI_NAMESPACE: ResourceID by lazy {
        Resource.xml.genericui_namespace.also { activeTable.registerResourceId(it) }
    }
    val LOADING_IMAGE: ResourceID by lazy {
        Resource.drawable.loading.also { ensureLoadingImageRegistered(it) }
    }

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

    private val genericUiStyleSheet: PrecompiledStyleSheet by lazy {
        object : PrecompiledStyleSheet {
            override val name: String = "genericui"
            override val sourcePath: String = "gui/genericui.css"
            override val cssResourcePath: String = "gui/genericui.css"
            override val styleSheet: CssStyleSheet
                get() = coreDefaultStyleSheet()
            override val rawCss: String = ""
        }
    }

    private val bootstrapStyleSheet: PrecompiledStyleSheet by lazy {
        object : PrecompiledStyleSheet {
            override val name: String = "bootstrap"
            override val sourcePath: String = "gui/bootstrap.min.css"
            override val cssResourcePath: String = "gui/bootstrap.min.css"
            override val styleSheet: CssStyleSheet = CssStyleSheet.empty()
            override val rawCss: String = ""
        }
    }

    private val bootstrapIconsStyleSheet: PrecompiledStyleSheet by lazy {
        object : PrecompiledStyleSheet {
            override val name: String = "bootstrap_icons"
            override val sourcePath: String = "gui/bootstrap-icons.min.css"
            override val cssResourcePath: String = "gui/bootstrap-icons.min.css"
            override val styleSheet: CssStyleSheet = CssStyleSheet.empty()
            override val rawCss: String = ""
        }
    }

    private fun ensureGenericUiRegistered(genericUiId: ResourceID) {
        if (activeTable.getStyleSheet(genericUiId) == null && StyleSheetRegistry.resolveByResourceId(genericUiId) == null) {
            activeTable.registerStyleSheet(genericUiId, genericUiStyleSheet)
        }
        if (StyleSheetRegistry.resolveByPath("gui/genericui.css") == null) {
            val targetSheet = activeTable.getStyleSheet(genericUiId) ?: genericUiStyleSheet
            StyleSheetRegistry.register("genericui.css", "gui/genericui.css", genericUiId, targetSheet)
            StyleSheetRegistry.register("gui/genericui.css", "gui/genericui.css", genericUiId, targetSheet)
            StyleSheetRegistry.register("gui/styles/genericui.css", "gui/styles/genericui.css", genericUiId, targetSheet)
            StyleSheetRegistry.register("genericui", "styles/genericui.css", genericUiId, targetSheet)
        }
    }

    private fun ensureBootstrapRegistered(bootstrapId: ResourceID) {
        if (activeTable.getStyleSheet(bootstrapId) == null && StyleSheetRegistry.resolveByResourceId(bootstrapId) == null) {
            activeTable.registerStyleSheet(bootstrapId, bootstrapStyleSheet)
        }
        if (StyleSheetRegistry.resolveByPath("gui/bootstrap.min.css") == null) {
            val targetSheet = activeTable.getStyleSheet(bootstrapId) ?: bootstrapStyleSheet
            StyleSheetRegistry.register("bootstrap", "gui/bootstrap.min.css", bootstrapId, targetSheet)
            StyleSheetRegistry.register("bootstrap.min", "gui/bootstrap.min.css", bootstrapId, targetSheet)
            StyleSheetRegistry.register("gui/bootstrap.min.css", "gui/bootstrap.min.css", bootstrapId, targetSheet)
            StyleSheetRegistry.register("gui/styles/bootstrap.min.css", "gui/styles/bootstrap.min.css", bootstrapId, targetSheet)
        }
    }

    private fun ensureBootstrapIconsRegistered(bootstrapIconsId: ResourceID) {
        if (activeTable.getStyleSheet(bootstrapIconsId) == null && StyleSheetRegistry.resolveByResourceId(bootstrapIconsId) == null) {
            activeTable.registerStyleSheet(bootstrapIconsId, bootstrapIconsStyleSheet)
        }
        if (StyleSheetRegistry.resolveByPath("gui/bootstrap-icons.min.css") == null) {
            val targetSheet = activeTable.getStyleSheet(bootstrapIconsId) ?: bootstrapIconsStyleSheet
            StyleSheetRegistry.register("bootstrap-icons", "gui/bootstrap-icons.min.css", bootstrapIconsId, targetSheet)
            StyleSheetRegistry.register("bootstrap_icons", "gui/bootstrap-icons.min.css", bootstrapIconsId, targetSheet)
            StyleSheetRegistry.register("bootstrap-icons.min", "gui/bootstrap-icons.min.css", bootstrapIconsId, targetSheet)
            StyleSheetRegistry.register("gui/bootstrap-icons.min.css", "gui/bootstrap-icons.min.css", bootstrapIconsId, targetSheet)
            StyleSheetRegistry.register("gui/styles/bootstrap-icons.min.css", "gui/styles/bootstrap-icons.min.css", bootstrapIconsId, targetSheet)
        }
    }

    private fun ensureLoadingImageRegistered(loadingId: ResourceID) {
        if (activeTable.getDrawable(loadingId) == null) {
            activeTable.registerDrawable(
                DrawableResource(
                    resId = loadingId,
                    format = "svg",
                    viewBoxWidth = 48f,
                    viewBoxHeight = 48f
                )
            )
        }
    }

    fun ensureBuiltInResourcesRegistered() {
        GeneratedResourceRegistry.ensureInitialized(activeTable)
        ensureGenericUiRegistered(GENERICUI)
        ensureBootstrapRegistered(BOOTSTRAP)
        ensureBootstrapIconsRegistered(BOOTSTRAP_ICONS)
        activeTable.registerResourceId(BOOTSTRAP_JS)
        activeTable.registerResourceId(GENERICUI_NAMESPACE)
        ensureLoadingImageRegistered(LOADING_IMAGE)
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
