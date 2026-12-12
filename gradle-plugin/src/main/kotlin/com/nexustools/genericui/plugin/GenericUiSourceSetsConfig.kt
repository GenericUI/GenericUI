package com.nexustools.genericui.plugin

import org.gradle.api.Action

/**
 * DSL container (`genericui { sourceSets { ... } }`) providing first-class GenericUI multiplatform
 * source sets organized in a hierarchical tree:
 * ```
 * - common (common / commonMain, commonTest)
 *   - web (web / webMain, webTest -> jsMain, wasmJsMain)
 *   - systemCommon (systemCommon / systemMain, systemTest)
 *     - desktopCommon (desktopCommon / desktopMain, desktopTest)
 *       - swing (swing / swingMain, swingTest -> jvmMain)
 *       - desktopNativeCommon (desktopNativeCommon / desktopNativeMain, desktopNativeTest)
 *         - kde, gtk, windows, mac (kde / kdeMain, gtk / gtkMain, linuxCommon / linuxMain, windows / windowsMain, mac / macMain / macosMain)
 *     - mobileCommon (mobileCommon / mobileMain, mobileTest)
 *       - android, ios (android / androidMain, ios / iosMain)
 * ```
 */
open class GenericUiSourceSetsConfig {
    val common: GenericUiSourceSetSpec = GenericUiSourceSetSpec("commonMain")
    val commonMain: GenericUiSourceSetSpec get() = common
    val commonTest: GenericUiSourceSetSpec = GenericUiSourceSetSpec("commonTest")
    val commonJestElectricRunner: GenericUiSourceSetSpec = GenericUiSourceSetSpec("commonJestElectricRunner")

    val web: GenericUiSourceSetSpec = GenericUiSourceSetSpec("webMain")
    val webMain: GenericUiSourceSetSpec get() = web
    val webTest: GenericUiSourceSetSpec = GenericUiSourceSetSpec("webTest")
    val webJestElectricRunner: GenericUiSourceSetSpec = GenericUiSourceSetSpec("webJestElectricRunner")
    val nodeJestElectricRunner: GenericUiSourceSetSpec = GenericUiSourceSetSpec("nodeJestElectricRunner")

    val systemCommon: GenericUiSourceSetSpec = GenericUiSourceSetSpec("systemCommon")
    val systemMain: GenericUiSourceSetSpec get() = systemCommon
    val systemTest: GenericUiSourceSetSpec = GenericUiSourceSetSpec("systemTest")
    val systemJestElectricRunner: GenericUiSourceSetSpec = GenericUiSourceSetSpec("systemJestElectricRunner")

    val appleCommon: GenericUiSourceSetSpec = GenericUiSourceSetSpec("appleMain")
    val appleMain: GenericUiSourceSetSpec get() = appleCommon
    val appleTest: GenericUiSourceSetSpec = GenericUiSourceSetSpec("appleTest")
    val appleJestElectricRunner: GenericUiSourceSetSpec = GenericUiSourceSetSpec("appleJestElectricRunner")

    val jvmCommon: GenericUiSourceSetSpec = GenericUiSourceSetSpec("jvmCommon")
    val jvmCommonTest: GenericUiSourceSetSpec = GenericUiSourceSetSpec("jvmCommonTest")
    val jvmCommonJestElectricRunner: GenericUiSourceSetSpec = GenericUiSourceSetSpec("jvmCommonJestElectricRunner")

    val desktopCommon: GenericUiSourceSetSpec = GenericUiSourceSetSpec("desktopCommon")
    val desktopMain: GenericUiSourceSetSpec get() = desktopCommon
    val desktopTest: GenericUiSourceSetSpec = GenericUiSourceSetSpec("desktopTest")
    val desktopJestElectricRunner: GenericUiSourceSetSpec = GenericUiSourceSetSpec("desktopJestElectricRunner")

    val swing: GenericUiSourceSetSpec = GenericUiSourceSetSpec("swingMain")
    val swingMain: GenericUiSourceSetSpec get() = swing
    val swingTest: GenericUiSourceSetSpec = GenericUiSourceSetSpec("swingTest")
    val swingJestElectricRunner: GenericUiSourceSetSpec = GenericUiSourceSetSpec("swingJestElectricRunner")

