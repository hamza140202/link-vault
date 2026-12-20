package com.momostack.app.feature.screenshotvault

/** URLs parsed from OCR text for the screenshot detail "Extracted URLs" section. */
object ExtractedUrls {
    private val tlds = setOf("com","net","org","io","in","co","app","dev","me","info","xyz","site","online","store","ai","gg","ly","gl","to","tv","cc","us","uk","edu","gov")
    private val regex = Regex("""(?i)\b(?:https?://|www\.)[^\s<>"')\]]+|(?<![\w@.-])[a-z0-9-]+(?:\.[a-z0-9-]+)*\.[a-z]{2,}(?:/[^\s<>"')\]]*)?""")

    fun extract(text: String): List<String> {
        val seen = LinkedHashSet<String>()
        for (m in regex.findAll(text)) {
            var raw = m.value.trimEnd('.', ',', ';', ':', '!', '?')
            while (raw.endsWith(")") && raw.count { it == '(' } < raw.count { it == ')' }) raw = raw.dropLast(1)
            while (raw.endsWith("]") && raw.count { it == '[' } < raw.count { it == ']' }) raw = raw.dropLast(1)
            raw = raw.trimEnd('.', ',', ';', ':', '!', '?')
            if (raw.isEmpty()) continue
            val lower = raw.lowercase()
            val normalized = when {
                lower.startsWith("http://") || lower.startsWith("https://") -> raw
                lower.startsWith("www.") -> "https://$raw"
                else -> {
                    val host = raw.substringBefore('/').substringBefore('?').substringBefore('#')
                    val tld = host.substringAfterLast('.').lowercase()
                    if (tld !in tlds) continue
                    "https://$raw"
                }
            }
            if (seen.none { it.equals(normalized, ignoreCase = true) }) seen.add(normalized)
            if (seen.size >= 50) break
        }
        return seen.toList()
    }
}
