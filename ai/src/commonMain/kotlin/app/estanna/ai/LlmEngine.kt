package app.estanna.ai

/**
 * Platform-neutral contract for an on-device language model.
 * Implementations live in the platform apps:
 *  - Android: LiteRtLmEngine (Gemma 4 E2B via LiteRT-LM), later GeminiNanoEngine (ML Kit Prompt API)
 *  - iOS:     LiteRT-LM Swift bridge, optionally Apple Foundation Models
 * Tests use a fake.
 */
interface LlmEngine {
    /** True when the model file is present and the engine can be initialized. */
    suspend fun isAvailable(): Boolean

    /** Runs one prompt and returns the raw model text. Must be called off the main thread. */
    suspend fun generate(prompt: LlmPrompt): String

    /** Release native memory (the model holds ~1.5 GB while loaded). */
    fun close() {}
}

data class LlmPrompt(
    val system: String,
    val user: String,
    /** Absolute path of a screenshot to analyze, for multimodal models. */
    val imagePath: String? = null,
)
