import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.tasks.testing.AbstractTestTask
import org.gradle.testing.jacoco.plugins.JacocoPluginExtension
import org.gradle.testing.jacoco.tasks.JacocoReport
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
import org.jetbrains.kotlin.gradle.tasks.BaseKotlinCompile
import org.jetbrains.kotlin.gradle.tasks.KotlinNativeCompile

plugins {
    alias(libs.plugins.androidMultiplatformLibrary) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    id("com.nexustools.knode.jest") apply false
    jacoco
}

configure<JacocoPluginExtension> {
    toolVersion = "0.8.16"
}

allprojects {
    val parentSuffix = parent?.path?.trimStart(':')?.replace(':', '.') ?: ""
    group = if (parentSuffix.isEmpty()) {
        "com.nexustools.genericui"
    } else {
        "com.nexustools.genericui.$parentSuffix"
    }
    version = "0.1.0-SNAPSHOT"

    tasks.withType(com.nexustools.knode.jest.gradle.KJestExecTask::class.java).configureEach {
        timeout.convention(java.time.Duration.ofSeconds(120))
    }
}

listOf(
    "jestElectricRunner",
    "jestElectricRunnerCoverageReport",
    "jestElectricRunnerSwing",
    "jestElectricRunnerWindowsX64",
    "jestElectricRunnerWindows",
    "jestElectricRunnerMacosArm64",
    "jestElectricRunnerMacosX64",
    "jestElectricRunnerMacos",
    "jestElectricRunnerLinuxGtkX64",
    "jestElectricRunnerLinuxGtkArm64",
    "jestElectricRunnerLinuxGtk",
    "jestElectricRunnerLinuxKdeX64",
    "jestElectricRunnerLinuxKdeArm64",
    "jestElectricRunnerLinuxKde",
    "jestElectricRunnerLinux",
    "jestElectricRunnerCursesJvm",
    "jestElectricRunnerCursesWindowsX64",
    "jestElectricRunnerCursesLinuxX64",
    "jestElectricRunnerCursesLinuxArm64",
    "jestElectricRunnerCursesMacosArm64",
    "jestElectricRunnerCurses",
    "jestElectricRunnerAndroid",
    "jestElectricRunnerIosSimulatorArm64",
    "jestElectricRunnerIosArm64",
    "jestElectricRunnerIosX64",
    "jestElectricRunnerIos",
    "jestElectricRunnerIpadosSimulatorArm64",
    "jestElectricRunnerIpadosArm64",
    "jestElectricRunnerIpados",
    "jestElectricRunnerWebJs",
    "jestElectricRunnerWebWasmJs",
    "jestElectricRunnerWeb",
    "jest",
    "jestJvm",
    "jestAndroid",
    "jestCoverageReport",
    "verifyKNodeJestOnlyTests"
).forEach { aggregateName ->
    if (tasks.findByName(aggregateName) == null) {
        tasks.register(aggregateName) {
            group = "verification"
            description = "Aggregates $aggregateName across all non-example subprojects."
            dependsOn(provider {
                subprojects
                    .filter { !it.path.startsWith(":examples") }
                    .mapNotNull { it.tasks.findByName(aggregateName) }
            })
        }
    }
}

if (tasks.findByName("verifyGenericUiJestOnlyTests") == null) {
    tasks.register("verifyGenericUiJestOnlyTests") {
        group = "verification"
        description = "Aggregates verifyGenericUiJestOnlyTests across all non-example subprojects."
        dependsOn(provider {
            subprojects
                .filter { !it.path.startsWith(":examples") }
                .mapNotNull {
                    it.tasks.findByName("verifyGenericUiJestOnlyTests") ?: it.tasks.findByName("verifyKNodeJestOnlyTests")
                }
        })
    }
}

val genericUiJacocoExcludes = listOf(
    "**/R.class",
    "**/R\$*.class",
    "**/BuildConfig.*",
    "**/Manifest*.*",
    "**/GeneratedKJestMainKt*",
    "**/*Test*.*"
)

fun registerMergedGenericUiJacocoReport(
    taskName: String,
    descriptionText: String,
    includePlugins: Boolean
) {
    if (tasks.findByName(taskName) != null) return
    fun targetSubprojects(): List<Project> = subprojects.filter { sub ->
        !sub.path.startsWith(":examples") &&
            (includePlugins || (!sub.path.startsWith(":gradle-plugin") && !sub.path.startsWith(":idea-plugin")))
    }
    tasks.register<JacocoReport>(taskName) {
        group = "verification"
        description = descriptionText
        executionData.from(provider {
            targetSubprojects().flatMap { sub ->
                val jacocoDir = File(sub.layout.buildDirectory.get().asFile, "jacoco")
                if (!jacocoDir.isDirectory) {
                    emptyList()
                } else {
                    jacocoDir.listFiles()
                        ?.filter { it.isFile && it.extension == "exec" && it.exists() }
                        .orEmpty()
                }
            }
        })
        classDirectories.from(provider {
            val seenClassRelPaths = HashSet<String>()
            val trees = mutableListOf<Any>()
            for (sub in targetSubprojects()) {
                val buildDir = sub.layout.buildDirectory.get().asFile
                val candidateDirs = listOf(
                    File(buildDir, "classes/kotlin/jvm/main"),
                    File(buildDir, "classes/kotlin/main"),
                    File(buildDir, "classes/java/main"),
                    File(buildDir, "classes/kotlin/android/main")
                ).filter { it.isDirectory }
                for (dir in candidateDirs) {
                    val alreadySeenSnapshot = HashSet(seenClassRelPaths)
                    trees.add(
                        sub.fileTree(dir) {
                            include("**/*.class")
                            exclude(genericUiJacocoExcludes)
                            if (alreadySeenSnapshot.isNotEmpty()) {
                                exclude { details ->
                                    !details.isDirectory &&
                                        details.relativePath.pathString in alreadySeenSnapshot
                                }
                            }
                        }
                    )
                    dir.walkTopDown()
                        .filter { it.isFile && it.extension == "class" }
                        .forEach { file ->
                            seenClassRelPaths.add(file.relativeTo(dir).invariantSeparatorsPath)
                        }
                }
            }
            trees
        })
        sourceDirectories.from(provider {
            targetSubprojects().flatMap { sub ->
                val srcRoot = sub.file("src")
                if (!srcRoot.isDirectory) {
                    emptyList()
                } else {
                    srcRoot.listFiles()
                        ?.filter { it.isDirectory && (it.name == "main" || it.name.endsWith("Main")) }
                        ?.flatMap { ssDir ->
                            listOf(File(ssDir, "kotlin"), File(ssDir, "java")).filter { it.isDirectory }
                        }
                        .orEmpty()
                }
            }.distinct()
        })
        reports {
            xml.required.set(true)
            xml.outputLocation.set(layout.buildDirectory.file("reports/jacoco/$taskName/$taskName.xml"))
            csv.required.set(true)
            csv.outputLocation.set(layout.buildDirectory.file("reports/jacoco/$taskName/$taskName.csv"))
            html.required.set(false)
        }
        mustRunAfter(provider {
            targetSubprojects().flatMap { sub ->
                val names = buildSet {
                    addAll(sub.tasks.withType(JacocoReport::class.java).names)
                    addAll(sub.tasks.withType(AbstractTestTask::class.java).names)
                    addAll(sub.tasks.withType(com.nexustools.knode.jest.gradle.KJestExecTask::class.java).names)
                    addAll(sub.tasks.names.filter { it == "jest" || it.startsWith("jest") })
                }
                names.map { sub.tasks.named(it) }
            }
        })
        onlyIf {
            executionData.files.any { it.exists() && it.length() > 0L }
        }
    }
}

