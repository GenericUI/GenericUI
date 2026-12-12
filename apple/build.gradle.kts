plugins {
    alias(libs.plugins.kotlinMultiplatform)
    id("com.nexustools.knode.jest")
}

kotlin {
    macosArm64()
    iosArm64()
    iosSimulatorArm64()

    applyDefaultHierarchyTemplate()

    sourceSets {
        commonMain.dependencies {
            api(project(":system"))
            api("com.nexustools.knode:apple:0.1.0-SNAPSHOT")
            implementation(libs.kotlinx.coroutines.core)
        }
        val commonJest = maybeCreate("commonJest").apply {
            dependencies {
                implementation("com.nexustools.knode.jest:core:0.1.0-SNAPSHOT")
            }
        }
    }
}
