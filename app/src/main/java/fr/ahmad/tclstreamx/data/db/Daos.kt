package fr.ahmad.tclstreamx.data.db

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import fr.ahmad.tclstreamx.data.m3u.M3uParser

private const val ACTIVE = "INNER JOIN playlists p ON p.id = c.playlistId AND p.activeGeneration = c.generation"

/** Channels of categories locked by the parental code are left out while the app is locked. */
private const val UNLOCKED = "NOT EXISTS (SELECT 1 FROM locked_groups l WHERE (l.groupTitle = c.groupTitle OR l.groupTitle = '$CHANNEL_LOCK_PREFIX' || c.channelKey) AND l.hidden = 1)"

/**
 * Lineup filter shared by every channel query:
 * kind selects the section (live, movies, series); playlistId = 0 means every playlist, group = null means every group, fav = 1 keeps favorites only,
 * region = null means every country and language, otherwise an upper case country code or a lower case language code.
 */
private const val LINEUP = """
    c.kind = :kind
    AND (:playlistId = 0 OR c.playlistId = :playlistId)
    AND (:grp IS NULL OR c.groupTitle = :grp)
    AND (:fav = 0 OR c.channelKey IN (SELECT channelKey FROM favorites))
    AND (:region IS NULL OR c.country = :region OR c.language = :region)
    AND $UNLOCKED
"""

/**
 * The same filter for one named group. A separate query because SQLite plans a statement once: with
 * "(:grp IS NULL OR c.groupTitle = :grp)" it cannot use the (kind, groupTitle, position) index, so opening a
 * category scanned and sorted every entry of the section (all the series of an account) for each page.
 * "c.groupTitle = :grp" reads only that group's rows from the index.
 */
