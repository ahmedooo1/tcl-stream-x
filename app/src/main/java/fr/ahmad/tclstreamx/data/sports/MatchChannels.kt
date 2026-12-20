package fr.ahmad.tclstreamx.data.sports

import fr.ahmad.tclstreamx.data.db.ChannelEntity
import fr.ahmad.tclstreamx.data.m3u.M3uParser

/**
 * Which of the user's channels carry a given match: Arabic feeds of the broadcaster only, and the one
 * the TV guide shows the match on first.
 */
object MatchChannels {
    private val ARABIC_SCRIPT = Regex("[\\u0600-\\u06FF]")
    private val TOKEN_SPLIT = Regex("[^\\p{L}\\p{N}]+")
    private val ARABIC_MARKERS = setOf("ar", "ara", "arab", "arabic", "arabe", "mena", "عربي", "عربية")

    /** Country or language tags that mark another feed of the same broadcaster (beIN France, USA, Türkiye...). */
    private val FOREIGN_MARKERS = setOf(
        "fr", "france", "en", "eng", "uk", "usa", "us", "tr", "turk", "turkiye", "turkey", "es", "esp", "espana",
        "de", "it", "ita", "au", "aus", "ca", "id", "my", "th", "hk", "nz", "asia", "pt", "br", "pl", "nl",
    )

    /** Club words too common to identify a team on their own. */
    private val GENERIC = setOf(
        "real", "united", "city", "club", "sporting", "athletic", "athletico", "atletico", "football", "calcio",
        "olympique", "olympic", "deportivo", "union", "borussia", "inter", "racing", "stade", "town", "rovers",
    )

    private fun tokens(s: String): List<String> = M3uParser.normalize(s).split(TOKEN_SPLIT).filter { it.isNotBlank() }

    /**
     * An Arabic feed: tagged Arabic, or untagged with Arabic letters or an Arabic tag (AR, MENA...) in its name
     * or category. A channel tagged with another language, or named after another country's feed, is not.
     */
    fun isArabicFeed(ch: ChannelEntity): Boolean {
        val nameTokens = tokens(ch.name)
        if (nameTokens.any { it in FOREIGN_MARKERS }) return false
        val language = ch.language?.lowercase()
        if (language != null && language != "ar") return false
        if (language == "ar") return true
        val text = ch.name + " " + ch.groupTitle
        if (ARABIC_SCRIPT.containsMatchIn(text)) return true
        return (nameTokens + tokens(ch.groupTitle)).any { it in ARABIC_MARKERS }
    }

    private fun teamMentioned(text: String, team: String): Boolean {
        val full = M3uParser.normalize(team)
        if (full.length >= 4 && text.contains(full)) return true
        return tokens(team).any { it.length >= 5 && it !in GENERIC && text.contains(it) }
    }

    /** A guide entry naming one of the two teams (titles are often "League: Home vs Away" or one club only). */
    fun mentionsMatch(programmeText: String, home: String, away: String): Boolean {
        val text = M3uParser.normalize(programmeText)
        return teamMentioned(text, home) || teamMentioned(text, away)
    }
}
