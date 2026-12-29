package com.example.veil.data.scan

/**
 * Turns No-Intro / Redump / scene style file names into display titles.
 * "Legend of Zelda, The - A Link to the Past (USA) [!].sfc" → "The Legend of Zelda - A Link to the Past"
 */
object TitleCleaner {
    private val tags = Regex("""\s*[(\[{][^)\]}]*[)\]}]""")
    private val underscores = Regex("[_.]+(?=\\S)")
    private val whitespace = Regex("\\s+")
    private val trailingArticle = Regex("""^(.*),\s*(The|A|An|Le|La|Les|Der|Die|Das|El|Los)(\s*[-:].*)?$""", RegexOption.IGNORE_CASE)
    private val leadingArticle = Regex("""^(the|a|an)\s+""", RegexOption.IGNORE_CASE)

    fun stem(fileName: String): String {
        val dot = fileName.lastIndexOf('.')
        return if (dot > 0) fileName.substring(0, dot) else fileName
    }

    fun extension(fileName: String): String {
        val dot = fileName.lastIndexOf('.')
        return if (dot in 1 until fileName.lastIndex) fileName.substring(dot + 1).lowercase() else ""
    }

    fun clean(fileName: String): String {
        var t = stem(fileName)
        t = tags.replace(t, "")
        // Only treat underscores/dots as spaces if the name has no regular spaces.
        if (!t.contains(' ')) t = underscores.replace(t, " ")
        t = whitespace.replace(t, " ").trim()
        trailingArticle.matchEntire(t)?.let { m ->
            t = "${m.groupValues[2]} ${m.groupValues[1]}${m.groupValues[3]}"
        }
        return t.ifBlank { stem(fileName) }
    }

    /**
     * File names that say nothing about the game. Dumps for disc-based systems are often stored one game per
     * folder with a fixed file name ("Angry Birds Trilogy/DVD.iso", "Halo 3/default.xex", "Game/disc.iso"),
     * so for these the folder name is the real title.
     */
    private val genericStem = Regex(
        """(dvd|disc|disk|cd|game|default|image|rom|iso|eboot|main|boot|content|data)\s*\d*""",
        RegexOption.IGNORE_CASE,
    )

    fun isGenericName(fileName: String): Boolean = genericStem.matches(stem(fileName).trim())

    /**
     * The name a game should be known by: its file name, or — when the file name is generic and the file sits
     * in its own folder — that folder's name.
     */
    fun gameName(fileName: String, parentFolder: String?): String =
        if (parentFolder != null && isGenericName(fileName)) parentFolder else fileName

    /** Sort key: case-insensitive, ignores leading articles. */
    fun sortKey(title: String): String = leadingArticle.replace(title.lowercase(), "").trim()

    /** Region hint from file name tags, for scraper media preference. */
    fun region(fileName: String): String? {
        val lower = fileName.lowercase()
        return when {
            "(usa" in lower || "(us)" in lower || "(u)" in lower -> "us"
            "(europe" in lower || "(eu" in lower || "(e)" in lower -> "eu"
            "(japan" in lower || "(j)" in lower -> "jp"
            "(world" in lower -> "wor"
            else -> null
        }
    }
}
