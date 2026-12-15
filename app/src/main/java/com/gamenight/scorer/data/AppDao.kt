package com.gamenight.scorer.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * All database queries. Functions returning [Flow] update the screen automatically
 * whenever the data changes. Everything is written to disk immediately.
 */
@Dao
interface AppDao {
    // ---- Events ----
    @Query("SELECT * FROM events ORDER BY dateMillis DESC, id DESC")
    fun observeEvents(): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE id = :id")
    fun observeEvent(id: Long): Flow<EventEntity?>

    @Query("SELECT * FROM events WHERE id = :id")
    suspend fun getEvent(id: Long): EventEntity?

    @Insert suspend fun insertEvent(event: EventEntity): Long
    @Update suspend fun updateEvent(event: EventEntity)

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun deleteEvent(id: Long)

    // ---- Teams ----
    @Query("SELECT * FROM teams WHERE eventId = :eventId ORDER BY position, id")
    fun observeTeams(eventId: Long): Flow<List<TeamEntity>>

    @Query("SELECT * FROM teams WHERE eventId = :eventId ORDER BY position, id")
    suspend fun getTeams(eventId: Long): List<TeamEntity>

    @Insert suspend fun insertTeam(team: TeamEntity): Long
    @Insert suspend fun insertTeams(teams: List<TeamEntity>)
    @Update suspend fun updateTeam(team: TeamEntity)

    @Query("DELETE FROM teams WHERE id = :id")
    suspend fun deleteTeam(id: Long)

    // ---- Game library ----
    @Query("SELECT * FROM games ORDER BY position, id")
    fun observeGames(): Flow<List<GameEntity>>

    @Query("SELECT * FROM games ORDER BY position, id")
    suspend fun getGames(): List<GameEntity>

    @Query("SELECT * FROM games WHERE id = :id")
    suspend fun getGame(id: Long): GameEntity?

    @Insert suspend fun insertGame(game: GameEntity): Long
    @Insert suspend fun insertGames(games: List<GameEntity>)
    @Update suspend fun updateGame(game: GameEntity)

    @Query("DELETE FROM games WHERE id = :id")
    suspend fun deleteGame(id: Long)

    // ---- Games chosen for an event ----
    /** The games of an event, in play order. */
    @Query(
        "SELECT g.* FROM games g INNER JOIN event_games eg ON eg.gameId = g.id " +
            "WHERE eg.eventId = :eventId ORDER BY eg.position, eg.id",
    )
    fun observeEventGames(eventId: Long): Flow<List<GameEntity>>

    @Query("SELECT * FROM event_games WHERE eventId = :eventId ORDER BY position, id")
    suspend fun getEventGameLinks(eventId: Long): List<EventGameEntity>

    @Insert suspend fun insertEventGame(link: EventGameEntity): Long
    @Update suspend fun updateEventGame(link: EventGameEntity)

    @Query("DELETE FROM event_games WHERE eventId = :eventId AND gameId = :gameId")
    suspend fun deleteEventGame(eventId: Long, gameId: Long)

    // ---- Score entries ----
    @Query("SELECT * FROM score_entries WHERE eventId = :eventId ORDER BY timestamp DESC, id DESC")
    fun observeEntries(eventId: Long): Flow<List<ScoreEntryEntity>>

    @Query("SELECT * FROM score_entries WHERE eventId = :eventId ORDER BY id")
    suspend fun getEntries(eventId: Long): List<ScoreEntryEntity>

    @Insert suspend fun insertEntry(entry: ScoreEntryEntity): Long
    @Insert suspend fun insertEntries(entries: List<ScoreEntryEntity>)
    @Update suspend fun updateEntry(entry: ScoreEntryEntity)

    @Query("DELETE FROM score_entries WHERE id = :id")
    suspend fun deleteEntry(id: Long)

    @Query("SELECT * FROM score_entries WHERE eventId = :eventId ORDER BY id DESC LIMIT 1")
    suspend fun lastEntry(eventId: Long): ScoreEntryEntity?

    @Query("SELECT * FROM score_entries WHERE eventId = :eventId AND batchId = :batchId")
    suspend fun getBatch(eventId: Long, batchId: Long): List<ScoreEntryEntity>

    @Query("DELETE FROM score_entries WHERE eventId = :eventId AND batchId = :batchId")
    suspend fun deleteBatch(eventId: Long, batchId: Long)

    @Query("DELETE FROM score_entries WHERE eventId = :eventId AND gameId = :gameId AND round = :round AND source = 'rank'")
    suspend fun deleteRankEntries(eventId: Long, gameId: Long, round: String)

    @Query("DELETE FROM score_entries WHERE eventId = :eventId AND gameId = :gameId")
    suspend fun deleteEntriesForGame(eventId: Long, gameId: Long)

    // ---- Backup ----
    @Query("SELECT * FROM events ORDER BY id") suspend fun getAllEvents(): List<EventEntity>
    @Query("SELECT * FROM teams ORDER BY id") suspend fun getAllTeams(): List<TeamEntity>
    @Query("SELECT * FROM event_games ORDER BY id") suspend fun getAllEventGames(): List<EventGameEntity>
    @Query("SELECT * FROM score_entries ORDER BY id") suspend fun getAllEntries(): List<ScoreEntryEntity>
    @Insert suspend fun insertEvents(events: List<EventEntity>)
    @Insert suspend fun insertEventGames(links: List<EventGameEntity>)

    @Query("DELETE FROM events") suspend fun deleteAllEvents()
    @Query("DELETE FROM games") suspend fun deleteAllGames()
}