registerMergedGenericUiJacocoReport(
    taskName = "jestElectricRunnerCoverageReportMerged",
    descriptionText = "Generates merged JaCoCo XML and CSV coverage reports across all non-example GenericUI library subprojects.",
    includePlugins = false
)

registerMergedGenericUiJacocoReport(
    taskName = "jestCoverageReportMerged",
    descriptionText = "Generates merged JaCoCo XML and CSV coverage reports across all non-example GenericUI subprojects.",
    includePlugins = true
)

fun addFriendCompilation(
    consumer: KotlinCompilation<*>,
    friendProj: Project,
    friendComp: KotlinCompilation<*>
) {
    val friendOutputs = friendComp.output.classesDirs
    val friendTargetName = friendComp.target.name
    val isJvmOrAndroid = friendTargetName == "jvm" ||
        friendTargetName == "android" ||
        friendTargetName.isEmpty()
    val jarTaskNames = if (isJvmOrAndroid) {
        setOf(
            "jvmJar",
            "jar",
            "bundleAndroidMainClassesToCompileJar",
            "bundleAndroidMainClassesToRuntimeJar"
        )
    } else {
        emptySet()
    }
    val friendJarOutputs = friendProj.tasks.matching { it.name in jarTaskNames }
    consumer.compileTaskProvider.configure {
        when (this) {
            is BaseKotlinCompile -> {
                friendPaths.from(friendOutputs)
                if (isJvmOrAndroid) {
                    friendPaths.from(friendJarOutputs)
                }
            }
            is KotlinNativeCompile -> {
                val friendModuleCol = javaClass.methods
                    .firstOrNull { it.name.startsWith("getFriendModule") && it.parameterCount == 0 }
                    ?.invoke(this) as? org.gradle.api.file.ConfigurableFileCollection
                friendModuleCol?.from(friendOutputs)
            }
        }
    }
}

fun collectDirectProjectDependencies(project: Project, commonOnly: Boolean): Set<Project> {
    val result = linkedSetOf<Project>()
    for (config in project.configurations.toList()) {
        if (commonOnly) {
            val name = config.name
            val isCommonConfig = name.startsWith("commonMain") ||
                name == "api" ||
                name == "implementation" ||
                name == "compileOnly"
            if (!isCommonConfig) continue
        }
        for (dep in config.dependencies.withType(ProjectDependency::class.java)) {
            val targetProject = project.rootProject.findProject(dep.path)
            if (targetProject != null && targetProject != project) {
                result.add(targetProject)
            }
        }
    }
    return result
}

fun collectTransitiveFriendProjects(start: Project, commonOnly: Boolean): Set<Project> {
    val visited = linkedSetOf<Project>()
    val queue = ArrayDeque<Project>()
    for (direct in collectDirectProjectDependencies(start, commonOnly)) {
        if (visited.add(direct)) {
            queue.add(direct)
        }
    }
    while (queue.isNotEmpty()) {
        val current = queue.removeFirst()
        for (next in collectDirectProjectDependencies(current, commonOnly)) {
            if (next != start && visited.add(next)) {
                queue.add(next)
            }
        }
    }
    return visited
}

object ModuleResGenerator {
    data class ModuleResEntry(
        val category: String,
        val typeEnum: String,
        val typeCode: Int,
        val name: String,
        val subDirSegments: List<String> = emptyList(),
        val numericId: Int,
        val moduleLocalRelPath: String,
        val canonicalRelPath: String,
        val format: String,
        val value: String? = null,
        val base64Data: String? = null,
        val svgSource: String? = null,
        val svgViewBoxWidth: Float = 24f,
        val svgViewBoxHeight: Float = 24f
    )

    private data class RawClassified(
        val category: String,
        val typeEnum: String,
        val typeCode: Int,
        val baseIdent: String,
        val subDirSegments: List<String>,
        val ext: String,
        val relPath: String,
        val file: File
    )

    private class ResTreeNode {
        val entries: MutableList<ModuleResEntry> = mutableListOf()
        val children: LinkedHashMap<String, ResTreeNode> = linkedMapOf()
    }

    private fun resourceIdSubclass(category: String): String = when (category) {
        "drawable" -> "DrawableResourceID"
        "style" -> "StyleResourceID"
        "raw" -> "RawResourceID"
        "xml" -> "XmlResourceID"
        "font" -> "FontResourceID"
        "string" -> "StringResourceID"
        "color" -> "ColorResourceID"
        "dimen" -> "DimenResourceID"
        "integer" -> "IntegerResourceID"
        "bool" -> "BoolResourceID"
        else -> "ResourceID"
    }

    fun computeExtensionModuleByte(
        category: String,
        extension: String,
        extensionsRootDir: File? = null
    ): Int {
        val normalizedKey = "${category.trim().lowercase()}:${extension.trim().lowercase()}"
        val minExtByte = 0x20
        val maxExtByte = 0x7D
        val span = (maxExtByte - minExtByte) + 1
        fun fnvOffset(key: String): Int {
            var hash = 0x811C9DC5.toInt()
            for (ch in key) {
                hash = hash xor ch.code
                hash *= 0x01000193
            }
            return minExtByte + ((hash and 0x7FFF_FFFF) % span)
        }
        val root = extensionsRootDir ?: return fnvOffset(normalizedKey)
        if (!root.isDirectory) return fnvOffset(normalizedKey)
        val allKeys = root.listFiles()
            ?.asSequence()
            ?.filter { it.isDirectory }
            ?.flatMap { catDir ->
                catDir.listFiles()
                    ?.asSequence()
                    ?.filter { it.isDirectory && File(it, "build.gradle.kts").isFile }
                    ?.map { extDir -> "${catDir.name.trim().lowercase()}:${extDir.name.trim().lowercase()}" }
                    ?: emptySequence()
            }
            ?.distinct()
            ?.sorted()
            ?.toList()
            ?: emptyList()
        if (allKeys.isEmpty() || normalizedKey !in allKeys) {
            return fnvOffset(normalizedKey)
        }
        val assigned = linkedMapOf<String, Int>()
        val used = linkedSetOf<Int>()
        for (key in allKeys) {
            var candidate = fnvOffset(key)
            var attempts = 0
            while (candidate in used && attempts < span) {
                candidate = minExtByte + (((candidate - minExtByte) + 1) % span)
                attempts++
            }
            if (candidate in used) {
                throw org.gradle.api.GradleException(
                    "Exhausted extension moduleByte space (0x20..0x7D) while assigning $key"
                )
            }
            used.add(candidate)
            assigned[key] = candidate
        }
        return assigned[normalizedKey] ?: fnvOffset(normalizedKey)
    }

    fun discoverExtensionPackagePrefix(projectDir: File, extCategory: String, extName: String): String {
        if (extCategory.equals("media", ignoreCase = true) && extName.equals("media", ignoreCase = true)) {
            return "com.nexustools.genericui.component.media"
        }
        val ktDir = File(projectDir, "src/commonMain/kotlin")
        if (ktDir.isDirectory) {
            val extFile = ktDir.walkTopDown()
                .filter { it.isFile && it.name.endsWith("Extension.kt") }
                .sortedBy { it.invariantSeparatorsPath }
                .firstOrNull()
            if (extFile != null) {
                val pkgLine = extFile.useLines { lines ->
                    lines.map { it.trim() }.firstOrNull { it.startsWith("package ") }
                }
                if (pkgLine != null) {
                    return pkgLine.removePrefix("package ").trim()
                }
            }
            val anyPkg = ktDir.walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .mapNotNull { file ->
                    file.useLines { lines ->
                        lines.map { it.trim() }.firstOrNull { it.startsWith("package ") }
                            ?.removePrefix("package ")?.trim()
                    }
                }
                .sortedBy { it.length }
                .firstOrNull()
            if (!anyPkg.isNullOrBlank()) {
                return anyPkg
            }
        }
        return "com.nexustools.genericui.ext.${extName.lowercase()}"
    }

