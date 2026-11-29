package com.nexustools.genericui.style.sass

import com.nexustools.genericui.enums.css.CssCursor
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.CalcExpression
import com.nexustools.genericui.style.css.CompiledSelectorSegment
import com.nexustools.genericui.style.css.CompiledStyleRule
import com.nexustools.genericui.style.css.ComponentStyle
import com.nexustools.genericui.style.css.CssAspectRatio
import com.nexustools.genericui.style.css.CssBackgroundImage
import com.nexustools.genericui.style.css.CssBackgroundPosition
import com.nexustools.genericui.style.css.CssBackgroundSize
import com.nexustools.genericui.style.css.CssContentValue
import com.nexustools.genericui.style.css.CssCornerRadii
import com.nexustools.genericui.style.css.CssCustomCursor
import com.nexustools.genericui.style.css.CssEdgeLengths
import com.nexustools.genericui.style.css.CssFilter
import com.nexustools.genericui.style.css.CssFontFamily
import com.nexustools.genericui.style.css.CssGridArea
import com.nexustools.genericui.style.css.CssGridLine
import com.nexustools.genericui.style.css.CssGridPlacement
import com.nexustools.genericui.style.css.CssGridRepeatCount
import com.nexustools.genericui.style.css.CssGridTemplateAreas
import com.nexustools.genericui.style.css.CssGridTrackList
import com.nexustools.genericui.style.css.CssGridTrackSize
import com.nexustools.genericui.style.css.CssIterationCount
import com.nexustools.genericui.style.css.CssLength
import com.nexustools.genericui.style.css.CssProperty
import com.nexustools.genericui.style.css.CssRule
import com.nexustools.genericui.style.css.CssShadow
import com.nexustools.genericui.style.css.CssStyleSheet
import com.nexustools.genericui.style.css.CssTransform
import com.nexustools.genericui.style.css.CssTransformOp
import com.nexustools.genericui.style.css.CssTransitionProperty
import com.nexustools.genericui.style.css.PrecompiledStyleSheet
import com.nexustools.genericui.style.gradient.Gradient.Gradient
import com.nexustools.genericui.style.gradient.Gradient.LinearGradient
import com.nexustools.genericui.style.gradient.Gradient.RadialGradient
import com.nexustools.genericui.style.transition.CssTimingFunction
import com.nexustools.genericui.style.transition.CssTransitionSpec

/**
 * Compiles `.scss` / `.sass` / `.css` source text into a [PrecompiledStyleSheet] with pre-parsed
 * [CompiledStyleRule]s (including pre-tokenized [CompiledSelectorSegment] chains and typed
 * [ComponentStyle] objects) and generates direct Kotlin constructor code (`.kt`) with zero
 * runtime `*.parse(...)` calls.
 */
object SassKotlinPrecompiler {

    fun precompile(
        scssSource: String,
        name: String = "stylesheet",
        resourcePath: String = "$name.css",
        variables: Map<String, String> = emptyMap(),
        imports: Map<String, String> = emptyMap()
    ): PrecompiledStyleSheet {
        val varHeader = if (variables.isEmpty()) {
            ""
        } else {
            variables.entries.joinToString("\n") { (k, v) ->
                val varName = if (k.startsWith("$")) k else "\$$k"
                "$varName: $v;"
            } + "\n"
        }
        val importHeader = if (imports.isEmpty()) {
            ""
        } else {
            imports.values.joinToString("\n") + "\n"
        }
        val combinedSource = importHeader + varHeader + scssSource
        val compiledCss = SassCompiler.compileToCss(combinedSource)
        val webCss = SassCompiler.compileToWebCss(combinedSource)
        val parsedSheet = CssStyleSheet.parse(compiledCss)
        val compiledRules = parsedSheet.rules.mapIndexed { idx, rule ->
            compileRule(rule, idx)
        }
        val keyframesMap = parsedSheet.keyframes
        val precompiledSheet = CssStyleSheet.precompiledFromCompiledRules(
            compiledRules = compiledRules,
            keyframes = keyframesMap,
            rawCss = webCss
        )
        precompiledSheet.keyframeVariants = parsedSheet.keyframeVariants
        return object : PrecompiledStyleSheet {
            override val name: String = name
            override val cssResourcePath: String = resourcePath
            override val rawCss: String = webCss
            override val compiledRules: List<CompiledStyleRule> = compiledRules
            override val keyframes: Map<String, Map<String, Map<String, String>>> = keyframesMap
            override val styleSheet: CssStyleSheet = precompiledSheet
        }
    }

    fun compileRule(rule: CssRule, sourceOrder: Int = 0): CompiledStyleRule {
        val segments = CompiledSelectorSegment.parseChain(rule.selector)
        val style = CssDeclarationApplyUtil.fromDeclarations(rule.declarations)
        for (impProp in rule.importantProps) {
            CssProperty.fromCssName(impProp)?.let { style.markImportant(it, true) }
        }
        return CompiledStyleRule(
            selector = rule.selector,
            specificity = rule.specificity,
            sourceOrder = sourceOrder,
            style = style,
            declarations = rule.cleanedDeclarations,
            segments = segments,
            mediaMinWidthPx = rule.mediaMinWidthPx,
            mediaMaxWidthPx = rule.mediaMaxWidthPx,
            backendMask = rule.backendMask
        )
    }

    fun toCssStyleSheet(
        compiledRules: List<CompiledStyleRule>,
        keyframes: Map<String, Map<String, Map<String, String>>> = emptyMap(),
        rawCss: String = ""
    ): CssStyleSheet = CssStyleSheet.precompiledFromCompiledRules(
        compiledRules = compiledRules,
        keyframes = keyframes,
        rawCss = rawCss
    )

