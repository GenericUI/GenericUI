import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `kotlin-dsl`
    `java-gradle-plugin`
    id("com.nexustools.knode.jest")
}

group = "com.nexustools.genericui"
version = "0.1.0"

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

kjest {
    taskTimeoutSeconds.set(900L)
    timeoutMs.set(180_000L)
}

val extensionsRepoDir = layout.projectDirectory.dir("../extensions").asFile
tasks.named<org.gradle.language.jvm.tasks.ProcessResources>("processResources") {
    duplicatesStrategy = org.gradle.api.file.DuplicatesStrategy.INCLUDE
    if (extensionsRepoDir.isDirectory) {
        val extensionJsonFiles = extensionsRepoDir.walkTopDown()
            .onEnter { dir -> dir.name != "build" && dir.name != ".gradle" }
            .filter { file ->
                file.isFile &&
                    file.extension.equals("json", ignoreCase = true) &&
                    file.parentFile?.name == "extensions" &&
                    file.parentFile?.parentFile?.name == "genericui" &&
                    file.parentFile?.parentFile?.parentFile?.name == "META-INF" &&
                    file.path.replace('\\', '/').contains("/src/commonMain/resources/META-INF/genericui/extensions/")
            }
            .toList()
        if (extensionJsonFiles.isNotEmpty()) {
            from(extensionJsonFiles) {
                into("META-INF/genericui/extensions")
            }
        }
    }
    val webTemplatesCss = layout.projectDirectory.file("../web/src/commonMain/resources/templates/genericui.css").asFile
    if (webTemplatesCss.isFile) {
        from(webTemplatesCss) {
            into("META-INF/genericui/templates")
        }
    }
}

kotlin.target.compilations.maybeCreate("jest")

dependencies {
    compileOnly(gradleApi())
    api("com.nexustools.knode:gradle-plugin:0.1.0-SNAPSHOT")
    api("com.nexustools.knode.jest:knode-jest-gradle-plugin:0.1.0-SNAPSHOT")
    implementation(libs.kotlin.gradle.plugin)
    "jestImplementation"("com.nexustools.knode.jest:core:0.1.0-SNAPSHOT")
    "jestImplementation"(gradleTestKit())
}

gradlePlugin {
    testSourceSets(sourceSets.getByName("jest"))
    plugins {
        create("genericUiPlugin") {
            id = "com.nexustools.genericui"
            implementationClass = "com.nexustools.genericui.plugin.GenericUiGradlePlugin"
            displayName = "GenericUI Multiplatform Configuration & Packaging Plugin"
            description = "Configures GenericUI multiplatform targets, optional LWJGL GL & Vulkan libraries, Google ANGLE & MoltenVK native binaries, SASS compilation, and extensions (:extensions:aichat, :extensions:threejs, :extensions:box2d, :extensions:box3d)."
        }
        create("genericUiSettingsPlugin") {
            id = "com.nexustools.genericui.settings"
            implementationClass = "com.nexustools.genericui.plugin.GenericUiSettingsPlugin"
            displayName = "GenericUI Settings & Android App Wrapper Plugin"
            description = "Synthesizes and includes a companion Android application wrapper module (build/genericui/android-app) for multiplatform GenericUI projects."
        }
    }
}