    val cursesJestElectricRunner: GenericUiSourceSetSpec = GenericUiSourceSetSpec("cursesJestElectricRunner")

    val nativeDesktopCommon: GenericUiSourceSetSpec = GenericUiSourceSetSpec("nativeDesktopCommon")
    val nativeDesktopMain: GenericUiSourceSetSpec get() = nativeDesktopCommon
    val nativeDesktopTest: GenericUiSourceSetSpec = GenericUiSourceSetSpec("nativeDesktopTest")
    val nativeDesktopJestElectricRunner: GenericUiSourceSetSpec = GenericUiSourceSetSpec("nativeDesktopJestElectricRunner")

    @Deprecated("Use nativeDesktopCommon", ReplaceWith("nativeDesktopCommon"))
    val desktopNativeCommon: GenericUiSourceSetSpec get() = nativeDesktopCommon

    @Deprecated("Use nativeDesktopMain", ReplaceWith("nativeDesktopMain"))
    val desktopNativeMain: GenericUiSourceSetSpec get() = nativeDesktopCommon

    @Deprecated("Use nativeDesktopTest", ReplaceWith("nativeDesktopTest"))
    val desktopNativeTest: GenericUiSourceSetSpec get() = nativeDesktopTest

    @Deprecated("Use nativeDesktopJestElectricRunner", ReplaceWith("nativeDesktopJestElectricRunner"))
    val desktopNativeJestElectricRunner: GenericUiSourceSetSpec get() = nativeDesktopJestElectricRunner

    val windows: GenericUiSourceSetSpec = GenericUiSourceSetSpec("windowsMain")
    val windowsMain: GenericUiSourceSetSpec get() = windows
    val windowsTest: GenericUiSourceSetSpec = GenericUiSourceSetSpec("windowsTest")
    val windowsJestElectricRunner: GenericUiSourceSetSpec = GenericUiSourceSetSpec("windowsJestElectricRunner")

    val mac: GenericUiSourceSetSpec = GenericUiSourceSetSpec("macMain")
    val macMain: GenericUiSourceSetSpec get() = mac
    val macosMain: GenericUiSourceSetSpec get() = mac
    val macTest: GenericUiSourceSetSpec = GenericUiSourceSetSpec("macTest")
    val macosTest: GenericUiSourceSetSpec get() = macTest
    val macJestElectricRunner: GenericUiSourceSetSpec = GenericUiSourceSetSpec("macJestElectricRunner")
    val macosJestElectricRunner: GenericUiSourceSetSpec get() = macJestElectricRunner

    val linuxCommon: GenericUiSourceSetSpec = GenericUiSourceSetSpec("linuxCommon")
    val linuxMain: GenericUiSourceSetSpec get() = linuxCommon
    val linuxTest: GenericUiSourceSetSpec = GenericUiSourceSetSpec("linuxTest")
    val linuxJestElectricRunner: GenericUiSourceSetSpec = GenericUiSourceSetSpec("linuxJestElectricRunner")

    val gtk: GenericUiSourceSetSpec = GenericUiSourceSetSpec("gtkMain")
    val gtkMain: GenericUiSourceSetSpec get() = gtk
    val gtkTest: GenericUiSourceSetSpec = GenericUiSourceSetSpec("gtkTest")
    val gtkJestElectricRunner: GenericUiSourceSetSpec = GenericUiSourceSetSpec("gtkJestElectricRunner")

    val kde: GenericUiSourceSetSpec = GenericUiSourceSetSpec("kdeMain")
    val kdeMain: GenericUiSourceSetSpec get() = kde
    val kdeTest: GenericUiSourceSetSpec = GenericUiSourceSetSpec("kdeTest")
    val kdeJestElectricRunner: GenericUiSourceSetSpec = GenericUiSourceSetSpec("kdeJestElectricRunner")

    val mobileCommon: GenericUiSourceSetSpec = GenericUiSourceSetSpec("mobileCommon")
    val mobileMain: GenericUiSourceSetSpec get() = mobileCommon
    val mobileTest: GenericUiSourceSetSpec = GenericUiSourceSetSpec("mobileTest")
    val mobileJestElectricRunner: GenericUiSourceSetSpec = GenericUiSourceSetSpec("mobileJestElectricRunner")

