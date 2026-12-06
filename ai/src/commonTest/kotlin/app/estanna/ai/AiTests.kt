package app.estanna.ai

import app.estanna.core.ScanInput
import app.estanna.core.VerdictLevel
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LlmResponseParserTest {

    @Test fun parsesCleanJson() {
        val a = LlmResponseParser.parse(
            """{"verdict":"scam","confidence":0.92,"reasons":[{"text":"بيطلب الكود","evidence":"ابعتلي الكود"}],"category":"otp_theft"}""",
        )
        assertNotNull(a)
        assertEquals(VerdictLevel.LIKELY_SCAM, a.level)
        assertEquals("otp_theft", a.category)
        assertEquals("ابعتلي الكود", a.reasons.single().evidence)
    }

    @Test fun toleratesFencesAndChatter() {
        val raw = "Sure! Here is the result:\n```json\n{\"verdict\": \"Suspicious\", \"reasons\": []}\n```"
        assertEquals(VerdictLevel.SUSPICIOUS, LlmResponseParser.parse(raw)?.level)
    }

    @Test fun handlesBracesInsideStrings() {
        val raw = """{"verdict":"safe","reasons":[{"text":"رسالة {عادية}","evidence":""}]}"""
        assertEquals("رسالة {عادية}", LlmResponseParser.parse(raw)?.reasons?.single()?.text)
    }

    @Test fun rejectsGarbage() {
        assertNull(LlmResponseParser.parse("I think this is a scam"))
        assertNull(LlmResponseParser.parse("""{"verdict":"maybe"}"""))
    }

    @Test fun stripsPhoneNumbersAndLinksFromModelText() {
        val a = LlmResponseParser.parse(
            """{"verdict":"scam","reasons":[{"text":"كلم البنك على 0100 123 4567 او www.fake.com","evidence":""}]}""",
        )!!
        val text = a.reasons.single().text
        assertFalse(text.contains("4567"), text)
        assertFalse(text.contains("fake.com"), text)
    }
}

class HybridScamAnalyzerTest {

    private class FakeEngine(private val reply: String, private val available: Boolean = true) : LlmEngine {
        var lastPrompt: LlmPrompt? = null
        override suspend fun isAvailable() = available
        override suspend fun generate(prompt: LlmPrompt): String { lastPrompt = prompt; return reply }
    }

    private val otpScam = ScanInput("معاك خدمة عملاء انستاباي ابعتلي الكود اللي وصلك")

    @Test fun rulesOnlyWhenNoModel() = runTest {
        val r = HybridScamAnalyzer(llm = null).analyze(otpScam)
        assertEquals(VerdictLevel.LIKELY_SCAM, r.level)
        assertFalse(r.usedLocalModel)
        assertTrue(r.reasons.isNotEmpty())
    }

    @Test fun modelCannotFullyClearARulesScam() = runTest {
        val engine = FakeEngine("""{"verdict":"safe","confidence":0.9,"reasons":[]}""")
        val r = HybridScamAnalyzer(llm = engine).analyze(otpScam)
        assertEquals(VerdictLevel.SUSPICIOUS, r.level, "model may soften by one step only")
    }

    @Test fun modelCanEscalate() = runTest {
        val engine = FakeEngine("""{"verdict":"scam","confidence":0.8,"reasons":[{"text":"عرض شغل وهمي","evidence":"اربح 5000 يوميا"}],"category":"fake_job"}""")
        val r = HybridScamAnalyzer(llm = engine).analyze(ScanInput("مطلوب موظفين من البيت، اربح 5000 يوميا"))
        assertEquals(VerdictLevel.LIKELY_SCAM, r.level)
        assertTrue(r.usedLocalModel)
        assertEquals("fake_job", r.modelCategory)
    }

    @Test fun badModelOutputFallsBackToRules() = runTest {
        val r = HybridScamAnalyzer(llm = FakeEngine("lol")).analyze(otpScam)
        assertEquals(VerdictLevel.LIKELY_SCAM, r.level)
        assertFalse(r.usedLocalModel)
    }

    @Test fun promptCarriesRuleHints() = runTest {
        val engine = FakeEngine("""{"verdict":"scam","reasons":[]}""")
        HybridScamAnalyzer(llm = engine).analyze(otpScam)
        assertTrue(engine.lastPrompt!!.user.contains("OTP_REQUEST"))
    }

    @Test fun combineTable() {
        val S = VerdictLevel.LIKELY_SCAM; val M = VerdictLevel.SUSPICIOUS; val O = VerdictLevel.LOOKS_OK
        assertEquals(M, HybridScamAnalyzer.combine(S, O))
        assertEquals(S, HybridScamAnalyzer.combine(O, S))
        assertEquals(O, HybridScamAnalyzer.combine(M, O))
        assertEquals(M, HybridScamAnalyzer.combine(M, null))
    }
}
