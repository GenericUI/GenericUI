package com.nexustools.genericui.plugin.packaging.tasks

import com.nexustools.genericui.plugin.packaging.builders.LinuxAppImageBuilder
import com.nexustools.genericui.plugin.packaging.builders.LinuxDebBuilder
import com.nexustools.genericui.plugin.packaging.builders.LinuxFlatpakBuilder
import com.nexustools.genericui.plugin.packaging.builders.LinuxRpmBuilder
import com.nexustools.genericui.plugin.packaging.builders.LinuxTarGzBuilder
import com.nexustools.genericui.plugin.packaging.builders.LinuxZipBuilder
import com.nexustools.genericui.plugin.packaging.builders.MacDmgBuilder
import com.nexustools.genericui.plugin.packaging.builders.ReleaseFormatBuilder
import com.nexustools.genericui.plugin.packaging.builders.WindowsMsiBuilder
import com.nexustools.genericui.plugin.packaging.builders.WindowsZipBuilder
import com.nexustools.genericui.plugin.packaging.config.GenericUiPackagingConfig
import com.nexustools.genericui.plugin.packaging.model.ReleaseAppMetadata
import com.nexustools.genericui.plugin.packaging.model.ReleaseArtifactEntry
import com.nexustools.genericui.plugin.packaging.model.ReleaseArtifactManifest
import com.nexustools.genericui.plugin.packaging.model.ReleaseBuildRequest
import com.nexustools.genericui.plugin.packaging.model.ReleaseCpuArch
import com.nexustools.genericui.plugin.packaging.model.ReleasePackageFormat
import com.nexustools.genericui.plugin.packaging.model.ReleaseTargetPlatform
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File
import java.security.MessageDigest

/**
 * Cacheable Gradle task that stages an assembled dist directory, runs one or more
 * [ReleaseFormatBuilder]s for a specific `(platform, arch, variant, format)` tuple,
 * invokes optional [com.nexustools.genericui.plugin.packaging.config.ReleaseSigningConfig] hooks,
 * and writes `SHA256SUMS.txt` + `release-manifest.json`.
 */
@CacheableTask
abstract class GenericUiPackageReleaseTask : DefaultTask() {

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    @get:Optional
    abstract val distDirectory: DirectoryProperty

    @get:Input
    abstract val platformId: Property<String>

    @get:Input
    abstract val archId: Property<String>

    @get:Input
    abstract val variantName: Property<String>

    @get:Input
    abstract val formatIds: ListProperty<String>

    @get:Input
    abstract val metadata: Property<ReleaseAppMetadata>

    @get:Input
    abstract val packagingConfig: Property<GenericUiPackagingConfig>

    @get:Input
    abstract val writeChecksums: Property<Boolean>

    @get:Input
    @get:Optional
    abstract val secondaryExecutableNames: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val secondaryExecutableSuffixes: ListProperty<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    init {
        secondaryExecutableNames.convention(emptyList())
        secondaryExecutableSuffixes.convention(emptyList())
    }

    @TaskAction
    fun packageRelease() {
        val platform = ReleaseTargetPlatform.fromId(platformId.get())
            ?: throw GradleException("Unknown release platform '${platformId.get()}'.")
        val arch = ReleaseCpuArch.fromId(archId.get())
            ?: throw GradleException("Unknown release architecture '${archId.get()}'.")
        val variant = variantName.get()
        val appMeta = metadata.get()
        val pkgCfg = packagingConfig.get()
        val outDir = outputDirectory.get().asFile
        outDir.mkdirs()

        val distDir = distDirectory.orNull?.asFile
            ?: throw GradleException("Missing distDirectory for $name.")
        if (!distDir.exists()) {
            throw GradleException("Distribution directory does not exist for task $name: ${distDir.absolutePath}")
        }

        val formats = formatIds.get().mapNotNull { ReleasePackageFormat.fromId(it, platform) }
        if (formats.isEmpty()) return

        val entries = GenericUiStagingCollector.collectStagedEntries(
            distDir = distDir,
            platform = platform,
            metadata = appMeta,
            packaging = pkgCfg,
            secondaryExecutableNames = secondaryExecutableNames.getOrElse(emptyList())
                .map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet(),
            secondaryExecutableSuffixes = secondaryExecutableSuffixes.getOrElse(emptyList())
                .map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        )
        val request = ReleaseBuildRequest(
            platform = platform,
            arch = arch,
            variant = variant,
            inputDir = distDir,
            outputDir = outDir,
            formats = formats,
            packagingConfig = pkgCfg
        )

        val emitted = mutableListOf<ReleaseArtifactEntry>()
        for (fmt in formats) {
            val builder = builderFor(fmt)
            val artifactFile = builder.build(request, entries, appMeta)
            val entry = ReleaseArtifactEntry(
                platform = platform.id,
                arch = arch.id,
                variant = variant,
                format = fmt.id,
                fileName = artifactFile.name,
                filePath = artifactFile.absolutePath,
                sizeBytes = artifactFile.length(),
                sha256 = sha256Hex(artifactFile)
            )
            if (pkgCfg.signing.enabled) {
                pkgCfg.signing.onPackageArtifact?.invoke(entry, artifactFile)
            }
            emitted.add(entry)
            logger.lifecycle("GenericUI Release Packager wrote {} ({} bytes)", artifactFile.name, artifactFile.length())
        }

        if (writeChecksums.getOrElse(true) && emitted.isNotEmpty()) {
            writeOrUpdateManifest(outDir, appMeta, emitted)
        }
    }

