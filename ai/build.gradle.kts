plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.library)
}

kotlin {
    androidTarget()
    jvm()
    iosArm64(); iosSimulatorArm64()   // no iosX64: Compose Multiplatform 1.11 dropped Intel-Mac simulators

    sourceSets {
        commonMain.dependencies {
            api(project(":core"))
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json) // JsonElement parsing only, no compiler plugin needed
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

android {
    namespace = "app.estanna.ai"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    defaultConfig { minSdk = libs.versions.android.minSdk.get().toInt() }
}

// The dataset eval reads ../data/samples.jsonl
tasks.withType<Test>().configureEach {
    systemProperty("estanna.dataDir", rootProject.file("data").absolutePath)
    testLogging { showStandardStreams = true }
}
