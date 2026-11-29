package com.nexustools.genericui.style.css

import com.nexustools.genericui.enums.css.CssUnit

/**
 * Strongly-typed, operation-order-preserving W3C CSS `transform` representation
 * (`translate`, `scale`, `rotate`, `skew`, `matrix`) retaining exact [CssLength] units.
 */
data class CssTransform(
    val operations: List<CssTransformOp> = emptyList()
) : CssValue {

    val isIdentity: Boolean
        get() = operations.isEmpty()

    /**
     * Composes all [operations] in W3C left-to-right order into a 2D [AffineMatrix2D]
     * using [refWidthPx] / [refHeightPx] as percentage reference bases for `translateX` / `translateY`.
     */
    fun toAffineMatrix2D(
        refWidthPx: Float = 0f,
        refHeightPx: Float = 0f,
        ctx: CssResolveContext = CssResolveContext()
    ): AffineMatrix2D {
        if (operations.isEmpty()) return AffineMatrix2D.IDENTITY
        val xCtx = ctx.copy(referenceBasisPx = refWidthPx)
        val yCtx = ctx.copy(referenceBasisPx = refHeightPx)
        var acc = AffineMatrix2D.IDENTITY
        for (op in operations) {
            val m = when (op) {
                is CssTransformOp.Translate -> {
                    val dx = op.x.resolvePx(xCtx) ?: 0f
                    val dy = op.y.resolvePx(yCtx) ?: 0f
                    AffineMatrix2D.translate(dx, dy)
                }
                is CssTransformOp.Scale -> AffineMatrix2D.scale(op.x, op.y)
                is CssTransformOp.Rotate -> AffineMatrix2D.rotateRad(op.angle.resolveRadians() ?: 0f)
                is CssTransformOp.Skew -> {
                    val rx = op.x.resolveRadians() ?: 0f
                    val ry = op.y.resolveRadians() ?: 0f
                    AffineMatrix2D.skewRad(rx, ry)
                }
                is CssTransformOp.Matrix -> AffineMatrix2D(op.a, op.b, op.c, op.d, op.e, op.f)
            }
            acc = acc * m
        }
        return acc
    }

    /**
     * Resolves total `(tx, ty)` translation in pixels for a box of size `[widthPx] x [heightPx]`.
     */
    fun resolveTranslationPx(
        widthPx: Int,
        heightPx: Int,
        ctx: CssResolveContext = CssResolveContext()
    ): Pair<Float, Float> {
        val m = toAffineMatrix2D(widthPx.toFloat(), heightPx.toFloat(), ctx)
        return m.tx to m.ty
    }

    /**
     * Computes combined `(scaleX, scaleY)` factors from [operations].
     */
    fun resolveScale(): Pair<Float, Float> {
        var sx = 1f
        var sy = 1f
        for (op in operations) {
            when (op) {
                is CssTransformOp.Scale -> {
                    sx *= op.x
                    sy *= op.y
                }
                is CssTransformOp.Matrix -> {
                    sx *= op.a
                    sy *= op.d
                }
                else -> Unit
            }
        }
        return sx to sy
    }

    /**
     * Interpolates toward [target] at normalized progress [progress] (`0f..1f`), preserving units
     * when operation chains match and falling back to matrix interpolation otherwise.
     */
    fun interpolateTo(
        target: CssTransform,
        progress: Float,
        refWidthPx: Float = 0f,
        refHeightPx: Float = 0f,
        ctx: CssResolveContext = CssResolveContext()
    ): CssTransform {
        val t = progress.coerceIn(0f, 1f)
        if (t <= 0f) return this
        if (t >= 1f) return target

        if (operations.isEmpty() || target.operations.isEmpty()) {
            val fromOps = if (operations.isEmpty()) target.operations.map(::identityForOp) else operations
            val toOps = if (target.operations.isEmpty()) operations.map(::identityForOp) else target.operations
            return interpolateMatchingOps(fromOps, toOps, t, refWidthPx, refHeightPx, ctx)
                ?: interpolateMatrices(target, t, refWidthPx, refHeightPx, ctx)
        }

        return interpolateMatchingOps(operations, target.operations, t, refWidthPx, refHeightPx, ctx)
            ?: interpolateMatrices(target, t, refWidthPx, refHeightPx, ctx)
    }

    private fun identityForOp(op: CssTransformOp): CssTransformOp = when (op) {
        is CssTransformOp.Translate -> CssTransformOp.Translate(
            CssLength(0f, op.x.unit),
            CssLength(0f, op.y.unit)
        )
        is CssTransformOp.Scale -> CssTransformOp.Scale(1f, 1f)
        is CssTransformOp.Rotate -> CssTransformOp.Rotate(CssLength(0f, op.angle.unit))
        is CssTransformOp.Skew -> CssTransformOp.Skew(
            CssLength(0f, op.x.unit),
            CssLength(0f, op.y.unit)
        )
        is CssTransformOp.Matrix -> CssTransformOp.Matrix(1f, 0f, 0f, 1f, 0f, 0f)
    }

    private fun interpolateMatchingOps(
        fromOps: List<CssTransformOp>,
        toOps: List<CssTransformOp>,
        t: Float,
        refWidthPx: Float,
        refHeightPx: Float,
        ctx: CssResolveContext
    ): CssTransform? {
        if (fromOps.size != toOps.size) return null
        val out = ArrayList<CssTransformOp>(fromOps.size)
        for (i in fromOps.indices) {
            val a = fromOps[i]
            val b = toOps[i]
            val interpolated = when {
                a is CssTransformOp.Translate && b is CssTransformOp.Translate -> {
                    val ix = interpolateLength(a.x, b.x, t, refWidthPx, ctx) ?: return null
                    val iy = interpolateLength(a.y, b.y, t, refHeightPx, ctx) ?: return null
                    CssTransformOp.Translate(ix, iy)
                }
                a is CssTransformOp.Scale && b is CssTransformOp.Scale ->
                    CssTransformOp.Scale(lerp(a.x, b.x, t), lerp(a.y, b.y, t))
                a is CssTransformOp.Rotate && b is CssTransformOp.Rotate -> {
                    val da = a.angle.resolveDegrees() ?: return null
                    val db = b.angle.resolveDegrees() ?: return null
                    if (a.angle.unit == b.angle.unit && a.angle.calc == null && b.angle.calc == null) {
                        CssTransformOp.Rotate(CssLength(lerp(a.angle.value, b.angle.value, t), a.angle.unit))
                    } else {
                        CssTransformOp.Rotate(CssLength.deg(lerp(da, db, t)))
                    }
                }
                a is CssTransformOp.Skew && b is CssTransformOp.Skew -> {
                    val ax = a.x.resolveDegrees() ?: return null
                    val bx = b.x.resolveDegrees() ?: return null
                    val ay = a.y.resolveDegrees() ?: return null
                    val by = b.y.resolveDegrees() ?: return null
                    CssTransformOp.Skew(CssLength.deg(lerp(ax, bx, t)), CssLength.deg(lerp(ay, by, t)))
                }
                a is CssTransformOp.Matrix && b is CssTransformOp.Matrix ->
                    CssTransformOp.Matrix(
                        lerp(a.a, b.a, t),
                        lerp(a.b, b.b, t),
                        lerp(a.c, b.c, t),
                        lerp(a.d, b.d, t),
                        lerp(a.e, b.e, t),
                        lerp(a.f, b.f, t)
                    )
                else -> return null
            }
            out.add(interpolated)
        }
        return CssTransform(out)
    }

    private fun interpolateLength(
        a: CssLength,
        b: CssLength,
        t: Float,
        refPx: Float,
        ctx: CssResolveContext
    ): CssLength? {
        if (a.calc == null && b.calc == null) {
            if (a.unit == b.unit) {
                return CssLength(lerp(a.value, b.value, t), a.unit)
            }
            if (a.value == 0f) return CssLength(lerp(0f, b.value, t), b.unit)
            if (b.value == 0f) return CssLength(lerp(a.value, 0f, t), a.unit)
        }
        val resolvedCtx = ctx.copy(referenceBasisPx = refPx)
        val ap = a.resolvePx(resolvedCtx) ?: return null
        val bp = b.resolvePx(resolvedCtx) ?: return null
        return CssLength.px(lerp(ap, bp, t))
    }

    private fun interpolateMatrices(
        target: CssTransform,
        t: Float,
        refWidthPx: Float,
        refHeightPx: Float,
        ctx: CssResolveContext
    ): CssTransform {
        val m1 = toAffineMatrix2D(refWidthPx, refHeightPx, ctx)
        val m2 = target.toAffineMatrix2D(refWidthPx, refHeightPx, ctx)
        return CssTransform(
            listOf(
                CssTransformOp.Matrix(
                    a = lerp(m1.a, m2.a, t),
                    b = lerp(m1.b, m2.b, t),
                    c = lerp(m1.c, m2.c, t),
                    d = lerp(m1.d, m2.d, t),
                    e = lerp(m1.tx, m2.tx, t),
                    f = lerp(m1.ty, m2.ty, t)
                )
            )
        )
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    companion object {
        val IDENTITY = CssTransform(emptyList())

        fun of(vararg ops: CssTransformOp): CssTransform =
            if (ops.isEmpty()) IDENTITY else CssTransform(ops.toList())

        fun translate(x: CssLength, y: CssLength = CssLength.ZERO): CssTransform =
            CssTransform(listOf(CssTransformOp.Translate(x, y)))

        fun scale(x: Float, y: Float = x): CssTransform =
            CssTransform(listOf(CssTransformOp.Scale(x, y)))

        fun rotate(angle: CssLength): CssTransform =
            CssTransform(listOf(CssTransformOp.Rotate(angle)))

        fun skew(x: CssLength, y: CssLength = CssLength.ZERO): CssTransform =
            CssTransform(listOf(CssTransformOp.Skew(x, y)))

        fun matrix(a: Float, b: Float, c: Float, d: Float, e: Float, f: Float): CssTransform =
            CssTransform(listOf(CssTransformOp.Matrix(a, b, c, d, e, f)))

        /**
         * Parses a CSS `transform` declaration preserving exact operation order and [CssLength] units,
         * or returns `null` if blank or invalid.
         */
        fun parse(raw: String?): CssTransform? {
            if (raw.isNullOrBlank()) return null
            val cleaned = raw.replace("!important", "", ignoreCase = true).trim()
            if (cleaned.isEmpty()) return null
            if (cleaned.equals("none", ignoreCase = true)) return IDENTITY

            val ops = ArrayList<CssTransformOp>(4)
            var idx = 0
            while (idx < cleaned.length) {
                while (idx < cleaned.length && cleaned[idx].isWhitespace()) idx++
                if (idx >= cleaned.length) break
                val nameStart = idx
                while (idx < cleaned.length && (cleaned[idx].isLetterOrDigit() || cleaned[idx] == '-' || cleaned[idx] == '_')) {
                    idx++
                }
                if (idx == nameStart) return null
                val fnName = cleaned.substring(nameStart, idx).lowercase()
                while (idx < cleaned.length && cleaned[idx].isWhitespace()) idx++
                if (idx >= cleaned.length || cleaned[idx] != '(') return null
                idx++ // '('
                val argStart = idx
                var depth = 1
                while (idx < cleaned.length && depth > 0) {
                    when (cleaned[idx]) {
                        '(' -> depth++
                        ')' -> depth--
                    }
                    idx++
                }
                if (depth != 0) return null
                val rawArgs = cleaned.substring(argStart, idx - 1)
                val args = splitTopLevelCommas(rawArgs)
                when (fnName) {
                    "translate", "translate3d" -> {
                        val x = args.getOrNull(0)?.let { CssLength.parse(it) } ?: return null
                        val y = if (args.size >= 2) (CssLength.parse(args[1]) ?: return null) else CssLength.ZERO
                        ops.add(CssTransformOp.Translate(x, y))
                    }
                    "translatex" -> {
                        val x = args.getOrNull(0)?.let { CssLength.parse(it) } ?: return null
                        ops.add(CssTransformOp.Translate(x, CssLength.ZERO))
                    }
                    "translatey" -> {
                        val y = args.getOrNull(0)?.let { CssLength.parse(it) } ?: return null
                        ops.add(CssTransformOp.Translate(CssLength.ZERO, y))
                    }
                    "scale", "scale3d" -> {
                        val sx = args.getOrNull(0)?.toFloatOrNull() ?: return null
                        val sy = if (args.size >= 2) (args[1].toFloatOrNull() ?: return null) else sx
                        ops.add(CssTransformOp.Scale(sx, sy))
                    }
                    "scalex" -> {
                        val sx = args.getOrNull(0)?.toFloatOrNull() ?: return null
                        ops.add(CssTransformOp.Scale(sx, 1f))
                    }
                    "scaley" -> {
                        val sy = args.getOrNull(0)?.toFloatOrNull() ?: return null
                        ops.add(CssTransformOp.Scale(1f, sy))
                    }
                    "rotate", "rotatez" -> {
                        val angle = args.getOrNull(0)?.let { CssLength.parseAngle(it) } ?: return null
                        ops.add(CssTransformOp.Rotate(angle))
                    }
                    "skew" -> {
                        val x = args.getOrNull(0)?.let { CssLength.parseAngle(it) } ?: return null
                        val y = if (args.size >= 2) (CssLength.parseAngle(args[1]) ?: return null) else CssLength.deg(0f)
                        ops.add(CssTransformOp.Skew(x, y))
                    }
                    "skewx" -> {
                        val x = args.getOrNull(0)?.let { CssLength.parseAngle(it) } ?: return null
                        ops.add(CssTransformOp.Skew(x, CssLength.deg(0f)))
                    }
                    "skewy" -> {
                        val y = args.getOrNull(0)?.let { CssLength.parseAngle(it) } ?: return null
                        ops.add(CssTransformOp.Skew(CssLength.deg(0f), y))
                    }
                    "matrix" -> {
                        if (args.size < 6) return null
                        val a = args[0].toFloatOrNull() ?: return null
                        val b = args[1].toFloatOrNull() ?: return null
                        val c = args[2].toFloatOrNull() ?: return null
                        val d = args[3].toFloatOrNull() ?: return null
                        val e = args[4].toFloatOrNull() ?: return null
                        val f = args[5].toFloatOrNull() ?: return null
                        ops.add(CssTransformOp.Matrix(a, b, c, d, e, f))
                    }
                    else -> return null
                }
            }
            return if (ops.isEmpty()) null else CssTransform(ops)
        }

        private fun splitTopLevelCommas(raw: String): List<String> {
            val out = mutableListOf<String>()
            var depth = 0
            var start = 0
            for (i in raw.indices) {
                when (raw[i]) {
                    '(' -> depth++
                    ')' -> if (depth > 0) depth--
                    ',' -> if (depth == 0) {
                        val part = raw.substring(start, i).trim()
                        if (part.isNotEmpty()) out.add(part)
                        start = i + 1
                    }
                }
            }
            val tail = raw.substring(start).trim()
            if (tail.isNotEmpty()) out.add(tail)
            return out
        }
    }
}
