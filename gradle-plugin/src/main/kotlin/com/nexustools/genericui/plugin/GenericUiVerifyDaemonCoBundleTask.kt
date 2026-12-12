package com.nexustools.genericui.plugin

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption

/**
 * Verifies a staged native desktop distribution co-bundled with a local daemon binary:
 * ensures the daemon executable and `daemongui-bundle.properties` exist, every required shared
 * library from the daemon plan is present, zero managed shared libraries appear more than once,
 * and zero `*.dll.a` or `*.kexe` artifacts remain in the distribution.
 */
@DisableCachingByDefault(because = "Validates staged native desktop distribution layout")
abstract class GenericUiVerifyDaemonCoBundleTask : DefaultTask() {

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val distDirectory: DirectoryProperty

    @get:Input
    abstract val daemonExecutableName: Property<String>

    @get:Input
    abstract val requiredSharedLibraries: SetProperty<String>

    @get:Input
    abstract val windowsTarget: Property<Boolean>

    @get:Input
    abstract val macOsTarget: Property<Boolean>

    init {
        group = GenericUiGradlePlugin.TASK_GROUP
        description = "Verifies co-bundled daemon executable, metadata, and deduplicated shared libraries."
        requiredSharedLibraries.convention(emptySet())
        windowsTarget.convention(false)
        macOsTarget.convention(false)
    }

    @TaskAction
    fun verifyCoBundle() {
        verifyDirectory(
            distDir = distDirectory.get().asFile,
            daemonExecutableName = daemonExecutableName.get(),
            requiredSharedLibraries = requiredSharedLibraries.getOrElse(emptySet()),
            isWindowsTarget = windowsTarget.getOrElse(false),
            isMacOsTarget = macOsTarget.getOrElse(false)
        )
    }

    companion object {
        fun verifyDirectory(
            distDir: File,
            daemonExecutableName: String,
            requiredSharedLibraries: Set<String> = emptySet(),
            isWindowsTarget: Boolean = false,
            isMacOsTarget: Boolean = false
        ) {
            if (!distDir.isDirectory) {
                throw GradleException(
                    "Daemon co-bundle verification failed: dist directory does not exist at '${distDir.absolutePath}'."
                )
            }

            val appBundle = if (isMacOsTarget) {
                distDir.listFiles()?.firstOrNull { it.isDirectory && it.name.endsWith(".app") }
                    ?: throw GradleException(
                        "Daemon co-bundle verification failed: missing .app bundle in '${distDir.absolutePath}'."
                    )
            } else {
                null
            }

            val binaryDir = if (appBundle != null) File(appBundle, "Contents/MacOS") else distDir
            val metadataDir = if (appBundle != null) File(appBundle, "Contents/Resources") else distDir
            val libsDir = if (appBundle != null) File(appBundle, "Contents/Frameworks") else distDir
            val scanRoot = appBundle ?: distDir

            val expectedExeName = GenericUiDaemonCoBundler.formatDistExecutableName(daemonExecutableName, isWindowsTarget)
            val expectedExeFile = File(binaryDir, expectedExeName)
            if (!expectedExeFile.isFile) {
                throw GradleException(
                    "Daemon co-bundle verification failed: missing daemon executable '${expectedExeFile.absolutePath}'."
                )
            }

            val bundleProps = File(metadataDir, GenericUiDaemonCoBundler.BUNDLE_PROPERTIES_NAME)
            if (!bundleProps.isFile) {
                throw GradleException(
                    "Daemon co-bundle verification failed: missing '${bundleProps.absolutePath}'."
                )
            }

            val managedLibCounts = LinkedHashMap<String, MutableList<File>>()
            val forbiddenFiles = mutableListOf<File>()

            GenericUiSymlinkPreservingCopy.walkPathsNoFollow(distDir, bottomUp = false) { path ->
                if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) return@walkPathsNoFollow
                val file = path.toFile()
                val lower = file.name.lowercase()
                if (lower.endsWith(".dll.a") || lower.endsWith(".kexe")) {
                    forbiddenFiles += file
                }
                if (scanRoot == distDir || file.toPath().startsWith(scanRoot.toPath())) {
                    if (GenericUiBuildNativeSharedLibsTask.isManagedSharedLibraryFileName(file.name)) {
                        managedLibCounts.getOrPut(file.name) { mutableListOf() }.add(file)
                    }
                }
            }

            if (forbiddenFiles.isNotEmpty()) {
                throw GradleException(
                    "Daemon co-bundle verification failed: forbidden *.dll.a or *.kexe file(s) present: " +
                        forbiddenFiles.joinToString { it.absolutePath }
                )
            }

            val duplicates = managedLibCounts.filterValues { it.size > 1 }
            if (duplicates.isNotEmpty()) {
                val summary = duplicates.entries.joinToString("; ") { (name, paths) ->
                    "$name (${paths.size}x: ${paths.joinToString { it.absolutePath }})"
                }
                throw GradleException(
                    "Daemon co-bundle verification failed: duplicate managed shared libraries detected: $summary"
                )
            }

            val presentLibNames = libsDir.listFiles()
                ?.filter {
                    val p = it.toPath()
                    (Files.isSymbolicLink(p) || Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
                }
                ?.mapTo(HashSet()) { it.name }
                .orEmpty()

            val missingLibs = requiredSharedLibraries.filter { it !in presentLibNames }.sorted()
            if (missingLibs.isNotEmpty()) {
                throw GradleException(
                    "Daemon co-bundle verification failed: missing required daemon shared library(ies) " +
                        "${missingLibs.joinToString()} in '${libsDir.absolutePath}'."
                )
            }
        }
    }
}
