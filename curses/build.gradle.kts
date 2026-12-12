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

    mingwX64()
    macosArm64()
    linuxX64()
    linuxArm64()

    sourceSets {
        val commonMain by getting {
            dependencies {
                api(project(":common"))
                api(project(":system"))
                api("com.nexustools.knode:common:0.1.0-SNAPSHOT")
                api("com.nexustools.knode:system:0.1.0-SNAPSHOT")
                implementation(libs.kotlinx.coroutines.core)
            }
        }

        val commonJest = maybeCreate("commonJest").apply {
            dependencies {
                implementation("com.nexustools.knode.jest:core:0.1.0-SNAPSHOT")
            }
        }

        val systemMain by creating {
            dependsOn(commonMain)
            dependencies {
                api("com.nexustools.knode:desktop:0.1.0-SNAPSHOT")
            }
        }

        val systemJest = maybeCreate("systemJest").apply {
            dependsOn(commonJest)
        }

        val jvmMain by getting {
            dependsOn(systemMain)
        }

        val jvmJest = maybeCreate("jvmJest").apply {
            dependsOn(systemJest)
        }

        val posixMain by creating {
            dependsOn(systemMain)
        }

        val posixJest = maybeCreate("posixJest").apply {
            dependsOn(systemJest)
        }

        val linuxMain by creating {
            dependsOn(posixMain)
        }

        val linuxJest = maybeCreate("linuxJest").apply {
            dependsOn(posixJest)
        }

        val linuxX64Main by getting {
            dependsOn(linuxMain)
        }

        val linuxX64Jest = maybeCreate("linuxX64Jest").apply {
            dependsOn(linuxJest)
        }

        val linuxArm64Main by getting {
            dependsOn(linuxMain)
        }

        val linuxArm64Jest = maybeCreate("linuxArm64Jest").apply {
            dependsOn(linuxJest)
        }

        val macosMain by creating {
            dependsOn(posixMain)
        }

        val macosJest = maybeCreate("macosJest").apply {
            dependsOn(posixJest)
        }

        val macosArm64Main by getting {
            dependsOn(macosMain)
        }

        val macosArm64Jest = maybeCreate("macosArm64Jest").apply {
            dependsOn(macosJest)
        }

        val mingwX64Main by getting {
            dependsOn(systemMain)
        }

        val mingwX64Jest = maybeCreate("mingwX64Jest").apply {
            dependsOn(systemJest)
        }
    }
}
