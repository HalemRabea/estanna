package app.estanna.core.text

data class ExtractedLink(
    val raw: String,
    /** Lowercased host without "www.", e.g. "instapay-eg.xyz". */
    val host: String,
)

/**
 * Finds links in free text, including ones without "http" ("instapay-eg.com/login")
 * because scam SMS often omit the scheme so the phone doesn't auto-preview them.
 */
object LinkExtractor {

    private val withScheme = Regex("""https?://[^\s<>"'،]+""", RegexOption.IGNORE_CASE)

    // bare domain: label(.label)+.tld, optional path. TLD 2-24 letters (also punycode xn--).
    private val bareDomain = Regex(
        """(?<![@\w.-])((?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+(?:[a-z]{2,24}|xn--[a-z0-9-]{2,59}))(?::\d{2,5})?(?:/[^\s<>"'،]*)?""",
        RegexOption.IGNORE_CASE,
    )

    fun extract(text: String): List<ExtractedLink> {
        val found = LinkedHashMap<String, ExtractedLink>()
        withScheme.findAll(text).forEach { m ->
            val raw = m.value.trimEnd('.', ',', ')', '!', '?', '؟')
            hostOf(raw)?.let { found.putIfAbsent(raw, ExtractedLink(raw, it)) }
        }
        // remove scheme links before looking for bare domains so we don't double count
        val rest = withScheme.replace(text, " ")
        bareDomain.findAll(rest).forEach { m ->
            val raw = m.value.trimEnd('.', ',', ')', '!', '?', '؟')
            val host = hostOf("http://$raw") ?: return@forEach
            if (host.substringAfterLast('.').all { it.isDigit() } && !isIpAddress(host)) return@forEach // "1.5" etc.
            found.putIfAbsent(raw, ExtractedLink(raw, host))
        }
        return found.values.toList()
    }

    fun isIpAddress(host: String): Boolean =
        Regex("""^\d{1,3}(\.\d{1,3}){3}$""").matches(host)

    private fun hostOf(url: String): String? {
        val afterScheme = url.substringAfter("://", "")
        if (afterScheme.isEmpty()) return null
        val hostPort = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        val host = hostPort.substringAfterLast('@').substringBefore(':').lowercase().removePrefix("www.")
        return host.ifBlank { null }
    }
}
