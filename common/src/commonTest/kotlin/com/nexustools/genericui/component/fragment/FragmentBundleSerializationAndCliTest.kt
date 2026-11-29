package com.nexustools.genericui.component.fragment

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
@JestSuite
val fragmentBundleSerializationAndCliSuite: JestSuiteNode = jestSuite("FragmentBundleSerializationAndCliTest") {

    it("toJson and fromJson are deterministic and roundtrip all supported value types") {

        val bundleA = FragmentBundle().apply {
            putString("title", "Episode \"1\" \\ \n\t 日本語 \u0007")
            putInt("episodeIndex", -42)
            putLong("positionMs", Long.MAX_VALUE)
            putLong("minLong", Long.MIN_VALUE)
            putFloat("playbackRate", 1.25f)
            putFloat("nanFloat", Float.NaN)
            putFloat("infFloat", Float.POSITIVE_INFINITY)
            putDouble("aspectRatio", 16.0 / 9.0)
            putDouble("negInfDouble", Double.NEGATIVE_INFINITY)
            putBoolean("autoplay", true)
            putBoolean("muted", false)
            putStringList("subtitleTracks", listOf("en", "ja", "es"))
            putStringList("emptyList", emptyList())
            putString("nullableKey", null)
        }

        val bundleB = FragmentBundle().apply {
            putString("nullableKey", null)
            putStringList("emptyList", emptyList())
            putStringList("subtitleTracks", listOf("en", "ja", "es"))
            putBoolean("muted", false)
            putBoolean("autoplay", true)
            putDouble("negInfDouble", Double.NEGATIVE_INFINITY)
            putDouble("aspectRatio", 16.0 / 9.0)
            putFloat("infFloat", Float.POSITIVE_INFINITY)
            putFloat("nanFloat", Float.NaN)
            putFloat("playbackRate", 1.25f)
            putLong("minLong", Long.MIN_VALUE)
            putLong("positionMs", Long.MAX_VALUE)
            putInt("episodeIndex", -42)
            putString("title", "Episode \"1\" \\ \n\t 日本語 \u0007")
        }

        val jsonA = bundleA.toJson()
        val jsonB = bundleB.toJson()
        expect(jsonB).toEqual(jsonA)

        val decoded = FragmentBundle.fromJson(jsonA)
        expect(decoded.getString("title")).toEqual("Episode \"1\" \\ \n\t 日本語 \u0007")
        expect(decoded.getInt("episodeIndex")).toEqual(-42)
        expect(decoded.getLong("positionMs")).toEqual(Long.MAX_VALUE)
        expect(decoded.getLong("minLong")).toEqual(Long.MIN_VALUE)
        expect(decoded.getFloat("playbackRate")).toEqual(1.25f)
        expect(decoded.getFloat("nanFloat").isNaN()).toBe(true)
        expect(decoded.getFloat("infFloat")).toEqual(Float.POSITIVE_INFINITY)
        expect(decoded.getDouble("aspectRatio")).toEqual(16.0 / 9.0)
        expect(decoded.getDouble("negInfDouble")).toEqual(Double.NEGATIVE_INFINITY)
        expect(decoded.getBoolean("autoplay")).toBe(true)
        expect(decoded.getBoolean("muted")).toBe(false)
        expect(decoded.getStringList("subtitleTracks")).toEqual(listOf("en", "ja", "es"))
        expect(decoded.getStringList("emptyList")).toEqual(emptyList<String>())
        expect(decoded.containsKey("nullableKey")).toBe(true)
        expect(decoded.getString("nullableKey")).toBeNull()

        val b64 = bundleA.toBase64Url()
        expect('=' in b64).toBe(false)
        expect('+' in b64).toBe(false)
        expect('/' in b64).toBe(false)
        val decodedB64 = FragmentBundle.fromBase64Url(b64)
        expect(decodedB64.getLong("positionMs")).toEqual(Long.MAX_VALUE)
        expect(decodedB64.getStringList("subtitleTracks")).toEqual(listOf("en", "ja", "es"))
        expect(decodedB64.getString("title")).toEqual("Episode \"1\" \\ \n\t 日本語 \u0007")

    }


    it("fromCommandLineArgs decodes fragment-args-b64 then overlays explicit CLI flags and preserves open-window") {

        val encodedArgs = FragmentBundle().apply {
            putString(FragmentBundle.KEY_LAUNCH_FRAGMENT_ID, "com.example.OldFragment")
            putString(FragmentBundle.KEY_LAUNCH_ROUTE, "/old")
            putInt("episodeId", 9001)
            putBoolean(FragmentBundle.KEY_LAUNCH_SINGLE_TOP, false)
            putStringList("filters", listOf("hd", "sub"))
        }.toBase64Url()

        val parsed = FragmentBundle.fromCommandLineArgs(
            arrayOf(
                "--open-window",
                "--fragment-args-b64=$encodedArgs",
                "--fragment=com.example.PlayerFragment",
                "--route=/player",
                "--launch-mode=NEW_WINDOW",
                "--single-top=true"
            )
        )

        expect(parsed.getInt("episodeId")).toEqual(9001)
        expect(parsed.getStringList("filters")).toEqual(listOf("hd", "sub"))
        expect(parsed.getString(FragmentBundle.KEY_LAUNCH_FRAGMENT_ID)).toEqual("com.example.PlayerFragment")
        expect(parsed.getString(FragmentBundle.KEY_LAUNCH_ROUTE)).toEqual("/player")
        expect(parsed.getString(FragmentBundle.KEY_LAUNCH_MODE)).toEqual("NEW_WINDOW")
        expect(parsed.getBoolean(FragmentBundle.KEY_LAUNCH_SINGLE_TOP)).toBe(true)
        expect(parsed.hasCommandLineArgs()).toBe(true)
        expect(parsed.getCommandLineArgs().contains("--open-window")).toBe(true)

    }


    it("fromCommandLineArgs rejects invalid single-top values and malformed payloads fail fast") {

        var caughtFailure1: Throwable? = null
        try {
            FragmentBundle.fromCommandLineArgs(arrayOf("--single-top=maybe"))
        } catch (t: Throwable) {
            caughtFailure1 = t
        }
        expect(caughtFailure1 is IllegalArgumentException).toBe(true)
        var caughtFailure2: Throwable? = null
        try {
            FragmentBundle.fromJson("")
        } catch (t: Throwable) {
            caughtFailure2 = t
        }
        expect(caughtFailure2 is IllegalArgumentException).toBe(true)
        var caughtFailure3: Throwable? = null
        try {
            FragmentBundle.fromBase64Url("   ")
        } catch (t: Throwable) {
            caughtFailure3 = t
        }
        expect(caughtFailure3 is IllegalArgumentException).toBe(true)

    }
}
