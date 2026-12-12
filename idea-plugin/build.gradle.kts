import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.IgnoreEmptyDirectories
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.File

plugins {
    alias(libs.plugins.kotlinJvm)
    `java-library`
    id("com.nexustools.knode.jest")
}

group = "com.nexustools.genericui"
version = "0.1.0-SNAPSHOT"

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

@CacheableTask
abstract class SyncExtensionDescriptorsTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    @get:IgnoreEmptyDirectories
    abstract val fallbackDescriptorFiles: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    @get:IgnoreEmptyDirectories
    abstract val extensionDescriptorFiles: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun sync() {
        val destMetaDir = outputDir.get().asFile.resolve("META-INF/genericui/extensions")
        destMetaDir.deleteRecursively()
        destMetaDir.mkdirs()

        val collected = linkedMapOf<String, File>()
        fallbackDescriptorFiles.files
            .asSequence()
            .filter { it.isFile && it.extension.equals("json", ignoreCase = true) }
            .sortedBy { it.name }
            .forEach { file -> collected[file.name] = file }

        extensionDescriptorFiles.files
            .asSequence()
            .filter { it.isFile && it.extension.equals("json", ignoreCase = true) }
            .sortedBy { it.invariantSeparatorsPath }
            .forEach { file -> collected[file.name] = file }

        for ((name, src) in collected) {
            src.copyTo(destMetaDir.resolve(name), overwrite = true)
        }
        if (collected.isNotEmpty()) {
            destMetaDir.resolve("index.txt").writeText(
                collected.keys.sorted().joinToString("\n") + "\n",
                Charsets.UTF_8
            )
        }
    }
}

val syncBundledExtensionDescriptors = tasks.register(
    "syncBundledExtensionDescriptors",
    SyncExtensionDescriptorsTask::class.java
) {
    fallbackDescriptorFiles.from(
        fileTree(layout.projectDirectory.dir("../gradle-plugin/src/main/resources/META-INF/genericui/extensions")).apply {
            include("*.json")
        }
    )
    extensionDescriptorFiles.from(
        fileTree(layout.projectDirectory.dir("../extensions")).apply {
            include("**/META-INF/genericui/extensions/*.json")
            exclude("**/build/**", "**/.gradle/**", "**/node_modules/**", "**/.git/**")
        }
    )
    outputDir.set(layout.buildDirectory.dir("generated/genericui-descriptors/resources"))
}

sourceSets.named("main") {
    resources.srcDir(syncBundledExtensionDescriptors.flatMap { it.outputDir })
}

tasks.named<org.gradle.language.jvm.tasks.ProcessResources>("processResources") {
    dependsOn(syncBundledExtensionDescriptors)
    val agentsTemplate = layout.projectDirectory.file("../templates/AGENTS.md").asFile
    require(agentsTemplate.isFile) {
        "Missing GenericUI consumer template: ${agentsTemplate.absolutePath}"
    }
    from(agentsTemplate) {
        into("META-INF/genericui/templates")
    }
}

kotlin.target.compilations.maybeCreate("jest")

dependencies {
    api("com.nexustools.knode:idea-plugin:0.1.0-SNAPSHOT")
    "jestImplementation"("com.nexustools.knode.jest:core:0.1.0-SNAPSHOT")
}

tasks.jar {
    manifest {
        attributes(
            "Implementation-Title" to "GenericUI IntelliJ IDEA Plugin",
            "Implementation-Version" to project.version,
            "Plugin-Id" to "com.nexustools.genericui.idea"
        )
    }
}