    val android: GenericUiSourceSetSpec = GenericUiSourceSetSpec("androidMain")
    val androidMain: GenericUiSourceSetSpec get() = android
    val androidTest: GenericUiSourceSetSpec = GenericUiSourceSetSpec("androidTest")
    val androidJestElectricRunner: GenericUiSourceSetSpec = GenericUiSourceSetSpec("androidJestElectricRunner")

    val iosCommon: GenericUiSourceSetSpec = GenericUiSourceSetSpec("iosCommon")
    val iosCommonMain: GenericUiSourceSetSpec get() = iosCommon
    val iosCommonTest: GenericUiSourceSetSpec = GenericUiSourceSetSpec("iosCommonTest")
    val iosCommonJestElectricRunner: GenericUiSourceSetSpec = GenericUiSourceSetSpec("iosCommonJestElectricRunner")

    val ios: GenericUiSourceSetSpec = GenericUiSourceSetSpec("iosMain")
    val iosMain: GenericUiSourceSetSpec get() = ios
    val iosTest: GenericUiSourceSetSpec = GenericUiSourceSetSpec("iosTest")
    val iosJestElectricRunner: GenericUiSourceSetSpec = GenericUiSourceSetSpec("iosJestElectricRunner")

    val ipados: GenericUiSourceSetSpec = GenericUiSourceSetSpec("ipadosMain")
    val ipadosMain: GenericUiSourceSetSpec get() = ipados
    val ipad: GenericUiSourceSetSpec get() = ipados
    val ipadMain: GenericUiSourceSetSpec get() = ipados
    val ipadosTest: GenericUiSourceSetSpec = GenericUiSourceSetSpec("ipadosTest")
    val ipadTest: GenericUiSourceSetSpec get() = ipadosTest
    val ipadosJestElectricRunner: GenericUiSourceSetSpec = GenericUiSourceSetSpec("ipadosJestElectricRunner")
    val ipadJestElectricRunner: GenericUiSourceSetSpec get() = ipadosJestElectricRunner

    fun common(action: Action<in GenericUiSourceSetSpec>) = action.execute(common)
    fun commonMain(action: Action<in GenericUiSourceSetSpec>) = action.execute(common)
    fun commonTest(action: Action<in GenericUiSourceSetSpec>) = action.execute(commonTest)
    fun commonJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(commonJestElectricRunner)

    fun web(action: Action<in GenericUiSourceSetSpec>) = action.execute(web)
    fun webMain(action: Action<in GenericUiSourceSetSpec>) = action.execute(web)
    fun webTest(action: Action<in GenericUiSourceSetSpec>) = action.execute(webTest)
    fun webJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(webJestElectricRunner)
    fun nodeJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(nodeJestElectricRunner)

    fun systemCommon(action: Action<in GenericUiSourceSetSpec>) = action.execute(systemCommon)
    fun systemMain(action: Action<in GenericUiSourceSetSpec>) = action.execute(systemCommon)
    fun systemTest(action: Action<in GenericUiSourceSetSpec>) = action.execute(systemTest)
    fun systemJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(systemJestElectricRunner)

    fun desktopCommon(action: Action<in GenericUiSourceSetSpec>) = action.execute(desktopCommon)
    fun desktopMain(action: Action<in GenericUiSourceSetSpec>) = action.execute(desktopCommon)
    fun desktopTest(action: Action<in GenericUiSourceSetSpec>) = action.execute(desktopTest)
    fun desktopJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(desktopJestElectricRunner)

    fun swing(action: Action<in GenericUiSourceSetSpec>) = action.execute(swing)
    fun swingMain(action: Action<in GenericUiSourceSetSpec>) = action.execute(swing)
    fun swingTest(action: Action<in GenericUiSourceSetSpec>) = action.execute(swingTest)
    fun swingJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(swingJestElectricRunner)

    fun cursesJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(cursesJestElectricRunner)