private const val LINEUP_IN_GROUP = """
    c.kind = :kind
    AND c.groupTitle = :grp
    AND (:playlistId = 0 OR c.playlistId = :playlistId)
    AND (:fav = 0 OR c.channelKey IN (SELECT channelKey FROM favorites))
    AND (:region IS NULL OR c.country = :region OR c.language = :region)
    AND $UNLOCKED
"""

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY kind = 'BUILTIN' DESC, id")
    fun observeAll(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists ORDER BY id")
    suspend fun all(): List<PlaylistEntity>

    @Query("SELECT * FROM playlists WHERE id = :id")
    suspend fun byId(id: Long): PlaylistEntity?

    @Query("SELECT * FROM playlists WHERE kind = 'BUILTIN' LIMIT 1")
    suspend fun builtin(): PlaylistEntity?

    @Insert
    suspend fun insert(p: PlaylistEntity): Long

    @Upsert
    suspend fun upsert(p: PlaylistEntity)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface ChannelDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(channels: List<ChannelEntity>)

    /** Blocking variant used by the streaming importer, which already runs on an IO thread. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertAllBlocking(channels: List<ChannelEntity>)

    @Query("DELETE FROM channels WHERE playlistId = :playlistId AND generation != :keepGeneration")
    suspend fun deleteOtherGenerations(playlistId: Long, keepGeneration: Int): Int

    @Query("DELETE FROM channels WHERE playlistId = :playlistId")
    suspend fun deleteForPlaylist(playlistId: Long)

    @Query("SELECT c.* FROM channels c $ACTIVE WHERE $LINEUP ORDER BY c.playlistId, c.position")
    fun pagingAny(playlistId: Long, grp: String?, fav: Int, kind: Int, region: String?): PagingSource<Int, ChannelEntity>

    @Query("SELECT c.* FROM channels c $ACTIVE WHERE $LINEUP_IN_GROUP ORDER BY c.playlistId, c.position")
    fun pagingInGroup(playlistId: Long, grp: String, fav: Int, kind: Int, region: String?): PagingSource<Int, ChannelEntity>

    @Query("SELECT c.* FROM channels c $ACTIVE WHERE $LINEUP ORDER BY c.playlistId, c.position LIMIT :limit")
    suspend fun firstOfLineupAny(playlistId: Long, grp: String?, fav: Int, kind: Int, region: String?, limit: Int): List<ChannelEntity>

    @Query("SELECT c.* FROM channels c $ACTIVE WHERE $LINEUP_IN_GROUP ORDER BY c.playlistId, c.position LIMIT :limit")
    suspend fun firstOfLineupInGroup(playlistId: Long, grp: String, fav: Int, kind: Int, region: String?, limit: Int): List<ChannelEntity>

    @Query(
        """SELECT c.groupTitle AS groupTitle, COUNT(*) AS count FROM channels c $ACTIVE
           WHERE c.kind = :kind AND (:playlistId = 0 OR c.playlistId = :playlistId)
           AND (:region IS NULL OR c.country = :region OR c.language = :region) AND $UNLOCKED
           GROUP BY c.groupTitle ORDER BY MIN(c.playlistId), MIN(c.position)"""
    )
    fun observeGroups(playlistId: Long, kind: Int, region: String?): Flow<List<GroupCount>>

    @Query(
        """SELECT COUNT(*) FROM channels c $ACTIVE WHERE c.kind = :kind AND (:playlistId = 0 OR c.playlistId = :playlistId)
           AND (:region IS NULL OR c.country = :region OR c.language = :region) AND $UNLOCKED"""
    )
    fun observeCount(playlistId: Long, kind: Int, region: String?): Flow<Int>

    /** Countries and languages present in a section, most represented first. */
    @Query(
        """SELECT code, SUM(n) AS count FROM (
             SELECT c.country AS code, COUNT(*) AS n FROM channels c $ACTIVE
             WHERE (:kind < 0 OR c.kind = :kind) AND (:playlistId = 0 OR c.playlistId = :playlistId) AND c.country IS NOT NULL AND c.country != ''
             GROUP BY c.country
             UNION ALL
             SELECT c.language AS code, COUNT(*) AS n FROM channels c $ACTIVE
             WHERE (:kind < 0 OR c.kind = :kind) AND (:playlistId = 0 OR c.playlistId = :playlistId) AND c.language IS NOT NULL AND c.language != ''
             GROUP BY c.language
           ) GROUP BY code ORDER BY count DESC LIMIT 80"""
    )
    fun observeRegions(playlistId: Long, kind: Int): Flow<List<RegionCount>>

    /** Entries of a group that are not Xtream series containers (M3U episodes), to pick the series layout. */
    @Query("SELECT COUNT(*) FROM channels c $ACTIVE WHERE c.kind = :kind AND c.groupTitle = :grp AND c.url NOT LIKE 'xtream://%/series/%'")
    suspend fun countPlainEntries(kind: Int, grp: String): Int

    /** Every entry of one series group, for grouping episodes by show in memory. */
    @Query("SELECT c.* FROM channels c $ACTIVE WHERE c.kind = :kind AND c.groupTitle = :grp AND $UNLOCKED ORDER BY c.position LIMIT :limit")
    suspend fun allInGroup(kind: Int, grp: String, limit: Int): List<ChannelEntity>

    @Query("SELECT c.* FROM channels c $ACTIVE WHERE c.id = :id")
    suspend fun byId(id: Long): ChannelEntity?

    @Query("SELECT c.* FROM channels c $ACTIVE WHERE c.channelKey = :key LIMIT 1")
    suspend fun byKey(key: String): ChannelEntity?

    /** Next channel of the lineup (wraps around in the caller when null). */
    @Query(
        """SELECT c.* FROM channels c $ACTIVE WHERE $LINEUP
           AND (c.playlistId > :fromPlaylist OR (c.playlistId = :fromPlaylist AND c.position > :fromPosition))
           ORDER BY c.playlistId, c.position LIMIT 1"""
    )
    suspend fun nextAny(playlistId: Long, grp: String?, fav: Int, kind: Int, region: String?, fromPlaylist: Long, fromPosition: Int): ChannelEntity?

    @Query(
        """SELECT c.* FROM channels c $ACTIVE WHERE $LINEUP_IN_GROUP
           AND (c.playlistId > :fromPlaylist OR (c.playlistId = :fromPlaylist AND c.position > :fromPosition))
           ORDER BY c.playlistId, c.position LIMIT 1"""
    )
    suspend fun nextInGroup(playlistId: Long, grp: String, fav: Int, kind: Int, region: String?, fromPlaylist: Long, fromPosition: Int): ChannelEntity?

    @Query(
        """SELECT c.* FROM channels c $ACTIVE WHERE $LINEUP
           AND (c.playlistId < :fromPlaylist OR (c.playlistId = :fromPlaylist AND c.position < :fromPosition))
           ORDER BY c.playlistId DESC, c.position DESC LIMIT 1"""
    )
    suspend fun previousAny(playlistId: Long, grp: String?, fav: Int, kind: Int, region: String?, fromPlaylist: Long, fromPosition: Int): ChannelEntity?

    @Query(
        """SELECT c.* FROM channels c $ACTIVE WHERE $LINEUP_IN_GROUP
           AND (c.playlistId < :fromPlaylist OR (c.playlistId = :fromPlaylist AND c.position < :fromPosition))
           ORDER BY c.playlistId DESC, c.position DESC LIMIT 1"""
    )
    suspend fun previousInGroup(playlistId: Long, grp: String, fav: Int, kind: Int, region: String?, fromPlaylist: Long, fromPosition: Int): ChannelEntity?

    @Query(
        """SELECT c.* FROM channels c $ACTIVE WHERE $LINEUP
           ORDER BY c.playlistId DESC, c.position DESC LIMIT 1"""
    )
    suspend fun lastOfLineupAny(playlistId: Long, grp: String?, fav: Int, kind: Int, region: String?): ChannelEntity?

    @Query(
        """SELECT c.* FROM channels c $ACTIVE WHERE $LINEUP_IN_GROUP
           ORDER BY c.playlistId DESC, c.position DESC LIMIT 1"""
    )
    suspend fun lastOfLineupInGroup(playlistId: Long, grp: String, fav: Int, kind: Int, region: String?): ChannelEntity?

    @Query("SELECT c.* FROM channels c $ACTIVE WHERE c.playlistId = :playlistId AND c.position = :number LIMIT 1")
    suspend fun byNumber(playlistId: Long, number: Int): ChannelEntity?

    @Query(
        """SELECT c.* FROM channels c $ACTIVE WHERE c.nameNorm LIKE '%' || :query || '%' AND $UNLOCKED
           ORDER BY (c.nameNorm LIKE :query || '%') DESC, length(c.nameNorm), c.position LIMIT :limit"""
    )
    suspend fun search(query: String, limit: Int): List<ChannelEntity>

    /**
     * Search with filters: kind < 0 for every section, playlistId = 0 for every source, region = null for every
     * country and language, online = 1 for channels that answered at their last check.
     */
    @Query(
        """SELECT c.* FROM channels c $ACTIVE WHERE c.nameNorm LIKE '%' || :query || '%'
           AND (:kind < 0 OR c.kind = :kind)
           AND (:playlistId = 0 OR c.playlistId = :playlistId)
           AND (:region IS NULL OR c.country = :region OR c.language = :region)
           AND (:online = 0 OR c.status = 1) AND $UNLOCKED
           ORDER BY (c.nameNorm LIKE :query || '%') DESC, length(c.nameNorm), c.position LIMIT :limit"""
    )
    suspend fun searchFiltered(query: String, kind: Int, playlistId: Long, region: String?, online: Int, limit: Int): List<ChannelEntity>

    /** Categories whose name contains the text, in every section, largest first. */
    @Query(
        """SELECT c.kind AS kind, c.groupTitle AS groupTitle, COUNT(*) AS count FROM channels c $ACTIVE
           WHERE c.groupTitle != '' AND c.groupTitle LIKE '%' || :query || '%' AND $UNLOCKED
           GROUP BY c.kind, c.groupTitle ORDER BY count DESC LIMIT :limit"""
    )
    suspend fun searchGroups(query: String, limit: Int): List<GroupHit>

    /** Live sports channels of the user's own sources (category or name mentions sport). */
    @Query(
        """SELECT c.* FROM channels c $ACTIVE WHERE p.kind != 'BUILTIN' AND c.kind = 0 AND $UNLOCKED AND (
             c.groupTitle LIKE '%sport%' OR c.name LIKE '%sport%' OR c.groupTitle LIKE '%bein%' OR c.name LIKE '%bein%'
             OR c.groupTitle LIKE '%رياض%' OR c.name LIKE '%رياض%' OR c.groupTitle LIKE '%foot%')
           ORDER BY c.playlistId, c.position LIMIT :limit"""
    )
    fun observeOwnSports(limit: Int): Flow<List<ChannelEntity>>

    /** Unified search restricted to one section (live, movies or series). */
    @Query(
        """SELECT c.* FROM channels c $ACTIVE WHERE c.kind = :kind AND c.nameNorm LIKE '%' || :query || '%' AND $UNLOCKED
           ORDER BY (c.nameNorm LIKE :query || '%') DESC, length(c.nameNorm), c.position LIMIT :limit"""
    )
    suspend fun searchKind(query: String, kind: Int, limit: Int): List<ChannelEntity>

    @Query("SELECT c.* FROM channels c $ACTIVE WHERE c.category = :category ORDER BY c.status != 1, c.position")
    fun observeCategory(category: String): Flow<List<ChannelEntity>>

    @Query(
        """SELECT c.* FROM channels c $ACTIVE INNER JOIN history h ON h.channelKey = c.channelKey WHERE $UNLOCKED
           GROUP BY c.channelKey ORDER BY h.watchedAt DESC LIMIT :limit"""
    )
    fun observeRecent(limit: Int): Flow<List<ChannelEntity>>

    @Query(
        """SELECT c.* FROM channels c $ACTIVE INNER JOIN favorites f ON f.channelKey = c.channelKey WHERE $UNLOCKED
           GROUP BY c.channelKey ORDER BY f.addedAt DESC LIMIT :limit"""
    )
    fun observeFavorites(limit: Int): Flow<List<ChannelEntity>>

    @Query(
        """SELECT c.* FROM channels c $ACTIVE INNER JOIN favorites f ON f.channelKey = c.channelKey
           WHERE c.kind = :kind AND $UNLOCKED GROUP BY c.channelKey ORDER BY f.addedAt DESC LIMIT :limit"""
    )
    fun observeFavoritesOfKind(kind: Int, limit: Int): Flow<List<ChannelEntity>>

    /** Newest titles of the user's own sources (movies or series), for the home rows. */
    @Query(
        """SELECT c.* FROM channels c $ACTIVE WHERE c.kind = :kind AND c.addedAt > 0 AND $UNLOCKED
           ORDER BY c.addedAt DESC LIMIT :limit"""
    )
    fun observeNewest(kind: Int, limit: Int): Flow<List<ChannelEntity>>

    /** Best rated titles of the user's own sources; recent ones first among equal ratings. */
    @Query(
        """SELECT c.* FROM channels c $ACTIVE WHERE c.kind = :kind AND c.rating > 0 AND $UNLOCKED
           ORDER BY c.rating DESC, c.addedAt DESC LIMIT :limit"""
    )
    fun observeTopRated(kind: Int, limit: Int): Flow<List<ChannelEntity>>

    /**
     * A category in a chosen order: 0 = as the source lists it, 1 = by name, 2 = most recently added,
     * 3 = best rated.
     */
    @Query(
        """SELECT c.* FROM channels c $ACTIVE WHERE $LINEUP
           ORDER BY CASE WHEN :sort = 1 THEN c.nameNorm END,
                    CASE WHEN :sort = 2 THEN -c.addedAt END,
                    CASE WHEN :sort = 3 THEN -c.rating END,
                    c.playlistId, c.position"""
    )
    fun pagingSortedAny(playlistId: Long, grp: String?, fav: Int, kind: Int, region: String?, sort: Int): PagingSource<Int, ChannelEntity>

    @Query(
        """SELECT c.* FROM channels c $ACTIVE WHERE $LINEUP_IN_GROUP
           ORDER BY CASE WHEN :sort = 1 THEN c.nameNorm END,
                    CASE WHEN :sort = 2 THEN -c.addedAt END,
                    CASE WHEN :sort = 3 THEN -c.rating END,
                    c.playlistId, c.position"""
    )
    fun pagingSortedInGroup(playlistId: Long, grp: String, fav: Int, kind: Int, region: String?, sort: Int): PagingSource<Int, ChannelEntity>

    /** The search field above a list: the same lineup and order, names containing [q] (already normalized). */
    @Query(
        """SELECT c.* FROM channels c $ACTIVE WHERE $LINEUP AND c.nameNorm LIKE '%' || :q || '%'
           ORDER BY CASE WHEN :sort = 1 THEN c.nameNorm END,
                    CASE WHEN :sort = 2 THEN -c.addedAt END,
                    CASE WHEN :sort = 3 THEN -c.rating END,
                    c.playlistId, c.position"""
    )
    fun pagingMatchingAny(playlistId: Long, grp: String?, fav: Int, kind: Int, region: String?, sort: Int, q: String): PagingSource<Int, ChannelEntity>

    @Query(
        """SELECT c.* FROM channels c $ACTIVE WHERE $LINEUP_IN_GROUP AND c.nameNorm LIKE '%' || :q || '%'
           ORDER BY CASE WHEN :sort = 1 THEN c.nameNorm END,
                    CASE WHEN :sort = 2 THEN -c.addedAt END,
                    CASE WHEN :sort = 3 THEN -c.rating END,
                    c.playlistId, c.position"""
    )
    fun pagingMatchingInGroup(playlistId: Long, grp: String, fav: Int, kind: Int, region: String?, sort: Int, q: String): PagingSource<Int, ChannelEntity>

    @Query(
        """SELECT c.* FROM channels c $ACTIVE WHERE $LINEUP
           ORDER BY c.statusCheckedAt, c.position LIMIT :limit"""
    )
    suspend fun stalestAny(playlistId: Long, grp: String?, fav: Int, kind: Int, region: String?, limit: Int): List<ChannelEntity>

    @Query(
        """SELECT c.* FROM channels c $ACTIVE WHERE $LINEUP_IN_GROUP
           ORDER BY c.statusCheckedAt, c.position LIMIT :limit"""
    )
    suspend fun stalestInGroup(playlistId: Long, grp: String, fav: Int, kind: Int, region: String?, limit: Int): List<ChannelEntity>

    @Query("UPDATE channels SET status = :status, statusDetail = :detail, statusCheckedAt = :checkedAt WHERE channelKey = :key")
    suspend fun updateStatus(key: String, status: Int, detail: String?, checkedAt: Long)

    @Query("SELECT DISTINCT c.tvgId FROM channels c $ACTIVE WHERE c.tvgId IS NOT NULL AND c.tvgId != ''")
    suspend fun allTvgIds(): List<String>
}

