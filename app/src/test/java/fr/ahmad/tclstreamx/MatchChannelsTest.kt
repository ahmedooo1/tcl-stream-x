package fr.ahmad.tclstreamx

import fr.ahmad.tclstreamx.data.db.ChannelEntity
import fr.ahmad.tclstreamx.data.sports.MatchChannels
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchChannelsTest {
    private fun ch(name: String, group: String = "", language: String? = null) = ChannelEntity(
        playlistId = 1, generation = 1, position = 1, name = name, nameNorm = name.lowercase(),
        url = "http://x/$name", groupTitle = group, language = language, channelKey = name,
    )

    @Test fun arabicFeedsAreKept() {
        assertTrue(MatchChannels.isArabicFeed(ch("beIN SPORTS 1 HD", language = "ar")))
        assertTrue(MatchChannels.isArabicFeed(ch("AR: beIN SPORTS 2")))
        assertTrue(MatchChannels.isArabicFeed(ch("beIN SPORTS 3 HD", group = "ARABIC | SPORT")))
        assertTrue(MatchChannels.isArabicFeed(ch("beIN SPORTS 4 MENA")))
        assertTrue(MatchChannels.isArabicFeed(ch("بي ان سبورت 1")))
        assertTrue(MatchChannels.isArabicFeed(ch("beIN SPORTS 5", group = "بي ان سبورت")))
    }

    @Test fun foreignFeedsAreDropped() {
        assertFalse(MatchChannels.isArabicFeed(ch("beIN SPORTS 1 HD", language = "fr")))
        assertFalse(MatchChannels.isArabicFeed(ch("FR: beIN SPORTS 1")))
        assertFalse(MatchChannels.isArabicFeed(ch("beIN Sports USA")))
        assertFalse(MatchChannels.isArabicFeed(ch("beIN SPORTS 1 TR", group = "AR | SPORT")))
        assertFalse(MatchChannels.isArabicFeed(ch("beIN SPORTS 2", group = "SPORT")))
    }

    @Test fun guideEntriesNamingATeamMatch() {
        assertTrue(MatchChannels.mentionsMatch("LaLiga: Real Madrid vs Barcelona", "Real Madrid", "Barcelona"))
        assertTrue(MatchChannels.mentionsMatch("Premier League - Liverpool v Arsenal (Live)", "Liverpool", "Arsenal"))
        assertTrue(MatchChannels.mentionsMatch("Live: Manchester City - Chelsea", "Manchester City", "Chelsea"))
        assertFalse(MatchChannels.mentionsMatch("Serie A: Napoli v Roma", "Real Madrid", "Barcelona"))
        // "Real" alone is not enough: Real Sociedad is not Real Madrid.
        assertFalse(MatchChannels.mentionsMatch("Real Sociedad vs Valencia", "Real Madrid", "Getafe"))
    }
}
