import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName.set("diemApp")
        browser {
            commonWebpackConfig {
                outputFileName = "diemApp.js"
            }
        }
        binaries.executable()
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":app:shared"))
            implementation(project(":shared"))
            implementation(project(":core"))
            implementation(libs.compose.runtime)
            implementation(libs.compose.ui)
        }
        wasmJsMain.dependencies {
            implementation(libs.wrappers.browser)
        }
    }
}