@Dao
interface LockDao {
    @Query("SELECT * FROM locked_groups ORDER BY groupTitle")
    fun observeAll(): Flow<List<LockedGroupEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun lock(g: LockedGroupEntity)

    @Query("DELETE FROM locked_groups WHERE groupTitle = :group")
    suspend fun unlockGroup(group: String)

    /** 1 hides every locked category (locked app), 0 shows them for the session. */
    @Query("UPDATE locked_groups SET hidden = :hidden")
    suspend fun setHidden(hidden: Int)

    @Query("SELECT DISTINCT c.groupTitle FROM channels c WHERE c.groupTitle != '' AND (" +
        "lower(c.groupTitle) LIKE '%xxx%' OR lower(c.groupTitle) LIKE '%adult%' OR lower(c.groupTitle) LIKE '%18+%' " +
        "OR lower(c.groupTitle) LIKE '%+18%' OR lower(c.groupTitle) LIKE '%porn%' OR c.groupTitle LIKE '%للكبار%')")
    suspend fun adultLookingGroups(): List<String>
}

@Dao
interface FavoriteDao {
    @Query("SELECT channelKey FROM favorites")
    fun observeKeys(): Flow<List<String>>

    @Upsert
    suspend fun add(f: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE channelKey = :key")
    suspend fun remove(key: String)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE channelKey = :key)")
    suspend fun isFavorite(key: String): Boolean
}

