package com.nexustools.genericui.style.css

/**
 * Concise Kotlin DSL extensions constructing strongly-typed [CssLength] values from [Number] literals
 * (e.g., `16.dp`, `100.percent - 24.dp`, `1.5.rem`, `45.deg`, `250.ms`).
 */
val Number.px: CssLength get() = CssLength.px(this)
val Number.dp: CssLength get() = CssLength.dp(this)
val Number.sp: CssLength get() = CssLength.sp(this)
val Number.pt: CssLength get() = CssLength.pt(this)
val Number.percent: CssLength get() = CssLength.percent(this)
val Number.em: CssLength get() = CssLength.em(this)
val Number.rem: CssLength get() = CssLength.rem(this)
val Number.vw: CssLength get() = CssLength.vw(this)
val Number.vh: CssLength get() = CssLength.vh(this)
val Number.vmin: CssLength get() = CssLength.vmin(this)
val Number.vmax: CssLength get() = CssLength.vmax(this)
val Number.ch: CssLength get() = CssLength.ch(this)
val Number.ex: CssLength get() = CssLength.ex(this)
val Number.fr: CssLength get() = CssLength.fr(this)
val Number.deg: CssLength get() = CssLength.deg(this)
val Number.rad: CssLength get() = CssLength.rad(this)
val Number.turn: CssLength get() = CssLength.turn(this)
val Number.ms: CssLength get() = CssLength.ms(this)
val Number.s: CssLength get() = CssLength.s(this)
