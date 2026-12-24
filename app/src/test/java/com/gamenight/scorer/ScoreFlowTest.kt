package com.gamenight.scorer

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gamenight.scorer.data.AppDatabase
import com.gamenight.scorer.data.GameCodec
import com.gamenight.scorer.data.GameEntity
import com.gamenight.scorer.data.Repository
import com.gamenight.scorer.data.ScoreButton
import com.gamenight.scorer.data.ScoringType
import com.gamenight.scorer.data.buttons
import com.gamenight.scorer.data.rankPoints
import com.gamenight.scorer.data.rounds
import com.gamenight.scorer.data.type
import com.gamenight.scorer.logic.Export
import com.gamenight.scorer.logic.ScoreCalc
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Runs the real database (in memory) through the main flows:
 * create event -> score with every scoring type -> undo -> check the leaderboard totals.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScoreFlowTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: Repository

    @Before
    fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = Repository(db)
    }

    @After
    fun tearDown() = db.close()

    private suspend fun game(name: String) = repo.dao.getGames().first { it.name.startsWith(name) }

    @Test
    fun preloadedGamesMatchTheSpec() = runBlocking {
        repo.seedDefaultGames()
        val games = repo.dao.getGames()
        assertEquals(6, games.size)
        val cup = game("Blindfolded")
        assertEquals(90, cup.timerSeconds)
        assertEquals(listOf(ScoreButton("Reached finish", 10), ScoreButton("Cup touched", -1)), cup.buttons)
        val throwGame = game("Blind Throw")
        assertEquals(ScoringType.COUNT, throwGame.type)
        assertEquals(1, throwGame.pointsPerItem)
        assertEquals(60, throwGame.timerSeconds)
        val guess = game("Guess It")
        assertEquals(listOf("Song", "Company", "Place"), guess.rounds)
        assertEquals(20, guess.timerSeconds)
        assertEquals(listOf(10, 7, 5, 3), game("Balance").rankPoints)
        assertEquals(0, game("Head").timerSeconds)
    }

    @Test
    fun newEventHasFourTeamsAndAllGames() = runBlocking {
        repo.seedDefaultGames()
        val id = repo.createEvent("Friday")
        val teams = repo.dao.getTeams(id)
        assertEquals(listOf("Team 1", "Team 2", "Team 3", "Team 4"), teams.map { it.name })
        assertEquals(6, repo.dao.getEventGameLinks(id).size)
    }

    @Test
    fun fullFlowTotalsAndUndo() = runBlocking {
        repo.seedDefaultGames()
        val ev = repo.createEvent("Test night")
        val (t1, t2, t3, t4) = repo.dao.getTeams(ev).map { it.id }

        // TAP: +10 and -1 for team 1
        val cup = game("Blindfolded")
        repo.addScore(ev, cup.id, t1, 10, "Reached finish")
        repo.addScore(ev, cup.id, t1, -1, "Cup touched")

        // COUNT: 7 balls x 1 point for team 2
        val balls = game("Blind Throw")
        assertEquals(7, repo.addCountScore(ev, balls, t2, 7))

        // RANK: team2 1st, team1 2nd, team3 3rd, team4 4th  => 10 / 7 / 5 / 3
        val build = game("Balance")
        repo.saveRanking(ev, build, "", mapOf(t2 to 1, t1 to 2, t3 to 3, t4 to 4))

        // MANUAL: +15 then -4 for team 3
        val head = game("Head")
        repo.addScore(ev, head.id, t3, 15, "Manual", source = "manual")
        repo.addScore(ev, head.id, t3, -4, "Manual", source = "manual")

        suspend fun totals() = ScoreCalc.standings(repo.dao.getTeams(ev), repo.dao.getEntries(ev))
            .associate { it.team.id to it.total }

        // t1 = 10-1+7 = 16 ; t2 = 7+10 = 17 ; t3 = 5+15-4 = 16 ; t4 = 3
        assertEquals(mapOf(t1 to 16, t2 to 17, t3 to 16, t4 to 3), totals())

        // UNDO removes only the last action (-4)
        assertEquals(1, repo.undoLast(ev).size)
        assertEquals(20, totals()[t3])

        // UNDO the +15, then UNDO the whole ranking (4 entries at once)
        repo.undoLast(ev)
        assertEquals(5, totals()[t3])
        assertEquals(4, repo.undoLast(ev).size)
        assertEquals(mapOf(t1 to 9, t2 to 7, t3 to 0, t4 to 0), totals())

        // Undo everything left, then there is nothing to undo
        repeat(3) { repo.undoLast(ev) }
        assertTrue(repo.undoLast(ev).isEmpty())
        assertTrue(repo.dao.getEntries(ev).isEmpty())
    }

    @Test
    fun rankingAgainReplacesThePreviousOne() = runBlocking {
        repo.seedDefaultGames()
        val ev = repo.createEvent("Rank")
        val ids = repo.dao.getTeams(ev).map { it.id }
        val build = game("Balance")
        repo.saveRanking(ev, build, "", ids.withIndex().associate { (i, id) -> id to i + 1 })
        repo.saveRanking(ev, build, "", ids.withIndex().associate { (i, id) -> id to 4 - i }) // reversed
        val entries = repo.dao.getEntries(ev)
        assertEquals(4, entries.size)
        assertEquals(3, entries.first { it.teamId == ids[0] }.points) // team 1 is now 4th
        assertEquals(10, entries.first { it.teamId == ids[3] }.points)
    }

    @Test
    fun placesBeyondTheTableScoreZero() {
        assertEquals(0, ScoreCalc.pointsForPlace(listOf(10, 7), 3))
        assertEquals(7, ScoreCalc.pointsForPlace(listOf(10, 7), 2))
    }

    @Test
    fun roundsAreTrackedSeparately() = runBlocking {
        repo.seedDefaultGames()
        val ev = repo.createEvent("Rounds")
        val t1 = repo.dao.getTeams(ev).first().id
        val g = game("Guess It")
        repo.addScore(ev, g.id, t1, 10, "Correct", "Song")
        repo.addScore(ev, g.id, t1, 5, "Steal", "Place")
        repo.addScore(ev, g.id, t1, 10, "Correct", "Song")
        val e = repo.dao.getEntries(ev)
        assertEquals(20, ScoreCalc.total(e, t1, g.id, "Song"))
        assertEquals(5, ScoreCalc.total(e, t1, g.id, "Place"))
        assertEquals(0, ScoreCalc.total(e, t1, g.id, "Company"))
        assertEquals(25, ScoreCalc.total(e, t1, g.id))
    }

    @Test
    fun tiesShareARank() = runBlocking {
        repo.seedDefaultGames()
        val ev = repo.createEvent("Ties")
        val teams = repo.dao.getTeams(ev)
        val g = game("Head")
        repo.addScore(ev, g.id, teams[0].id, 5)
        repo.addScore(ev, g.id, teams[1].id, 5)
        repo.addScore(ev, g.id, teams[2].id, 2)
        val s = ScoreCalc.standings(teams, repo.dao.getEntries(ev))
        assertEquals(listOf(1, 1, 3, 4), s.map { it.rank })
        assertEquals(2, ScoreCalc.winners(s).size)
    }

    @Test
    fun teamLimitsAreEnforced() = runBlocking {
        repo.seedDefaultGames()
        val ev = repo.createEvent("Teams")
        repeat(4) { assertTrue(repo.addTeam(ev)) }
        assertEquals(8, repo.dao.getTeams(ev).size)
        assertFalse(repo.addTeam(ev)) // max 8
        repeat(6) { assertTrue(repo.removeTeam(ev, repo.dao.getTeams(ev).last().id)) }
        assertFalse(repo.removeTeam(ev, repo.dao.getTeams(ev).last().id)) // min 2
        assertEquals(2, repo.dao.getTeams(ev).size)
    }

    @Test
    fun deletingTeamGameAndEventRemovesTheirScores() = runBlocking {
        repo.seedDefaultGames()
        val ev = repo.createEvent("Delete")
        val teams = repo.dao.getTeams(ev)
        val head = game("Head")
        val cup = game("Blindfolded")
        repo.addScore(ev, head.id, teams[0].id, 1)
        repo.addScore(ev, cup.id, teams[1].id, 10)
        repo.addScore(ev, cup.id, teams[2].id, 10)

        repo.removeTeam(ev, teams[2].id)
        assertEquals(2, repo.dao.getEntries(ev).size)

        repo.removeGameFromEvent(ev, cup.id)
        assertEquals(1, repo.dao.getEntries(ev).size)
        assertEquals(5, repo.dao.getEventGameLinks(ev).size)

        repo.deleteGame(head.id) // from the library: scores go too
        assertTrue(repo.dao.getEntries(ev).isEmpty())

        repo.deleteEvent(ev)
        assertTrue(repo.dao.getTeams(ev).isEmpty())
    }

    @Test
    fun editAndDeleteAnEntry() = runBlocking {
        repo.seedDefaultGames()
        val ev = repo.createEvent("Edit")
        val teams = repo.dao.getTeams(ev)
        val head = game("Head")
        val id = repo.addScore(ev, head.id, teams[0].id, 1)
        val entry = repo.dao.getEntries(ev).first { it.id == id }
        repo.updateEntry(entry.copy(points = 5, teamId = teams[1].id, note = "fixed"))
        val e = repo.dao.getEntries(ev).single()
        assertEquals(5, e.points); assertEquals(teams[1].id, e.teamId); assertEquals("fixed", e.note)
        repo.deleteEntry(id)
        assertTrue(repo.dao.getEntries(ev).isEmpty())
    }

    @Test
    fun reorderingGamesInLibraryAndEvent() = runBlocking {
        repo.seedDefaultGames()
        val ev = repo.createEvent("Order")
        val first = repo.dao.getGames()[0]
        repo.moveGame(first.id, 1)
        assertEquals(first.id, repo.dao.getGames()[1].id)
        repo.moveEventGame(ev, first.id, 2)
        val order = repo.dao.getEventGameLinks(ev).map { it.gameId }
        assertEquals(first.id, order[2])
        val copyId = repo.duplicateGame(first.id)!!
        assertEquals("${first.name} (copy)", repo.dao.getGame(copyId)!!.name)
    }

    @Test
    fun backupRoundTripRestoresEverything() = runBlocking {
        repo.seedDefaultGames()
        val ev = repo.createEvent("Backup, \"quoted\"")
        val teams = repo.dao.getTeams(ev)
        repo.addScore(ev, game("Head").id, teams[0].id, 3, "note")
        repo.saveRanking(ev, game("Balance"), "", teams.withIndex().associate { (i, t) -> t.id to i + 1 })
        val json = repo.exportBackup()

        // Change things, then restore.
        repo.deleteEvent(ev)
        repo.deleteGame(game("Head").id)
        repo.importBackup(json)

        assertEquals(6, repo.dao.getGames().size)
        assertEquals(1, db.dao().getAllEvents().size)
        val restored = repo.dao.getEntries(ev)
        assertEquals(5, restored.size)
        assertEquals(3, ScoreCalc.total(restored, teams[0].id, game("Head").id))
        assertEquals("Backup, \"quoted\"", db.dao().getAllEvents().single().name)

        // A bad file must not wipe anything.
        try {
            repo.importBackup("not json")
            throw AssertionError("should have failed")
        } catch (_: IllegalArgumentException) {
        }
        assertEquals(5, repo.dao.getEntries(ev).size)
    }

    @Test
    fun csvContainsTotalsAndLog() = runBlocking {
        repo.seedDefaultGames()
        val ev = repo.createEvent("CSV")
        val teams = repo.dao.getTeams(ev)
        val games = repo.dao.getGames()
        repo.addScore(ev, games[0].id, teams[0].id, 4, "a, b")
        val csv = Export.buildCsv("CSV", teams, games, repo.dao.getEntries(ev))
        assertTrue(csv.contains("Rank,Team,"))
        assertTrue(csv.contains("1,Team 1,4,"))
        assertTrue(csv.contains("\"a, b\""))
    }

    @Test
    fun codecKeepsTextSafe() {
        val buttons = listOf(ScoreButton("Odd | label\nline", 3), ScoreButton("Minus", -2))
        val decoded = GameCodec.decodeButtons(GameCodec.encodeButtons(buttons))
        assertEquals(listOf(ScoreButton("Odd   label line", 3), ScoreButton("Minus", -2)), decoded)
        assertEquals(listOf("A", "B"), GameCodec.decodeRounds(" A , ,B"))
        assertEquals(GameEntity(name = "x").type, ScoringType.TAP)
    }

    @Test
    fun addingATeamAfterRemovingOneDoesNotRepeatAName() = runBlocking {
        val eventId = repo.createEvent("Names")
        val second = repo.dao.getTeams(eventId)[1]
        assertTrue(repo.removeTeam(eventId, second.id))
        assertTrue(repo.addTeam(eventId))
        val names = repo.dao.getTeams(eventId).map { it.name }
        assertEquals(names.size, names.toSet().size)
        assertEquals("Team 2", names.last())
    }

    @Test
    fun aGameAddedBackGoesToTheEnd() = runBlocking {
        repo.seedDefaultGames()
        val eventId = repo.createEvent("Order")
        val first = repo.dao.getEventGameLinks(eventId).first().gameId
        repo.removeGameFromEvent(eventId, first)
        repo.addGameToEvent(eventId, first)
        val links = repo.dao.getEventGameLinks(eventId)
        assertEquals(first, links.last().gameId)
        assertEquals(links.size, links.map { it.position }.toSet().size)
    }
}
