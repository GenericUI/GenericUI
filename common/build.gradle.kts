import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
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
        namespace = "com.nexustools.genericui.common"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()

        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
    }

    iosArm64()
    iosSimulatorArm64()

    macosArm64()

    mingwX64()

    linuxX64()
    linuxArm64()

    js {
        browser()
    }

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser()
    }

    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.coroutines.core)
            api("com.nexustools.knode:common:0.1.0-SNAPSHOT")
            api("com.nexustools.knode.modules:fs:0.1.0-SNAPSHOT")
            api("com.nexustools.knode.modules:stream:0.1.0-SNAPSHOT")
            api("com.nexustools.knode.modules:fetch:0.1.0-SNAPSHOT")
            api("com.nexustools.knode.extensions:binarycodecs:0.1.0-SNAPSHOT")
            api("com.nexustools.knode.extensions:fetchcache:0.1.0-SNAPSHOT")
        }
        jvmMain {
            kotlin.srcDir("src/jvmAndAndroidMain/kotlin")
        }
        androidMain {
            kotlin.srcDir("src/jvmAndAndroidMain/kotlin")
        }
        val commonJest = maybeCreate("commonJest").apply {
            dependencies {
                implementation("com.nexustools.knode.jest:core:0.1.0-SNAPSHOT")
                implementation("com.nexustools.knode.extensions.socket.io:client:0.1.0-SNAPSHOT")
            }
        }
    }
}
