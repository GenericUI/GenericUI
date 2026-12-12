package com.nexustools.genericui.plugin

import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import com.nexustools.knode.jest.dsl.jestSuite
import org.gradle.testfixtures.ProjectBuilder
import java.io.File

@JestSuite
val cursesBackendPluginSuite: JestSuiteNode = jestSuite("CursesBackendPluginTest") {
    it("resolves curses variant scope, style mask, and backend configuration cleanly", timeoutMs = 30_000L) {
        expect(GenericUiVariantScope.fromNameOrNull("curses")).toBe(GenericUiVariantScope.CURSES)
        expect(GenericUiVariantScope.fromNameOrNull("cursesMain")).toBe(GenericUiVariantScope.CURSES)
        expect(GenericUiVariantScope.fromNameOrNull("terminal")).toBe(GenericUiVariantScope.CURSES)
        expect(GenericUiVariantScope.fromNameOrNull("tui")).toBe(GenericUiVariantScope.CURSES)
        expect(GenericUiVariantScope.CURSES in GenericUiVariantScope.ALL_BACKENDS).toBe(true)

        val chain = GenericUiVariantScope.specificityChainFor(GenericUiVariantScope.CURSES)
        expect(chain).toEqual(
            listOf(
                GenericUiVariantScope.COMMON,
                GenericUiVariantScope.SYSTEM_COMMON,
                GenericUiVariantScope.CURSES
            )
        )

        expect(GenericUiBackendStyleMask.parseToken("curses")).toEqual(GenericUiBackendStyleMask.CURSES)
        expect(GenericUiBackendStyleMask.parseToken("terminal")).toEqual(GenericUiBackendStyleMask.TERMINAL)
        expect(GenericUiBackendStyleMask.formatCanonicalDirective(GenericUiBackendStyleMask.CURSES)).toBe("@curses")
        expect(GenericUiBackendStyleMask.formatKotlinExpr(GenericUiBackendStyleMask.CURSES))
            .toBe("BackendStyleMask.CURSES")
        expect(GenericUiBackendStyleMask.ALL).toEqual(0x3FF)

        val backends = GenericUiBackendsConfig()
        expect(backends.cursesEnabled).toBe(false)
        expect(backends.requiresCursesModule).toBe(false)

        backends.curses {
            jvmOnly()
        }
        expect(backends.cursesEnabled).toBe(true)
        expect(backends.cursesConfig.enableJvm).toBe(true)
        expect(backends.cursesConfig.enableLinuxX64).toBe(false)
        expect(backends.requiresSystemModule).toBe(true)
        expect(backends.requiresCursesModule).toBe(true)
        expect(com.nexustools.knode.gradle.KNodeTargetScope.JVM in backends.enabledTargetScopes()).toBe(true)
        expect(backends.desktopJvmEnabled).toBe(false)
        expect(backends.enabledBackendModulePaths()).toEqual(listOf(":system", ":curses"))
    }

    it("classifies com.nexustools.genericui:curses in native shared library catalog", timeoutMs = 30_000L) {
        val group = GenericUiNativeSharedLibraryCatalog.classifyKlibGroup(
            uniqueName = "com.nexustools.genericui:curses",
            konanTargetName = "linux_x64",
            backendVariant = "curses"
        )
        expect(group).toBe("genericui-curses")
        expect(
            GenericUiNativeSharedLibraryCatalog.backendGroupId("mingw_x64", "curses")
        ).toBe("genericui-curses")
    }

    it("generates Curses launcher main and wires extension variant config", timeoutMs = 30_000L) {
        val project = ProjectBuilder.builder().withName("curses-consumer").build()
        project.group = "com.example.curses"
        project.version = "1.0.0"

        val srcDir = File(project.projectDir, "src/commonMain/kotlin/com/example/curses").apply { mkdirs() }
        File(srcDir, "MainFragment.kt").writeText(
            """
            package com.example.curses

            import com.nexustools.genericui.component.fragment.Fragment
            import com.nexustools.genericui.component.fragment.MainAppFragment

            @MainAppFragment
            class MainFragment : Fragment()
            """.trimIndent()
        )

        project.pluginManager.apply("com.nexustools.genericui")
        val ext = project.extensions.getByType(GenericUiExtension::class.java)
        ext.backends {
            curses(true)
        }
        ext.curses {
            title = "Terminal Demo"
        }

        expect(ext.variantConfigFor(GenericUiVariantScope.CURSES).title).toBe("Terminal Demo")
        expect(GenericUiVariantScope.CURSES in GenericUiGenerateLaunchersTask.LAUNCHER_BACKEND_SCOPES).toBe(true)
        expect(GenericUiVariantScope.CURSES in GenericUiGenerateLaunchersTask.enabledLauncherBackendScopes(ext.backends)).toBe(true)

        val outputDir = File(project.projectDir, "build/generated/genericui/launchers")
        val generated = GenericUiGenerateLaunchersTask.generateForProject(
            projectDir = project.projectDir,
            outputRootDir = outputDir,
            extension = ext,
            projectGroup = "com.example.curses"
        )

        val cursesMain = generated.firstOrNull {
            it.invariantSeparatorsPath.contains("/curses/kotlin/") &&
                it.readText().contains("com.nexustools.genericui.curses.core.CursesLauncher.launch")
        }
        expect(cursesMain).toBeNotNull()
    }
}
