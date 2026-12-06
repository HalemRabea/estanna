plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.library)
}

kotlin {
    androidTarget()
    jvm() // fast unit tests + dataset evaluation on any machine / CI
    iosArm64(); iosSimulatorArm64()   // no iosX64: Compose Multiplatform 1.11 dropped Intel-Mac simulators

    sourceSets {
        // core is deliberately dependency-free: it must also run inside the tiny
        // iOS Message Filter extension later, where memory is very limited.
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

android {
    namespace = "app.estanna.core"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    defaultConfig { minSdk = libs.versions.android.minSdk.get().toInt() }
}
