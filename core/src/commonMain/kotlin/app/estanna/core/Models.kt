package app.estanna.core

/** What the user shared or pasted. */
data class ScanInput(
    val text: String,
    val source: Source = Source.PASTE,
    /** Sender name/number if known (SMS). Optional. */
    val sender: String? = null,
)

enum class Source { PASTE, SHARE_TEXT, SHARE_IMAGE, SMS }

/** One red flag found in the message, with the exact text that triggered it. */
data class Signal(
    val type: SignalType,
    /** 0.0..1.0 — how strongly this flag alone suggests a scam. */
    val weight: Double,
    /** The piece of the original message that triggered it (shown to the user). */
    val evidence: String,
)

enum class SignalType {
    OTP_REQUEST,             // asks you to send/share a verification code
    SECRET_REQUEST,          // asks for PIN, password, CVV, card number
    URGENCY,                 // "within 1 hour", "your account will be closed"
    ACCOUNT_THREAT,          // suspension / blocking / legal threats
    PRIZE_OR_GIFT,           // you won, free gift, lottery
    MONEY_TRANSFER_REQUEST,  // transfer to a wallet / number
    WRONG_TRANSFER_CLAIM,    // "I sent you money by mistake, send it back"
    BRAND_MENTION,           // mentions a bank / InstaPay / wallet (context, low weight)
    LOOKALIKE_DOMAIN,        // link pretends to be a known brand
    SHORTENED_LINK,          // bit.ly etc. hides the destination
    RISKY_LINK,              // raw IP, punycode, risky TLD
    MOVE_TO_CHAT_APP,        // "contact us on WhatsApp / Telegram"
}

enum class VerdictLevel { LIKELY_SCAM, SUSPICIOUS, LOOKS_OK }

data class Verdict(
    val level: VerdictLevel,
    /** Combined 0.0..1.0 risk score. */
    val score: Double,
    val signals: List<Signal>,
)