    private fun sanitizeModuleResIdent(raw: String): String {
        val cleaned = raw.trim()
            .replace('-', '_')
            .replace('.', '_')
            .replace(' ', '_')
            .replace(Regex("[^A-Za-z0-9_]"), "")
            .lowercase()
        if (cleaned.isEmpty()) return ""
        return if (cleaned[0].isDigit()) "_$cleaned" else cleaned
    }

    private fun sanitizeNativeModuleKey(raw: String): String {
        val trimmed = raw.trim().replace('\\', '/').trim('/')
        if (trimmed.isEmpty()) return "res_unnamed"
        val sb = StringBuilder(trimmed.length + 4)
        for (ch in trimmed) {
            val lower = ch.lowercaseChar()
            if (lower in 'a'..'z' || lower in '0'..'9' || lower == '_') {
                sb.append(lower)
            } else {
                sb.append('_')
            }
        }
        var out = sb.toString().trim('_')
        if (out.isEmpty()) return "res_unnamed"
        if (out[0] !in 'a'..'z') {
            out = "r_$out"
        }
        return out
    }

    private fun escapeModuleKotlinStr(value: String): String = buildString {
        append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '$' -> append("\\$")
                else -> append(ch)
            }
        }
        append('"')
    }

    private fun escapeModuleJsonStr(value: String): String = buildString {
        append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
        append('"')
    }

    private fun resolveModuleThemeSassImports(
        file: File,
        visited: MutableSet<String> = mutableSetOf()
    ): String {
        val raw = file.readText(Charsets.UTF_8)
        val importRegex = Regex("""@(?:import|use)\s+["']([^"']+)["'](?:\s+as\s+[^;]+)?\s*;""")
        return importRegex.replace(raw) { match ->
            val importTarget = match.groupValues[1].trim()
            if (importTarget.startsWith("http://") || importTarget.startsWith("https://") || importTarget.endsWith(".css")) {
                match.value
            } else {
                val parentDir = file.parentFile ?: return@replace ""
                val candidates = listOf(
                    File(parentDir, importTarget),
                    File(parentDir, "$importTarget.scss"),
                    File(parentDir, "$importTarget.sass"),
                    File(parentDir, "_$importTarget.scss"),
                    File(parentDir, "_$importTarget.sass"),
                    File(parentDir, "_$importTarget")
                )
                val resolved = candidates.firstOrNull { it.exists() && it.isFile }
                if (resolved != null && visited.add(resolved.canonicalPath)) {
                    resolveModuleThemeSassImports(resolved, visited)
                } else {
                    ""
                }
            }
        }
    }

    private fun escapeModuleKotlinStringExpr(rawText: String): String {
        if (rawText.length <= 32768) {
            return escapeModuleKotlinStr(rawText)
        }
        return buildString {
            append("buildString { ")
            var offset = 0
            while (offset < rawText.length) {
                val end = (offset + 16384).coerceAtMost(rawText.length)
                append("append(")
                append(escapeModuleKotlinStr(rawText.substring(offset, end)))
                append("); ")
                offset = end
            }
            append("}")
        }
    }

    fun copyKlibMetadata(out: File, metaRoot: File) {
        val metaSubdirs = listOf(
            "META-INF/genericui/module-resources",
            "META-INF/genericui/themes"
        )
        val filesToCopy = mutableListOf<Pair<String, File>>()
        for (sub in metaSubdirs) {
            val srcDir = File(metaRoot, sub)
            if (srcDir.isDirectory) {
                srcDir.walkTopDown()
                    .filter { it.isFile }
                    .sortedBy { it.relativeTo(metaRoot).invariantSeparatorsPath }
                    .forEach { file ->
                        val rel = file.relativeTo(metaRoot).invariantSeparatorsPath.trimStart('/')
                        filesToCopy.add("default/resources/$rel" to file)
                    }
            }
        }
        if (filesToCopy.isEmpty()) return

        if (out.isDirectory) {
            for ((entryRel, srcFile) in filesToCopy) {
                val destFile = File(out, entryRel)
                destFile.parentFile?.mkdirs()
                srcFile.copyTo(destFile, overwrite = true)
            }
        } else if (out.isFile && (out.extension.equals("klib", ignoreCase = true) || out.extension.equals("zip", ignoreCase = true))) {
            val overridePaths = filesToCopy.associate { (entryRel, srcFile) -> entryRel to srcFile }
            val tempOut = File(out.parentFile, "${out.name}.tmp.${System.nanoTime()}")
            try {
                java.util.zip.ZipFile(out).use { zipIn ->
                    java.util.zip.ZipOutputStream(tempOut.outputStream().buffered()).use { zipOut ->
                        val existingEntries = zipIn.entries()
                        while (existingEntries.hasMoreElements()) {
                            val entry = existingEntries.nextElement()
                            val normName = entry.name.replace('\\', '/').trimStart('/')
                            if (normName in overridePaths) continue
                            val cloned = java.util.zip.ZipEntry(entry.name)
                            if (entry.time >= 0) cloned.time = entry.time
                            zipOut.putNextEntry(cloned)
                            if (!entry.isDirectory) {
                                zipIn.getInputStream(entry).use { it.copyTo(zipOut) }
                            }
                            zipOut.closeEntry()
                        }
                        for ((entryRel, srcFile) in filesToCopy) {
                            zipOut.putNextEntry(java.util.zip.ZipEntry(entryRel))
                            srcFile.inputStream().use { it.copyTo(zipOut) }
                            zipOut.closeEntry()
                        }
                    }
                }
                if (tempOut.exists() && tempOut.length() > 0L) {
                    tempOut.copyTo(out, overwrite = true)
                }
            } finally {
                tempOut.delete()
            }
        }
    }

    fun generate(
        resSourceDir: File,
        ktRoot: File,
        metaRoot: File,
        moduleByte: Int,
        scopeId: String,
        moduleGroupId: String,
        scopePrefix: String,
        packageName: String
    ) {
        ktRoot.deleteRecursively()
        metaRoot.deleteRecursively()
        ktRoot.mkdirs()
        metaRoot.mkdirs()

        val files = resSourceDir.walkTopDown()
            .filter { it.isFile }
            .sortedBy { it.relativeTo(resSourceDir).invariantSeparatorsPath }
            .toList()

        val drawableExts = setOf("svg", "png", "ico", "webp", "jpg", "jpeg", "gif", "bmp")
        val fontExts = setOf("ttf", "otf", "woff", "woff2")
        val styleExts = setOf("scss", "sass", "css")

        val classified = mutableListOf<RawClassified>()
        val rawThemeChunks = mutableListOf<String>()
        for (file in files) {
            val relPath = file.relativeTo(resSourceDir).invariantSeparatorsPath
            val pathParts = relPath.split('/')
            val rawDirs = pathParts.dropLast(1)
            val topDirLower = rawDirs.firstOrNull()?.lowercase() ?: ""
            val parentLower = rawDirs.lastOrNull()?.lowercase() ?: ""
            val ext = file.extension.lowercase()
            val baseIdent = sanitizeModuleResIdent(file.nameWithoutExtension)
            if (baseIdent.isEmpty()) continue
            fun subDirsDropping(dropCount: Int): List<String> =
                rawDirs.drop(dropCount).mapNotNull { seg -> sanitizeModuleResIdent(seg).takeIf { it.isNotEmpty() } }
            when {
                (topDirLower.startsWith("drawable") || topDirLower.startsWith("mipmap") ||
                    topDirLower == "icons" || topDirLower == "images" ||
                    parentLower.startsWith("drawable") || parentLower.startsWith("mipmap") ||
                    parentLower == "icons" || parentLower == "images") && ext in drawableExts -> {
                    val isTopRoot = topDirLower.startsWith("drawable") || topDirLower.startsWith("mipmap") ||
                        topDirLower == "icons" || topDirLower == "images"
                    val subDirs = if (isTopRoot) subDirsDropping(1) else emptyList()
                    classified.add(RawClassified("drawable", "DRAWABLE", 0x01, baseIdent, subDirs, ext, relPath, file))
                }
                (topDirLower in setOf("styles", "style", "css", "scss", "sass") ||
                    parentLower in setOf("styles", "style", "css", "scss", "sass") ||
                    file.parentFile == resSourceDir) && ext in styleExts && !file.name.startsWith("_") -> {
                    if (file.nameWithoutExtension.equals("theme", ignoreCase = true)) {
                        // Library modules (:common, :extensions:*) MUST NEVER compile theme.scss or emit R.style.theme;
                        // ship raw uncompiled theme templates inside META-INF metadata for consumer apps only.
                        val rawTheme = resolveModuleThemeSassImports(file, mutableSetOf(file.canonicalPath)).trim()
                        if (rawTheme.isNotEmpty()) {
                            rawThemeChunks.add("/* Theme Template: $scopeId ($relPath) */\n$rawTheme")
                        }
                    } else {
                        val isTopRoot = topDirLower in setOf("styles", "style", "css", "scss", "sass")
                        val subDirs = if (isTopRoot) subDirsDropping(1) else emptyList()
                        classified.add(RawClassified("style", "STYLE", 0x0C, baseIdent, subDirs, ext, relPath, file))
                    }
                }
                topDirLower in setOf("raw", "scripts", "media", "audio", "video") ||
                    parentLower in setOf("raw", "scripts", "media", "audio", "video") -> {
                    val subDirs = when {
                        topDirLower in setOf("raw", "scripts") -> subDirsDropping(1)
                        topDirLower in setOf("media", "audio", "video") -> subDirsDropping(0)
                        else -> emptyList()
                    }
                    classified.add(RawClassified("raw", "RAW", 0x07, baseIdent, subDirs, ext, relPath, file))
                }
                (topDirLower in setOf("font", "fonts") || parentLower in setOf("font", "fonts")) && ext in fontExts -> {
                    val isTopRoot = topDirLower in setOf("font", "fonts")
                    val subDirs = if (isTopRoot) subDirsDropping(1) else emptyList()
                    classified.add(RawClassified("font", "FONT", 0x08, baseIdent, subDirs, ext, relPath, file))
                }
                (topDirLower.startsWith("xml") || parentLower.startsWith("xml")) && ext == "xml" -> {
                    val isTopRoot = topDirLower.startsWith("xml")
                    val subDirs = if (isTopRoot) subDirsDropping(1) else emptyList()
                    classified.add(RawClassified("xml", "XML", 0x09, baseIdent, subDirs, ext, relPath, file))
                }
            }
        }

        val childFolderNamesByScope = mutableMapOf<Pair<String, List<String>>, MutableSet<String>>()
        for (item in classified) {
            for (depth in item.subDirSegments.indices) {
                val parentPath = item.subDirSegments.subList(0, depth)
                childFolderNamesByScope
                    .getOrPut(item.category to parentPath) { mutableSetOf() }
                    .add(item.subDirSegments[depth])
            }
        }

        val stemCounts = classified.groupingBy { Triple(it.category, it.subDirSegments, it.baseIdent) }.eachCount()
        val counters = mutableMapOf<String, Int>()
        val usedNames = mutableMapOf<Pair<String, List<String>>, MutableSet<String>>()
        val entries = mutableListOf<ModuleResEntry>()

        for (item in classified) {
            var ident = if ((stemCounts[Triple(item.category, item.subDirSegments, item.baseIdent)] ?: 0) > 1 && item.ext.isNotEmpty()) {
                "${item.baseIdent}_${sanitizeModuleResIdent(item.ext)}"
            } else {
                item.baseIdent
            }
            val scopeKey = item.category to item.subDirSegments
            val reservedFolders = childFolderNamesByScope[scopeKey].orEmpty()
            val scopeSet = usedNames.getOrPut(scopeKey) { mutableSetOf() }
            if (ident in reservedFolders || !scopeSet.add(ident)) {
                var suffix = 2
                while (("${ident}_$suffix" in reservedFolders) || !scopeSet.add("${ident}_$suffix")) suffix++
                ident = "${ident}_$suffix"
            }
            val nextIdx = (counters[item.category] ?: 0) + 1
            counters[item.category] = nextIdx
            val numId = ((moduleByte and 0xFF) shl 24) or ((item.typeCode and 0xFF) shl 16) or (nextIdx and 0xFFFF)
            val canonicalRel = "$scopePrefix/${item.relPath}"
            val bytes = item.file.readBytes()
            val b64 = java.util.Base64.getEncoder().encodeToString(bytes)
            var svgSrc: String? = null
            var vbW = 24f
            var vbH = 24f
            if (item.category == "drawable" && item.ext == "svg") {
                svgSrc = bytes.toString(Charsets.UTF_8)
                val vbMatch = Regex("viewBox\\s*=\\s*[\"']\\s*[-0-9.]+\\s+[-0-9.]+\\s+([0-9.]+)\\s+([0-9.]+)\\s*[\"']").find(svgSrc)
                if (vbMatch != null) {
                    vbW = vbMatch.groupValues[1].toFloatOrNull() ?: 24f
                    vbH = vbMatch.groupValues[2].toFloatOrNull() ?: 24f
                }
            }
            entries.add(
                ModuleResEntry(
                    category = item.category,
                    typeEnum = item.typeEnum,
                    typeCode = item.typeCode,
                    name = ident,
                    subDirSegments = item.subDirSegments,
                    numericId = numId,
                    moduleLocalRelPath = item.relPath,
                    canonicalRelPath = canonicalRel,
                    format = item.ext,
                    base64Data = b64,
                    svgSource = svgSrc,
                    svgViewBoxWidth = vbW,
                    svgViewBoxHeight = vbH
                )
            )
        }

        val pkgDir = File(ktRoot, packageName.replace('.', '/')).apply { mkdirs() }
        val byCategory = entries.groupBy { it.category }
        val allCategories = listOf("drawable", "string", "color", "dimen", "integer", "bool", "raw", "font", "xml", "style")

        fun emitTreeNode(sb: StringBuilder, node: ResTreeNode, indent: String) {
            for (e in node.entries) {
                val idClass = resourceIdSubclass(e.category)
                sb.appendLine(
                    "${indent}val ${e.name}: $idClass = $idClass(0x${e.numericId.toString(16)}, ${escapeModuleKotlinStr(e.name)}, ${escapeModuleKotlinStr(e.canonicalRelPath)}, ${escapeModuleKotlinStr(moduleGroupId)})"
                )
            }
            for ((segName, child) in node.children) {
                sb.appendLine("${indent}object $segName {")
                emitTreeNode(sb, child, "$indent    ")
                sb.appendLine("${indent}    init { GeneratedResourceRegistry.ensureInitialized() }")
                sb.appendLine("${indent}}")
            }
        }

        fun appendResObjects(sb: StringBuilder, withHelpers: Boolean) {
            for (cat in allCategories) {
                val list = byCategory[cat].orEmpty()
                val rootNode = ResTreeNode()
                for (e in list) {
                    var cur = rootNode
                    for (seg in e.subDirSegments) {
                        cur = cur.children.getOrPut(seg) { ResTreeNode() }
                    }
                    cur.entries.add(e)
                }
                val categoryType = cat.replaceFirstChar { ch -> ch.uppercaseChar() } + "Entries"
                sb.appendLine("    object $categoryType {")
                emitTreeNode(sb, rootNode, "        ")
                sb.appendLine("        init { GeneratedResourceRegistry.ensureInitialized() }")
                sb.appendLine("    }")
                sb.appendLine()
                sb.appendLine("    val $cat: $categoryType")
                sb.appendLine("        get() = $categoryType")
                sb.appendLine()
            }
            if (withHelpers) {
                sb.appendLine("    fun getString(id: ResourceID, vararg formatArgs: Any): String =")
                sb.appendLine("        com.nexustools.genericui.resources.ResourceResolver.getString(id, *formatArgs)")
                sb.appendLine()
                sb.appendLine("    fun getColor(id: ResourceID): com.nexustools.genericui.style.color.RgbaColor =")
                sb.appendLine("        com.nexustools.genericui.resources.ResourceResolver.getColor(id)")
                sb.appendLine()
                sb.appendLine("    fun getDimenPx(id: ResourceID): Float =")
                sb.appendLine("        com.nexustools.genericui.resources.ResourceResolver.getDimenPx(id)")
                sb.appendLine()
                sb.appendLine("    fun getInteger(id: ResourceID): Int =")
                sb.appendLine("        com.nexustools.genericui.resources.ResourceResolver.getInteger(id)")
                sb.appendLine()
                sb.appendLine("    fun getBool(id: ResourceID): Boolean =")
                sb.appendLine("        com.nexustools.genericui.resources.ResourceResolver.getBool(id)")
                sb.appendLine()
                sb.appendLine("    fun getUrl(id: ResourceID): String =")
                sb.appendLine("        com.nexustools.genericui.resources.ResourceResolver.getUrl(id)")
                sb.appendLine()
                sb.appendLine("    fun getBytes(id: ResourceID): ByteArray? =")
                sb.appendLine("        com.nexustools.genericui.resources.ResourceResolver.getBytes(id)")
                sb.appendLine()
                sb.appendLine("    suspend fun openReadable(id: ResourceID): com.nexustools.knode.io.KNodeReadable? =")
                sb.appendLine("        com.nexustools.genericui.resources.ResourceResolver.openReadable(id)")
                sb.appendLine()
                sb.appendLine("    suspend fun openStream(id: ResourceID): com.nexustools.knode.io.KNodeReadable? =")
                sb.appendLine("        com.nexustools.genericui.resources.ResourceResolver.openReadable(id)")
                sb.appendLine()
                sb.appendLine("    fun getImageBuffer(id: ResourceID): com.nexustools.genericui.image.ImageBuffer? =")
                sb.appendLine("        com.nexustools.genericui.resources.ResourceResolver.getImageBuffer(id)")
            }
        }

        File(pkgDir, "R.kt").writeText(buildString {
            appendLine("package $packageName")
            appendLine()
            // Top-level property R compiles into RKt.class (never stripped by Android Gradle Plugin's
            // R.class filter) while supporting `R.drawable.*`, `R.style.*`, etc. across all targets.
            appendLine("val R: Resource")
            appendLine("    get() = Resource")
        }, Charsets.UTF_8)

        File(pkgDir, "RC.kt").writeText(buildString {
            appendLine("package $packageName")
            appendLine()
            appendLine("import com.nexustools.genericui.res.DrawableResource")
            appendLine("import com.nexustools.genericui.res.Resources")
            appendLine("import com.nexustools.genericui.resources.ResourceID")
            appendLine("import com.nexustools.genericui.style.color.RgbaColor")
            appendLine()
            appendLine("object RC {")
            for (cat in allCategories) {
                val categoryType = cat.replaceFirstChar { ch -> ch.uppercaseChar() } + "Entries"
                appendLine("    val $cat: Resource.$categoryType get() = Resource.$cat")
            }
            appendLine("    fun getString(resId: ResourceID): String = Resources.getString(resId)")
            appendLine("    fun getString(resId: ResourceID, vararg args: Any): String = Resources.getString(resId, *args)")
            appendLine("    fun getColor(resId: ResourceID): RgbaColor = Resources.getColor(resId)")
            appendLine("    fun getDimen(resId: ResourceID): Float = Resources.getDimen(resId)")
            appendLine("    fun getDrawable(resId: ResourceID): DrawableResource? = Resources.getDrawable(resId)")
            appendLine("    init { GeneratedResourceRegistry.ensureInitialized() }")
            appendLine("}")
        }, Charsets.UTF_8)

        File(pkgDir, "Resource.kt").writeText(buildString {
            appendLine("package $packageName")
            appendLine()
            appendLine("import com.nexustools.genericui.resources.*")
            appendLine()
            appendLine("object Resource {")
            appendResObjects(this, withHelpers = true)
            appendLine("    init { GeneratedResourceRegistry.ensureInitialized() }")
            appendLine("}")
        }, Charsets.UTF_8)

        File(pkgDir, "GeneratedResourceRegistry.kt").writeText(buildString {
            appendLine("package $packageName")
            appendLine()
            appendLine("import com.nexustools.genericui.res.DrawableResource")
            appendLine("import com.nexustools.genericui.res.Resources")
            appendLine("import com.nexustools.genericui.resources.*")
            appendLine()
            appendLine("object GeneratedResourceRegistry {")
            appendLine("    private var initialized: Boolean = false")
            appendLine()
            appendLine("    init {")
            appendLine("        ResourceResolver.registerModuleInitializer { ensureInitialized() }")
            appendLine("    }")
            appendLine()
            appendLine("    fun ensureInitialized(table: ResourceTable = Resources.activeTable) {")
            appendLine("        if (initialized) return")
            appendLine("        initialized = true")
            for (e in entries) {
                val idClass = resourceIdSubclass(e.category)
                val idExpr = "$idClass(0x${e.numericId.toString(16)}, ${escapeModuleKotlinStr(e.name)}, ${escapeModuleKotlinStr(e.canonicalRelPath)}, ${escapeModuleKotlinStr(moduleGroupId)})"
                when (e.category) {
                    "drawable" -> {
                        appendLine("        table.registerDrawable(DrawableResource(resId = $idExpr, format = ${escapeModuleKotlinStr(e.format)}, viewBoxWidth = ${e.svgViewBoxWidth}f, viewBoxHeight = ${e.svgViewBoxHeight}f))")
                    }
                    "font" -> {
                        appendLine("        table.registerFont($idExpr, ${escapeModuleKotlinStr(e.canonicalRelPath)})")
                    }
                    else -> {
                        appendLine("        table.registerResourceId($idExpr)")
                    }
                }
            }
            appendLine("    }")
            appendLine("}")
        }, Charsets.UTF_8)

        val combinedRawThemeScss = rawThemeChunks.joinToString("\n\n").trim()
        val themeScssBase64 = if (combinedRawThemeScss.isNotEmpty()) {
            val themeTemplateFile = File(metaRoot, "META-INF/genericui/themes/$scopeId.scss")
            themeTemplateFile.parentFile?.mkdirs()
            themeTemplateFile.writeText(combinedRawThemeScss + "\n", Charsets.UTF_8)
            java.util.Base64.getEncoder().encodeToString(combinedRawThemeScss.toByteArray(Charsets.UTF_8))
        } else {
            ""
        }

        val manifestFile = File(metaRoot, "META-INF/genericui/module-resources/$scopeId.json")
        manifestFile.parentFile.mkdirs()
        val entryLines = entries.map { e ->
            val nativeKey = sanitizeNativeModuleKey(e.moduleLocalRelPath)
            buildString {
                append("{")
                append("\"type\":${escapeModuleJsonStr(e.typeEnum)},")
                append("\"name\":${escapeModuleJsonStr(e.name)},")
                append("\"id\":${e.numericId},")
                append("\"relativePath\":${escapeModuleJsonStr(e.moduleLocalRelPath)},")
                append("\"canonicalRelativePath\":${escapeModuleJsonStr(e.canonicalRelPath)},")
                append("\"nativeResourceKey\":${escapeModuleJsonStr(nativeKey)},")
                append("\"nativeLibraryGroupId\":${escapeModuleJsonStr(moduleGroupId)},")
                append("\"format\":${escapeModuleJsonStr(e.format)},")
                if (e.category == "drawable") {
                    val svgB64 = e.svgSource?.let {
                        java.util.Base64.getEncoder().encodeToString(it.toByteArray(Charsets.UTF_8))
                    } ?: ""
                    append("\"viewBoxWidth\":${e.svgViewBoxWidth},")
                    append("\"viewBoxHeight\":${e.svgViewBoxHeight},")
                    append("\"svgBase64\":${escapeModuleJsonStr(svgB64)},")
                }
                if (e.format in setOf("txt", "json", "xml", "js", "ts", "css", "scss", "sass", "svg")) {
                    val txtB64 = e.base64Data ?: ""
                    append("\"textBase64\":${escapeModuleJsonStr(txtB64)},")
                }
                append("\"base64Data\":${escapeModuleJsonStr(e.base64Data ?: "")}")
                append("}")
            }
        }
        manifestFile.writeText(buildString {
            appendLine("{")
            appendLine("  \"schemaVersion\": 2,")
            appendLine("  \"scopeId\": ${escapeModuleJsonStr(scopeId)},")
            appendLine("  \"moduleByte\": $moduleByte,")
            appendLine("  \"moduleGroupId\": ${escapeModuleJsonStr(moduleGroupId)},")
            appendLine("  \"scopePrefix\": ${escapeModuleJsonStr(scopePrefix)},")
            appendLine("  \"package\": ${escapeModuleJsonStr(packageName)},")
            if (themeScssBase64.isNotEmpty()) {
                appendLine("  \"themeScssBase64\": ${escapeModuleJsonStr(themeScssBase64)},")
            }
            appendLine("  \"entries\": [")
            entryLines.forEachIndexed { idx, line ->
                val comma = if (idx < entryLines.lastIndex) "," else ""
                appendLine("    $line$comma")
            }
            appendLine("  ]")
            appendLine("}")
        }, Charsets.UTF_8)
    }
}

