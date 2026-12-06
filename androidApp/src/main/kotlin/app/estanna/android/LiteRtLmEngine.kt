package app.estanna.android

import app.estanna.ai.LlmEngine
import app.estanna.ai.LlmPrompt
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Gemma 4 E2B through LiteRT-LM.
 * API per https://developers.google.com/edge/litert-lm/android — check it when you bump
 * the litertlm version; the library is young and names may change.
 *
 * The engine is created lazily (loading takes seconds and ~1.5 GB RAM) and reused.
 * A fresh Conversation is used per check so messages never leak into each other.
 */
class LiteRtLmEngine(
    private val modelFile: File,
    private val cacheDir: File,
) : LlmEngine {

    private val lock = Mutex()
    private var engine: Engine? = null

    override suspend fun isAvailable(): Boolean = modelFile.exists() && modelFile.length() > 0

    override suspend fun generate(prompt: LlmPrompt): String = withContext(Dispatchers.Default) {
        lock.withLock {
            val e = engine ?: Engine(
                EngineConfig(
                    modelPath = modelFile.absolutePath,
                    backend = Backend.GPU(),        // falls back poorly on some GPUs: try Backend.CPU() if init fails
                    visionBackend = Backend.GPU(),  // needed for screenshot input
                    cacheDir = cacheDir.absolutePath,
                ),
            ).also { it.initialize(); engine = it }

            val config = ConversationConfig(
                systemInstruction = Contents.of(prompt.system),
                samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0), // deterministic for classification
            )
            e.createConversation(config).use { conversation ->
                val message = if (prompt.imagePath != null) {
                    Contents.of(Content.ImageFile(prompt.imagePath!!), Content.Text(prompt.user))
                } else {
                    Contents.of(Content.Text(prompt.user))
                }
                conversation.sendMessage(message).toString()
            }
        }
    }

    override fun close() {
        engine?.close()
        engine = null
    }
}
