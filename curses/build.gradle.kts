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

        val commonTest by getting {
            dependencies {
                implementation("com.nexustools.knode.jest:core:0.1.0-SNAPSHOT")
            }
        }

        val systemMain by creating {
            dependsOn(commonMain)
        }

        val systemTest by creating {
            dependsOn(commonTest)
        }

        val jvmMain by getting {
            dependsOn(systemMain)
        }

        val jvmTest by getting {
            dependsOn(systemTest)
        }

        val posixMain by creating {
            dependsOn(systemMain)
        }

        val posixTest by creating {
            dependsOn(systemTest)
        }

        val linuxMain by creating {
            dependsOn(posixMain)
        }

        val linuxTest by creating {
            dependsOn(posixTest)
        }

        val linuxX64Main by getting {
            dependsOn(linuxMain)
        }

        val linuxX64Test by getting {
            dependsOn(linuxTest)
        }

        val linuxArm64Main by getting {
            dependsOn(linuxMain)
        }

        val linuxArm64Test by getting {
            dependsOn(linuxTest)
        }

        val macosMain by creating {
            dependsOn(posixMain)
        }

        val macosTest by creating {
            dependsOn(posixTest)
        }

        val macosArm64Main by getting {
            dependsOn(macosMain)
        }

        val macosArm64Test by getting {
            dependsOn(macosTest)
        }

        val mingwX64Main by getting {
            dependsOn(systemMain)
        }

        val mingwX64Test by getting {
            dependsOn(systemTest)
        }
    }
}