@Dao
interface HistoryDao {
    @Upsert
    suspend fun touch(h: HistoryEntity)

    @Query("DELETE FROM history")
    suspend fun clear()

    @Query("DELETE FROM history WHERE channelKey NOT IN (SELECT channelKey FROM history ORDER BY watchedAt DESC LIMIT :keep)")
    suspend fun trim(keep: Int)
}

@Dao
interface EpgDao {
    @Insert
    suspend fun insertAll(items: List<ProgrammeEntity>)

    @Insert
    fun insertAllBlocking(items: List<ProgrammeEntity>)

    @Query("DELETE FROM programmes")
    suspend fun clear()

    @Query("DELETE FROM programmes WHERE stop < :before")
    suspend fun deleteEndedBefore(before: Long)

    @Query("SELECT * FROM programmes WHERE channelTvgId = :tvgId AND stop > :now ORDER BY start LIMIT :limit")
    suspend fun upcoming(tvgId: String, now: Long, limit: Int): List<ProgrammeEntity>

    @Query("SELECT * FROM programmes WHERE channelTvgId = :tvgId AND stop > :now ORDER BY start LIMIT :limit")
    fun observeUpcoming(tvgId: String, now: Long, limit: Int): Flow<List<ProgrammeEntity>>

    @Query("SELECT COUNT(*) FROM programmes")
    fun observeCount(): Flow<Int>

