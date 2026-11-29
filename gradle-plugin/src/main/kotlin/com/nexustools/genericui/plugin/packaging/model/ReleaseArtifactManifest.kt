package com.nexustools.genericui.plugin.packaging.model

import java.io.File
import java.io.Serializable

/**
 * Release manifest written alongside emitted artifacts (`release-manifest.json` and `SHA256SUMS.txt`).
 */
data class ReleaseArtifactManifest(
    val appId: String,
    val appName: String,
    val version: String,
    val artifacts: List<ReleaseArtifactEntry>
) : Serializable {

    fun toSha256SumsText(): String = buildString {
        for (a in artifacts.sortedBy { it.fileName }) {
            append(a.sha256)
            append("  ")
            append(a.fileName)
            append('\n')
        }
    }

    fun toJson(): String = buildString {
        append("{\n")
        append("  \"appId\": ").append(jsonQuote(appId)).append(",\n")
        append("  \"appName\": ").append(jsonQuote(appName)).append(",\n")
        append("  \"version\": ").append(jsonQuote(version)).append(",\n")
        append("  \"artifacts\": [")
        if (artifacts.isNotEmpty()) {
            append('\n')
            artifacts.forEachIndexed { idx, a ->
                append("    {\n")
                append("      \"platform\": ").append(jsonQuote(a.platform)).append(",\n")
                append("      \"arch\": ").append(jsonQuote(a.arch)).append(",\n")
                append("      \"variant\": ").append(jsonQuote(a.variant)).append(",\n")
                append("      \"format\": ").append(jsonQuote(a.format)).append(",\n")
                append("      \"fileName\": ").append(jsonQuote(a.fileName)).append(",\n")
                append("      \"filePath\": ").append(jsonQuote(a.filePath)).append(",\n")
                append("      \"sizeBytes\": ").append(a.sizeBytes).append(",\n")
                append("      \"sha256\": ").append(jsonQuote(a.sha256)).append('\n')
                append("    }")
                if (idx < artifacts.lastIndex) append(',')
                append('\n')
            }
            append("  ")
        }
        append("]\n")
        append("}\n")
    }

    fun writeToDirectory(outputDir: File) {
        outputDir.mkdirs()
        File(outputDir, "release-manifest.json").writeText(toJson(), Charsets.UTF_8)
        File(outputDir, "SHA256SUMS.txt").writeText(toSha256SumsText(), Charsets.UTF_8)
    }

    companion object {
        private fun jsonQuote(s: String): String = buildString {
            append('"')
            for (ch in s) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> if (ch.code < 0x20) {
                        append("\\u%04x".format(ch.code))
                    } else {
                        append(ch)
                    }
                }
            }
            append('"')
        }
    }
}
