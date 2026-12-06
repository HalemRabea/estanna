package app.estanna.ai

import app.estanna.core.ScanInput
import app.estanna.core.Verdict
import app.estanna.core.VerdictLevel
import app.estanna.core.explain.Explanations
import app.estanna.core.rules.RulesEngine

/** What the UI shows. Same shape whichever layer produced it. */
data class AnalysisResult(
    val level: VerdictLevel,
    val headline: String,
    val reasons: List<LlmReason>,
    val actions: List<String>,
    val usedLocalModel: Boolean,
    val ruleVerdict: Verdict,
    val modelCategory: String? = null,
)

interface ScamAnalyzer {
    suspend fun analyze(input: ScanInput, imagePath: String? = null): AnalysisResult
}

/**
 * Layer 1 (rules) always runs. Layer 2 (local LLM) runs only if available.
 *
 * Safety policy — the model can make things STRICTER, but can only soften a rules
 * verdict by one step: if rules say LIKELY_SCAM, the final answer is at least SUSPICIOUS.
 * A 2B model must never talk a user into trusting an OTP-theft message.
 */
class HybridScamAnalyzer(
    private val rules: RulesEngine = RulesEngine(),
    private val llm: LlmEngine? = null,
) : ScamAnalyzer {

    override suspend fun analyze(input: ScanInput, imagePath: String?): AnalysisResult {
        val ruleVerdict = rules.scan(input)

        val assessment = llm
            ?.takeIf { runCatching { it.isAvailable() }.getOrDefault(false) }
            ?.let { engine ->
                runCatching { engine.generate(PromptBuilder.build(input, ruleVerdict, imagePath)) }
                    .getOrNull()
                    ?.let(LlmResponseParser::parse)
            }

        // Screenshot with no text and no model: we can't say anything useful.
        if (assessment == null && input.text.isBlank()) {
            return AnalysisResult(
                level = VerdictLevel.SUSPICIOUS,
                headline = "مقدرناش نقرا الصورة",
                reasons = listOf(LlmReason("انسخ نص الرسالة والصقه هنا، أو نزّل ميزة الشرح الذكي عشان نقرا الصور.", "")),
                actions = Explanations.actionsAr(VerdictLevel.SUSPICIOUS),
                usedLocalModel = false,
                ruleVerdict = ruleVerdict,
            )
        }

        val finalLevel = combine(ruleVerdict.level, assessment?.level)
        val reasons = assessment?.reasons?.takeIf { it.isNotEmpty() }
            ?: ruleVerdict.signals
                .distinctBy { it.type }
                .sortedByDescending { it.weight }
                .take(3)
                .map { LlmReason(Explanations.reasonAr(it.type), it.evidence) }

        return AnalysisResult(
            level = finalLevel,
            headline = Explanations.headlineAr(finalLevel),
            reasons = reasons,
            actions = Explanations.actionsAr(finalLevel),
            usedLocalModel = assessment != null,
            ruleVerdict = ruleVerdict,
            modelCategory = assessment?.category,
        )
    }

    companion object {
        /** Ordinal: LIKELY_SCAM(0) is most severe, LOOKS_OK(2) least. */
        fun combine(rules: VerdictLevel, model: VerdictLevel?): VerdictLevel {
            if (model == null) return rules
            val stricter = minOf(rules.ordinal, model.ordinal)
            val softestAllowed = minOf(rules.ordinal + 1, VerdictLevel.LOOKS_OK.ordinal)
            val chosen = if (model.ordinal < rules.ordinal) stricter else minOf(model.ordinal, softestAllowed)
            return VerdictLevel.entries[chosen]
        }
    }
}
