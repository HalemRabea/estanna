package app.estanna.ai

import app.estanna.core.ScanInput
import app.estanna.core.Verdict

/**
 * Builds the prompt for the local model. Design choices:
 *  - Output is strict JSON so the app never shows raw model text.
 *  - The rules engine's findings are passed as hints: the model explains and catches
 *    what rules missed, instead of starting from zero (better on a 2B model).
 *  - The model is told NOT to produce phone numbers or links; actions come from fixed app text.
 *  - Version the prompt: when you change it, bump VERSION and re-run the dataset eval.
 */
object PromptBuilder {
    const val VERSION = "v1"

    val SYSTEM = """
        You are Estanna, a scam-detection assistant for people in Egypt.
        You receive a message (SMS, WhatsApp, Facebook, or a screenshot) and decide if it is a scam.
        Common Egyptian scams: fake InstaPay / bank staff asking for OTP or PIN, fake wallet
        (Vodafone Cash etc.) transfers, fake delivery fees, fake prizes, fake job offers,
        Marketplace buyers sending fake payment links.

        Rules:
        - Reply with ONLY one JSON object, no markdown, no extra text.
        - Write "reasons" in simple Egyptian Arabic that an elderly person understands. Max 3 reasons, each under 25 words.
        - Quote the exact suspicious words from the message in "evidence".
        - NEVER include phone numbers, links, or instructions to contact anyone.
        - If the message is a normal bank notification that says NOT to share the code, it is safe.
        - If unsure, use "suspicious", not "safe".

        JSON schema:
        {"verdict": "scam" | "suspicious" | "safe",
         "confidence": number 0.0-1.0,
         "reasons": [{"text": string, "evidence": string}],
         "category": "otp_theft" | "fake_bank" | "fake_wallet_transfer" | "fake_delivery" | "fake_prize" | "fake_job" | "marketplace" | "other" | "none"}
    """.trimIndent()

    fun build(input: ScanInput, ruleVerdict: Verdict, imagePath: String? = null): LlmPrompt {
        val hints = if (ruleVerdict.signals.isEmpty()) "none"
        else ruleVerdict.signals.joinToString("; ") { "${it.type.name}: \"${it.evidence}\"" }

        val user = buildString {
            appendLine("Source: ${input.source.name}")
            input.sender?.let { appendLine("Sender: $it") }
            appendLine("Automatic checks found: $hints")
            appendLine("Message:")
            appendLine("<<<")
            appendLine(input.text.take(MAX_MESSAGE_CHARS))
            appendLine(">>>")
            if (imagePath != null) appendLine("A screenshot of the message is attached; read all text in it.")
        }
        return LlmPrompt(system = SYSTEM, user = user, imagePath = imagePath)
    }

    /** Small models degrade on long inputs; scam messages are short anyway. */
    const val MAX_MESSAGE_CHARS = 2_000
}