    fun nativeDesktopCommon(action: Action<in GenericUiSourceSetSpec>) = action.execute(nativeDesktopCommon)
    fun nativeDesktopMain(action: Action<in GenericUiSourceSetSpec>) = action.execute(nativeDesktopCommon)
    fun nativeDesktopTest(action: Action<in GenericUiSourceSetSpec>) = action.execute(nativeDesktopTest)
    fun nativeDesktopJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(nativeDesktopJestElectricRunner)

    @Deprecated("Use nativeDesktopCommon", ReplaceWith("nativeDesktopCommon(action)"))
    fun desktopNativeCommon(action: Action<in GenericUiSourceSetSpec>) = action.execute(nativeDesktopCommon)

    @Deprecated("Use nativeDesktopMain", ReplaceWith("nativeDesktopMain(action)"))
    fun desktopNativeMain(action: Action<in GenericUiSourceSetSpec>) = action.execute(nativeDesktopCommon)

    @Deprecated("Use nativeDesktopTest", ReplaceWith("nativeDesktopTest(action)"))
    fun desktopNativeTest(action: Action<in GenericUiSourceSetSpec>) = action.execute(nativeDesktopTest)

    @Deprecated("Use nativeDesktopJestElectricRunner", ReplaceWith("nativeDesktopJestElectricRunner(action)"))
    fun desktopNativeJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(nativeDesktopJestElectricRunner)

    fun windows(action: Action<in GenericUiSourceSetSpec>) = action.execute(windows)
    fun windowsMain(action: Action<in GenericUiSourceSetSpec>) = action.execute(windows)
    fun windowsTest(action: Action<in GenericUiSourceSetSpec>) = action.execute(windowsTest)
    fun windowsJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(windowsJestElectricRunner)

    fun mac(action: Action<in GenericUiSourceSetSpec>) = action.execute(mac)
    fun macMain(action: Action<in GenericUiSourceSetSpec>) = action.execute(mac)
    fun macosMain(action: Action<in GenericUiSourceSetSpec>) = action.execute(mac)
    fun macTest(action: Action<in GenericUiSourceSetSpec>) = action.execute(macTest)
    fun macosTest(action: Action<in GenericUiSourceSetSpec>) = action.execute(macTest)
    fun macJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(macJestElectricRunner)
    fun macosJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(macJestElectricRunner)

    fun linuxCommon(action: Action<in GenericUiSourceSetSpec>) = action.execute(linuxCommon)
    fun linuxMain(action: Action<in GenericUiSourceSetSpec>) = action.execute(linuxCommon)
    fun linuxTest(action: Action<in GenericUiSourceSetSpec>) = action.execute(linuxTest)
    fun linuxJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(linuxJestElectricRunner)

    fun gtk(action: Action<in GenericUiSourceSetSpec>) = action.execute(gtk)
    fun gtkMain(action: Action<in GenericUiSourceSetSpec>) = action.execute(gtk)
    fun gtkTest(action: Action<in GenericUiSourceSetSpec>) = action.execute(gtkTest)
    fun gtkJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(gtkJestElectricRunner)

    fun kde(action: Action<in GenericUiSourceSetSpec>) = action.execute(kde)
    fun kdeMain(action: Action<in GenericUiSourceSetSpec>) = action.execute(kde)
    fun kdeTest(action: Action<in GenericUiSourceSetSpec>) = action.execute(kdeTest)
    fun kdeJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(kdeJestElectricRunner)

    fun mobileCommon(action: Action<in GenericUiSourceSetSpec>) = action.execute(mobileCommon)
    fun mobileMain(action: Action<in GenericUiSourceSetSpec>) = action.execute(mobileCommon)
    fun mobileTest(action: Action<in GenericUiSourceSetSpec>) = action.execute(mobileTest)
    fun mobileJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(mobileJestElectricRunner)

    fun android(action: Action<in GenericUiSourceSetSpec>) = action.execute(android)
    fun androidMain(action: Action<in GenericUiSourceSetSpec>) = action.execute(android)
    fun androidTest(action: Action<in GenericUiSourceSetSpec>) = action.execute(androidTest)
    fun androidJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(androidJestElectricRunner)