    fun generateKotlinSource(
        scssSource: String,
        packageName: String,
        objectName: String,
        styleName: String = objectName,
        cssResourcePath: String = "styles/$styleName.css",
        variables: Map<String, String> = emptyMap(),
        imports: Map<String, String> = emptyMap()
    ): String {
        val precompiled = precompile(
            scssSource = scssSource,
            name = styleName,
            resourcePath = cssResourcePath,
            variables = variables,
            imports = imports
        )
        val sb = StringBuilder()
        sb.appendLine("package $packageName")
        sb.appendLine()
        sb.appendLine("import com.nexustools.genericui.enums.css.CalcFunctionKind")
        sb.appendLine("import com.nexustools.genericui.enums.css.CalcOperator")
        sb.appendLine("import com.nexustools.genericui.enums.css.CssPositionEdge")
        sb.appendLine("import com.nexustools.genericui.enums.css.CssUnit")
        sb.appendLine("import com.nexustools.genericui.style.color.RgbaColor")
        sb.appendLine("import com.nexustools.genericui.style.css.BackendStyleMask")
        sb.appendLine("import com.nexustools.genericui.style.css.CalcExpression")
        sb.appendLine("import com.nexustools.genericui.style.css.CompiledSelectorSegment")
        sb.appendLine("import com.nexustools.genericui.style.css.CompiledStyleRule")
        sb.appendLine("import com.nexustools.genericui.style.css.ComponentStyle")
        sb.appendLine("import com.nexustools.genericui.style.css.CssAnimationSpec")
        sb.appendLine("import com.nexustools.genericui.style.css.CssAspectRatio")
        sb.appendLine("import com.nexustools.genericui.style.css.CssBackgroundImage")
        sb.appendLine("import com.nexustools.genericui.style.css.CssBackgroundPosition")
        sb.appendLine("import com.nexustools.genericui.style.css.CssBackgroundSize")
        sb.appendLine("import com.nexustools.genericui.style.css.CssCombinator")
        sb.appendLine("import com.nexustools.genericui.style.css.CssContentValue")
        sb.appendLine("import com.nexustools.genericui.style.css.CssCornerRadii")
        sb.appendLine("import com.nexustools.genericui.style.css.CssCustomCursor")
        sb.appendLine("import com.nexustools.genericui.style.css.CssEdgeLengths")
        sb.appendLine("import com.nexustools.genericui.style.css.CssFilter")
        sb.appendLine("import com.nexustools.genericui.style.css.CssFontFamily")
        sb.appendLine("import com.nexustools.genericui.style.css.CssGridArea")
        sb.appendLine("import com.nexustools.genericui.style.css.CssGridLine")
        sb.appendLine("import com.nexustools.genericui.style.css.CssGridPlacement")
        sb.appendLine("import com.nexustools.genericui.style.css.CssGridRepeatCount")
        sb.appendLine("import com.nexustools.genericui.style.css.CssGridTemplateAreas")
        sb.appendLine("import com.nexustools.genericui.style.css.CssGridTrackList")
        sb.appendLine("import com.nexustools.genericui.style.css.CssGridTrackSize")
        sb.appendLine("import com.nexustools.genericui.style.css.CssIterationCount")
        sb.appendLine("import com.nexustools.genericui.style.css.CssLength")
        sb.appendLine("import com.nexustools.genericui.style.css.CssProperty")
        sb.appendLine("import com.nexustools.genericui.style.css.CssShadow")
        sb.appendLine("import com.nexustools.genericui.style.css.CssShadowList")
        sb.appendLine("import com.nexustools.genericui.style.css.CssStyleSheet")
        sb.appendLine("import com.nexustools.genericui.style.css.CssTransform")
        sb.appendLine("import com.nexustools.genericui.style.css.CssTransformOp")
        sb.appendLine("import com.nexustools.genericui.style.css.CssTransitionProperty")
        sb.appendLine("import com.nexustools.genericui.style.css.PrecompiledStyleSheet")
        sb.appendLine("import com.nexustools.genericui.style.gradient.Gradient.GradientStop")
        sb.appendLine("import com.nexustools.genericui.style.gradient.Gradient.LinearGradient")
        sb.appendLine("import com.nexustools.genericui.style.gradient.Gradient.RadialGradient")
        sb.appendLine("import com.nexustools.genericui.style.gradient.Gradient.RadialGradientShape")
        sb.appendLine("import com.nexustools.genericui.style.transition.CssTimingFunction")
        sb.appendLine("import com.nexustools.genericui.style.transition.CssTransitionSpec")
        sb.appendLine()
        sb.appendLine("object $objectName : PrecompiledStyleSheet {")
        sb.appendLine("    override val name: String = ${escapeKotlinString(precompiled.name)}")
        sb.appendLine("    override val cssResourcePath: String = ${escapeKotlinString(precompiled.cssResourcePath)}")
        sb.appendLine("    override val rawCss: String = ${escapeKotlinString(precompiled.rawCss)}")
        sb.appendLine("    override val compiledRules: List<CompiledStyleRule> = listOf(")
        for ((idx, rule) in precompiled.compiledRules.withIndex()) {
            val comma = if (idx < precompiled.compiledRules.lastIndex) "," else ""
            sb.appendLine("        CompiledStyleRule(")
            sb.appendLine("            selector = ${escapeKotlinString(rule.selector)},")
            sb.appendLine("            specificity = ${rule.specificity},")
            sb.appendLine("            sourceOrder = ${rule.sourceOrder},")
            sb.appendLine("            mediaMinWidthPx = ${rule.mediaMinWidthPx ?: "null"},")
            sb.appendLine("            mediaMaxWidthPx = ${rule.mediaMaxWidthPx ?: "null"},")
            if (rule.backendMask != com.nexustools.genericui.style.css.BackendStyleMask.ALL) {
                sb.appendLine("            backendMask = ${com.nexustools.genericui.style.css.BackendStyleMask.formatKotlinExpr(rule.backendMask)},")
            }
            val dynamicVarDecls = rule.declarations.filter { (k, v) ->
                k.startsWith("--") || "var(" in v.lowercase()
            }
            if (dynamicVarDecls.isNotEmpty()) {
                val entries = dynamicVarDecls.entries.joinToString(", ") { (k, v) ->
                    "${escapeKotlinString(k)} to ${escapeKotlinString(v)}"
                }
                sb.appendLine("            declarations = mapOf($entries),")
            }
            sb.appendLine("            segments = listOf(")
            for ((sIdx, seg) in rule.segments.withIndex()) {
                val sComma = if (sIdx < rule.segments.lastIndex) "," else ""
                val classesLiteral = if (seg.classes.isEmpty()) "emptySet()" else "setOf(${seg.classes.joinToString(", ") { escapeKotlinString(it) }})"
                val pseudosLiteral = if (seg.pseudoClasses.isEmpty()) "emptySet()" else "setOf(${seg.pseudoClasses.joinToString(", ") { escapeKotlinString(it) }})"
                val combLiteral = seg.combinatorToNext?.let { "CssCombinator.${it.name}" } ?: "null"
                val exclClassesArg = if (seg.excludedClasses.isEmpty()) "" else ", excludedClasses = setOf(${seg.excludedClasses.joinToString(", ") { escapeKotlinString(it) }})"
                val exclPseudosArg = if (seg.excludedPseudoClasses.isEmpty()) "" else ", excludedPseudoClasses = setOf(${seg.excludedPseudoClasses.joinToString(", ") { escapeKotlinString(it) }})"
                val exclTagsArg = if (seg.excludedTags.isEmpty()) "" else ", excludedTags = setOf(${seg.excludedTags.joinToString(", ") { escapeKotlinString(it) }})"
                val exclIdsArg = if (seg.excludedIds.isEmpty()) "" else ", excludedIds = setOf(${seg.excludedIds.joinToString(", ") { escapeKotlinString(it) }})"
                sb.appendLine("                CompiledSelectorSegment(tagName = ${seg.tagName?.let { escapeKotlinString(it) } ?: "null"}, id = ${seg.id?.let { escapeKotlinString(it) } ?: "null"}, classes = $classesLiteral, pseudoClasses = $pseudosLiteral, combinatorToNext = $combLiteral$exclClassesArg$exclPseudosArg$exclTagsArg$exclIdsArg)$sComma")
            }
            sb.appendLine("            ),")
            sb.appendLine("            style = ComponentStyle().apply {")
            emitTypedStyleCalls(sb, rule.style)
            sb.appendLine("            }")
            sb.appendLine("        )$comma")
        }
        sb.appendLine("    )")
        sb.appendLine("    override val styleSheet: CssStyleSheet by lazy {")
        sb.appendLine("        CssStyleSheet.precompiledFromCompiledRules(compiledRules, keyframes, rawCss)")
        sb.appendLine("    }")
        sb.appendLine("}")
        return sb.toString()
    }

