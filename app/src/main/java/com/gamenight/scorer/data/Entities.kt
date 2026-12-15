package com.gamenight.scorer.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * Database tables (Room "entities").
 *
 *  events ──< teams
 *  events ──< event_games >── games      (which games an event plays, and in what order)
 *  events ──< score_entries >── teams, games   (the point log: every change is one row)
 *
 * Foreign keys use CASCADE, so deleting an event removes its teams/scores, and deleting
 * a team or a game removes the scores that belonged to it.
 */

/** One game night. */
@Entity(tableName = "events")
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val dateMillis: Long,
    val createdAt: Long = System.currentTimeMillis(),
)

/** A team inside one event. [color] is an ARGB int. [position] is the display order. */
@Entity(
    tableName = "teams",
    foreignKeys = [ForeignKey(EventEntity::class, ["id"], ["eventId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("eventId")],
)
data class TeamEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventId: Long,
    val name: String,
    val color: Int,
    val position: Int,
)

/**
 * A game in the reusable library. The scoring set-up is stored in plain text columns
 * (see GameModel.kt for the helpers that read and write them):
 *  - [scoringType]    TAP / RANK / COUNT / MANUAL
 *  - [buttonsText]    TAP: one "label|points" per line
 *  - [rankPointsText] RANK: points per place, e.g. "10,7,5,3"
 *  - [pointsPerItem]  COUNT: points for each counted item
 *  - [countLabel]     COUNT: what is being counted, e.g. "Balls caught"
 *  - [roundsText]     optional rounds, e.g. "Song,Company,Place"
 */
@Entity(tableName = "games")
data class GameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val rules: String = "",
    val timerSeconds: Int = 0,
    val scoringType: String = ScoringType.TAP.name,
    val buttonsText: String = "",
    val rankPointsText: String = "",
    val pointsPerItem: Int = 1,
    val countLabel: String = "Count",
    val roundsText: String = "",
    val position: Int = 0,
)

/** Says that [gameId] is played in [eventId], at order [position]. */
@Entity(
    tableName = "event_games",
    foreignKeys = [
        ForeignKey(EventEntity::class, ["id"], ["eventId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(GameEntity::class, ["id"], ["gameId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("eventId"), Index("gameId")],
)
data class EventGameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventId: Long,
    val gameId: Long,
    val position: Int,
)

/**
 * One point change. The whole scoreboard is just the sum of these rows, which is what
 * makes history, editing and undo easy.
 *  - [round]    round name, or "" when the game has no rounds
 *  - [source]   "tap", "rank", "count" or "manual"
 *  - [batchId]  entries created by one action share it (a ranking creates one per team),
 *               so "Undo" can remove the whole action at once
 */
@Entity(
    tableName = "score_entries",
    foreignKeys = [
        ForeignKey(EventEntity::class, ["id"], ["eventId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(TeamEntity::class, ["id"], ["teamId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(GameEntity::class, ["id"], ["gameId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("eventId"), Index("teamId"), Index("gameId")],
)
data class ScoreEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventId: Long,
    val gameId: Long,
    val teamId: Long,
    val points: Int,
    val note: String = "",
    val round: String = "",
    val source: String = "tap",
    val batchId: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
)
