package com.nexustools.genericui.ide.generator

import com.nexustools.genericui.ide.model.GenericUiExtensionCatalog
import com.nexustools.genericui.ide.model.GenericUiProjectConfig
import com.nexustools.genericui.ide.model.GenericUiStarterSnippet
import com.nexustools.knode.idea.generator.KNodeStarterSourceGenerator

/**
 * Generates starter Kotlin Multiplatform source files (`MainFragment.kt`), descriptor-contributed
 * companion starter files, `knode:jest` (`@JestSuite` / `JestElectricRunner.suite`) test suites,
 * SASS stylesheets (`main.scss`), and bundled `AGENTS.md` without hardcoding extension-specific
 * imports or classes.
 */
open class GenericUiStarterSourceGenerator : KNodeStarterSourceGenerator() {

    /**
     * Loads the bundled GenericUI consumer `AGENTS.md` template from classpath resources
     * (`META-INF/genericui/templates/AGENTS.md`), failing fast if missing.
     */
    fun generateAgentsMd(config: GenericUiProjectConfig): String {
        val classLoader = this::class.java.classLoader ?: ClassLoader.getSystemClassLoader()
        val stream = classLoader.getResourceAsStream(BUNDLED_GENERICUI_AGENTS_TEMPLATE_RESOURCE)
            ?: throw IllegalStateException(
                "Missing bundled GenericUI AGENTS.md template resource '$BUNDLED_GENERICUI_AGENTS_TEMPLATE_RESOURCE'"
            )
        return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    /**
     * Generates `src/commonMain/kotlin/<packagePath>/MainFragment.kt` using core templates
     * (`STANDARD_FRAGMENT`, `WIZARD_PAGE_SYSTEM`) or template/snippet metadata discovered from [catalog].
     */
    fun generateMainFragmentKt(
        config: GenericUiProjectConfig,
        catalog: GenericUiExtensionCatalog = config.discoverCatalog()
    ): String = buildString {
        val resolvedExtensions = config.resolvedExtensions(catalog)
        val template = config.resolveTemplate(catalog)
        val useDsl = catalog.isCompanionRoleEnabled("dsl", resolvedExtensions)
        val snippets = catalog.starterSnippetsFor(resolvedExtensions, template.id, config.selectedBackends)
        val stylingSnippets = snippets.filter { it.replacesCoreStyling }
        val bodySnippets = snippets.filter { !it.replacesCoreStyling }

        val imports = linkedSetOf(
            "com.nexustools.genericui.component.fragment.Fragment",
            "com.nexustools.genericui.component.fragment.FragmentBundle",
            "com.nexustools.genericui.component.fragment.MainAppFragment",
            "com.nexustools.genericui.enums.css.CssCursor",
            "com.nexustools.genericui.theme.SpacingScale"
        )
        val templateImports = if (useDsl && template.dslImports.isNotEmpty()) {
            template.dslImports
        } else {
            template.imports
        }
        templateImports.mapTo(imports) { renderPlaceholders(it, config).trim() }

        for (snippet in snippets) {
            val snippetImports = if (useDsl && snippet.dslImports.isNotEmpty()) {
                snippet.dslImports
            } else {
                snippet.imports
            }
            snippetImports.mapTo(imports) { renderPlaceholders(it, config).trim() }
        }

        appendLine("package ${config.packageName}")
        appendLine()
        for (imp in imports.filter { it.isNotEmpty() }.sorted()) {
            appendLine("import $imp")
        }
        appendLine()

        val docLines = template.docLines.ifEmpty {
            listOf(template.description.ifBlank { "Primary application fragment for {{projectName}}." })
        }
        appendLine("/**")
        for (line in docLines) {
            val rendered = renderPlaceholders(line, config)
            if (rendered.isBlank()) {
                appendLine(" *")
            } else {
                appendLine(" * $rendered")
            }
        }
        appendLine(" */")
        appendLine("@MainAppFragment")
        appendLine("class MainFragment : Fragment() {")
        appendLine("    val title: String = \"${config.projectName}${renderPlaceholders(template.fragmentTitleSuffix, config)}\"")
        for (prop in template.classProperties) {
            appendLine("    ${renderPlaceholders(prop, config)}")
        }
        appendLine()
        appendLine("    override fun onCreate(savedState: FragmentBundle?) {")
        appendLine("        super.onCreate(savedState)")

        val activeDslStylingLines = if (useDsl) {
            stylingSnippets.flatMap { snippet ->
                if (snippet.dslOnCreateLines.isNotEmpty()) snippet.dslOnCreateLines else snippet.onCreateLines
            }
        } else {
            emptyList()
        }
        if (activeDslStylingLines.isNotEmpty()) {
            for (line in activeDslStylingLines) {
                appendLine("        ${renderPlaceholders(line, config)}")
            }
        } else {
            appendCoreStylingSnippet()
        }

        val templateBodyLines = if (useDsl && template.dslOnCreateLines.isNotEmpty()) {
            template.dslOnCreateLines
        } else {
            template.onCreateLines
        }
        for (line in templateBodyLines) {
            appendLine("        ${renderPlaceholders(line, config)}")
        }

        for (snippet in bodySnippets) {
            for (line in selectSnippetLines(snippet, useDsl)) {
                appendLine("        ${renderPlaceholders(line, config)}")
            }
        }

        appendLine("    }")
        append("}")
    }

    /**
     * Generates relative-path -> content pairs for all companion starter files contributed by
     * enabled extension descriptors in [catalog].
     */
    fun generateCompanionFiles(
        config: GenericUiProjectConfig,
        catalog: GenericUiExtensionCatalog = config.discoverCatalog()
    ): Map<String, String> {
        val resolvedExtensions = config.resolvedExtensions(catalog)
        val useDsl = catalog.isCompanionRoleEnabled("dsl", resolvedExtensions)
        val companions = catalog.companionFilesFor(config.selectedExtensions, config.selectedBackends)
        if (companions.isEmpty()) return emptyMap()

        val result = linkedMapOf<String, String>()
        for (companion in companions) {
            val relPath = renderPlaceholders(companion.relativePathTemplate, config)
                .trim()
                .replace('\\', '/')
                .trimStart('/')
            if (relPath.isEmpty()) continue
            val rawContent = if (useDsl && !companion.dslContentTemplate.isNullOrBlank()) {
                companion.dslContentTemplate
            } else {
                companion.contentTemplate
            }
            result[relPath] = renderPlaceholders(rawContent, config)
        }
        return result
    }

    /**
     * Generates `src/commonJestElectricRunner/kotlin/<packagePath>/MainFragmentTest.kt`
     * powered by `knode:jest` (`@JestSuite`) and `:tests` (`JestElectricRunner.suite`) with an explicit timeout.
     */
    fun generateMainFragmentTestKt(config: GenericUiProjectConfig): String = buildString {
        appendLine("package ${config.packageName}")
        appendLine()
        appendLine("import com.nexustools.genericui.tests.JestElectricRunner")
        appendLine("import com.nexustools.knode.jest.dsl.JestSuite")
        appendLine("import com.nexustools.knode.jest.dsl.JestSuiteNode")
        appendLine()
        appendLine("/**")
        appendLine(" * Multi-backend UI test suite for ${config.projectName} powered by `:tests` (`JestElectricRunner`) and `knode:jest`.")
        appendLine(" */")
        appendLine("@JestSuite")
        appendLine("val mainFragmentJestSuite: JestSuiteNode = JestElectricRunner.suite(")
        appendLine("    suiteName = \"${config.projectName}\",")
        appendLine("    visualOnWindows = false")
        appendLine(") {")
        appendLine("    describe(\"MainFragment\") {")
        appendLine("        it(\"creates and resumes MainFragment\", timeoutMs = 15_000L) {")
        appendLine("            val controller = launchFragment { MainFragment() }")
        appendLine("            expect(controller.fragment.title.isNotBlank()).toBe(true)")
        appendLine("            controller.destroy()")
        appendLine("        }")
        appendLine("    }")
        append("}")
    }

    /**
     * Generates `src/commonMain/resources/styles/main.scss` with Bootstrap-compatible variables and theme rules.
     */
    fun generateStyleScss(config: GenericUiProjectConfig): String = buildString {
        appendLine("// ${config.projectName} - GenericUI SASS Stylesheet")
        appendLine("\$primary-accent: #0d6efd;")
        appendLine("\$surface-bg: #181a1f;")
        appendLine("\$surface-fg: #e6edf3;")
        appendLine("\$panel-radius: 8px;")
        appendLine()
        appendLine(".app-root {")
        appendLine("    background-color: \$surface-bg;")
        appendLine("    color: \$surface-fg;")
        appendLine("    padding: 16px;")
        appendLine()
        appendLine("    .toolbar-header {")
        appendLine("        border-radius: \$panel-radius;")
        appendLine("        border-color: \$primary-accent;")
        appendLine("    }")
        appendLine("}")
    }

    private fun StringBuilder.appendCoreStylingSnippet() {
        appendLine("        bootstrap.apply {")
        appendLine("            padding = SpacingScale.S3")
        appendLine("        }")
        appendLine("        style.apply {")
        appendLine("            cursor = CssCursor.DEFAULT")
        appendLine("        }")
    }

    private fun selectSnippetLines(
        snippet: GenericUiStarterSnippet,
        useDsl: Boolean
    ): List<String> =
        if (useDsl && snippet.dslOnCreateLines.isNotEmpty()) {
            snippet.dslOnCreateLines
        } else {
            snippet.onCreateLines
        }

    private fun renderPlaceholders(raw: String, config: GenericUiProjectConfig): String =
        raw
            .replace("{{projectName}}", config.projectName)
            .replace("{{packageName}}", config.packageName)
            .replace("{{packagePath}}", config.packageName.replace('.', '/'))
            .replace("{{appName}}", config.projectName)
            .replace("{{baseName}}", config.projectName)
            .replace("{{themeMode}}", config.themeMode)

    companion object {
        const val BUNDLED_GENERICUI_AGENTS_TEMPLATE_RESOURCE: String = "META-INF/genericui/templates/AGENTS.md"
    }
}