    private fun emitTypedStyleCalls(sb: StringBuilder, s: ComponentStyle) {
        fun floatLit(v: Float): String = "${v}f"
        fun nullableStr(v: String?): String = v?.let { escapeKotlinString(it) } ?: "null"
        fun colorLit(c: RgbaColor): String = "RgbaColor(${c.r}, ${c.g}, ${c.b}, ${c.a})"
        lateinit var lengthExpr: (CssLength) -> String
        fun calcExprLit(expr: CalcExpression): String = when (expr) {
            is CalcExpression.Literal -> "CalcExpression.Literal(${lengthExpr(expr.length)})"
            is CalcExpression.BinaryOp -> "CalcExpression.BinaryOp(CalcOperator.${expr.op.name}, ${calcExprLit(expr.left)}, ${calcExprLit(expr.right)})"
            is CalcExpression.Func -> "CalcExpression.Func(CalcFunctionKind.${expr.fn.name}, listOf(${expr.args.joinToString(", ") { calcExprLit(it) }}))"
        }
        lengthExpr = { len: CssLength ->
            when {
                len.calc != null -> "CssLength(0f, CssUnit.PX, ${calcExprLit(len.calc)})"
                else -> "CssLength(${floatLit(len.value)}, CssUnit.${len.unit.name})"
            }
        }
        fun edgeLit(e: CssEdgeLengths): String =
            "CssEdgeLengths(${lengthExpr(e.top)}, ${lengthExpr(e.right)}, ${lengthExpr(e.bottom)}, ${lengthExpr(e.left)})"
        fun cornerLit(c: CssCornerRadii): String =
            "CssCornerRadii(${lengthExpr(c.topLeft)}, ${lengthExpr(c.topRight)}, ${lengthExpr(c.bottomRight)}, ${lengthExpr(c.bottomLeft)})"
        fun gradientLit(g: Gradient): String {
            val stopsExpr = "listOf(${g.stops.joinToString(", ") { "GradientStop(${colorLit(it.color)}, ${it.position?.let(::floatLit) ?: "null"})" }})"
            return when (g) {
                is LinearGradient -> "LinearGradient(angleDegrees = ${floatLit(g.angleDegrees)}, stops = $stopsExpr, repeating = ${g.repeating})"
                is RadialGradient -> "RadialGradient(centerX = ${floatLit(g.centerX)}, centerY = ${floatLit(g.centerY)}, radiusX = ${floatLit(g.radiusX)}, radiusY = ${floatLit(g.radiusY)}, shape = RadialGradientShape.${g.shape.name}, stops = $stopsExpr, repeating = ${g.repeating})"
                else -> "LinearGradient(stops = $stopsExpr, repeating = ${g.repeating})"
            }
        }
        fun bgImageLit(img: CssBackgroundImage): String {
            val layersExpr = if (img.layers.isEmpty()) "emptyList()" else "listOf(${img.layers.joinToString(", ") { bgImageLit(it) }})"
            return "CssBackgroundImage(gradient = ${img.gradient?.let(::gradientLit) ?: "null"}, resourceId = null, imageBuffer = null, urlOrPath = ${nullableStr(img.urlOrPath)}, layers = $layersExpr, isNone = ${img.isNone})"
        }
        fun bgSizeLit(sz: CssBackgroundSize): String =
            "CssBackgroundSize(keyword = ${sz.keyword?.let { "com.nexustools.genericui.enums.css.CssBackgroundSizeKeyword.${it.name}" } ?: "null"}, width = ${sz.width?.let { lengthExpr(it) } ?: "null"}, height = ${sz.height?.let { lengthExpr(it) } ?: "null"})"
        fun bgPosLit(pos: CssBackgroundPosition): String =
            "CssBackgroundPosition(CssPositionEdge.${pos.horizontalEdge.name}, CssPositionEdge.${pos.verticalEdge.name}, ${pos.offsetX?.let { lengthExpr(it) } ?: "null"}, ${pos.offsetY?.let { lengthExpr(it) } ?: "null"})"
        fun shadowLit(sh: CssShadow): String =
            "CssShadow(${lengthExpr(sh.offsetX)}, ${lengthExpr(sh.offsetY)}, ${lengthExpr(sh.blurRadius)}, ${lengthExpr(sh.spreadRadius)}, ${colorLit(sh.color)}, ${sh.inset})"
        fun timingLit(tf: CssTimingFunction): String =
            "CssTimingFunction(${floatLit(tf.x1)}, ${floatLit(tf.y1)}, ${floatLit(tf.x2)}, ${floatLit(tf.y2)}, ${tf.isLinear})"
        fun transPropLit(tp: CssTransitionProperty): String = when (tp) {
            is CssTransitionProperty.All -> "CssTransitionProperty.All"
            is CssTransitionProperty.None -> "CssTransitionProperty.None"
            is CssTransitionProperty.Property -> "CssTransitionProperty.Property(CssProperty.${tp.property.name})"
        }
        fun transformOpLit(op: CssTransformOp): String = when (op) {
            is CssTransformOp.Translate -> "CssTransformOp.Translate(${lengthExpr(op.x)}, ${lengthExpr(op.y)})"
            is CssTransformOp.Scale -> "CssTransformOp.Scale(${floatLit(op.x)}, ${floatLit(op.y)})"
            is CssTransformOp.Rotate -> "CssTransformOp.Rotate(${lengthExpr(op.angle)})"
            is CssTransformOp.Skew -> "CssTransformOp.Skew(${lengthExpr(op.x)}, ${lengthExpr(op.y)})"
            is CssTransformOp.Matrix -> "CssTransformOp.Matrix(${floatLit(op.a)}, ${floatLit(op.b)}, ${floatLit(op.c)}, ${floatLit(op.d)}, ${floatLit(op.e)}, ${floatLit(op.f)})"
        }
        fun gridLineLit(line: CssGridLine): String = when (line) {
            is CssGridLine.Auto -> "CssGridLine.Auto"
            is CssGridLine.Index -> "CssGridLine.Index(${line.line})"
            is CssGridLine.Span -> "CssGridLine.Span(${line.count}, ${nullableStr(line.name)})"
            is CssGridLine.Named -> "CssGridLine.Named(${escapeKotlinString(line.name)}, ${line.index ?: "null"})"
        }
        fun gridRepeatLit(rc: CssGridRepeatCount): String = when (rc) {
            is CssGridRepeatCount.AutoFill -> "CssGridRepeatCount.AutoFill"
            is CssGridRepeatCount.AutoFit -> "CssGridRepeatCount.AutoFit"
            is CssGridRepeatCount.Fixed -> "CssGridRepeatCount.Fixed(${rc.count})"
        }
        fun gridTrackLit(t: CssGridTrackSize): String = when (t) {
            is CssGridTrackSize.Fixed -> "CssGridTrackSize.Fixed(${lengthExpr(t.length)})"
            is CssGridTrackSize.MinMax -> "CssGridTrackSize.MinMax(${lengthExpr(t.min)}, ${lengthExpr(t.max)})"
            is CssGridTrackSize.FitContent -> "CssGridTrackSize.FitContent(${lengthExpr(t.limit)})"
            is CssGridTrackSize.Repeat -> "CssGridTrackSize.Repeat(${gridRepeatLit(t.count)}, listOf(${t.tracks.joinToString(", ") { gridTrackLit(it) }}))"
        }
        fun gridTrackListLit(list: CssGridTrackList): String =
            if (list.isNone) "CssGridTrackList.NONE" else "CssGridTrackList(listOf(${list.tracks.joinToString(", ") { gridTrackLit(it) }}), false)"
        fun iterLit(ic: CssIterationCount): String = when (ic) {
            is CssIterationCount.Infinite -> "CssIterationCount.Infinite"
            is CssIterationCount.Finite -> "CssIterationCount.Finite(${floatLit(ic.count)})"
        }
        fun filterLit(f: CssFilter): String =
            "CssFilter(blur = ${f.blur?.let { lengthExpr(it) } ?: "null"}, brightness = ${f.brightness?.let(::floatLit) ?: "null"}, contrast = ${f.contrast?.let(::floatLit) ?: "null"}, grayscale = ${f.grayscale?.let(::floatLit) ?: "null"}, hueRotate = ${f.hueRotate?.let { lengthExpr(it) } ?: "null"}, invert = ${f.invert?.let(::floatLit) ?: "null"}, opacity = ${f.opacity?.let(::floatLit) ?: "null"}, saturate = ${f.saturate?.let(::floatLit) ?: "null"}, sepia = ${f.sepia?.let(::floatLit) ?: "null"}, dropShadow = ${f.dropShadow?.let(::shadowLit) ?: "null"}, isNone = ${f.isNone})"

        fun emitProp(field: String, expr: String, cssProp: CssProperty) {
            sb.appendLine("                $field = $expr")
            if (s.isImportant(cssProp)) {
                sb.appendLine("                markImportant(CssProperty.${cssProp.name}, true)")
            }
        }

        s.backgroundColor?.let { emitProp("backgroundColor", colorLit(it), CssProperty.BACKGROUND_COLOR) }
        s.backgroundImage?.let { emitProp("backgroundImage", bgImageLit(it), CssProperty.BACKGROUND_IMAGE) }
        s.backgroundSize?.let { emitProp("backgroundSize", bgSizeLit(it), CssProperty.BACKGROUND_SIZE) }
        s.backgroundPosition?.let { emitProp("backgroundPosition", bgPosLit(it), CssProperty.BACKGROUND_POSITION) }
        s.backgroundRepeat?.let { emitProp("backgroundRepeat", "com.nexustools.genericui.enums.css.CssBackgroundRepeat.${it.name}", CssProperty.BACKGROUND_REPEAT) }
        s.backgroundAttachment?.let { emitProp("backgroundAttachment", "com.nexustools.genericui.enums.css.CssBackgroundAttachment.${it.name}", CssProperty.BACKGROUND_ATTACHMENT) }
        s.backgroundClip?.let { emitProp("backgroundClip", "com.nexustools.genericui.enums.css.CssBackgroundClip.${it.name}", CssProperty.BACKGROUND_CLIP) }
        s.backgroundOrigin?.let { emitProp("backgroundOrigin", "com.nexustools.genericui.enums.css.CssBackgroundOrigin.${it.name}", CssProperty.BACKGROUND_ORIGIN) }
        s.color?.let { emitProp("color", colorLit(it), CssProperty.COLOR) }
        s.accentColor?.let { emitProp("accentColor", colorLit(it), CssProperty.ACCENT_COLOR) }
        s.opacity?.let { emitProp("opacity", floatLit(it), CssProperty.OPACITY) }

        s.display?.let { emitProp("display", "com.nexustools.genericui.enums.css.CssDisplay.${it.name}", CssProperty.DISPLAY) }
        s.visibility?.let { emitProp("visibility", "com.nexustools.genericui.enums.css.CssVisibility.${it.name}", CssProperty.VISIBILITY) }
        s.position?.let { emitProp("position", "com.nexustools.genericui.enums.css.CssPosition.${it.name}", CssProperty.POSITION) }
        s.top?.let { emitProp("top", lengthExpr(it), CssProperty.TOP) }
        s.right?.let { emitProp("right", lengthExpr(it), CssProperty.RIGHT) }
        s.bottom?.let { emitProp("bottom", lengthExpr(it), CssProperty.BOTTOM) }
        s.left?.let { emitProp("left", lengthExpr(it), CssProperty.LEFT) }
        s.width?.let { emitProp("width", lengthExpr(it), CssProperty.WIDTH) }
        s.height?.let { emitProp("height", lengthExpr(it), CssProperty.HEIGHT) }
        s.minWidth?.let { emitProp("minWidth", lengthExpr(it), CssProperty.MIN_WIDTH) }
        s.minHeight?.let { emitProp("minHeight", lengthExpr(it), CssProperty.MIN_HEIGHT) }
        s.maxWidth?.let { emitProp("maxWidth", lengthExpr(it), CssProperty.MAX_WIDTH) }
        s.maxHeight?.let { emitProp("maxHeight", lengthExpr(it), CssProperty.MAX_HEIGHT) }
        s.margin?.let { emitProp("margin", edgeLit(it), CssProperty.MARGIN) }
        s.marginTop?.let { emitProp("marginTop", lengthExpr(it), CssProperty.MARGIN_TOP) }
        s.marginRight?.let { emitProp("marginRight", lengthExpr(it), CssProperty.MARGIN_RIGHT) }
        s.marginBottom?.let { emitProp("marginBottom", lengthExpr(it), CssProperty.MARGIN_BOTTOM) }
        s.marginLeft?.let { emitProp("marginLeft", lengthExpr(it), CssProperty.MARGIN_LEFT) }
        s.padding?.let { emitProp("padding", edgeLit(it), CssProperty.PADDING) }
        s.paddingTop?.let { emitProp("paddingTop", lengthExpr(it), CssProperty.PADDING_TOP) }
        s.paddingRight?.let { emitProp("paddingRight", lengthExpr(it), CssProperty.PADDING_RIGHT) }
        s.paddingBottom?.let { emitProp("paddingBottom", lengthExpr(it), CssProperty.PADDING_BOTTOM) }
        s.paddingLeft?.let { emitProp("paddingLeft", lengthExpr(it), CssProperty.PADDING_LEFT) }
        s.boxSizing?.let { emitProp("boxSizing", "com.nexustools.genericui.enums.css.CssBoxSizing.${it.name}", CssProperty.BOX_SIZING) }
        s.floatSide?.let { emitProp("floatSide", "com.nexustools.genericui.enums.css.CssFloat.${it.name}", CssProperty.FLOAT) }
        s.clearSide?.let { emitProp("clearSide", "com.nexustools.genericui.enums.css.CssClear.${it.name}", CssProperty.CLEAR) }

        s.borderWidth?.let { emitProp("borderWidth", edgeLit(it), CssProperty.BORDER_WIDTH) }
        s.borderTopWidth?.let { emitProp("borderTopWidth", lengthExpr(it), CssProperty.BORDER_TOP_WIDTH) }
        s.borderRightWidth?.let { emitProp("borderRightWidth", lengthExpr(it), CssProperty.BORDER_RIGHT_WIDTH) }
        s.borderBottomWidth?.let { emitProp("borderBottomWidth", lengthExpr(it), CssProperty.BORDER_BOTTOM_WIDTH) }
        s.borderLeftWidth?.let { emitProp("borderLeftWidth", lengthExpr(it), CssProperty.BORDER_LEFT_WIDTH) }
        s.borderStyle?.let { emitProp("borderStyle", "com.nexustools.genericui.enums.css.CssBorderStyle.${it.name}", CssProperty.BORDER_STYLE) }
        s.borderTopStyle?.let { emitProp("borderTopStyle", "com.nexustools.genericui.enums.css.CssBorderStyle.${it.name}", CssProperty.BORDER_TOP_STYLE) }
        s.borderRightStyle?.let { emitProp("borderRightStyle", "com.nexustools.genericui.enums.css.CssBorderStyle.${it.name}", CssProperty.BORDER_RIGHT_STYLE) }
        s.borderBottomStyle?.let { emitProp("borderBottomStyle", "com.nexustools.genericui.enums.css.CssBorderStyle.${it.name}", CssProperty.BORDER_BOTTOM_STYLE) }
        s.borderLeftStyle?.let { emitProp("borderLeftStyle", "com.nexustools.genericui.enums.css.CssBorderStyle.${it.name}", CssProperty.BORDER_LEFT_STYLE) }
        s.borderColor?.let { emitProp("borderColor", colorLit(it), CssProperty.BORDER_COLOR) }
        s.borderTopColor?.let { emitProp("borderTopColor", colorLit(it), CssProperty.BORDER_TOP_COLOR) }
        s.borderRightColor?.let { emitProp("borderRightColor", colorLit(it), CssProperty.BORDER_RIGHT_COLOR) }
        s.borderBottomColor?.let { emitProp("borderBottomColor", colorLit(it), CssProperty.BORDER_BOTTOM_COLOR) }
        s.borderLeftColor?.let { emitProp("borderLeftColor", colorLit(it), CssProperty.BORDER_LEFT_COLOR) }
        s.borderRadius?.let { emitProp("borderRadius", cornerLit(it), CssProperty.BORDER_RADIUS) }
        s.outlineWidth?.let { emitProp("outlineWidth", lengthExpr(it), CssProperty.OUTLINE_WIDTH) }
        s.outlineStyle?.let { emitProp("outlineStyle", "com.nexustools.genericui.enums.css.CssBorderStyle.${it.name}", CssProperty.OUTLINE_STYLE) }
        s.outlineColor?.let { emitProp("outlineColor", colorLit(it), CssProperty.OUTLINE_COLOR) }
        s.outlineOffset?.let { emitProp("outlineOffset", lengthExpr(it), CssProperty.OUTLINE_OFFSET) }
        s.focusRingColor?.let { sb.appendLine("                focusRingColor = ${colorLit(it)}") }
        s.focusRingWidth?.let { sb.appendLine("                focusRingWidth = ${lengthExpr(it)}") }
        s.boxShadow?.let { emitProp("boxShadow", if (it.isNone) "CssShadowList.NONE" else "CssShadowList(listOf(${it.shadows.joinToString(", ") { sh -> shadowLit(sh) }}), false)", CssProperty.BOX_SHADOW) }
        s.textShadow?.let { emitProp("textShadow", if (it.isNone) "CssShadowList.NONE" else "CssShadowList(listOf(${it.shadows.joinToString(", ") { sh -> shadowLit(sh) }}), false)", CssProperty.TEXT_SHADOW) }

        s.fontFamily?.let { ff ->
            val genExpr = ff.genericFamily?.let { "com.nexustools.genericui.enums.css.CssGenericFontFamily.${it.name}" } ?: "null"
            val fbExpr = if (ff.fallbacks.isEmpty()) "emptyList()" else "listOf(${ff.fallbacks.joinToString(", ") { "com.nexustools.genericui.enums.css.CssGenericFontFamily.${it.name}" }})"
            emitProp("fontFamily", "CssFontFamily(resourceId = null, genericFamily = $genExpr, familyName = ${nullableStr(ff.familyName)}, fallbacks = $fbExpr)", CssProperty.FONT_FAMILY)
        }
        s.fontSize?.let { emitProp("fontSize", lengthExpr(it), CssProperty.FONT_SIZE) }
        s.fontWeight?.let { emitProp("fontWeight", "com.nexustools.genericui.enums.bootstrap.FontWeight.${it.name}", CssProperty.FONT_WEIGHT) }
            ?: s.fontWeightNumeric?.let { emitProp("fontWeightNumeric", it.toString(), CssProperty.FONT_WEIGHT) }
        s.fontStyle?.let { emitProp("fontStyle", "com.nexustools.genericui.enums.css.CssFontStyle.${it.name}", CssProperty.FONT_STYLE) }
        s.lineHeight?.let { emitProp("lineHeight", lengthExpr(it), CssProperty.LINE_HEIGHT) }
        s.letterSpacing?.let { emitProp("letterSpacing", lengthExpr(it), CssProperty.LETTER_SPACING) }
        s.textAlign?.let { emitProp("textAlign", "com.nexustools.genericui.enums.bootstrap.TextAlignment.${it.name}", CssProperty.TEXT_ALIGN) }
        s.textDecoration?.let { emitProp("textDecoration", "com.nexustools.genericui.enums.css.CssTextDecoration.${it.name}", CssProperty.TEXT_DECORATION) }
        s.textTransform?.let { emitProp("textTransform", "com.nexustools.genericui.enums.bootstrap.TextTransform.${it.name}", CssProperty.TEXT_TRANSFORM) }
        s.textOverflow?.let { emitProp("textOverflow", "com.nexustools.genericui.enums.bootstrap.TextOverflow.${it.name}", CssProperty.TEXT_OVERFLOW) }
        s.whiteSpace?.let { emitProp("whiteSpace", "com.nexustools.genericui.enums.css.CssWhiteSpace.${it.name}", CssProperty.WHITE_SPACE) }
        s.wordBreak?.let { emitProp("wordBreak", "com.nexustools.genericui.enums.css.CssWordBreak.${it.name}", CssProperty.WORD_BREAK) }
        s.verticalAlign?.let { emitProp("verticalAlign", "com.nexustools.genericui.enums.css.CssVerticalAlign.${it.name}", CssProperty.VERTICAL_ALIGN) }
        s.textIndent?.let { emitProp("textIndent", lengthExpr(it), CssProperty.TEXT_INDENT) }

        s.flexDirection?.let { emitProp("flexDirection", "com.nexustools.genericui.enums.bootstrap.FlexDirection.${it.name}", CssProperty.FLEX_DIRECTION) }
        s.flexWrap?.let { emitProp("flexWrap", "com.nexustools.genericui.enums.bootstrap.FlexWrap.${it.name}", CssProperty.FLEX_WRAP) }
        s.justifyContent?.let { emitProp("justifyContent", "com.nexustools.genericui.enums.bootstrap.JustifyContent.${it.name}", CssProperty.JUSTIFY_CONTENT) }
        s.alignItems?.let { emitProp("alignItems", "com.nexustools.genericui.enums.bootstrap.AlignItems.${it.name}", CssProperty.ALIGN_ITEMS) }
        s.alignSelf?.let { emitProp("alignSelf", "com.nexustools.genericui.enums.bootstrap.AlignSelf.${it.name}", CssProperty.ALIGN_SELF) }
        s.alignContent?.let { emitProp("alignContent", "com.nexustools.genericui.enums.css.CssAlignContent.${it.name}", CssProperty.ALIGN_CONTENT) }
        s.flexGrow?.let { emitProp("flexGrow", floatLit(it), CssProperty.FLEX_GROW) }
        s.flexShrink?.let { emitProp("flexShrink", floatLit(it), CssProperty.FLEX_SHRINK) }
        s.flexBasis?.let { emitProp("flexBasis", lengthExpr(it), CssProperty.FLEX_BASIS) }
        s.order?.let { emitProp("order", it.toString(), CssProperty.ORDER) }
        s.gap?.let { emitProp("gap", lengthExpr(it), CssProperty.GAP) }
        s.rowGap?.let { emitProp("rowGap", lengthExpr(it), CssProperty.ROW_GAP) }
        s.columnGap?.let { emitProp("columnGap", lengthExpr(it), CssProperty.COLUMN_GAP) }

        s.gridTemplateColumns?.let { emitProp("gridTemplateColumns", gridTrackListLit(it), CssProperty.GRID_TEMPLATE_COLUMNS) }
        s.gridTemplateRows?.let { emitProp("gridTemplateRows", gridTrackListLit(it), CssProperty.GRID_TEMPLATE_ROWS) }
        s.gridTemplateAreas?.let { areas ->
            val expr = if (areas.isNone) {
                "CssGridTemplateAreas.NONE"
            } else {
                val rowsExpr = areas.rows.joinToString(", ") { row -> "listOf(${row.joinToString(", ") { nullableStr(it) }})" }
                "CssGridTemplateAreas(listOf($rowsExpr), false)"
            }
            emitProp("gridTemplateAreas", expr, CssProperty.GRID_TEMPLATE_AREAS)
        }
        s.gridArea?.let { ga ->
            val expr = when (ga) {
                is CssGridArea.Named -> "CssGridArea.Named(${escapeKotlinString(ga.name)})"
                is CssGridArea.Lines -> "CssGridArea.Lines(${gridLineLit(ga.rowStart)}, ${ga.columnStart?.let(::gridLineLit) ?: "null"}, ${ga.rowEnd?.let(::gridLineLit) ?: "null"}, ${ga.columnEnd?.let(::gridLineLit) ?: "null"})"
            }
            emitProp("gridArea", expr, CssProperty.GRID_AREA)
        }
        s.gridColumn?.let { emitProp("gridColumn", "CssGridPlacement(${gridLineLit(it.start)}, ${it.end?.let(::gridLineLit) ?: "null"})", CssProperty.GRID_COLUMN) }
        s.gridColumnStart?.let { emitProp("gridColumnStart", gridLineLit(it), CssProperty.GRID_COLUMN_START) }
        s.gridColumnEnd?.let { emitProp("gridColumnEnd", gridLineLit(it), CssProperty.GRID_COLUMN_END) }
        s.gridRow?.let { emitProp("gridRow", "CssGridPlacement(${gridLineLit(it.start)}, ${it.end?.let(::gridLineLit) ?: "null"})", CssProperty.GRID_ROW) }
        s.gridRowStart?.let { emitProp("gridRowStart", gridLineLit(it), CssProperty.GRID_ROW_START) }
        s.gridRowEnd?.let { emitProp("gridRowEnd", gridLineLit(it), CssProperty.GRID_ROW_END) }
        s.gridAutoFlow?.let { emitProp("gridAutoFlow", "com.nexustools.genericui.enums.css.CssGridAutoFlow.${it.name}", CssProperty.GRID_AUTO_FLOW) }
        s.gridAutoRows?.let { emitProp("gridAutoRows", gridTrackListLit(it), CssProperty.GRID_AUTO_ROWS) }
        s.gridAutoColumns?.let { emitProp("gridAutoColumns", gridTrackListLit(it), CssProperty.GRID_AUTO_COLUMNS) }
        s.justifyItems?.let { emitProp("justifyItems", "com.nexustools.genericui.enums.css.CssJustifyItems.${it.name}", CssProperty.JUSTIFY_ITEMS) }
        s.justifySelf?.let { emitProp("justifySelf", "com.nexustools.genericui.enums.css.CssJustifySelf.${it.name}", CssProperty.JUSTIFY_SELF) }

        s.overflow?.let { emitProp("overflow", "com.nexustools.genericui.enums.bootstrap.OverflowBehavior.${it.name}", CssProperty.OVERFLOW) }
        s.overflowX?.let { emitProp("overflowX", "com.nexustools.genericui.enums.bootstrap.OverflowBehavior.${it.name}", CssProperty.OVERFLOW_X) }
        s.overflowY?.let { emitProp("overflowY", "com.nexustools.genericui.enums.bootstrap.OverflowBehavior.${it.name}", CssProperty.OVERFLOW_Y) }
        s.cursor?.let { cur ->
            val expr = when (cur) {
                is CssCursor -> "com.nexustools.genericui.enums.css.CssCursor.${cur.name}"
                is CssCustomCursor -> "CssCustomCursor(resourceId = null, imageBuffer = null, svgMarkup = ${nullableStr(cur.svgMarkup)}, urlOrPath = ${nullableStr(cur.urlOrPath)}, widthPx = ${cur.widthPx}, heightPx = ${cur.heightPx}, hotspotX = ${cur.hotspotX}, hotspotY = ${cur.hotspotY}, fallback = com.nexustools.genericui.enums.css.CssCursor.${cur.fallback.name})"
                else -> "com.nexustools.genericui.enums.css.CssCursor.AUTO"
            }
            emitProp("cursor", expr, CssProperty.CURSOR)
        }
        s.pointerEvents?.let { emitProp("pointerEvents", "com.nexustools.genericui.enums.css.CssPointerEvents.${it.name}", CssProperty.POINTER_EVENTS) }
        s.userSelect?.let { emitProp("userSelect", "com.nexustools.genericui.enums.css.CssUserSelect.${it.name}", CssProperty.USER_SELECT) }
        s.objectFit?.let { emitProp("objectFit", "com.nexustools.genericui.enums.ui.ObjectFit.${it.name}", CssProperty.OBJECT_FIT) }
        s.aspectRatio?.let { emitProp("aspectRatio", "CssAspectRatio(${floatLit(it.widthRatio)}, ${floatLit(it.heightRatio)}, ${it.isAuto})", CssProperty.ASPECT_RATIO) }
        s.zIndex?.let { emitProp("zIndex", it.toString(), CssProperty.Z_INDEX) }
        s.transform?.let { tr ->
            val expr = if (tr.operations.isEmpty()) "CssTransform.IDENTITY" else "CssTransform(listOf(${tr.operations.joinToString(", ") { transformOpLit(it) }}))"
            emitProp("transform", expr, CssProperty.TRANSFORM)
        }
        s.transformOrigin?.let { emitProp("transformOrigin", bgPosLit(it), CssProperty.TRANSFORM_ORIGIN) }
        s.transitions?.let { list ->
            val expr = if (list.isEmpty()) "emptyList()" else "listOf(${list.joinToString(", ") { t -> "CssTransitionSpec(${transPropLit(t.property)}, ${lengthExpr(t.duration)}, ${timingLit(t.timingFunction)}, ${lengthExpr(t.delay)})" }})"
            emitProp("transitions", expr, CssProperty.TRANSITION)
        }
        s.transitionProperties?.let { list ->
            emitProp("transitionProperties", "listOf(${list.joinToString(", ") { transPropLit(it) }})", CssProperty.TRANSITION_PROPERTY)
        }
        s.transitionDurations?.let { list ->
            emitProp("transitionDurations", "listOf(${list.joinToString(", ") { lengthExpr(it) }})", CssProperty.TRANSITION_DURATION)
        }
        s.transitionTimingFunctions?.let { list ->
            emitProp("transitionTimingFunctions", "listOf(${list.joinToString(", ") { timingLit(it) }})", CssProperty.TRANSITION_TIMING_FUNCTION)
        }
        s.transitionDelays?.let { list ->
            emitProp("transitionDelays", "listOf(${list.joinToString(", ") { lengthExpr(it) }})", CssProperty.TRANSITION_DELAY)
        }
        s.animations?.let { list ->
            val expr = if (list.isEmpty()) {
                "emptyList()"
            } else {
                "listOf(${list.joinToString(", ") { a ->
                    "CssAnimationSpec(name = ${escapeKotlinString(a.name)}, duration = ${lengthExpr(a.duration)}, timingFunction = ${timingLit(a.timingFunction)}, delay = ${lengthExpr(a.delay)}, iterationCount = ${iterLit(a.iterationCount)}, direction = com.nexustools.genericui.enums.css.CssAnimationDirection.${a.direction.name}, fillMode = com.nexustools.genericui.enums.css.CssAnimationFillMode.${a.fillMode.name}, playState = com.nexustools.genericui.enums.css.CssAnimationPlayState.${a.playState.name})"
                }})"
            }
            emitProp("animations", expr, CssProperty.ANIMATION)
        }
        s.animationNames?.let { list ->
            emitProp("animationNames", "listOf(${list.joinToString(", ") { escapeKotlinString(it) }})", CssProperty.ANIMATION_NAME)
        }
        s.animationDurations?.let { list ->
            emitProp("animationDurations", "listOf(${list.joinToString(", ") { lengthExpr(it) }})", CssProperty.ANIMATION_DURATION)
        }
        s.animationTimingFunctions?.let { list ->
            emitProp("animationTimingFunctions", "listOf(${list.joinToString(", ") { timingLit(it) }})", CssProperty.ANIMATION_TIMING_FUNCTION)
        }
        s.animationDelays?.let { list ->
            emitProp("animationDelays", "listOf(${list.joinToString(", ") { lengthExpr(it) }})", CssProperty.ANIMATION_DELAY)
        }
        s.animationIterationCounts?.let { list ->
            emitProp("animationIterationCounts", "listOf(${list.joinToString(", ") { iterLit(it) }})", CssProperty.ANIMATION_ITERATION_COUNT)
        }
        s.animationDirections?.let { list ->
            emitProp("animationDirections", "listOf(${list.joinToString(", ") { "com.nexustools.genericui.enums.css.CssAnimationDirection.${it.name}" }})", CssProperty.ANIMATION_DIRECTION)
        }
        s.animationFillModes?.let { list ->
            emitProp("animationFillModes", "listOf(${list.joinToString(", ") { "com.nexustools.genericui.enums.css.CssAnimationFillMode.${it.name}" }})", CssProperty.ANIMATION_FILL_MODE)
        }
        s.animationPlayStates?.let { list ->
            emitProp("animationPlayStates", "listOf(${list.joinToString(", ") { "com.nexustools.genericui.enums.css.CssAnimationPlayState.${it.name}" }})", CssProperty.ANIMATION_PLAY_STATE)
        }
        s.filter?.let { emitProp("filter", filterLit(it), CssProperty.FILTER) }
        s.backdropFilter?.let { emitProp("backdropFilter", filterLit(it), CssProperty.BACKDROP_FILTER) }
        s.listStyleType?.let { emitProp("listStyleType", "com.nexustools.genericui.enums.css.CssListStyleType.${it.name}", CssProperty.LIST_STYLE_TYPE) }
        s.content?.let { cv ->
            val expr = when (cv) {
                is CssContentValue.Normal -> "CssContentValue.Normal"
                is CssContentValue.None -> "CssContentValue.None"
                is CssContentValue.Text -> "CssContentValue.Text(${escapeKotlinString(cv.text)})"
                is CssContentValue.Attr -> "CssContentValue.Attr(${escapeKotlinString(cv.attributeName)})"
                is CssContentValue.Counter -> "CssContentValue.Counter(${escapeKotlinString(cv.counterName)}, ${cv.style?.let { "com.nexustools.genericui.enums.css.CssListStyleType.${it.name}" } ?: "null"})"
            }
            emitProp("content", expr, CssProperty.CONTENT)
        }
        s.borderCollapse?.let { emitProp("borderCollapse", "com.nexustools.genericui.enums.css.CssBorderCollapse.${it.name}", CssProperty.BORDER_COLLAPSE) }
        s.borderSpacing?.let { emitProp("borderSpacing", lengthExpr(it), CssProperty.BORDER_SPACING) }
    }

    fun parseSelectorSegments(selector: String): List<CompiledSelectorSegment> =
        CompiledSelectorSegment.parseChain(selector)

    private fun escapeKotlinString(value: String): String {
        val sb = StringBuilder("\"")
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '$' -> sb.append("\\$")
                else -> sb.append(ch)
            }
        }
        sb.append("\"")
        return sb.toString()
    }
}
