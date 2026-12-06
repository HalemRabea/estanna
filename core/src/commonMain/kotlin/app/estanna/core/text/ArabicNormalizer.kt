package app.estanna.core.text

/**
 * Normalizes Arabic (incl. Egyptian) text so simple keyword matching works:
 *  - removes diacritics (tashkeel) and tatweel (ـ)
 *  - unifies alef forms (أ إ آ ٱ → ا), ى → ي, ة → ه, ؤ → و, ئ → ي
 *  - converts Arabic-Indic and Persian digits to ASCII
 *  - lowercases Latin text, collapses whitespace
 *
 * Scammers often add tatweel or diacritics to dodge filters ("الـكـود"), so this matters.
 */
object ArabicNormalizer {

    private val diacritics = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]")
    private const val TATWEEL = 'ـ'
    private val whitespace = Regex("\\s+")

    fun normalize(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input.replace(diacritics, "")) {
            when (ch) {
                TATWEEL -> Unit
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ى' -> sb.append('ي')
                'ة' -> sb.append('ه')
                'ؤ' -> sb.append('و')
                'ئ' -> sb.append('ي')
                in '٠'..'٩' -> sb.append('0' + (ch - '٠'))   // ٠-٩
                in '۰'..'۹' -> sb.append('0' + (ch - '۰'))   // ۰-۹
                else -> sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString().replace(whitespace, " ").trim()
    }
}