subprojects {
    val subproject = this
    val pathSegments = subproject.path.trimStart(':').split(':').filter { it.isNotEmpty() }
    val isCommonModule = subproject.path == ":common"
    val isExtensionModule = pathSegments.size == 3 && pathSegments[0] == "extensions"
    if (!isCommonModule && !isExtensionModule) return@subprojects

    val resSourceDir = subproject.file("src/commonMain/resources")
    val hasResourceFiles = resSourceDir.isDirectory && resSourceDir.walkTopDown().any { it.isFile }
    if (!hasResourceFiles) return@subprojects

    val moduleByte: Int
    val scopeId: String
    val moduleGroupId: String
    val scopePrefix: String
    val packageName: String
    if (isCommonModule) {
        moduleByte = 0x7E
        scopeId = "genericui-common"
        moduleGroupId = "genericui"
        scopePrefix = "gui"
        packageName = "com.nexustools.genericui.res"
    } else {
        val extCat = pathSegments[1].lowercase()
        val extName = pathSegments[2].lowercase()
        moduleByte = ModuleResGenerator.computeExtensionModuleByte(extCat, extName, rootProject.file("extensions"))
        scopeId = "genericui-ext-$extCat-$extName"
        moduleGroupId = "genericui-ext-$extName"
        scopePrefix = "gui/ext/$extCat/$extName"
        val rootPkg = ModuleResGenerator.discoverExtensionPackagePrefix(subproject.projectDir, extCat, extName)
        packageName = "$rootPkg.res"
    }

    val ktGenDir = subproject.layout.buildDirectory.dir("generated/genericui/module-resources/kotlin/commonMain")
    val metaGenDir = subproject.layout.buildDirectory.dir("generated/genericui/module-resources/resources")

    val generateModuleResources = subproject.tasks.register("generateModuleResources") {
        group = "genericui"
        description = "Generates scoped R/RC/Resource/GeneratedResourceRegistry Kotlin files and META-INF module manifest for ${subproject.path}."
        inputs.dir(resSourceDir)
        inputs.property("moduleByte", moduleByte)
        inputs.property("scopeId", scopeId)
        inputs.property("moduleGroupId", moduleGroupId)
        inputs.property("scopePrefix", scopePrefix)
        inputs.property("packageName", packageName)
        inputs.property("generatorVersion", "v6-zero-bake-wide-module-byte")
        outputs.dir(ktGenDir)
        outputs.dir(metaGenDir)

        val srcDirPath = resSourceDir.absolutePath
        val ktProvider = ktGenDir
        val metaProvider = metaGenDir
        doLast {
            ModuleResGenerator.generate(
                resSourceDir = File(srcDirPath),
                ktRoot = ktProvider.get().asFile,
                metaRoot = metaProvider.get().asFile,
                moduleByte = moduleByte,
                scopeId = scopeId,
                moduleGroupId = moduleGroupId,
                scopePrefix = scopePrefix,
                packageName = packageName
            )
        }
    }

    subproject.plugins.withId("org.jetbrains.kotlin.multiplatform") {
        val kmp = subproject.extensions.findByType(KotlinMultiplatformExtension::class.java) ?: return@withId
        kmp.sourceSets.named("commonMain") {
            kotlin.srcDir(ktGenDir)
            resources.srcDir(metaGenDir)
        }
        subproject.tasks.configureEach {
            if (this is BaseKotlinCompile ||
                this is org.gradle.language.jvm.tasks.ProcessResources ||
                this is org.gradle.api.tasks.bundling.AbstractArchiveTask ||
                name.startsWith("compile") ||
                name.contains("ProcessResources") ||
                name.contains("SourcesJar")
            ) {
                if (this.name != "generateModuleResources") {
                    dependsOn(generateModuleResources)
                }
            }
            if (this is KotlinNativeCompile) {
                val outProvider = outputFile
                val metaProvider = metaGenDir
                doLast {
                    ModuleResGenerator.copyKlibMetadata(
                        out = outProvider.get(),
                        metaRoot = metaProvider.get().asFile
                    )
                }
            }
        }
    }
}

