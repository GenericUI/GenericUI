package com.nexustools.genericui.plugin

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.expect
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files

private fun wave6SassResolveJavaExe(): File {
    val isWin = System.getProperty("os.name").orEmpty().lowercase().contains("win")
    val exe = if (isWin) "java.exe" else "java"
    val home = System.getProperty("java.home").orEmpty()
    return File(home, "bin/$exe").takeIf { it.isFile } ?: File(exe)
}

@JestSuite
val wave6SassAndVlcBundlerSuite: JestSuiteNode = jestSuite("Wave6 Sass Compiler & VLC Bundler Coverage") {

    it("GenericUiSassCompileTask covers cssPropEnumName, colors/HSL/gradients, calc AST, all enums, complex selectors, and Companion helpers", timeoutMs = 45_000L) {
        val tempRoot = Files.createTempDirectory("wave6-sass-cov").toFile()
        try {
            val srcDir = File(tempRoot, "src/commonMain/resources/styles").apply { mkdirs() }
            val outDir = File(tempRoot, "build/styles")
            val webCssDir = File(tempRoot, "build/web-css")
            val ktDir = File(tempRoot, "build/kt")

            File(srcDir, "_vars.scss").writeText(
                """
                ${'$'}base-gap: 12dp;
                ${'$'}accent-clr: #112233;
                @mixin pill(${'$'}pad: 6dp, ${'$'}bg: #ffffff) {
                  padding: ${'$'}pad;
                  background-color: ${'$'}bg;
                }
                """.trimIndent(),
                Charsets.UTF_8
            )

            File(srcDir, "comprehensive.scss").writeText(
                """
                @import "vars";
                /* header comment with // inside "quoted 'text'" */
                ${'$'}half-gap: ${'$'}base-gap / 2;

                div > span + p ~ a[href^="https"][data-x$="y"][data-y*="z"][data-w~="w"][lang|="en"]:hover:focus:nth-child(2n+1)::before {
                  content: "hello\n\"world\"";
                  color: purple;
                  background-color: #1234;
                  accent-color: rgb(10% 20% 30% / 50%);
                  border-color: hsl(120deg, 50%, 50%);
                  outline-color: hsla(1rad, 60%, 40%, 0.8);
                  background-image: linear-gradient(to top left, red 10%, aqua 50%, fuchsia 90%);
                  width: calc(min(100px, 50%) + max(10px, 2rem) - clamp(1dp, 2dp, 3dp) + (10px * 2 / 1) - -4px + pi * 1px + e * 1px);
                  height: calc(+10px);
                  margin: 4px 8px 12px;
                  padding: 2px 4px;
                  border-radius: 4px 8px 12px;
                  border-collapse: collapse;
                  border-spacing: 2px;
                  box-shadow: 1px 2px 3px 4px rgba(10, 20, 30, 0.5), inset 0 1px 2px silver;
                  text-shadow: 1px 1px 2px orange;
                }

                #main.card.active {
                  display: inline-block;
                  visibility: visible;
                  position: static;
                  box-sizing: border-box;
                  border: 1px dotted yellow;
                  outline: 2px ridge cyan;
                  background-image: none;
                  background-repeat: space;
                  background-attachment: fixed;
                  background-clip: text;
                  background-origin: content-box;
                  background-position: right 10px bottom 20px;
                  font-weight: bolder;
                  font-style: italic;
                  text-align: center;
                  text-transform: uppercase;
                  text-overflow: nowrap;
                  text-decoration: underline;
                  white-space: pre-wrap;
                  flex-direction: column;
                  flex-wrap: wrap;
                  justify-content: flex-start;
                  align-items: flex-end;
                  align-self: center;
                  justify-items: flex-start;
                  justify-self: self-start;
                  overflow: visible;
                  pointer-events: auto;
                  user-select: text;
                  object-fit: contain;
                  list-style-type: decimal;
                  cursor: grab;
                  animation: fadeIn 200ms ease-in 50ms infinite alternate both paused;
                  animation-play-state: running;
                  transition-property: background-image, background-size, background-position, background-repeat, background-attachment, background-clip, background-origin, accent-color, display, visibility, position, top, right, bottom, left, width, height, min-width, min-height, max-width, max-height, margin, margin-top, margin-right, margin-bottom, margin-left, padding, padding-top, padding-right, padding-bottom, padding-left, border-width, border-top-width, border-right-width, border-bottom-width, border-left-width, border-style, border-color, border-radius, outline-color, outline-width, outline-offset, box-shadow, text-shadow, font-size, line-height, letter-spacing, flex-grow, flex-shrink, flex-basis, gap, row-gap, column-gap, z-index, transform, transform-origin, filter, backdrop-filter, background, border;
                  @include pill(8dp, #{lighten(${'$'}accent-clr, 10%)});
                }

                .extra-enums {
                  display: contents;
                  border-style: inset;
                  font-weight: 100;
                  text-align: right;
                  text-transform: lowercase;
                  text-overflow: clip;
                  text-decoration: none;
                  white-space: pre;
                  flex-direction: row;
                  flex-wrap: nowrap;
                  justify-content: flex-end;
                  align-items: stretch;
                  align-self: auto;
                  justify-items: stretch;
                  justify-self: normal;
                  overflow: hidden;
                  user-select: none;
                  object-fit: cover;
                  list-style-type: square;
                  cursor: default;
                  background-image: linear-gradient(0.25turn, black, white);
                  border-color: hsl(200grad, 50%, 50%);
                  color: gray;
                }

                .extra-enums-2 {
                  display: table;
                  border-style: outset;
                  font-weight: 400;
                  justify-content: center;
                  align-self: flex-start;
                  justify-items: center;
                  justify-self: center;
                  object-fit: fill;
                  list-style-type: circle;
                  content: none;
                  background-image: linear-gradient(to bottom right, green, blue);
                }

                .extra-enums-3 {
                  display: inline;
                  border-style: hidden;
                  font-weight: 700;
                  align-self: flex-end;
                  justify-items: end;
                  justify-self: end;
                  object-fit: none;
                  list-style-type: disc;
                  content: normal;
                  background-image: linear-gradient(to bottom left, #112233, #445566);
                }

                .extra-enums-4 {
                  display: inline-flex;
                  border-style: solid;
                  font-weight: 600;
                  justify-items: start;
                  justify-self: start;
                  list-style-type: none;
                }

                .extra-enums-5 {
                  display: table-row;
                  justify-items: left;
                  justify-self: auto;
                }

                .extra-enums-6 {
                  display: table-cell;
                  justify-items: right;
                  justify-self: stretch;
                }
                """.trimIndent(),
                Charsets.UTF_8
            )

            val project = ProjectBuilder.builder().withProjectDir(tempRoot).build()
            val task = project.tasks.register("compileSassW6", GenericUiSassCompileTask::class.java).get().apply {
                sourceDirectory.set(srcDir)
                compileSass.set(true)
                generateWebCss.set(true)
                precompileToKotlin.set(true)
                kotlinPackageName.set("com.w6.styles")
                minify.set(false)
                includeBootstrapVariables.set(true)
                outputDirectory.set(outDir)
                webCssOutputDirectory.set(webCssDir)
                kotlinOutputDirectory.set(ktDir)
            }
            task.compileStyles()

            val ktText = ktDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.joinToString("\n") { it.readText() }
            expect(ktText.contains("CssProperty.BACKDROP_FILTER")).toBe(true)
            expect(ktText.contains("CalcFunctionKind.CLAMP")).toBe(true)
            expect(ktText.contains("LinearGradient(")).toBe(true)
            expect(ktText.contains("CssContentValue.Text")).toBe(true)

            // Exercise Companion static helpers directly
            val themed = GenericUiSassCompileTask.compileThemedScssForLightAndDarkStatic(
                source = """
                // line comment with 'quote'
                .a {
                  font-family: "Foo // 'bar'";
                  padding: 16dp 8sp;
                  color: darken(#884422, 10%);
                  border-color: rgba(10%, 20%, 30%, 50%);
                  background-color: mix(red, blue, 25%);
                }
                @media (min-width: 600px) {
                  .a {
                    width: #{10px + 20px};
                    &.b { margin: 4dp; }
                  }
                }
                """.trimIndent(),
                lightPalette = mapOf("primary" to "#112233"),
                darkPalette = mapOf("primary" to "#445566"),
                themeMode = "auto",
                minifyOutput = false
            )
            expect(themed.contains("px")).toBe(true)

            val splitSemi = GenericUiSassCompileTask.splitTopLevelSemicolonsStatic("a: '1;2'; b: \"3;4\"; c: (5;6); d: 7")
            expect(splitSemi.size).toBe(4)
            val splitComma = GenericUiSassCompileTask.splitTopLevelCommasStatic("rgb(1, 2, 3), 'a,b', \"c,d\"")
            expect(splitComma.size).toBe(3)

            // Exercise Companion private color/comment/expression helpers via reflection
            val compCls = GenericUiSassCompileTask.Companion::class.java
            val parseColorMethod = compCls.getDeclaredMethod("parseSassColorStatic", String::class.java).apply { isAccessible = true }
            for (c in listOf("transparent", "white", "black", "red", "green", "blue", "gray", "yellow", "cyan", "magenta", "orange", "#123", "#1234", "#112233", "#11223344", "rgba(10, 20, 30, 0.5)", "bad")) {
                parseColorMethod.invoke(GenericUiSassCompileTask.Companion, c)
            }
            val rgbToHslMethod = compCls.getDeclaredMethod(
                "rgbToHslStatic",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            ).apply { isAccessible = true }
            expect(rgbToHslMethod.invoke(GenericUiSassCompileTask.Companion, 128, 128, 128) != null).toBe(true)
            expect(rgbToHslMethod.invoke(GenericUiSassCompileTask.Companion, 255, 100, 50) != null).toBe(true)

            val evalFnMethod = compCls.getDeclaredMethod("evaluateSingleSassFunctionCallStatic", String::class.java, String::class.java)
                .apply { isAccessible = true }
            expect(evalFnMethod.invoke(GenericUiSassCompileTask.Companion, "rgb", "10 20 30 / 50%") != null).toBe(true)
            expect(evalFnMethod.invoke(GenericUiSassCompileTask.Companion, "rgb", "10, 20, 30")).toBe("#0a141e")
            expect(evalFnMethod.invoke(GenericUiSassCompileTask.Companion, "rgba", "#112233, 0.4") != null).toBe(true)
            expect(evalFnMethod.invoke(GenericUiSassCompileTask.Companion, "rgba", "10, 20, 30, 0.4") != null).toBe(true)
            expect(evalFnMethod.invoke(GenericUiSassCompileTask.Companion, "mix", "red, blue, 50%") != null).toBe(true)
            expect(evalFnMethod.invoke(GenericUiSassCompileTask.Companion, "opacify", "#11223380, 0.2") != null).toBe(true)
            expect(evalFnMethod.invoke(GenericUiSassCompileTask.Companion, "transparentize", "#112233, 0.2") != null).toBe(true)
            expect(evalFnMethod.invoke(GenericUiSassCompileTask.Companion, "unknownFn", "1")).toBeNull()
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    it("GenericUiVlcBundler covers isUpToDate, resolveRequestedPlatforms, stage macOS/Linux/Windows, plugin filtering, candidates, and compilation error/copy helpers", timeoutMs = 45_000L) {
        val tempRoot = Files.createTempDirectory("wave6-vlc-bundler").toFile()
        try {
            val bundler = GenericUiVlcBundler
            val outDir = File(tempRoot, "vlc-out")

            // 1. resolveRequestedPlatforms (explicit vs host fallback)
            expect(bundler.resolveRequestedPlatforms(setOf(" macOS ", "Linux"))).toEqual(setOf("macos", "linux"))
            expect(bundler.resolveRequestedPlatforms(emptySet()).isNotEmpty()).toBe(true)

            // 2. isUpToDate when bundleVlcOnDesktop = false
            expect(bundler.isUpToDate(outDir, false, null, false, emptySet())).toBe(false)
            bundler.stage(outDir, bundleVlcOnDesktop = false, enableVlcHdrToneMapping = true, enableVlcHardwareDecode = false)
            expect(bundler.isUpToDate(outDir, false, null, false, emptySet())).toBe(true)

            // 3. Unsupported explicit platform throws GradleException
            var badPlatErr: GradleException? = null
            try {
                bundler.stage(outDir, true, true, true, explicitDir = null, searchSystem = false, targetPlatforms = setOf("solaris"))
            } catch (ex: GradleException) {
                badPlatErr = ex
            }
            expect(badPlatErr?.message?.contains("Unsupported LibVLC target platform") == true).toBe(true)

            // 4. Synthetic macOS VLC staging + filtered plugins (essential, heavy excluded, nested dir, jar excluded)
            val macSrc = File(tempRoot, "vlc-src-mac").apply {
                File(this, "lib").mkdirs()
                File(this, "lib/libvlc.5.dylib").writeBytes(byteArrayOf(1, 2, 3))
                File(this, "lib/libvlccore.9.dylib").writeBytes(byteArrayOf(4, 5, 6))
                File(this, "plugins/codec/nested").mkdirs()
                File(this, "plugins/codec/nested/libopus_plugin.dylib").writeBytes(byteArrayOf(7))
                File(this, "plugins/codec/ignored.jar").writeBytes(byteArrayOf(8))
                File(this, "plugins/video_output/libvout_plugin.dylib").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(9)) }
                File(this, "plugins/demux/libx264_plugin.dylib").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(10)) }
                File(this, "plugins/nonessential/libfoo.dylib").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(11)) }
            }
            bundler.stage(outDir, true, true, true, explicitDir = macSrc, searchSystem = false, targetPlatforms = setOf("macos"))
            expect(File(outDir, "macos/libvlc.5.dylib").isFile).toBe(true)
            expect(File(outDir, "macos/plugins/codec/nested/libopus_plugin.dylib").isFile).toBe(true)
            expect(File(outDir, "macos/plugins/codec/ignored.jar").exists()).toBe(false)
            expect(File(outDir, "macos/plugins/demux/libx264_plugin.dylib").exists()).toBe(false)
            expect(File(outDir, "macos/plugins/nonessential").exists()).toBe(false)
            // isUpToDate for macOS
            val macUpToDate = bundler.isUpToDate(outDir, true, macSrc, false, setOf("macos"))
            expect(macUpToDate || !System.getProperty("os.name").lowercase().contains("mac")).toBe(true)

            // 5. Synthetic Linux VLC staging
            val linSrc = File(tempRoot, "vlc-src-lin").apply {
                File(this, "lib").mkdirs()
                File(this, "lib/libvlc.so.5").writeBytes(byteArrayOf(1, 2, 3))
                File(this, "lib/libvlccore.so.9").writeBytes(byteArrayOf(4, 5, 6))
                File(this, "plugins/audio_output").mkdirs()
                File(this, "plugins/audio_output/libpulse.so").writeBytes(byteArrayOf(7))
            }
            bundler.stage(outDir, true, false, true, explicitDir = linSrc, searchSystem = false, targetPlatforms = setOf("linux"))
            expect(File(outDir, "linux/libvlc.so.5").isFile).toBe(true)
            expect(File(outDir, "linux/plugins/audio_output/libpulse.so").isFile).toBe(true)
            bundler.isUpToDate(outDir, true, linSrc, false, setOf("linux"))

            // 6. Synthetic Windows VLC staging + missing platform error branches
            val winSrc = File(tempRoot, "vlc-src-win").apply {
                mkdirs()
                File(this, "libvlc.dll").writeBytes(byteArrayOf(1, 2, 3))
                File(this, "libvlccore.dll").writeBytes(byteArrayOf(4, 5, 6))
                File(this, "plugins/codec").mkdirs()
                File(this, "plugins/codec/libavcodec_plugin.dll").writeBytes(byteArrayOf(7))
            }
            bundler.stage(outDir, true, true, true, explicitDir = winSrc, searchSystem = false, targetPlatforms = setOf("windows"))
            expect(File(outDir, "windows/libvlc.dll").isFile).toBe(true)
            bundler.isUpToDate(outDir, true, winSrc, false, setOf("windows"))

            val emptyDir = File(tempRoot, "empty-vlc").apply { mkdirs() }
            for (plat in listOf("windows", "macos", "linux")) {
                var missErr: GradleException? = null
                try {
                    bundler.stage(File(tempRoot, "fail-$plat"), true, true, true, explicitDir = emptyDir, searchSystem = false, targetPlatforms = setOf(plat))
                } catch (ex: GradleException) {
                    missErr = ex
                }
                expect(missErr?.message?.contains("LibVLC") == true).toBe(true)
            }

            // 7. Candidate/finder helpers + reflection on private process/copy helpers
            bundler.findWindowsVlcDirectory(emptyDir, searchSystem = true)
            bundler.findMacosVlcDirectory(emptyDir, searchSystem = true)
            bundler.findLinuxVlcDirectory(emptyDir, searchSystem = true)
            bundler.expectedLinuxOpusFixPluginNames()
            bundler.canCompileWindowsOpusFixDll()

            val vlcCls = GenericUiVlcBundler::class.java
            val findPathMethod = vlcCls.getDeclaredMethod("findRunnableOnPath", Array<String>::class.java).apply { isAccessible = true }
            findPathMethod.invoke(bundler, arrayOf("nonexistent_bin_w6_1", "nonexistent_bin_w6_2") as Any)

            val compileCMethod = vlcCls.getDeclaredMethod("compileCWithProcess", List::class.java, File::class.java, File::class.java)
                .apply { isAccessible = true }
            val dummyTarget = File(tempRoot, "dummy-out.dll")
            val javaExe = wave6SassResolveJavaExe()
            expect(compileCMethod.invoke(bundler, listOf(javaExe.absolutePath, "-badflag-w6"), dummyTarget, tempRoot)).toBe(false)

            val publishMethod = vlcCls.getDeclaredMethod("publishOpusFixPluginCopies", File::class.java, Array<File>::class.java)
                .apply { isAccessible = true }
            val compiledFake = File(tempRoot, "compiled.so").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            val copyA = File(tempRoot, "pub/a/p.so")
            val copyB = File(tempRoot, "pub/b/p.so")
            publishMethod.invoke(bundler, compiledFake, arrayOf(copyA, copyB) as Any)
            expect(copyA.isFile && copyB.isFile).toBe(true)

            val stageMacOpusMethod = vlcCls.getDeclaredMethod("stageMacosOpusFixPlugin", File::class.java).apply { isAccessible = true }
            stageMacOpusMethod.invoke(bundler, File(outDir, "macos"))
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
