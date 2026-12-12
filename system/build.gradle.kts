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
        namespace = "com.nexustools.genericui.system"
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

    linuxX64 {
        compilations.getByName("main").cinterops.create("linuxSecretAbi") {
            defFile(project.file("src/nativeInterop/cinterop/linux_secret_abi.def"))
        }
    }
    linuxArm64 {
        compilations.getByName("main").cinterops.create("linuxSecretAbi") {
            defFile(project.file("src/nativeInterop/cinterop/linux_secret_abi.def"))
        }
    }

    applyDefaultHierarchyTemplate()

    sourceSets {
        commonMain.dependencies {
            api(project(":common"))
            api("com.nexustools.knode:system:0.1.0-SNAPSHOT")
            api("com.nexustools.knode.modules:os:0.1.0-SNAPSHOT")
            implementation(libs.kotlinx.coroutines.core)
        }
        val commonJest = maybeCreate("commonJest").apply {
            dependencies {
                implementation("com.nexustools.knode.jest:core:0.1.0-SNAPSHOT")
            }
        }
    }
}