gradle.projectsEvaluated {
    for (subproject in subprojects) {
        if (
            subproject.path == ":common" ||
            subproject.path == ":gradle-plugin" ||
            subproject.path == ":idea-plugin" ||
            subproject.path.startsWith(":examples")
        ) {
            continue
        }

        val kmpExt = subproject.extensions.findByType(KotlinMultiplatformExtension::class.java)
        if (kmpExt != null) {
            val allFriends = collectTransitiveFriendProjects(subproject, commonOnly = false)
            val commonFriends = collectTransitiveFriendProjects(subproject, commonOnly = true)

            for (target in kmpExt.targets) {
                for (compilation in target.compilations) {
                    if (target.name == "metadata") {
                        for (friendProj in commonFriends) {
                            val friendKmp = friendProj.extensions.findByType(KotlinMultiplatformExtension::class.java)
                                ?: continue
                            if (friendKmp.targets.count { it.name != "metadata" } <= 1) continue
                            val friendComp = friendKmp.targets.findByName("metadata")
                                ?.compilations
                                ?.findByName("commonMain")
                            if (friendComp != null) {
                                addFriendCompilation(compilation, friendProj, friendComp)
                            }
                        }
                    } else {
                        for (friendProj in allFriends) {
                            val friendKmp = friendProj.extensions.findByType(KotlinMultiplatformExtension::class.java)
                            if (friendKmp != null) {
                                val friendTarget = friendKmp.targets.findByName(target.name)
                                val friendComp = friendTarget?.compilations?.findByName("main")
                                    ?: friendTarget?.compilations?.findByName("${target.name}Main")
                                if (friendComp != null) {
                                    addFriendCompilation(compilation, friendProj, friendComp)
                                }
                            } else if (target.name == "jvm") {
                                val friendJvm = friendProj.extensions.findByType(KotlinJvmProjectExtension::class.java)
                                val friendComp = friendJvm?.target?.compilations?.findByName("main")
                                if (friendComp != null) {
                                    addFriendCompilation(compilation, friendProj, friendComp)
                                }
                            }
                        }
                    }
                }
            }
        }

        val jvmExt = subproject.extensions.findByType(KotlinJvmProjectExtension::class.java)
        if (jvmExt != null) {
            val allFriends = collectTransitiveFriendProjects(subproject, commonOnly = false)
            for (compilation in jvmExt.target.compilations) {
                for (friendProj in allFriends) {
                    val friendKmp = friendProj.extensions.findByType(KotlinMultiplatformExtension::class.java)
                    if (friendKmp != null) {
                        val friendComp = friendKmp.targets.findByName("jvm")
                            ?.compilations
                            ?.findByName("main")
                        if (friendComp != null) {
                            addFriendCompilation(compilation, friendProj, friendComp)
                        }
                    } else {
                        val friendJvm = friendProj.extensions.findByType(KotlinJvmProjectExtension::class.java)
                        val friendComp = friendJvm?.target?.compilations?.findByName("main")
                        if (friendComp != null) {
                            addFriendCompilation(compilation, friendProj, friendComp)
                        }
                    }
                }
            }
        }
    }

    for (subproject in subprojects) {
        if (subproject.path.startsWith(":examples")) continue
        val allDepProjects = collectTransitiveFriendProjects(subproject, commonOnly = false)
        val isTestsOrDependsOnTests = subproject.path == ":tests" || allDepProjects.any { it.path == ":tests" }
        val dependsOnHarness = allDepProjects.any { it.path == ":tests:android-host-harness" }
        if (!isTestsOrDependsOnTests && !dependsOnHarness) continue

        val resolvedBootstrap = if (isTestsOrDependsOnTests) {
            "com.nexustools.genericui.tests.android.RoboElectricBootstrapMain"
        } else {
            "com.nexustools.genericui.tests.android.AndroidHostSandboxBootstrapMain"
        }
        val requiredRoboJvmArgs = listOf(
            "--add-opens=java.base/java.lang=ALL-UNNAMED",
            "--add-opens=java.base/java.io=ALL-UNNAMED",
            "--add-opens=java.base/java.util=ALL-UNNAMED",
            "--add-opens=java.base/java.lang.reflect=ALL-UNNAMED",
            "-Dorg.robolectric.packagesToNotAcquire=org.jacoco,javax.xml,org.w3c,org.xml",
            "-Dandroid.sdk=37",
            "-Drobolectric.logging.enabled=false"
        )
        subproject.tasks.withType(com.nexustools.knode.jest.gradle.KJestExecTask::class.java)
            .matching { it.name == "jestAndroid" }
            .configureEach {
                bootstrapMainClass.set(resolvedBootstrap)
                val existingArgs = extraJvmArgs.getOrElse(emptyList())
                extraJvmArgs.set((existingArgs + requiredRoboJvmArgs).distinct())
            }
    }

    if (gradle.parent != null && runCatching { gradle.includedBuilds.none { it.name == "knode" } }.getOrDefault(false)) {
        val kgpClassLoader = KotlinMultiplatformExtension::class.java.classLoader
        fun clearNestedNpmProjectResolvers() {
            val extContainer = rootProject.extensions
            val candidateClassNames = listOf(
                "org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsRootExtension",
                "org.jetbrains.kotlin.gradle.targets.wasm.nodejs.WasmNodeJsRootExtension",
                "org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsEnvSpec",
                "org.jetbrains.kotlin.gradle.targets.wasm.nodejs.WasmNodeJsEnvSpec",
                "org.jetbrains.kotlin.gradle.targets.web.nodejs.BaseNodeJsRootExtension"
            )
            val typedExts = candidateClassNames.mapNotNull { className ->
                runCatching {
                    val cls = Class.forName(className, false, kgpClassLoader)
                    extContainer.findByType(cls)
                }.getOrNull()
            }
            val rootExts = typedExts + extContainer.extensionsSchema.mapNotNull {
                runCatching { extContainer.findByName(it.name) }.getOrNull()
            }
            for (ext in rootExts.distinct()) {
                val resolver = runCatching {
                    ext.javaClass.methods.firstOrNull { it.name == "getResolver" && it.parameterCount == 0 }?.invoke(ext)
                }.getOrNull() ?: continue
                val map = runCatching {
                    resolver.javaClass.methods.firstOrNull { it.name == "getProjectResolvers" && it.parameterCount == 0 }?.invoke(resolver)
                }.getOrNull()
                if (map is MutableMap<*, *>) {
                    map.clear()
                }
            }
        }
        clearNestedNpmProjectResolvers()
        val rootPackageJsonTaskClass = listOf(
            "org.jetbrains.kotlin.gradle.targets.js.npm.tasks.RootPackageJsonTask",
            "org.jetbrains.kotlin.gradle.targets.web.npm.tasks.RootPackageJsonTask"
        ).firstNotNullOfOrNull { className ->
            runCatching { Class.forName(className, false, kgpClassLoader) }.getOrNull()
        }
        if (rootPackageJsonTaskClass != null) {
            @Suppress("UNCHECKED_CAST")
            rootProject.tasks.withType(rootPackageJsonTaskClass as Class<org.gradle.api.Task>).configureEach {
                clearNestedNpmProjectResolvers()
                setDependsOn(emptyList<Any>())
                enabled = false
            }
        } else {
            rootProject.tasks.configureEach {
                if (this.javaClass.name.endsWith(".RootPackageJsonTask")) {
                    clearNestedNpmProjectResolvers()
                    setDependsOn(emptyList<Any>())
                    enabled = false
                }
            }
        }
    }
}

