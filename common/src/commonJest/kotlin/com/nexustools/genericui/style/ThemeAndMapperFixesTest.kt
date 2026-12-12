package com.nexustools.genericui.style

import com.nexustools.genericui.component.action.styled.StyledButton
import com.nexustools.genericui.component.layout.Container
import com.nexustools.genericui.component.media.Image
import com.nexustools.genericui.enums.bootstrap.BootstrapType
import com.nexustools.genericui.enums.ui.ThemeMode
import com.nexustools.genericui.style.color.RgbaColor
import com.nexustools.genericui.style.css.StyledVisualSpec
import com.nexustools.genericui.style.mapper.BootstrapClassMapper
import com.nexustools.genericui.style.mapper.BootstrapStyleSnapshot
import com.nexustools.genericui.style.theme.SystemThemeDetector
import com.nexustools.genericui.style.theme.ThemeColorSet
import com.nexustools.genericui.style.theme.ThemeConfig
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val themeAndMapperFixesSuite: JestSuiteNode = jestSuite("ThemeAndMapperFixesTest") {

    it("ThemeConfig avoids top-level light leakage into dark mode and emits clean scoped Bootstrap 5.3 CSS") {
        val cfg = ThemeConfig(
            mode = ThemeMode.AUTO,
            colors = ThemeColorSet(
                primary = RgbaColor(232, 93, 120),
                background = RgbaColor(255, 255, 255),
                onBackground = RgbaColor(33, 37, 41),
                surface = RgbaColor(248, 249, 250),
                onSurface = RgbaColor(33, 37, 41)
            ),
            darkColors = ThemeColorSet(
                primary = RgbaColor(255, 126, 150),
                secondary = RgbaColor(142, 122, 134),
                surface = RgbaColor(27, 32, 43)
            )
        )

        val darkEff = cfg.resolveEffectiveColors(isDark = true)
        expect(darkEff.background).toBeNull()
        expect(darkEff.surface).toEqual(RgbaColor(27, 32, 43))
        expect(darkEff.onSurface).toBeNull()

        val css = cfg.generateWebBootstrapOverrideCss()
        expect(css.contains(":root, [data-bs-theme=\"light\"] .")).toBe(false)
        expect(css.contains("color-scheme: light;")).toBe(true)
        expect(css.contains("color-scheme: dark;")).toBe(true)
        expect(css.contains("--bs-modal-bg:")).toBe(true)
        expect(css.contains("--bs-card-bg:")).toBe(true)
        expect(css.contains("--bs-dropdown-bg:")).toBe(true)
        expect(css.contains("--bs-popover-bg:")).toBe(true)
        expect(css.contains("--bs-table-bg:")).toBe(true)
        expect(css.contains("  background-color: #")).toBe(false)
        expect(css.contains("  border-color: #")).toBe(false)

        val darkStart = css.indexOf("[data-bs-theme=\"dark\"] {")
        val darkCss = css.substring(darkStart)
        // Dark primary #FF7E96 has luminance > 0.30 -> #121212
        expect(darkCss.contains("--bs-btn-color: #121212;")).toBe(true)
        // Dark .btn-outline-secondary uses light text color & border rather than dim secondary
        expect(darkCss.contains("[data-bs-theme=\"dark\"] .btn-outline-secondary")).toBe(true)
        expect(darkCss.contains("--bs-btn-color: #f8f9fa;")).toBe(true)
        expect(darkCss.contains("--bs-btn-border-color: #495057;")).toBe(true)
        // Dark alert mixes toward dark surface (#1b202b), not white
        expect(darkCss.contains("--bs-alert-bg: #")).toBe(true)
        expect(darkCss.contains("--bs-alert-bg: #ffd")).toBe(false)
    }

    it("BootstrapClassMapper handles styled-btn outline variants and multi-token prefixes") {
        val styledOutline = BootstrapClassMapper.toClassString(
            BootstrapStyleSnapshot(
                componentPrefix = "styled-btn",
                type = BootstrapType.PRIMARY,
                outline = true
            )
        )
        expect(styledOutline).toEqual("styled-btn styled-btn-outline-primary")
        val parsedStyled = BootstrapClassMapper.fromClassString(styledOutline, componentPrefix = "styled-btn")
        expect(parsedStyled.type).toEqual(BootstrapType.PRIMARY)
        expect(parsedStyled.outline).toBe(true)

        val alertClasses = BootstrapClassMapper.toClassString(
            BootstrapStyleSnapshot(
                componentPrefix = "alert alert-dismissible",
                type = BootstrapType.INFO
            )
        )
        expect(alertClasses).toEqual("alert alert-info alert-dismissible")
        expect(alertClasses.contains("alert-dismissible-info")).toBe(false)
        val parsedAlert = BootstrapClassMapper.fromClassString(alertClasses, componentPrefix = "alert alert-dismissible")
        expect(parsedAlert.type).toEqual(BootstrapType.INFO)
        expect(parsedAlert.customClasses.isEmpty()).toBe(true)
    }

    it("StyledVisualSpec uses TRANSPARENT for outline background and StyledButton honors ancestor dark theme") {
        val outlineSpec = StyledVisualSpec.fromComponentAndComputed(
            componentStyle = null,
            computedStyle = null,
            snapshot = BootstrapStyleSnapshot(
                componentPrefix = "styled-btn",
                type = BootstrapType.PRIMARY,
                outline = true
            ),
            darkTheme = false
        )
        expect(outlineSpec.backgroundColor).toEqual(RgbaColor.TRANSPARENT)

        val prevOverride = SystemThemeDetector.overrideDetectedTheme
        try {
            SystemThemeDetector.overrideDetectedTheme = ThemeMode.LIGHT
            val darkOverlay = Container("hud").apply {
                setAttribute("data-bs-theme", "dark")
            }
            val iconBtn = StyledButton(
                image = Image("res://drawable/play.svg"),
                text = "",
                type = BootstrapType.NONE
            ).apply {
                tintImageToTheme = true
            }
            darkOverlay.addChild(iconBtn)

            val resolved = iconBtn.resolveBaseVisualSpec()
            expect(resolved.textColor).toEqual(RgbaColor(242, 245, 250, 255))
        } finally {
            SystemThemeDetector.overrideDetectedTheme = prevOverride
        }
    }
}
