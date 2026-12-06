rootProject.name = "estanna"

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

include(":core")        // Pure Kotlin: rules engine, models, text utils. No platform code.
include(":ai")          // ScamAnalyzer, prompts, LLM response parsing. Engine is injected per platform.
include(":ui")          // Compose Multiplatform screens shared by Android and iOS.
include(":androidApp")  // Android shell: share target, LiteRT-LM engine, device checks.