subprojects {
    val subproject = this
    if (subproject.path != ":system") return@subprojects

    val moduleStyleSpecs = listOf(
        Triple(":common", "genericui-common", "CommonStyleBlinkStyleSheet"),
        Triple(":extensions:ui:overlay", "genericui-ext-ui-overlay", "ExtUiOverlayStyleBlinkStyleSheet"),
        Triple(":extensions:media:media", "genericui-ext-media-media", "ExtMediaMediaStyleBlinkStyleSheet"),
        Triple(":extensions:ui:pip", "genericui-ext-ui-pip", "ExtUiPipStyleBlinkStyleSheet"),
        Triple(":extensions:ui:wysiwyg", "genericui-ext-ui-wysiwyg", "ExtUiWysiwygStyleBlinkStyleSheet"),
        Triple(":extensions:ui:codeeditor", "genericui-ext-ui-codeeditor", "ExtUiCodeeditorStyleBlinkStyleSheet"),
        Triple(":extensions:ui:aichat", "genericui-ext-ui-aichat", "ExtUiAichatStyleBlinkStyleSheet"),
        Triple(":extensions:graphics:canvas2d", "genericui-ext-graphics-canvas2d", "ExtGraphicsCanvas2dStyleBlinkStyleSheet"),
        Triple(":extensions:graphics:canvas3d", "genericui-ext-graphics-canvas3d", "ExtGraphicsCanvas3dStyleBlinkStyleSheet"),
        Triple(":extensions:game:engine", "genericui-ext-game-engine", "ExtGameEngineStyleBlinkStyleSheet")
    )

    val systemStylesKtDir = subproject.layout.buildDirectory.dir("generated/genericui/module-styles/kotlin/commonMain")
    val gradlePluginProj = rootProject.project(":gradle-plugin")
    val extensionsRootDir = rootProject.file("extensions")
    val pluginJarFileProp = subproject.objects.fileProperty()

    val generateSystemModuleStyleSheets = subproject.tasks.register("generateSystemModuleStyleSheets") {
        group = "genericui"
        description = "Precompiles :common and extension style.scss files into :system-only BlinkStyleSheet Kotlin sources."
        val specPayload = mutableListOf<Map<String, Any?>>()
        for ((projPath, scopeId, objectName) in moduleStyleSpecs) {
            val modProj = rootProject.findProject(projPath) ?: continue
            val scssFile = modProj.file("src/commonMain/resources/styles/style.scss")
            if (!scssFile.isFile) continue
            inputs.file(scssFile)
            val modResDir = modProj.file("src/commonMain/resources/styles")
            if (modResDir.isDirectory) {
                inputs.dir(modResDir)
            }
            val manifestFile = modProj.layout.buildDirectory
                .file("generated/genericui/module-resources/resources/META-INF/genericui/module-resources/$scopeId.json")
                .get().asFile
            inputs.file(manifestFile).optional()
            dependsOn(modProj.tasks.matching { it.name == "generateModuleResources" })
            val isCommon = projPath == ":common"
            val parts = projPath.trimStart(':').split(':').filter { it.isNotEmpty() }
            val extCat = if (!isCommon && parts.size == 3) parts[1].lowercase() else ""
            val extName = if (!isCommon && parts.size == 3) parts[2].lowercase() else ""
            val moduleByte = if (isCommon) 0x7E else ModuleResGenerator.computeExtensionModuleByte(extCat, extName, extensionsRootDir)
            val fallbackId = ((moduleByte and 0xFF) shl 24) or (0x0C shl 16) or 1
            val canonicalRelPath = if (isCommon) "gui/styles/style.scss" else "gui/ext/$extCat/$extName/styles/style.scss"
            val cssResourcePath = if (isCommon) "gui/genericui.css" else "gui/ext/$extCat/$extName/styles/style.css"
            val moduleGroupId = if (isCommon) "genericui" else "genericui-ext-$extName"
            specPayload.add(
                mapOf(
                    "scssFile" to scssFile,
                    "manifestFile" to manifestFile,
                    "objectName" to objectName,
                    "stylesheetName" to (if (isCommon) "genericui" else "style"),
                    "cssResourcePath" to cssResourcePath,
                    "canonicalRelPath" to canonicalRelPath,
                    "fallbackResourceId" to fallbackId,
                    "moduleGroupId" to moduleGroupId,
                    "isCommon" to isCommon
                )
            )
        }
        inputs.file(pluginJarFileProp)
        inputs.property("precompilerVersion", "v3-system-blink-wide-module-byte")
        outputs.dir(systemStylesKtDir)

        val outProvider = systemStylesKtDir
        val jarInputProp = pluginJarFileProp
        doLast {
            val jarFile = jarInputProp.get().asFile
            val finalSpecs = specPayload.map { raw ->
                val manifestFile = raw["manifestFile"] as File
                val fallbackId = raw["fallbackResourceId"] as Int
                var resolvedId = fallbackId
                var genericUiId: Int? = null
                if (manifestFile.isFile) {
                    val jsonText = manifestFile.readText(Charsets.UTF_8)
                    val styleMatch = Regex(""""type"\s*:\s*"STYLE"[^}]*"name"\s*:\s*"style"\s*,\s*"id"\s*:\s*(\d+)""").find(jsonText)
                    if (styleMatch != null) {
                        resolvedId = styleMatch.groupValues[1].toIntOrNull() ?: fallbackId
                    }
                    if (raw["isCommon"] == true) {
                        val guiMatch = Regex(""""type"\s*:\s*"STYLE"[^}]*"name"\s*:\s*"genericui"\s*,\s*"id"\s*:\s*(\d+)""").find(jsonText)
                        if (guiMatch != null) {
                            genericUiId = guiMatch.groupValues[1].toIntOrNull()
                        }
                    }
                }
                mapOf(
                    "scssFile" to raw["scssFile"],
                    "objectName" to raw["objectName"],
                    "stylesheetName" to raw["stylesheetName"],
                    "cssResourcePath" to raw["cssResourcePath"],
                    "canonicalRelPath" to raw["canonicalRelPath"],
                    "resourceId" to resolvedId,
                    "moduleGroupId" to raw["moduleGroupId"],
                    "genericUiResourceId" to genericUiId
                )
            }
            java.net.URLClassLoader(arrayOf(jarFile.toURI().toURL()), this::class.java.classLoader).use { cl ->
                val precompilerCls = Class.forName("com.nexustools.genericui.plugin.GenericUiModuleStylePrecompiler", true, cl)
                val method = precompilerCls.getMethod("precompileModuleStyleSheets", List::class.java, File::class.java)
                method.invoke(null, finalSpecs, outProvider.get().asFile)
            }
        }
    }

    gradlePluginProj.plugins.withId("java") {
        val jarTask = gradlePluginProj.tasks.named<org.gradle.jvm.tasks.Jar>("jar")
        generateSystemModuleStyleSheets.configure {
            dependsOn(jarTask)
        }
        pluginJarFileProp.set(jarTask.flatMap { it.archiveFile })
    }

    subproject.plugins.withId("org.jetbrains.kotlin.multiplatform") {
        val kmp = subproject.extensions.findByType(KotlinMultiplatformExtension::class.java) ?: return@withId
        kmp.sourceSets.named("commonMain") {
            kotlin.srcDir(systemStylesKtDir)
        }
        subproject.tasks.configureEach {
            if (this is BaseKotlinCompile ||
                name.startsWith("compile") ||
                name.contains("SourcesJar")
            ) {
                if (this.name != "generateSystemModuleStyleSheets") {
                    dependsOn(generateSystemModuleStyleSheets)
                }
            }
        }
    }
}
