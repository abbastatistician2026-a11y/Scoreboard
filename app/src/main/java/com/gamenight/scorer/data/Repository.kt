package com.gamenight.scorer.data

import androidx.room.withTransaction
import com.gamenight.scorer.logic.ScoreCalc

/**
 * All the app's "business rules" in one place: creating events, scoring, undo, backup...
 * The screens only call these functions; each one writes to the database immediately.
 */
class Repository(private val db: AppDatabase) {
    val dao: AppDao = db.dao()

    companion object {
        const val MIN_TEAMS = 2
        const val MAX_TEAMS = 8
        const val DEFAULT_TEAMS = 4

        /** Colours offered for teams (ARGB). The first ones are the defaults. */
        val TEAM_COLORS = listOf(
            0xFFE53935.toInt(), // red
            0xFF1E88E5.toInt(), // blue
            0xFF43A047.toInt(), // green
            0xFFFB8C00.toInt(), // orange
            0xFF8E24AA.toInt(), // purple
            0xFF00ACC1.toInt(), // teal
            0xFFD81B60.toInt(), // pink
            0xFFFDD835.toInt(), // yellow
            0xFF6D4C41.toInt(), // brown
            0xFF546E7A.toInt(), // grey-blue
        )
    }

    // Each action gets a unique "batch id" so Undo can remove it as one unit.
    private var lastBatch = 0L
    @Synchronized
    private fun nextBatch(): Long {
        val now = System.currentTimeMillis()
        lastBatch = if (now > lastBatch) now else lastBatch + 1
        return lastBatch
    }

    // ---------------------------------------------------------------- Events

    /** Creates an event with 4 default teams and every library game attached (in library order). */
    suspend fun createEvent(name: String, dateMillis: Long = System.currentTimeMillis()): Long =
        db.withTransaction {
            val eventId = dao.insertEvent(EventEntity(name = name.trim().ifEmpty { "Game Night" }, dateMillis = dateMillis))
            dao.insertTeams(
                (0 until DEFAULT_TEAMS).map {
                    TeamEntity(eventId = eventId, name = "Team ${it + 1}", color = TEAM_COLORS[it], position = it)
                },
            )
            dao.getGames().forEachIndexed { i, g ->
                dao.insertEventGame(EventGameEntity(eventId = eventId, gameId = g.id, position = i))
            }
            eventId
        }

    suspend fun renameEvent(eventId: Long, name: String) {
        val e = dao.getEvent(eventId) ?: return
        dao.updateEvent(e.copy(name = name.trim().ifEmpty { e.name }))
    }

    suspend fun setEventDate(eventId: Long, dateMillis: Long) {
        val e = dao.getEvent(eventId) ?: return
        dao.updateEvent(e.copy(dateMillis = dateMillis))
    }

    suspend fun deleteEvent(eventId: Long) = dao.deleteEvent(eventId)

    // ---------------------------------------------------------------- Teams

    /** Adds the next team. Returns false when the maximum (8) is reached. */
    suspend fun addTeam(eventId: Long): Boolean = db.withTransaction {
        val teams = dao.getTeams(eventId)
        if (teams.size >= MAX_TEAMS) return@withTransaction false
        val usedColors = teams.map { it.color }.toSet()
        val color = TEAM_COLORS.firstOrNull { it !in usedColors } ?: TEAM_COLORS[teams.size % TEAM_COLORS.size]
        dao.insertTeam(
            TeamEntity(
                // The first "Team n" not in use, so removing and adding never makes two teams with one name.
                eventId = eventId, color = color,
                name = generateSequence(1) { it + 1 }.map { "Team $it" }.first { n -> teams.none { it.name == n } },
                position = (teams.maxOfOrNull { it.position } ?: -1) + 1,
            ),
        )
        true
    }

    /** Removes a team and its scores. Returns false if only the minimum (2) teams would remain. */
    suspend fun removeTeam(eventId: Long, teamId: Long): Boolean = db.withTransaction {
        if (dao.getTeams(eventId).size <= MIN_TEAMS) return@withTransaction false
        dao.deleteTeam(teamId)
        true
    }

    suspend fun updateTeam(team: TeamEntity) = dao.updateTeam(team)

    // ---------------------------------------------------------------- Game library

    /** Inserts the preloaded games (only call on a fresh install). */
    suspend fun seedDefaultGames() {
        db.withTransaction {
            DefaultGames.all().forEachIndexed { i, g -> dao.insertGame(g.copy(position = i)) }
        }
    }

    /** Creates (id = 0) or updates a game. Returns its id. */
    suspend fun saveGame(game: GameEntity): Long {
        if (game.id == 0L) {
            val pos = (dao.getGames().maxOfOrNull { it.position } ?: -1) + 1
            return dao.insertGame(game.copy(position = pos))
        }
        dao.updateGame(game)
        return game.id
    }

    suspend fun duplicateGame(gameId: Long): Long? {
        val g = dao.getGame(gameId) ?: return null
        return saveGame(g.copy(id = 0, name = "${g.name} (copy)"))
    }

