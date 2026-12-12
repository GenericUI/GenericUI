package com.nexustools.genericui.plugin

import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.JavaExec
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * Executes GenericUI `JestElectricRunner` browser tests for a single isolated runtime (`js` or
 * `wasmJs`) by staging its separated test bundle and launching `:tests:web-runner`
 * (`SwingWebViewTestRunnerMain`) via [JavaExec] with strict runtime pinning.
 */
abstract class GenericUiSwingWebViewTestTask : JavaExec() {

    @get:Input
    abstract val runtime: Property<String>

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val bundleDir: DirectoryProperty

    @get:OutputDirectory
    abstract val junitXmlDir: DirectoryProperty

    @get:Input
    abstract val perTestTimeoutMs: Property<Long>

    @get:Input
    abstract val globalTimeoutMs: Property<Long>

    @get:Input
    abstract val visual: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val suiteFilter: Property<String>

    init {
        group = "verification"
        mainClass.convention(DEFAULT_RUNNER_MAIN_CLASS)
        perTestTimeoutMs.convention(15_000L)
        globalTimeoutMs.convention(120_000L)
        visual.convention(false)
        if (maxHeapSize.isNullOrBlank()) {
            maxHeapSize = "2560m"
        }
    }

    @TaskAction
    override fun exec() {
        val resolvedRuntime = runtime.get().trim()
        require(resolvedRuntime == RUNTIME_JS || resolvedRuntime == RUNTIME_WASM_JS) {
            "Unsupported GenericUI Web test runtime '$resolvedRuntime'; expected '$RUNTIME_JS' or '$RUNTIME_WASM_JS'."
        }
        val resolvedBundleDir = bundleDir.get().asFile
        require(resolvedBundleDir.isDirectory) {
            "Separated Web test bundle directory does not exist: ${resolvedBundleDir.absolutePath}"
        }
        val resolvedJunitXmlDir = junitXmlDir.get().asFile.apply { mkdirs() }

        val runnerArgs = buildList {
            add("--runtime=$resolvedRuntime")
            add("--bundleDir=${resolvedBundleDir.absolutePath}")
            add("--junitXml=${resolvedJunitXmlDir.absolutePath}")
            add("--perTestTimeoutMs=${perTestTimeoutMs.get().coerceAtLeast(100L)}")
            add("--globalTimeoutMs=${globalTimeoutMs.get().coerceAtLeast(1_000L)}")
            if (visual.getOrElse(false)) {
                add("--visual")
            }
            suiteFilter.orNull?.trim()?.takeIf { it.isNotEmpty() }?.let { filter ->
                add("--suiteFilter=$filter")
            }
        }
        args = runnerArgs
        super.exec()
    }

    companion object {
        const val DEFAULT_RUNNER_MAIN_CLASS =
            "com.nexustools.genericui.tests.webrunner.SwingWebViewTestRunnerMain"
        const val RUNTIME_JS = "js"
        const val RUNTIME_WASM_JS = "wasmJs"
    }
}