    /** Programmes overlapping a time window, for the guide grid. */
    @Query("SELECT * FROM programmes WHERE channelTvgId = :tvgId AND stop > :from AND start < :to ORDER BY start")
    suspend fun inRange(tvgId: String, from: Long, to: Long): List<ProgrammeEntity>
}

@Dao
interface VodProgressDao {
    @Upsert
    suspend fun save(p: VodProgressEntity)

    @Query("SELECT * FROM vod_progress WHERE `key` = :key")
    suspend fun get(key: String): VodProgressEntity?

    @Query("SELECT * FROM vod_progress WHERE positionMs > 0 AND positionMs < durationMs * 0.95 ORDER BY updatedAt DESC LIMIT :limit")
    fun observeContinue(limit: Int): Flow<List<VodProgressEntity>>

    @Query("DELETE FROM vod_progress WHERE `key` = :key")
    suspend fun delete(key: String)

    @Query("DELETE FROM vod_progress")
    suspend fun clear()
}

/*
 * Lineup queries by their usual names: one named group goes to the indexed "InGroup" query, every group to the
 * general one. Callers keep a single entry point (group = null means every group).
 */
fun ChannelDao.paging(playlistId: Long, grp: String?, fav: Int, kind: Int, region: String?): PagingSource<Int, ChannelEntity> =
    if (grp == null) pagingAny(playlistId, null, fav, kind, region) else pagingInGroup(playlistId, grp, fav, kind, region)

