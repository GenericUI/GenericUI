package com.nexustools.genericui.plugin.spi

import com.nexustools.genericui.plugin.GenericUiJsonParser

/**
 * Declares an external composite-build (`includeBuild`) or sibling repository JVM dependency whose
 * modules and compiled runtime classes should be bundled into Swing fat JARs when an extension
 * is enabled (for example WebView's NJS runtime `:common` and `:jvm`).
 */
data class ExtensionIncludedBuildJvmDependency(
    val buildName: String,
    val mavenGroup: String,
    val modulePaths: List<String> = emptyList(),
    val relativeBuildSubdir: String? = null,
    val requiredClasses: List<String> = emptyList()
) {
    fun toJsonString(): String = buildString {
        GenericUiJsonParser.writeJsonValue(
            mapOf(
                "buildName" to buildName,
                "mavenGroup" to mavenGroup,
                "modulePaths" to modulePaths,
                "relativeBuildSubdir" to relativeBuildSubdir,
                "requiredClasses" to requiredClasses
            ),
            this
        )
    }

    companion object {
        fun fromJsonString(json: String): ExtensionIncludedBuildJvmDependency? {
            val map = GenericUiJsonParser.parseRootObject(json, "ExtensionIncludedBuildJvmDependency")
            val buildName = map["buildName"] as? String ?: return null
            val mavenGroup = map["mavenGroup"] as? String ?: return null
            val modulePaths = (map["modulePaths"] as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            val relativeBuildSubdir = (map["relativeBuildSubdir"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            val requiredClasses = (map["requiredClasses"] as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            return ExtensionIncludedBuildJvmDependency(
                buildName = buildName.trim(),
                mavenGroup = mavenGroup.trim(),
                modulePaths = modulePaths.map { it.trim() }.filter { it.isNotEmpty() },
                relativeBuildSubdir = relativeBuildSubdir,
                requiredClasses = requiredClasses.map { it.trim() }.filter { it.isNotEmpty() }
            )
        }
    }
}
