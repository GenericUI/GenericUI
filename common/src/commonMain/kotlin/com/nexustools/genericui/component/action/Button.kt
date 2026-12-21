package com.nexustools.genericui.component.action

import com.nexustools.genericui.component.media.Image
import com.nexustools.genericui.component.shell.ContextMenu
import com.nexustools.genericui.core.AbstractComponent
import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.core.NativeFactory
import com.nexustools.genericui.enums.bootstrap.BootstrapSize
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.nativeimpl.action.ButtonNativeImpl
import com.nexustools.genericui.nativeimpl.shell.ContextMenuNativeImpl
import com.nexustools.genericui.res.Resources
import com.nexustools.genericui.resources.ResourceID
import com.nexustools.genericui.resources.ResourceResolver
import com.nexustools.genericui.resources.ResourceType
import com.nexustools.genericui.style.css.ComputedStyle

/**
 * Interactive push button component (`<button class="btn">`) supporting dual-mode
 * Bootstrap Enum styling ([type], [size], [outline]), SASS/CSS classes, [image] / [icon] + [text],
 * and icon/image-only buttons (`text = ""` with non-blank [icon] or [image]).
 */
open class Button(
    text: String = "",
    icon: String? = null,
    type: BootstrapType? = BootstrapType.NONE,
    size: BootstrapSize = BootstrapSize.MD,
    outline: Boolean = false,
    private val classPrefix: String = "btn"
) : AbstractComponent(classPrefix, htmlTag = "button"), IButton {

    override val labelTargetComponent: AbstractComponent
        get() = this

    constructor(
        text: String,
        type: BootstrapType?,
        size: BootstrapSize = BootstrapSize.MD,
        outline: Boolean = false,
        classPrefix: String = "btn"
    ) : this(
        text = text,
        icon = null,
        type = type,
        size = size,
        outline = outline,
        classPrefix = classPrefix
    )

    /**
     * Image-backed [Button] constructor accepting an [Image] component, optional caption [text],
     * and Bootstrap styling options.
     */
    constructor(
        image: Image,
        text: String = "",
        type: BootstrapType? = BootstrapType.NONE,
        size: BootstrapSize = BootstrapSize.MD,
        outline: Boolean = false,
        classPrefix: String = "btn"
    ) : this(
        text = text,
        icon = image.sourceUrl,
        type = type,
        size = size,
        outline = outline,
        classPrefix = classPrefix
    ) {
        this.iconRes = image.resourceId
        this.image = image
    }

    /**
     * Resource-backed [Button] constructor accepting a string or drawable [ResourceID] (`R.string.*` / `R.drawable.*`)
     * and an optional icon [ResourceID].
     */
    constructor(
        textResId: ResourceID,
        iconResId: ResourceID? = null
    ) : this(
        text = if (textResId.type == ResourceType.DRAWABLE && iconResId == null) "" else ResourceResolver.getString(textResId),
        icon = null
    ) {
        if (textResId.type == ResourceType.DRAWABLE && iconResId == null) {
            this.iconRes = textResId
        } else {
            this.textRes = textResId
            this.iconRes = iconResId
        }
    }

    /**
     * Icon-only [Button] constructor accepting a typed [ResourceID] (`R.drawable.*` / `RC.drawable.*`) and tooltip.
     */
    constructor(
        iconRes: ResourceID,
        tooltipText: String?,
        type: BootstrapType? = null,
        size: BootstrapSize = BootstrapSize.SM,
        outline: Boolean = false
    ) : this(
        text = "",
        icon = null,
        type = type,
        size = size,
        outline = outline
    ) {
        this.iconRes = iconRes
        this.tooltipText = tooltipText
    }

    /**
     * Resource-backed [Button] constructor accepting a string [ResourceID] (`R.string.*`), optional drawable [ResourceID],
     * and Bootstrap styling options.
     */
    constructor(
        textRes: ResourceID,
        iconRes: ResourceID?,
        type: BootstrapType?,
        size: BootstrapSize = BootstrapSize.MD,
        outline: Boolean = false
    ) : this(
        text = ResourceResolver.getString(textRes),
        icon = null,
        type = type,
        size = size,
        outline = outline
    ) {
        this.textRes = textRes
        this.iconRes = iconRes
    }

    private fun syncIconToNative(impl: ButtonNativeImpl<*>? = null) {
        val tint = tintImageToTheme
        val resId = iconRes ?: image?.resourceId
        val resolvedIcon = icon ?: image?.sourceUrl
        if (impl != null) {
            impl.setTintImageToTheme(tint)
            if (resId != null) {
                impl.setIconResource(resId)
            } else {
                impl.setIcon(resolvedIcon)
            }
            return
        }
        runOnNativeUi { native ->
            val btn = native as? ButtonNativeImpl<*> ?: return@runOnNativeUi
            btn.setTintImageToTheme(tint)
            if (resId != null) {
                btn.setIconResource(resId)
            } else {
                btn.setIcon(resolvedIcon)
            }
        }
    }

    /**
     * Controls whether button [image] / SVG [icon] drawables are automatically tinted to match the active theme.
     */
    internal open fun onButtonVisualContentChanged() {}

    override var tintImageToTheme: Boolean = true
        set(value) {
            field = value
            image?.setMonocolorThemeRecolor(value)
            syncIconToNative()
            onButtonVisualContentChanged()
        }

    /**
     * Optional [Image] displayed inside this button alongside or in place of [text].
     */
    override var image: Image? = null
        set(value) {
            val previous = field
            field = value
            if (value != null) {
                if (tintImageToTheme && value.tintMode == com.nexustools.genericui.style.color.ImageTintMode.NONE) {
                    value.setMonocolorThemeRecolor(true)
                }
                val resId = value.resourceId
                if (resId != null) {
                    if (iconRes != resId) {
                        iconRes = resId
                    }
                } else {
                    val resolvedUrl = value.sourceUrl?.takeIf { it.isNotBlank() }
                    if (resolvedUrl != null && icon != resolvedUrl) {
                        icon = resolvedUrl
                    }
                }
            } else if (previous != null) {
                iconRes = null
                icon = null
            }
            notifyParentCacheDirty()
            syncIconToNative()
            onButtonVisualContentChanged()
        }

    override fun setText(resId: ResourceID, vararg formatArgs: Any) {
        this.textRes = resId
        this.text = ResourceResolver.getString(resId, *formatArgs)
    }

    override fun setIcon(resId: ResourceID) {
        this.iconRes = resId
    }

    override fun setImage(image: Image?, tintToTheme: Boolean) {
        this.tintImageToTheme = tintToTheme
        if (image == null) {
            this.iconRes = null
            this.icon = null
        } else {
            image.setMonocolorThemeRecolor(tintToTheme)
        }
        this.image = image
    }

    override fun setImage(resId: ResourceID, tintToTheme: Boolean) {
        this.tintImageToTheme = tintToTheme
        this.iconRes = resId
        this.image = Image(resId).apply {
            setMonocolorThemeRecolor(tintToTheme)
        }
    }

    override fun setImage(src: String, tintToTheme: Boolean) {
        this.tintImageToTheme = tintToTheme
        this.iconRes = null
        this.icon = src
        this.image = Image(src = src).apply {
            setMonocolorThemeRecolor(tintToTheme)
        }
    }

    override var textRes: ResourceID? = null
        set(value) {
            field = value
            if (value != null) {
                text = Resources.getString(value)
            }
        }

    override var iconRes: ResourceID? = null
        set(value) {
            field = value
            if (value != null) {
                if (image?.resourceId != value) {
                    image = Image(value).apply {
                        setMonocolorThemeRecolor(tintImageToTheme)
                    }
                }
            }
            notifyParentCacheDirty()
            syncIconToNative()
            onButtonVisualContentChanged()
        }

    override var text: String = text
        set(value) {
            if (field != value) {
                field = value
                notifyParentCacheDirty()
                runOnNativeUi { (it as? ButtonNativeImpl<*>)?.setText(value) }
            }
        }

    override var icon: String? = icon
        set(value) {
            if (field != value) {
                field = value
                if (value != null && iconRes != null) {
                    iconRes = null
                }
                notifyParentCacheDirty()
                if (iconRes == null) {
                    runOnNativeUi { (it as? ButtonNativeImpl<*>)?.setIcon(value) }
                }
                onButtonVisualContentChanged()
            }
        }

    /**
     * Returns `true` when this button has an [icon], [iconRes], or [image] and no [text] caption.
     */
    override val isIconOnly: Boolean
        get() = (iconRes != null || !icon.isNullOrBlank() || image != null) && text.isBlank()

    override var type: BootstrapType?
        get() = bootstrap.type
        set(value) {
            bootstrap.type = value
        }

    override var size: BootstrapSize?
        get() = bootstrap.size
        set(value) {
            bootstrap.size = value
        }

    override var outline: Boolean
        get() = bootstrap.outline
        set(value) {
            bootstrap.outline = value
        }

    override var isEnabled: Boolean
        get() = super.isEnabled
        set(value) {
            super.isEnabled = value
        }

    override var tooltipText: String?
        get() = super.tooltipText
        set(value) {
            super.tooltipText = value
        }

    override var onClick: (() -> Unit)?
        get() = super.onClick
        set(value) {
            super.onClick = value
        }

    var primaryContextMenu: ContextMenu? = null
        set(value) {
            if (field === value) return
            val prev = field
            field = value
            if (prev != null && prev.parent === this) {
                prev.parent = null
            }
            if (value != null && value.parent == null) {
                value.parent = this
            }
            internalClickAction = if (value == null) {
                null
            } else {
                {
                    val menu = primaryContextMenu
                    if (menu != null && (resolveActiveFactory() != null || menu.resolveActiveFactory() != null || GenericUI.activeFactory != null)) {
                        val heightPx = getBounds().height.takeIf { it > 0 }
                            ?: style.height?.resolvePx()?.toInt()?.coerceAtLeast(0)
                            ?: 0
                        menu.showAt(this, 0, heightPx)
                    }
                }
            }
            runOnNativeUi { native ->
                val btnImpl = native as? ButtonNativeImpl<*> ?: return@runOnNativeUi
                syncPrimaryContextMenuToNative(btnImpl)
            }
        }

    override fun triggerClick() = super.triggerClick()

    init {
        this.type = type
        this.size = size
        this.outline = outline
        if (!icon.isNullOrBlank() && image == null) {
            image = Image(src = icon).apply {
                setMonocolorThemeRecolor(tintImageToTheme)
            }
        }
    }

    /**
     * `kotlinx.html`-style unary plus operator to set/append button caption text.
     */
    operator fun String.unaryPlus() {
        text = if (text.isEmpty()) this else text + this
    }

    override val supportsFocus: Boolean
        get() = true

    override val isFocusLeaf: Boolean
        get() = true

    override fun performDefaultAction(): Boolean {
        if (!isEnabled) return false
        triggerClick()
        return true
    }

    internal override fun onComputedStyleChanged(previous: ComputedStyle?, current: ComputedStyle) {
        image?.onThemeChanged()
    }

    override fun onThemeChanged() {
        super.onThemeChanged()
        image?.onThemeChanged()
    }

    private fun syncPrimaryContextMenuToNative(impl: ButtonNativeImpl<*>) {
        val menu = primaryContextMenu
        if (menu == null) {
            impl.setPrimaryContextMenu(null)
            return
        }
        if (menu.parent == null) {
            menu.parent = this
        }
        val menuImpl = menu.ensureNativeImpl() as? ContextMenuNativeImpl<*>
        impl.setPrimaryContextMenu(menuImpl)
    }

    protected override fun createNativeImpl(factory: NativeFactory): ButtonNativeImpl<*> =
        factory.createButton(classPrefix)

    override fun syncStateToNative() {
        super.syncStateToNative()
        val impl = typedNative<ButtonNativeImpl<*>>() ?: return
        impl.setText(text)
        syncIconToNative(impl)
        impl.setTooltipText(tooltipText)
        syncPrimaryContextMenuToNative(impl)
    }

    override fun dispose() {
        primaryContextMenu?.let { menu ->
            if (menu.parent === this) {
                menu.detachNativePeer()
                menu.parent = null
            }
        }
        super.dispose()
    }
}
