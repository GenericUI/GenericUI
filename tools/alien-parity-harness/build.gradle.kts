import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    id("com.nexustools.knode.jest")
}

kotlin {
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
    }

    sourceSets {
        val jvmMain by getting {
            dependencies {
                api(project(":common"))
                api(project(":extensions:ui:alien"))
                api(project(":extensions:ui:webview"))
                api(project(":extensions:graphics:imageprocessing"))
            }
        }

        val commonJest = maybeCreate("commonJest")

        val jvmJest = maybeCreate("jvmJest").apply {
            dependsOn(commonJest)
            dependencies {
                implementation("com.nexustools.knode.jest:core:0.1.0-SNAPSHOT")
            }
        }
    }
}
