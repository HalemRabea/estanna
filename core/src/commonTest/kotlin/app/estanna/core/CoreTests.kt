package app.estanna.core

import app.estanna.core.device.AiTier
import app.estanna.core.device.DevicePolicy
import app.estanna.core.device.DeviceSpecs
import app.estanna.core.rules.RulesEngine
import app.estanna.core.text.ArabicNormalizer
import app.estanna.core.text.LinkExtractor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse

class ArabicNormalizerTest {
    @Test fun removesTatweelAndDiacritics() =
        assertEquals("الكود", ArabicNormalizer.normalize("الـكـُـود"))

    @Test fun unifiesLettersAndDigits() =
        assertEquals("ادخل علي الرابط خلال 24 ساعه", ArabicNormalizer.normalize("أدخل على الرابط خلال ٢٤ ساعة"))

    @Test fun lowercasesLatin() =
        assertEquals("instapay otp", ArabicNormalizer.normalize("InstaPay  OTP"))
}

class LinkExtractorTest {
    @Test fun findsLinksWithAndWithoutScheme() {
        val links = LinkExtractor.extract("ادخل https://instapay-eg.xyz/login او www.nbe-update.com/verify.")
        assertEquals(listOf("instapay-eg.xyz", "nbe-update.com"), links.map { it.host })
    }

    @Test fun ignoresNumbersAndEmails() {
        val links = LinkExtractor.extract("المبلغ 1.500 جنيه، ابعت على test@mail.com")
        assertTrue(links.isEmpty(), "got $links")
    }

    @Test fun detectsIp() = assertTrue(LinkExtractor.isIpAddress("192.168.1.10"))
}

class RulesEngineTest {
    private val engine = RulesEngine()
    private fun level(text: String) = engine.scan(ScanInput(text)).level

    @Test fun otpTheftIsScam() = assertEquals(
        VerdictLevel.LIKELY_SCAM,
        level("معاك خدمة عملاء انستاباي، ابعتلي الكود اللي وصلك عشان نفعل حسابك"),
    )

    @Test fun realBankOtpNoticeIsNotScam() = assertEquals(
        VerdictLevel.LOOKS_OK,
        level("كود التحقق الخاص بك هو 482913. لا تشارك هذا الكود مع أي شخص. البنك الأهلي المصري"),
    )

    @Test fun englishOtpNoticeWithNeverIsNotScam() = assertEquals(
        VerdictLevel.LOOKS_OK,
        level("Your verification code is 731204. Never share this code with anyone."),
    )

    @Test fun lookalikeInstapayLinkIsScam() = assertEquals(
        VerdictLevel.LIKELY_SCAM,
        level("عزيزي العميل تم تعليق حسابك على انستاباي، حدث بياناتك من هنا instapay-eg.top/verify"),
    )

    @Test fun fakeDeliveryFeeIsAtLeastSuspicious() {
        val l = level("شحنتك متعطلة في المخزن، ادفع رسوم التوصيل 25 جنيه على bit.ly/3xYz النهارده بس")
        assertTrue(l == VerdictLevel.LIKELY_SCAM || l == VerdictLevel.SUSPICIOUS, "was $l")
    }

    @Test fun prizeWithTransferIsFlagged() {
        val l = level("مبروك! كسبت جايزة 50 الف جنيه من فودافون كاش، حول على 0100xxxxxxx رسوم الاستلام")
        assertTrue(l != VerdictLevel.LOOKS_OK, "was $l")
    }

    @Test fun wrongTransferScamIsCaught() = assertEquals(
        VerdictLevel.LIKELY_SCAM,
        level("مساء الخير انا حولتلك الف جنيه بالغلط يا فندم من فضلك حولى المبلغ وهبعت لحضرتك رقم الحساب"),
    )

    @Test fun presentTenseOtpRequestIsScam() = assertEquals(
        VerdictLevel.LIKELY_SCAM,
        level("ممكن تبعتلي الرسالة اللي فيها الكود عشان غلطت وكتبت رقمك"),
    )

    @Test fun normalChatIsOk() =
        assertEquals(VerdictLevel.LOOKS_OK, level("هنتقابل الساعة 7 عند المحطة، متتأخرش"))

    @Test fun evidenceIsReported() {
        val v = engine.scan(ScanInput("ابعتلي الكود بسرعة"))
        assertTrue(v.signals.any { it.type == SignalType.OTP_REQUEST && it.evidence.contains("الكود") })
    }
}

class DevicePolicyTest {
    @Test fun lowRamPhoneGetsRulesOnly() =
        assertEquals(AiTier.RULES_ONLY, DevicePolicy.tierFor(DeviceSpecs(totalRamMb = 4_000, freeStorageMb = 20_000)))

    @Test fun eightGbPhoneCanRunModel() =
        assertEquals(AiTier.LOCAL_LLM_CAPABLE, DevicePolicy.tierFor(DeviceSpecs(totalRamMb = 7_800, freeStorageMb = 20_000)))

    @Test fun needsStorageForModel() =
        assertFalse(DevicePolicy.hasSpaceForModel(DeviceSpecs(totalRamMb = 8_000, freeStorageMb = 2_000)))
}
