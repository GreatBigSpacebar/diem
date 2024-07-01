import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("java-library")
    alias(libs.plugins.jetbrains.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
}
kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_1_8)
    }
//    sourceSets{
//        all {
//            languageSettings.enableLanguageFeature("ExplicitBackingFields")
//        }
//    }
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
}