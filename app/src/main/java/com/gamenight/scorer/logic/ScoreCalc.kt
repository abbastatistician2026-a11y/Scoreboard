package com.gamenight.scorer.logic

import com.gamenight.scorer.data.ScoreEntryEntity
import com.gamenight.scorer.data.TeamEntity

/** Pure functions that turn the score log into totals and rankings. No Android code here. */
object ScoreCalc {

    data class Standing(val team: TeamEntity, val total: Int, val rank: Int)

    /** Sum of all points of one team. Optional filters: one game and/or one round. */
    fun total(
        entries: List<ScoreEntryEntity>,
        teamId: Long,
        gameId: Long? = null,
        round: String? = null,
    ): Int = entries.filter {
        it.teamId == teamId &&
            (gameId == null || it.gameId == gameId) &&
            (round == null || it.round == round)
    }.sumOf { it.points }

    /**
     * Teams sorted from best to worst. Teams with equal totals share a rank
     * (1, 1, 3 ...) and keep their normal team order.
     */
    fun standings(teams: List<TeamEntity>, entries: List<ScoreEntryEntity>): List<Standing> {
        val sorted = teams
            .map { it to total(entries, it.id) }
            .sortedWith(compareByDescending<Pair<TeamEntity, Int>> { it.second }.thenBy { it.first.position })
        var lastRank = 0
        return sorted.mapIndexed { i, (team, total) ->
            val rank = if (i > 0 && total == sorted[i - 1].second) lastRank else i + 1
            lastRank = rank
            Standing(team, total, rank)
        }
    }

    /** All teams that share first place (more than one means a tie). */
    fun winners(standings: List<Standing>): List<Standing> = standings.filter { it.rank == 1 }

    /** Points for a finishing place (1-based) from the editable rank table; 0 beyond the table. */
    fun pointsForPlace(table: List<Int>, place: Int): Int = table.getOrElse(place - 1) { 0 }
}
