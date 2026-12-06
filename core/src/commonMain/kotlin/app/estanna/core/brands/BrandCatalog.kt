package app.estanna.core.brands

/**
 * A brand scammers like to impersonate (banks, wallets, InstaPay, delivery...).
 *
 * @param mentions  words that mean the message talks about this brand (any form, normalized later)
 * @param domainTokens pieces that, if they appear in a link host, mean the link *claims* to be this brand
 * @param officialDomains the brand's real domains. A host that contains a domainToken but is NOT
 *        one of these (or a subdomain of one) is reported as a look-alike.
 */
data class Brand(
    val id: String,
    val displayNameAr: String,
    val displayNameEn: String,
    val mentions: List<String>,
    val domainTokens: List<String>,
    val officialDomains: Set<String> = emptySet(),
)

object BrandCatalog {

    /*
     * ⚠️ IMPORTANT — officialDomains are intentionally EMPTY.
     * Fill them ONLY from each organization's verified sources (their app store listing,
     * the domain printed on the card / official social pages). Until filled, ANY link that
     * contains a brand token is treated as a look-alike, which is the safe default
     * (more warnings, never a false "looks fine").
     * Track this in GitHub issue: "Verify official domains for BrandCatalog".
     */
    val egypt: List<Brand> = listOf(
        Brand(
            id = "instapay", displayNameAr = "إنستاباي", displayNameEn = "InstaPay",
            mentions = listOf("انستاباي", "انستا باي", "انستباي", "instapay", "insta pay"),
            domainTokens = listOf("instapay", "insta-pay", "instapy", "lnstapay"),
        ),
        Brand(
            id = "nbe", displayNameAr = "البنك الأهلي المصري", displayNameEn = "National Bank of Egypt",
            mentions = listOf("البنك الاهلي", "الاهلي المصري", "nbe", "national bank of egypt"),
            domainTokens = listOf("nbe", "alahly", "ahly-bank", "nationalbank"),
        ),
        Brand(
            id = "banquemisr", displayNameAr = "بنك مصر", displayNameEn = "Banque Misr",
            mentions = listOf("بنك مصر", "banque misr", "banquemisr"),
            domainTokens = listOf("banquemisr", "banque-misr", "bmisr", "bankmisr"),
        ),
        Brand(
            id = "cib", displayNameAr = "البنك التجاري الدولي", displayNameEn = "CIB",
            mentions = listOf("cib", "التجاري الدولي"),
            domainTokens = listOf("cib", "cibeg"),
        ),
        Brand(
            id = "vodafonecash", displayNameAr = "فودافون كاش", displayNameEn = "Vodafone Cash",
            mentions = listOf("فودافون كاش", "فودافون", "vodafone cash", "vodafone"),
            domainTokens = listOf("vodafone", "vodafon", "vfcash", "vf-cash"),
        ),
        Brand(
            id = "fawry", displayNameAr = "فوري", displayNameEn = "Fawry",
            mentions = listOf("فوري باي", "fawry"),   // "فوري" alone also means "immediately"
            domainTokens = listOf("fawry", "fawri"),
        ),
        Brand(
            id = "egyptpost", displayNameAr = "البريد المصري", displayNameEn = "Egypt Post",
            mentions = listOf("البريد المصري", "egypt post"),
            domainTokens = listOf("egyptpost", "egypt-post", "epost"),
        ),
    )
}
