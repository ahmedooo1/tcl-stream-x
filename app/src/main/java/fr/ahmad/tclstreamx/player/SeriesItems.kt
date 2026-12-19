package fr.ahmad.tclstreamx.player

import fr.ahmad.tclstreamx.data.db.ChannelDao
import fr.ahmad.tclstreamx.data.db.ChannelEntity
import fr.ahmad.tclstreamx.data.db.ContentKind
import fr.ahmad.tclstreamx.data.m3u.M3uParser
import fr.ahmad.tclstreamx.data.xtream.XtreamEpisode
import fr.ahmad.tclstreamx.data.xtream.XtreamRepository
import java.util.Locale

/** How many following episodes are queued after the one being played. */
const val MAX_UP_NEXT = 60
private const val MAX_GROUP_ENTRIES = 20_000

/** Key of an Xtream episode item: "<series channelKey>:e<episode id>". */
private val EPISODE_KEY = Regex("^(.+):e([^:]+)$")

fun xtreamEpisodeKey(series: ChannelEntity, ep: XtreamEpisode): String = "${series.channelKey}:e${ep.id}"

/** The play item of one episode of an Xtream series (same title and key wherever it is started from). */
fun xtreamEpisodeItem(xtream: XtreamRepository, series: ChannelEntity, ep: XtreamEpisode): PlayItem? {
    val ref = xtream.episodeRef(series.url, ep) ?: return null
    val code = "S%02dE%02d".format(Locale.ROOT, ep.season, ep.number)
    val title = listOf(series.name, code, ep.title.takeIf { it.isNotBlank() && !it.contains(series.name, true) })
        .filterNotNull().joinToString(" · ")
    return PlayItem(key = xtreamEpisodeKey(series, ep), title = title, urls = listOf(ref), isLive = false, poster = ep.image ?: series.logo)
}

/**
 * The episodes that follow an item, for an item started without its queue: from "Continue watching", which only
 * remembers the title, key and address. Works for Xtream episodes (found again through the series and its
 * episode list) and for playlist episodes (next entries of the same show in their group). Empty for anything
 * else, such as a movie.
 */
suspend fun followingEpisodes(item: PlayItem, dao: ChannelDao, xtream: XtreamRepository): List<PlayItem> {
    EPISODE_KEY.matchEntire(item.key)?.let { m ->
        val series = dao.byKey(m.groupValues[1])
        if (series != null && XtreamRepository.isSeries(series.url)) {
            val all = xtream.seriesInfo(series.url).episodes
            val index = all.indexOfFirst { it.id == m.groupValues[2] }
            if (index >= 0) return all.drop(index + 1).take(MAX_UP_NEXT).mapNotNull { xtreamEpisodeItem(xtream, series, it) }
        }
    }
    val ch = item.channel ?: dao.byKey(item.key) ?: return emptyList()
    if (ch.kind != ContentKind.SERIES || ch.groupTitle.isBlank()) return emptyList()
    val show = M3uParser.normalize(M3uParser.seriesShow(ch.name))
    val group = dao.allInGroup(ContentKind.SERIES, ch.groupTitle, MAX_GROUP_ENTRIES)
    val index = group.indexOfFirst { it.channelKey == ch.channelKey }
    if (index < 0) return emptyList()
    val lineup = Lineup(0, ch.groupTitle, false, ContentKind.SERIES)
    return group.drop(index + 1)
        .filter { M3uParser.normalize(M3uParser.seriesShow(it.name)) == show }
        .take(MAX_UP_NEXT)
        .map { PlayItem.fromChannel(it, lineup) }
}