    companion object {
        private val MANIFEST_LOCK = Any()

        fun builderFor(format: ReleasePackageFormat): ReleaseFormatBuilder = when (format) {
            ReleasePackageFormat.WIN_MSI -> WindowsMsiBuilder()
            ReleasePackageFormat.WIN_ZIP -> WindowsZipBuilder()
            ReleasePackageFormat.MAC_DMG -> MacDmgBuilder()
            ReleasePackageFormat.LINUX_DEB -> LinuxDebBuilder()
            ReleasePackageFormat.LINUX_RPM -> LinuxRpmBuilder()
            ReleasePackageFormat.LINUX_APPIMAGE -> LinuxAppImageBuilder()
            ReleasePackageFormat.LINUX_FLATPAK -> LinuxFlatpakBuilder()
            ReleasePackageFormat.LINUX_TAR_GZ -> LinuxTarGzBuilder()
            ReleasePackageFormat.LINUX_ZIP -> LinuxZipBuilder()
        }

        private fun sha256Hex(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(16384)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    digest.update(buf, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        }

        private fun writeOrUpdateManifest(
            outDir: File,
            meta: ReleaseAppMetadata,
            newEntries: List<ReleaseArtifactEntry>
        ) {
            synchronized(MANIFEST_LOCK) {
                val manifestFile = File(outDir, "release-manifest.json")
                val existingByFileName = linkedMapOf<String, ReleaseArtifactEntry>()
                if (manifestFile.isFile) {
                    parseExistingEntries(manifestFile.readText(Charsets.UTF_8)).forEach {
                        existingByFileName[it.fileName] = it
                    }
                }
                for (entry in newEntries) {
                    existingByFileName[entry.fileName] = entry
                }
                val manifest = ReleaseArtifactManifest(
                    appId = meta.appId,
                    appName = meta.appName,
                    version = meta.version,
                    artifacts = existingByFileName.values.sortedBy { it.fileName }
                )
                manifest.writeToDirectory(outDir)
            }
        }

        private fun parseExistingEntries(json: String): List<ReleaseArtifactEntry> {
            val entries = mutableListOf<ReleaseArtifactEntry>()
            val blockRegex = Regex("\\{\\s*\"platform\"\\s*:.*?\\}", setOf(RegexOption.DOT_MATCHES_ALL))
            for (match in blockRegex.findAll(json)) {
                val block = match.value
                val platform = extractJsonString(block, "platform") ?: continue
                val arch = extractJsonString(block, "arch") ?: continue
                val variant = extractJsonString(block, "variant") ?: "production"
                val format = extractJsonString(block, "format") ?: continue
                val fileName = extractJsonString(block, "fileName") ?: continue
                val filePath = extractJsonString(block, "filePath") ?: ""
                val sha256 = extractJsonString(block, "sha256") ?: ""
                val sizeBytes = extractJsonLong(block, "sizeBytes") ?: 0L
                entries.add(
                    ReleaseArtifactEntry(
                        platform = platform,
                        arch = arch,
                        variant = variant,
                        format = format,
                        fileName = fileName,
                        filePath = filePath,
                        sizeBytes = sizeBytes,
                        sha256 = sha256
                    )
                )
            }
            return entries
        }

        private fun extractJsonString(block: String, key: String): String? {
            val regex = Regex("\"$key\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
            val raw = regex.find(block)?.groupValues?.get(1) ?: return null
            return raw.replace("\\\"", "\"").replace("\\\\", "\\")
        }

        private fun extractJsonLong(block: String, key: String): Long? {
            val regex = Regex("\"$key\"\\s*:\\s*(\\d+)")
            return regex.find(block)?.groupValues?.get(1)?.toLongOrNull()
        }
    }
}
