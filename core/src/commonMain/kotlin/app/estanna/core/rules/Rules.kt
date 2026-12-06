package app.estanna.core.rules

import app.estanna.core.Signal
import app.estanna.core.SignalType
import app.estanna.core.brands.Brand
import app.estanna.core.text.ArabicNormalizer
import app.estanna.core.text.ExtractedLink
import app.estanna.core.text.LinkExtractor

/** Everything a rule may look at, computed once per message. */
class ScanContext(rawText: String) {
    val raw: String = rawText
    val normalized: String = ArabicNormalizer.normalize(rawText)
    /** Word tokens of the normalized text (letters and digits only). */
    val tokens: List<String> = normalized.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
    /** " tok1 tok2 ... " — lets us match whole-word phrases with a simple contains(). */
    val tokenLine: String = tokens.joinToString(" ", prefix = " ", postfix = " ")
    val links: List<ExtractedLink> = LinkExtractor.extract(rawText)
}

fun interface Rule {
    fun evaluate(ctx: ScanContext): List<Signal>
}

/** Matches whole-word phrases (after normalization). */
class PhraseRule(
    private val type: SignalType,
    private val weight: Double,
    phrases: List<String>,
) : Rule {
    private val normalizedPhrases = phrases.map { phrase ->
        " " + ArabicNormalizer.normalize(phrase).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
            .joinToString(" ") + " "
    }

    override fun evaluate(ctx: ScanContext): List<Signal> {
        val hit = normalizedPhrases.firstOrNull { ctx.tokenLine.contains(it) } ?: return emptyList()
        return listOf(Signal(type, weight, hit.trim()))
    }
}

/**
 * "Send me the code" style requests: a share-verb near a secret-noun, NOT negated.
 *
 * Legit banks say "لا تشارك الكود مع أي شخص" (don't share the code) — the negation check
 * is what keeps those real OTP messages from being flagged.
 */
class RequestRule(
    private val type: SignalType,
    private val weight: Double,
    verbStems: List<String>,
    nounParts: List<String>,
    private val window: Int = 6,
) : Rule {
    private val verbs = verbStems.map(ArabicNormalizer::normalize)
    private val nouns = nounParts.map(ArabicNormalizer::normalize)
    private val singleWordNouns = nouns.filter { ' ' !in it }
    /** e.g. "كلمه السر" — matched as a whole phrase inside the window. */
    private val multiWordNouns = nouns.filter { ' ' in it }.map { " $it " }
    private val negations = setOf(
        "لا", "لاتشارك", "متشاركش", "ماتشاركش", "متبعتش", "ماتبعتش", "متديش", "ماتديش",
        "متقولش", "ماتقولش", "عدم", "ابدا", "never", "not", "dont", "don", "doesn",
    ).map(ArabicNormalizer::normalize).toSet()

    override fun evaluate(ctx: ScanContext): List<Signal> {
        val t = ctx.tokens
        for (i in t.indices) {
            if (verbs.none { t[i].startsWith(it) }) continue
            val negated = (maxOf(0, i - 3) until i).any { t[it] in negations }
            if (negated) continue
            val from = maxOf(0, i - window)
            val to = minOf(t.lastIndex, i + window)
            for (j in from..to) {
                if (j != i && singleWordNouns.any { t[j].contains(it) }) {
                    val evidence = t.subList(minOf(i, j), maxOf(i, j) + 1).joinToString(" ")
                    return listOf(Signal(type, weight, evidence))
                }
            }
            val windowLine = t.subList(from, to + 1).joinToString(" ", prefix = " ", postfix = " ")
            multiWordNouns.firstOrNull { windowLine.contains(it) }?.let { noun ->
                return listOf(Signal(type, weight, "${t[i]} … ${noun.trim()}"))
            }
        }
        return emptyList()
    }
}

/** Link-based checks: look-alike brand domains, shorteners, raw IPs, punycode, risky TLDs. */
class LinkRule(private val brands: List<Brand>) : Rule {

    private val shorteners = setOf(
        "bit.ly", "tinyurl.com", "t.co", "goo.gl", "cutt.ly", "is.gd", "rb.gy", "shorturl.at",
        "tiny.cc", "ow.ly", "s.id", "t.ly", "rebrand.ly", "v.gd", "shorturl.asia",
    )
    private val riskyTlds = setOf(
        "xyz", "top", "click", "live", "buzz", "icu", "cfd", "sbs", "rest", "lol", "monster", "quest", "cyou",
    )

    override fun evaluate(ctx: ScanContext): List<Signal> {
        val out = mutableListOf<Signal>()
        for (link in ctx.links) {
            val host = link.host
            val lookalike = brands.firstOrNull { brand ->
                brand.domainTokens.any { tokenInHost(host, it) } &&
                    brand.officialDomains.none { host == it || host.endsWith(".$it") }
            }
            when {
                lookalike != null -> out += Signal(SignalType.LOOKALIKE_DOMAIN, 0.85, link.raw)
                host in shorteners -> out += Signal(SignalType.SHORTENED_LINK, 0.45, link.raw)
                LinkExtractor.isIpAddress(host) -> out += Signal(SignalType.RISKY_LINK, 0.6, link.raw)
                host.split('.').any { it.startsWith("xn--") } -> out += Signal(SignalType.RISKY_LINK, 0.6, link.raw)
                host.substringAfterLast('.') in riskyTlds -> out += Signal(SignalType.RISKY_LINK, 0.35, link.raw)
            }
            if (host == "wa.me" || host == "t.me") out += Signal(SignalType.MOVE_TO_CHAT_APP, 0.3, link.raw)
        }
        return out
    }

    /** "cib" must match "cib-eg.top" or "my.cib.xyz", but not "cibus.com". */
    private fun tokenInHost(host: String, token: String): Boolean {
        if (token.length >= 6) return host.contains(token)
        return host.split('.', '-').any { it == token }
    }
}

/** Context only: the message talks about a bank/wallet. Low weight; boosts other flags. */
class BrandMentionRule(private val brands: List<Brand>) : Rule {
    private val phrase = brands.associateWith { b ->
        PhraseRule(SignalType.BRAND_MENTION, 0.1, b.mentions)
    }
    override fun evaluate(ctx: ScanContext): List<Signal> =
        phrase.values.flatMap { it.evaluate(ctx) }.take(1)
}
