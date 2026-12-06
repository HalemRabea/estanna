package app.estanna.core.rules

import app.estanna.core.ScanInput
import app.estanna.core.Signal
import app.estanna.core.SignalType
import app.estanna.core.Verdict
import app.estanna.core.VerdictLevel
import app.estanna.core.brands.Brand
import app.estanna.core.brands.BrandCatalog

/**
 * Layer 1 of Estanna: fast, offline, explainable, runs on every phone
 * (and later inside the iOS Message Filter extension).
 */
class RulesEngine(
    brands: List<Brand> = BrandCatalog.egypt,
    private val rules: List<Rule> = defaultRules(brands),
) {

    fun scan(input: ScanInput): Verdict {
        val ctx = ScanContext(input.text)
        val signals = rules.flatMap { it.evaluate(ctx) }
        val score = score(signals)
        return Verdict(level = levelFor(score), score = score, signals = signals)
    }

    companion object {
        const val SCAM_THRESHOLD = 0.70
        const val SUSPICIOUS_THRESHOLD = 0.35

        fun levelFor(score: Double): VerdictLevel = when {
            score >= SCAM_THRESHOLD -> VerdictLevel.LIKELY_SCAM
            score >= SUSPICIOUS_THRESHOLD -> VerdictLevel.SUSPICIOUS
            else -> VerdictLevel.LOOKS_OK
        }

        /**
         * Noisy-OR over the strongest signal of each type: 1 - Π(1 - w).
         * Plus hard floors: asking for a code/PIN, or a fake brand link, is a scam on its own.
         */
        fun score(signals: List<Signal>): Double {
            if (signals.isEmpty()) return 0.0
            val strongestPerType = signals.groupBy { it.type }.mapValues { (_, s) -> s.maxOf { it.weight } }
            var keep = 1.0
            strongestPerType.values.forEach { keep *= (1.0 - it.coerceIn(0.0, 1.0)) }
            var score = 1.0 - keep

            val types = strongestPerType.keys
            if (SignalType.OTP_REQUEST in types || SignalType.SECRET_REQUEST in types) score = maxOf(score, 0.8)
            if (SignalType.LOOKALIKE_DOMAIN in types) score = maxOf(score, 0.8)
            if (SignalType.WRONG_TRANSFER_CLAIM in types && SignalType.MONEY_TRANSFER_REQUEST in types) score = maxOf(score, 0.8)
            // brand + money/link pressure together is a classic InstaPay/wallet pattern
            if (SignalType.BRAND_MENTION in types &&
                types.any { it == SignalType.MONEY_TRANSFER_REQUEST || it == SignalType.ACCOUNT_THREAT }
            ) score = maxOf(score, 0.6)
            return score.coerceIn(0.0, 1.0)
        }

        fun defaultRules(brands: List<Brand>): List<Rule> = listOf(
            RequestRule(
                SignalType.OTP_REQUEST, 0.9,
                verbStems = listOf(
                    // NOT "ادخل"/"enter": real banks say "enter the code in the app".
                    "ابعت", "ابعث", "ارسل", "قولي", "قوللي", "اكتبلي", "اديني", "شارك",
                    // Egyptian present-tense forms: "ممكن تبعتلي الكود"
                    "تبعت", "تبعث", "ترسل", "تقولي", "تقوللي", "تكتبلي", "تديني", "تشاركني",
                    "send", "share", "tell", "forward", "reply",
                ),
                nounParts = listOf("كود", "رمز", "otp", "code"),
            ),
            RequestRule(
                SignalType.SECRET_REQUEST, 0.9,
                verbStems = listOf(
                    "ابعت", "ابعث", "ارسل", "قولي", "قوللي", "اكتب", "اديني", "ادخل", "حدث", "اكد",
                    "send", "share", "tell", "enter", "confirm", "update", "verify",
                ),
                nounParts = listOf(
                    "سري", "باسورد", "باسوورد", "كلمه السر", "pin", "password", "cvv", "بيانات الكارت",
                    "رقم الكارت", "رقم البطاقه", "card",
                ),
            ),
            // "I transferred 1000 to you by mistake, please send it back"
            RequestRule(
                SignalType.WRONG_TRANSFER_CLAIM, 0.6,
                verbStems = listOf(
                    "حولت", "حولتلك", "بعتلك", "بعتت", "اتحول", "اتبعت", "وصلك", "نزلك", "شحنتلك", "شحنت",
                    "sent", "transferred", "received",
                ),
                nounParts = listOf("بالغلط", "بالخطا", "غلط", "mistake", "accidentally", "wrong number"),
            ),
            PhraseRule(
                SignalType.ACCOUNT_THREAT, 0.45,
                listOf(
                    "حسابك هيتقفل", "هيتم ايقاف", "تم ايقاف حسابك", "سيتم ايقاف", "تم تعليق", "هيتم تجميد",
                    "تجميد حسابك", "ايقاف المحفظه", "حسابك موقوف", "هيتم غلق", "سيتم غلق",
                    "account will be suspended", "account suspended", "account has been locked",
                    "account will be blocked", "account will be closed",
                ),
            ),
            PhraseRule(
                SignalType.URGENCY, 0.3,
                listOf(
                    "حالا", "فورا", "خلال ساعه", "خلال 24 ساعه", "اخر فرصه", "في اسرع وقت", "النهارده بس",
                    "immediately", "urgent", "within 24 hours", "final notice", "last chance", "right now",
                ),
            ),
            PhraseRule(
                SignalType.PRIZE_OR_GIFT, 0.45,
                listOf(
                    "كسبت", "ربحت", "فزت", "جايزه", "هديه مجانيه", "هديتك", "تم اختيارك", "كسبان",
                    "you won", "you have won", "winner", "free gift", "prize", "congratulations you",
                ),
            ),
            PhraseRule(
                SignalType.MONEY_TRANSFER_REQUEST, 0.4,
                listOf(
                    "حول على", "حولي على", "حوللي", "حول المبلغ", "حولي المبلغ", "رجع المبلغ", "رجعلي المبلغ",
                    "رجعهم", "رجعلي الفلوس", "تحويل مبلغ", "ادفع رسوم", "رسوم التوصيل",
                    "مصاريف الشحن", "رسوم الشحن", "ابعت فلوس", "ابعتلي فلوس", "على رقم المحفظه",
                    "send money", "transfer the amount", "pay a fee", "pay the fee", "delivery fee",
                ),
            ),
            PhraseRule(
                SignalType.MOVE_TO_CHAT_APP, 0.3,
                listOf("كلمنا واتساب", "كلمني واتس", "على الواتساب", "على التليجرام", "contact us on whatsapp", "telegram"),
            ),
            LinkRule(brands),
            BrandMentionRule(brands),
        )
    }
}
