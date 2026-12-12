import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    id("com.nexustools.knode.jest")
}

kotlin {
    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
    }

    android {
        namespace = "com.nexustools.genericui.jvm"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()

        withHostTestBuilder {
            sourceSetTreeName = "jest"
        }.configure {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }

        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":system"))
            api("com.nexustools.knode:jvm:0.1.0-SNAPSHOT")
            implementation(libs.kotlinx.coroutines.core)
        }
        getByName("jvmMain") {
            kotlin.srcDir("src/jvmSharedMain/kotlin")
        }
        getByName("androidMain") {
            kotlin.srcDir("src/jvmSharedMain/kotlin")
        }
        val commonJest = maybeCreate("commonJest").apply {
            dependencies {
                implementation("com.nexustools.knode.jest:core:0.1.0-SNAPSHOT")
            }
        }
        val jvmSharedJest = maybeCreate("jvmSharedJest").apply {
            dependsOn(commonJest)
        }
        val jvmJest = maybeCreate("jvmJest").apply {
            dependsOn(jvmSharedJest)
        }
        val androidJest = maybeCreate("androidJest").apply {
            dependsOn(jvmSharedJest)
        }
    }
}
