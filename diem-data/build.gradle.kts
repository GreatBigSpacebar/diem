plugins {
    id("java-library")
    alias(libs.plugins.jetbrains.kotlin.jvm)
    alias(libs.plugins.mongodb.realm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_18
    targetCompatibility = JavaVersion.VERSION_18
}
kotlin {
//    sourceSets {
//        all {
//            languageSettings.enableLanguageFeature("ExplicitBackingFields")
//        }
//    }
}


dependencies {
    implementation(project(":diem-core"))
    implementation(libs.mongodb.realm.base)
    implementation(libs.kotlinx.coroutines.core)
    implementation(platform(libs.koin.bom))
    implementation(libs.koin.core)
    implementation(kotlin("reflect"))
    
    testImplementation(libs.truth)
    
    testImplementation(libs.junit)
    
}