    fun iosCommon(action: Action<in GenericUiSourceSetSpec>) = action.execute(iosCommon)
    fun iosCommonMain(action: Action<in GenericUiSourceSetSpec>) = action.execute(iosCommon)
    fun iosCommonTest(action: Action<in GenericUiSourceSetSpec>) = action.execute(iosCommonTest)
    fun iosCommonJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(iosCommonJestElectricRunner)

    fun appleCommon(action: Action<in GenericUiSourceSetSpec>) = action.execute(appleCommon)
    fun appleMain(action: Action<in GenericUiSourceSetSpec>) = action.execute(appleCommon)
    fun appleTest(action: Action<in GenericUiSourceSetSpec>) = action.execute(appleTest)
    fun appleJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(appleJestElectricRunner)

    fun jvmCommon(action: Action<in GenericUiSourceSetSpec>) = action.execute(jvmCommon)
    fun jvmCommonTest(action: Action<in GenericUiSourceSetSpec>) = action.execute(jvmCommonTest)
    fun jvmCommonJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(jvmCommonJestElectricRunner)

    fun ios(action: Action<in GenericUiSourceSetSpec>) = action.execute(ios)
    fun iosMain(action: Action<in GenericUiSourceSetSpec>) = action.execute(ios)
    fun iosTest(action: Action<in GenericUiSourceSetSpec>) = action.execute(iosTest)
    fun iosJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(iosJestElectricRunner)

    fun ipados(action: Action<in GenericUiSourceSetSpec>) = action.execute(ipados)
    fun ipadosMain(action: Action<in GenericUiSourceSetSpec>) = action.execute(ipados)
    fun ipad(action: Action<in GenericUiSourceSetSpec>) = action.execute(ipados)
    fun ipadMain(action: Action<in GenericUiSourceSetSpec>) = action.execute(ipados)
    fun ipadosTest(action: Action<in GenericUiSourceSetSpec>) = action.execute(ipadosTest)
    fun ipadTest(action: Action<in GenericUiSourceSetSpec>) = action.execute(ipadosTest)
    fun ipadosJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(ipadosJestElectricRunner)
    fun ipadJestElectricRunner(action: Action<in GenericUiSourceSetSpec>) = action.execute(ipadosJestElectricRunner)