fun ChannelDao.pagingSorted(playlistId: Long, grp: String?, fav: Int, kind: Int, region: String?, sort: Int): PagingSource<Int, ChannelEntity> =
    if (grp == null) pagingSortedAny(playlistId, null, fav, kind, region, sort) else pagingSortedInGroup(playlistId, grp, fav, kind, region, sort)

/** A lineup narrowed by the search field above the list ([query] as typed; blank = the whole lineup). */
fun ChannelDao.pagingFiltered(playlistId: Long, grp: String?, fav: Int, kind: Int, region: String?, sort: Int, query: String): PagingSource<Int, ChannelEntity> {
    val q = M3uParser.normalize(query)
    return when {
        q.isEmpty() -> if (sort == 0) paging(playlistId, grp, fav, kind, region) else pagingSorted(playlistId, grp, fav, kind, region, sort)
        grp == null -> pagingMatchingAny(playlistId, null, fav, kind, region, sort, q)
        else -> pagingMatchingInGroup(playlistId, grp, fav, kind, region, sort, q)
    }
}

suspend fun ChannelDao.firstOfLineup(playlistId: Long, grp: String?, fav: Int, kind: Int, region: String?, limit: Int): List<ChannelEntity> =
    if (grp == null) firstOfLineupAny(playlistId, null, fav, kind, region, limit) else firstOfLineupInGroup(playlistId, grp, fav, kind, region, limit)

suspend fun ChannelDao.next(playlistId: Long, grp: String?, fav: Int, kind: Int, region: String?, fromPlaylist: Long, fromPosition: Int): ChannelEntity? =
    if (grp == null) nextAny(playlistId, null, fav, kind, region, fromPlaylist, fromPosition)
    else nextInGroup(playlistId, grp, fav, kind, region, fromPlaylist, fromPosition)

suspend fun ChannelDao.previous(playlistId: Long, grp: String?, fav: Int, kind: Int, region: String?, fromPlaylist: Long, fromPosition: Int): ChannelEntity? =
    if (grp == null) previousAny(playlistId, null, fav, kind, region, fromPlaylist, fromPosition)
    else previousInGroup(playlistId, grp, fav, kind, region, fromPlaylist, fromPosition)

suspend fun ChannelDao.lastOfLineup(playlistId: Long, grp: String?, fav: Int, kind: Int, region: String?): ChannelEntity? =
    if (grp == null) lastOfLineupAny(playlistId, null, fav, kind, region) else lastOfLineupInGroup(playlistId, grp, fav, kind, region)

suspend fun ChannelDao.stalest(playlistId: Long, grp: String?, fav: Int, kind: Int, region: String?, limit: Int): List<ChannelEntity> =
    if (grp == null) stalestAny(playlistId, null, fav, kind, region, limit) else stalestInGroup(playlistId, grp, fav, kind, region, limit)