    /** Deleting a game also removes it from all events and deletes the scores recorded for it. */
    suspend fun deleteGame(gameId: Long) = dao.deleteGame(gameId)

    /** Moves a game up (delta = -1) or down (+1) in the library. */
    suspend fun moveGame(gameId: Long, delta: Int) = db.withTransaction {
        val list = dao.getGames().toMutableList()
        val i = list.indexOfFirst { it.id == gameId }
        val j = i + delta
        if (i < 0 || j !in list.indices) return@withTransaction
        list.add(j, list.removeAt(i))
        list.forEachIndexed { pos, g -> if (g.position != pos) dao.updateGame(g.copy(position = pos)) }
    }

    // ---------------------------------------------------------------- Games of an event

    suspend fun addGameToEvent(eventId: Long, gameId: Long) = db.withTransaction {
        val links = dao.getEventGameLinks(eventId)
        if (links.none { it.gameId == gameId }) {
            // After a game has been removed, links.size can repeat a position that is still in use.
            val position = (links.maxOfOrNull { it.position } ?: -1) + 1
            dao.insertEventGame(EventGameEntity(eventId = eventId, gameId = gameId, position = position))
        }
    }

    /** Removes a game from the event, together with the scores that event recorded for it. */
    suspend fun removeGameFromEvent(eventId: Long, gameId: Long) = db.withTransaction {
        dao.deleteEntriesForGame(eventId, gameId)
        dao.deleteEventGame(eventId, gameId)
    }

    suspend fun moveEventGame(eventId: Long, gameId: Long, delta: Int) = db.withTransaction {
        val list = dao.getEventGameLinks(eventId).toMutableList()
        val i = list.indexOfFirst { it.gameId == gameId }
        val j = i + delta
        if (i < 0 || j !in list.indices) return@withTransaction
        list.add(j, list.removeAt(i))
        list.forEachIndexed { pos, l -> if (l.position != pos) dao.updateEventGame(l.copy(position = pos)) }
    }

    // ---------------------------------------------------------------- Scoring

    /** Saves one point change instantly. */
    suspend fun addScore(
        eventId: Long, gameId: Long, teamId: Long, points: Int,
        note: String = "", round: String = "", source: String = "tap",
    ): Long = dao.insertEntry(
        ScoreEntryEntity(
            eventId = eventId, gameId = gameId, teamId = teamId, points = points,
            note = note, round = round, source = source, batchId = nextBatch(),
        ),
    )

    /** COUNT scoring: [count] items × the game's points per item. Returns the points added. */
    suspend fun addCountScore(eventId: Long, game: GameEntity, teamId: Long, count: Int, round: String = ""): Int {
        val points = count * game.pointsPerItem
        addScore(eventId, game.id, teamId, points, "$count × ${game.pointsPerItem}", round, "count")
        return points
    }

    /**
     * RANK scoring. [places] maps team id -> finishing place (1 = first). Points come from the game's
     * rank table. Saving again for the same game and round REPLACES the earlier ranking.
     */
    suspend fun saveRanking(eventId: Long, game: GameEntity, round: String, places: Map<Long, Int>) =
        db.withTransaction {
            dao.deleteRankEntries(eventId, game.id, round)
            val batch = nextBatch()
            val table = game.rankPoints
            val now = System.currentTimeMillis()
            dao.insertEntries(
                places.map { (teamId, place) ->
                    ScoreEntryEntity(
                        eventId = eventId, gameId = game.id, teamId = teamId,
                        points = ScoreCalc.pointsForPlace(table, place),
                        note = "Rank ${ordinal(place)}", round = round, source = "rank",
                        batchId = batch, timestamp = now,
                    )
                },
            )
        }

    /** Undo: removes the most recent action (one tap, or a whole ranking). Returns what was removed. */
    suspend fun undoLast(eventId: Long): List<ScoreEntryEntity> = db.withTransaction {
        val last = dao.lastEntry(eventId) ?: return@withTransaction emptyList()
        val batch = dao.getBatch(eventId, last.batchId).ifEmpty { listOf(last) }
        if (last.batchId == 0L) dao.deleteEntry(last.id) else dao.deleteBatch(eventId, last.batchId)
        batch
    }

    suspend fun updateEntry(entry: ScoreEntryEntity) = dao.updateEntry(entry)
    suspend fun deleteEntry(entryId: Long) = dao.deleteEntry(entryId)

    // ---------------------------------------------------------------- Backup

    suspend fun exportBackup(): String = db.withTransaction {
        BackupJson.toJson(
            Snapshot(
                dao.getAllEvents(), dao.getAllTeams(), dao.getGames(),
                dao.getAllEventGames(), dao.getAllEntries(),
            ),
        )
    }

    /** Replaces ALL data with the backup. The file is fully parsed first, so a bad file changes nothing. */
    suspend fun importBackup(json: String) {
        val s = BackupJson.fromJson(json)
        db.withTransaction {
            dao.deleteAllEvents()
            dao.deleteAllGames()
            dao.insertGames(s.games)
            dao.insertEvents(s.events)
            dao.insertTeams(s.teams)
            dao.insertEventGames(s.eventGames)
            dao.insertEntries(s.entries)
        }
    }
}