    /** Resolves an existing [GenericUiSourceSetSpec] by name or defaults to [common]. */
    fun maybeCreate(sourceSetName: String): GenericUiSourceSetSpec {
        return allSpecs().firstOrNull {
            it.name.equals(sourceSetName, ignoreCase = true)
        } ?: when (sourceSetName.lowercase()) {
            "common", "commonmain" -> common
            "commontest" -> commonTest
            "commonjestelectricrunner" -> commonJestElectricRunner
            "web", "webmain", "jsmain", "wasmjsmain" -> web
            "webtest", "jstest", "wasmjstest" -> webTest
            "webjestelectricrunner", "jsjestelectricrunner", "wasmjsjestelectricrunner",
            "jswebjestelectricrunner", "wasmjswebjestelectricrunner" -> webJestElectricRunner
            "nodejestelectricrunner", "jsnodejestelectricrunner", "wasmjsnodejestelectricrunner" -> nodeJestElectricRunner
            "system", "systemcommon", "systemmain" -> systemCommon
            "systemtest" -> systemTest
            "systemjestelectricrunner", "systemcommonjestelectricrunner" -> systemJestElectricRunner
            "apple", "applecommon", "applemain" -> appleCommon
            "appletest" -> appleTest
            "applejestelectricrunner", "applecommonjestelectricrunner" -> appleJestElectricRunner
            "jvmcommon", "jvmcommonmain" -> jvmCommon
            "jvmcommontest" -> jvmCommonTest
            "jvmcommonjestelectricrunner" -> jvmCommonJestElectricRunner
            "desktop", "desktopmain", "desktopcommon" -> desktopCommon
            "desktoptest" -> desktopTest
            "desktopjestelectricrunner", "desktopcommonjestelectricrunner" -> desktopJestElectricRunner
            "swing", "swingmain", "jvmmain" -> swing
            "swingtest", "jvmtest" -> swingTest
            "swingjestelectricrunner", "jvmjestelectricrunner" -> swingJestElectricRunner
            "cursesjestelectricrunner" -> cursesJestElectricRunner
            "nativedesktop", "nativedesktopmain", "nativedesktopcommon",
            "desktopnative", "desktopnativemain", "desktopnativecommon" -> nativeDesktopCommon
            "nativedesktoptest", "desktopnativetest" -> nativeDesktopTest
            "nativedesktopjestelectricrunner", "desktopnativejestelectricrunner" -> nativeDesktopJestElectricRunner
            "windows", "windowsmain", "mingwx64main" -> windows
            "windowstest", "mingwx64test" -> windowsTest
            "windowsjestelectricrunner", "mingwx64jestelectricrunner" -> windowsJestElectricRunner
            "mac", "macos", "macmain", "macosmain" -> mac
            "mactest", "macostest" -> macTest
            "macjestelectricrunner", "macosjestelectricrunner", "macosarm64jestelectricrunner",
            "macosx64jestelectricrunner" -> macJestElectricRunner
            "linux", "linuxmain", "linuxcommon" -> linuxCommon
            "linuxtest" -> linuxTest
            "linuxjestelectricrunner", "linuxcommonjestelectricrunner" -> linuxJestElectricRunner
            "gtk", "gtkmain" -> gtk
            "gtktest" -> gtkTest
            "gtkjestelectricrunner" -> gtkJestElectricRunner
            "kde", "kdemain" -> kde
            "kdetest" -> kdeTest
            "kdejestelectricrunner" -> kdeJestElectricRunner
            "mobile", "mobilemain", "mobilecommon" -> mobileCommon
            "mobiletest" -> mobileTest
            "mobilejestelectricrunner", "mobilecommonjestelectricrunner" -> mobileJestElectricRunner
            "android", "androidmain" -> android
            "androidtest", "androidunittest" -> androidTest
            "androidjestelectricrunner", "androidhostjestelectricrunner",
            "androidunitjestelectricrunner" -> androidJestElectricRunner
            "ioscommon", "ioscommonmain" -> iosCommon
            "ioscommontest" -> iosCommonTest
            "ioscommonjestelectricrunner" -> iosCommonJestElectricRunner
            "ios", "iosmain" -> ios
            "iostest" -> iosTest
            "iosjestelectricrunner" -> iosJestElectricRunner
            "ipad", "ipados", "ipadmain", "ipadosmain" -> ipados
            "ipadtest", "ipadostest" -> ipadosTest
            "ipadjestelectricrunner", "ipadosjestelectricrunner" -> ipadosJestElectricRunner
            else -> common
        }
    }

    /** Returns all registered [GenericUiSourceSetSpec] instances in hierarchical order. */
    fun allSpecs(): List<GenericUiSourceSetSpec> = listOf(
        common,
        commonTest,
        commonJestElectricRunner,
        web,
        webTest,
        webJestElectricRunner,
        nodeJestElectricRunner,
        systemCommon,
        systemTest,
        systemJestElectricRunner,
        appleCommon,
        appleTest,
        appleJestElectricRunner,
        jvmCommon,
        jvmCommonTest,
        jvmCommonJestElectricRunner,
        desktopCommon,
        desktopTest,
        desktopJestElectricRunner,
        swing,
        swingTest,
        swingJestElectricRunner,
        cursesJestElectricRunner,
        nativeDesktopCommon,
        nativeDesktopTest,
        nativeDesktopJestElectricRunner,
        windows,
        windowsTest,
        windowsJestElectricRunner,
        mac,
        macTest,
        macJestElectricRunner,
        linuxCommon,
        linuxTest,
        linuxJestElectricRunner,
        gtk,
        gtkTest,
        gtkJestElectricRunner,
        kde,
        kdeTest,
        kdeJestElectricRunner,
        mobileCommon,
        mobileTest,
        mobileJestElectricRunner,
        android,
        androidTest,
        androidJestElectricRunner,
        iosCommon,
        iosCommonTest,
        iosCommonJestElectricRunner,
        ios,
        iosTest,
        iosJestElectricRunner,
        ipados,
        ipadosTest,
        ipadosJestElectricRunner
    )
}
