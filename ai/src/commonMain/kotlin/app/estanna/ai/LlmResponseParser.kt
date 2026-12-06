package app.estanna.ai

import app.estanna.core.VerdictLevel
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive

data class LlmReason(val text: String, val evidence: String)

data class LlmAssessment(
    val level: VerdictLevel,
    val confidence: Double,
    val reasons: List<LlmReason>,
    val category: String,
)

/**
 * Turns model text into a typed result. Small models are messy: they wrap JSON in
 * ```json fences, add a sentence before it, or use other casing. We tolerate that,
 * and return null when the output is unusable so the caller falls back to rules.
 */
object LlmResponseParser {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val phoneLike = Regex("""\+?\d[\d\s-]{7,}\d""")
    private val urlLike = Regex("""(https?://|www\.)\S+""", RegexOption.IGNORE_CASE)

    fun parse(raw: String): LlmAssessment? {
        val obj = extractJsonObject(raw) ?: return null
        val root = runCatching { json.parseToJsonElement(obj) as? JsonObject }.getOrNull() ?: return null

        val level = when (root["verdict"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase()) {
            "scam" -> VerdictLevel.LIKELY_SCAM
            "suspicious" -> VerdictLevel.SUSPICIOUS
            "safe" -> VerdictLevel.LOOKS_OK
            else -> return null
        }
        val confidence = (root["confidence"]?.jsonPrimitive?.doubleOrNull ?: 0.5).coerceIn(0.0, 1.0)
        val reasons = (root["reasons"] as? JsonArray).orEmpty().mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val text = o["text"]?.jsonPrimitive?.contentOrNull?.let(::sanitize) ?: return@mapNotNull null
            val evidence = o["evidence"]?.jsonPrimitive?.contentOrNull?.let(::sanitize).orEmpty()
            if (text.isBlank()) null else LlmReason(text, evidence)
        }.take(3)
        val category = root["category"]?.jsonPrimitive?.contentOrNull ?: "other"
        return LlmAssessment(level, confidence, reasons, category)
    }

    /** Finds the first balanced {...} block, respecting strings. */
    internal fun extractJsonObject(raw: String): String? {
        val start = raw.indexOf('{')
        if (start < 0) return null
        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until raw.length) {
            val c = raw[i]
            if (inString) {
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> inString = false
                }
                continue
            }
            when (c) {
                '"' -> inString = true
                '{' -> depth++
                '}' -> { depth--; if (depth == 0) return raw.substring(start, i + 1) }
            }
        }
        return null
    }

    /** Safety net: the app must never show a model-invented phone number or link. */
    private fun sanitize(s: String): String =
        s.replace(urlLike, "[لينك]").replace(phoneLike, "[رقم]").trim().take(300)
}
