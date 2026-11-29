package com.nexustools.genericui.style

import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.style.css.BackendStyleMask
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite

@JestSuite
val backendStyleMaskSuite: JestSuiteNode = jestSuite("BackendStyleMaskTest") {

    it("testConcreteBitsAndAllMatchBackendTargetEntries") {

        expect(BackendStyleMask.NONE).toEqual(0)
        expect(BackendStyleMask.ALL).toEqual(0x3FF)
        expect(BackendStyleMask.WINDOWS).toEqual(1 shl 0)
        expect(BackendStyleMask.MACOS).toEqual(1 shl 1)
        expect(BackendStyleMask.GTK).toEqual(1 shl 2)
        expect(BackendStyleMask.KDE).toEqual(1 shl 3)
        expect(BackendStyleMask.SWING).toEqual(1 shl 4)
        expect(BackendStyleMask.CURSES).toEqual(1 shl 9)
        expect(BackendStyleMask.TERMINAL).toEqual(BackendStyleMask.CURSES)
        expect(BackendStyleMask.ANDROID).toEqual(1 shl 5)
        expect(BackendStyleMask.IOS).toEqual(1 shl 6)
        expect(BackendStyleMask.IPADOS).toEqual(1 shl 7)
        expect(BackendStyleMask.WEB).toEqual(1 shl 8)

        var union = 0
        val seenBits = mutableSetOf<Int>()
        for (target in BackendTarget.entries) {
            val bit = BackendStyleMask.bitFor(target)
            expect(bit.countOneBits()).toEqual(1)
            expect(seenBits.add(bit)).toBe(true)
            union = union or bit
        }
        expect(union).toEqual(BackendStyleMask.ALL)
        expect(BackendTarget.entries.size).toEqual(10)

    }


    it("testAllThirteenGroupsMatchBackendTargetPropertiesOneToOne") {

        fun maskFromPredicate(predicate: (BackendTarget) -> Boolean): Int =
            BackendTarget.entries.filter(predicate).fold(0) { acc, t -> acc or BackendStyleMask.bitFor(t) }

        expect(BackendStyleMask.SYSTEM).toEqual(maskFromPredicate { it.isSystem })
        expect(BackendStyleMask.DESKTOP).toEqual(maskFromPredicate { it.isDesktop })
        expect(BackendStyleMask.NATIVE_DESKTOP).toEqual(maskFromPredicate { it.isNativeDesktop })
        expect(BackendStyleMask.LINUX).toEqual(maskFromPredicate { it.isLinux })
        expect(BackendStyleMask.MOBILE).toEqual(maskFromPredicate { it.isMobile })
        expect(BackendStyleMask.APPLE).toEqual(maskFromPredicate { it.isApple })
        expect(BackendStyleMask.IOS_FAMILY).toEqual(maskFromPredicate { it.isIosFamily })
        expect(BackendStyleMask.UNIX).toEqual(maskFromPredicate { it.isUnix })
        expect(BackendStyleMask.POSIX).toEqual(maskFromPredicate { it.isPosix })
        expect(BackendStyleMask.NATIVE).toEqual(maskFromPredicate { it.isNative })
        expect(BackendStyleMask.JVM).toEqual(maskFromPredicate { it.isJvm })
        expect(BackendStyleMask.TOUCH_PRIMARY).toEqual(maskFromPredicate { it.isTouchPrimary })
        expect(BackendStyleMask.BROWSER).toEqual(maskFromPredicate { it.isBrowser })
        expect(BackendStyleMask.TERMINAL).toEqual(maskFromPredicate { it.isTerminal })

    }


    it("testMatchesBehavior") {

        expect(BackendStyleMask.matches(BackendStyleMask.NONE, null)).toBe(false)
        for (target in BackendTarget.entries) {
            expect(BackendStyleMask.matches(BackendStyleMask.NONE, target)).toBe(false)
            expect(BackendStyleMask.matches(BackendStyleMask.ALL, target)).toBe(true)
            expect(BackendStyleMask.matches(BackendStyleMask.bitFor(target), target)).toBe(true)
            expect(BackendStyleMask.matches(BackendStyleMask.bitFor(target), null)).toBe(true)
        }
        expect(BackendStyleMask.matches(BackendStyleMask.DESKTOP, BackendTarget.MacOS)).toBe(true)
        expect(BackendStyleMask.matches(BackendStyleMask.DESKTOP, BackendTarget.Web)).toBe(false)
        expect(BackendStyleMask.matches(BackendStyleMask.SYSTEM, BackendTarget.Web)).toBe(false)
        expect(BackendStyleMask.matches(BackendStyleMask.SYSTEM, BackendTarget.Android)).toBe(true)

    }


    it("testParseTokenRecognizesAllConcreteAndGroupAliases") {

        val expected = mapOf(
            "windows" to BackendStyleMask.WINDOWS,
            "  MacOS  " to BackendStyleMask.MACOS,
            "GTK" to BackendStyleMask.GTK,
            "kde" to BackendStyleMask.KDE,
            "swing" to BackendStyleMask.SWING,
            "android" to BackendStyleMask.ANDROID,
            "ios" to BackendStyleMask.IOS,
            "ipados" to BackendStyleMask.IPADOS,
            "web" to BackendStyleMask.WEB,
            "system" to BackendStyleMask.SYSTEM,
            "desktop" to BackendStyleMask.DESKTOP,
            "native-desktop" to BackendStyleMask.NATIVE_DESKTOP,
            "nativedesktop" to BackendStyleMask.NATIVE_DESKTOP,
            "linux" to BackendStyleMask.LINUX,
            "mobile" to BackendStyleMask.MOBILE,
            "touch" to BackendStyleMask.TOUCH_PRIMARY,
            "touch-primary" to BackendStyleMask.TOUCH_PRIMARY,
            "apple" to BackendStyleMask.APPLE,
            "ios-family" to BackendStyleMask.IOS_FAMILY,
            "uikit" to BackendStyleMask.IOS_FAMILY,
            "unix" to BackendStyleMask.UNIX,
            "posix" to BackendStyleMask.POSIX,
            "native" to BackendStyleMask.NATIVE,
            "jvm" to BackendStyleMask.JVM,
            "browser" to BackendStyleMask.BROWSER,
            "all" to BackendStyleMask.ALL
        )
        for ((token, mask) in expected) {
            expect(BackendStyleMask.parseToken(token)).toEqual(mask)
        }
        expect(BackendStyleMask.parseToken("")).toBeNull()
        expect(BackendStyleMask.parseToken("media")).toBeNull()
        expect(BackendStyleMask.parseToken("unknown-os")).toBeNull()

    }


    it("testParseExpressionPrecedenceAndMalformedInputs") {

        expect(BackendStyleMask.parseExpression("macos")).toEqual(BackendStyleMask.MACOS)
        expect(BackendStyleMask.parseExpression("macos, windows")).toEqual(BackendStyleMask.MACOS or BackendStyleMask.WINDOWS)
        expect(BackendStyleMask.parseExpression("macos or linux")).toEqual(BackendStyleMask.MACOS or BackendStyleMask.LINUX)
        expect(BackendStyleMask.parseExpression("desktop and not macos")).toEqual(BackendStyleMask.DESKTOP and BackendStyleMask.MACOS.inv())
        expect(BackendStyleMask.parseExpression("not web")).toEqual(BackendStyleMask.SYSTEM)
        expect(BackendStyleMask.parseExpression("not not web")).toEqual(BackendStyleMask.WEB)
        expect(BackendStyleMask.parseExpression("windows or (desktop and jvm)")).toEqual(BackendStyleMask.WINDOWS or BackendStyleMask.SWING)
        // Precedence: not > and > or/,
        expect(BackendStyleMask.parseExpression("windows or desktop and not macos")).toEqual(BackendStyleMask.WINDOWS or (BackendStyleMask.DESKTOP and (BackendStyleMask.ALL and BackendStyleMask.MACOS.inv())))
        expect(BackendStyleMask.parseExpression("(macos, windows) and not swing")).toEqual((BackendStyleMask.MACOS or BackendStyleMask.WINDOWS) and BackendStyleMask.SWING.inv())
        expect(BackendStyleMask.parseExpression("not all")).toEqual(BackendStyleMask.NONE)

        // Malformed inputs must return null
        val invalid = listOf(
            "",
            "   ",
            "()",
            "(macos",
            "macos)",
            "macos,",
            ",macos",
            "macos windows",
            "and macos",
            "macos and",
            "not",
            "macos and or windows",
            "unknown",
            "macos and unknown",
            "macos | windows",
            "macos & windows"
        )
        for (expr in invalid) {
            expect(BackendStyleMask.parseExpression(expr)).toBeNull()
        }

    }


    it("testDirectiveHeaderParsingValidationAndFormatting") {

        expect(BackendStyleMask.parseDirectiveHeader("@macos")).toEqual(BackendStyleMask.MACOS)
        expect(BackendStyleMask.parseDirectiveHeader("  @MacOS  ")).toEqual(BackendStyleMask.MACOS)
        expect(BackendStyleMask.parseDirectiveHeader("@system")).toEqual(BackendStyleMask.SYSTEM)
        expect(BackendStyleMask.parseDirectiveHeader("@backend(windows, linux)")).toEqual(BackendStyleMask.WINDOWS or BackendStyleMask.LINUX)
        expect(BackendStyleMask.parseDirectiveHeader("@platform(desktop and not macos)")).toEqual(BackendStyleMask.DESKTOP and BackendStyleMask.MACOS.inv())
        expect(BackendStyleMask.parseDirectiveHeader("@target (apple)")).toEqual(BackendStyleMask.APPLE)

        // Standard CSS at-rules and trailing tokens must return null
        expect(BackendStyleMask.parseDirectiveHeader("@media (min-width: 600px)")).toBeNull()
        expect(BackendStyleMask.parseDirectiveHeader("@keyframes fade")).toBeNull()
        expect(BackendStyleMask.parseDirectiveHeader("@supports (display: grid)")).toBeNull()
        expect(BackendStyleMask.parseDirectiveHeader("@font-face")).toBeNull()
        expect(BackendStyleMask.parseDirectiveHeader("@layer utilities")).toBeNull()
        expect(BackendStyleMask.parseDirectiveHeader("@container (min-width: 400px)")).toBeNull()
        expect(BackendStyleMask.parseDirectiveHeader("@property --x")).toBeNull()
        expect(BackendStyleMask.parseDirectiveHeader("@macos screen")).toBeNull()
        expect(BackendStyleMask.parseDirectiveHeader("@backend(macos) extra")).toBeNull()

        expect(BackendStyleMask.isBackendDirectivePrefix("@backend")).toBe(true)
        expect(BackendStyleMask.isBackendDirectivePrefix("@platform(bad")).toBe(true)
        expect(BackendStyleMask.isBackendDirectivePrefix("@target(unknown)")).toBe(true)
        expect(BackendStyleMask.isBackendDirectivePrefix("@macos")).toBe(true)
        expect(BackendStyleMask.isBackendDirectivePrefix("@media (min-width: 600px)")).toBe(false)

        expect(BackendStyleMask.validateDirectiveHeader("@backend(macos, windows)")).toBeNull()
        expect(BackendStyleMask.validateDirectiveHeader("@macos")).toBeNull()
        expect(BackendStyleMask.validateDirectiveHeader("@backend")).toBeNotNull()
        expect(BackendStyleMask.validateDirectiveHeader("@backend()")).toBeNotNull()
        expect(BackendStyleMask.validateDirectiveHeader("@backend(macos")).toBeNotNull()
        expect(BackendStyleMask.validateDirectiveHeader("@platform(macos and )")).toBeNotNull()
        expect(BackendStyleMask.validateDirectiveHeader("@target(unknown)")).toBeNotNull()
        expect(BackendStyleMask.validateDirectiveHeader("@backend(macos) trailing")).toBeNotNull()

        expect(BackendStyleMask.formatCanonicalDirective(BackendStyleMask.MACOS)).toEqual("@macos")
        expect(BackendStyleMask.formatCanonicalDirective(BackendStyleMask.SYSTEM)).toEqual("@system")
        expect(BackendStyleMask.formatCanonicalDirective(BackendStyleMask.DESKTOP)).toEqual("@desktop")
        expect(BackendStyleMask.formatCanonicalDirective(BackendStyleMask.WINDOWS or BackendStyleMask.MACOS)).toEqual("@backend(windows, macos)")

        expect(BackendStyleMask.formatKotlinExpr(BackendStyleMask.ALL)).toEqual("BackendStyleMask.ALL")
        expect(BackendStyleMask.formatKotlinExpr(BackendStyleMask.MACOS)).toEqual("BackendStyleMask.MACOS")
        expect(BackendStyleMask.formatKotlinExpr(BackendStyleMask.WINDOWS or BackendStyleMask.MACOS)).toEqual("0x3")

    }


    it("testContainsGenericUiBackendDirectiveAndDescriptions") {

        expect(BackendStyleMask.containsGenericUiBackendDirective("@macos { .a { color: red; } }")).toBe(true)
        expect(BackendStyleMask.containsGenericUiBackendDirective(".a { @desktop { padding: 8px; } }")).toBe(true)
        expect(BackendStyleMask.containsGenericUiBackendDirective("@backend(windows, linux) { .a {} }")).toBe(true)
        expect(BackendStyleMask.containsGenericUiBackendDirective("@platform(not web) { .a {} }")).toBe(true)
        expect(BackendStyleMask.containsGenericUiBackendDirective("@target(apple) { .a {} }")).toBe(true)

        expect(BackendStyleMask.containsGenericUiBackendDirective("@media (min-width: 600px) { .a { color: red; } }")).toBe(false)
        expect(BackendStyleMask.containsGenericUiBackendDirective("@keyframes fade { from { opacity: 0; } to { opacity: 1; } }")).toBe(false)
        expect(BackendStyleMask.containsGenericUiBackendDirective("/* @macos { .a {} } */ .b { color: blue; }")).toBe(false)
        expect(BackendStyleMask.containsGenericUiBackendDirective("// @macos { .a {} }\n.b { color: blue; }")).toBe(false)
        expect(BackendStyleMask.containsGenericUiBackendDirective(".icon { background-image: url(\"icon@2x.png\"); content: \"@macos { }\"; }")).toBe(false)
        expect(BackendStyleMask.containsGenericUiBackendDirective(".btn { color: @color/primary; }")).toBe(false)

        val keys = BackendStyleMask.ALL_DIRECTIVE_DESCRIPTIONS.map { it.first }.toSet()
        for (target in BackendTarget.entries) {
            expect("@${target.id}" in keys).toBe(true)
        }
        expect("@system" in keys).toBe(true)
        expect("@desktop" in keys).toBe(true)
        expect("@backend(...)" in keys).toBe(true)

    }
}
