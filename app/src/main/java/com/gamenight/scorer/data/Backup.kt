package com.gamenight.scorer.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Everything in the database, as plain lists. Used for backup/restore. */
data class Snapshot(
    val events: List<EventEntity>,
    val teams: List<TeamEntity>,
    val games: List<GameEntity>,
    val eventGames: List<EventGameEntity>,
    val entries: List<ScoreEntryEntity>,
)

/** Converts a [Snapshot] to and from a readable JSON text file. */
object BackupJson {
    private const val FORMAT = "game-night-scorer-backup"
    private const val VERSION = 1

    fun toJson(s: Snapshot): String {
        val root = JSONObject()
        root.put("format", FORMAT)
        root.put("version", VERSION)
        root.put("events", JSONArray(s.events.map {
            JSONObject().put("id", it.id).put("name", it.name)
                .put("dateMillis", it.dateMillis).put("createdAt", it.createdAt)
        }))
        root.put("teams", JSONArray(s.teams.map {
            JSONObject().put("id", it.id).put("eventId", it.eventId).put("name", it.name)
                .put("color", it.color).put("position", it.position)
        }))
        root.put("games", JSONArray(s.games.map {
            JSONObject().put("id", it.id).put("name", it.name).put("rules", it.rules)
                .put("timerSeconds", it.timerSeconds).put("scoringType", it.scoringType)
                .put("buttonsText", it.buttonsText).put("rankPointsText", it.rankPointsText)
                .put("pointsPerItem", it.pointsPerItem).put("countLabel", it.countLabel)
                .put("roundsText", it.roundsText).put("position", it.position)
        }))
        root.put("eventGames", JSONArray(s.eventGames.map {
            JSONObject().put("id", it.id).put("eventId", it.eventId)
                .put("gameId", it.gameId).put("position", it.position)
        }))
        root.put("entries", JSONArray(s.entries.map {
            JSONObject().put("id", it.id).put("eventId", it.eventId).put("gameId", it.gameId)
                .put("teamId", it.teamId).put("points", it.points).put("note", it.note)
                .put("round", it.round).put("source", it.source)
                .put("batchId", it.batchId).put("timestamp", it.timestamp)
        }))
        return root.toString(2)
    }

    /** Throws [IllegalArgumentException] with a friendly message if the text is not a valid backup. */
    fun fromJson(text: String): Snapshot {
        try {
            val root = JSONObject(text)
            require(root.optString("format") == FORMAT) { "This is not a Game Night Scorer backup." }
            require(root.optInt("version") <= VERSION) { "This backup was made by a newer app version." }
            fun objects(key: String): List<JSONObject> {
                val a = root.getJSONArray(key)
                return List(a.length()) { a.getJSONObject(it) }
            }
            return Snapshot(
                events = objects("events").map {
                    EventEntity(it.getLong("id"), it.getString("name"), it.getLong("dateMillis"), it.getLong("createdAt"))
                },
                teams = objects("teams").map {
                    TeamEntity(it.getLong("id"), it.getLong("eventId"), it.getString("name"), it.getInt("color"), it.getInt("position"))
                },
                games = objects("games").map {
                    GameEntity(
                        it.getLong("id"), it.getString("name"), it.getString("rules"), it.getInt("timerSeconds"),
                        it.getString("scoringType"), it.getString("buttonsText"), it.getString("rankPointsText"),
                        it.getInt("pointsPerItem"), it.getString("countLabel"), it.getString("roundsText"),
                        it.getInt("position"),
                    )
                },
                eventGames = objects("eventGames").map {
                    EventGameEntity(it.getLong("id"), it.getLong("eventId"), it.getLong("gameId"), it.getInt("position"))
                },
                entries = objects("entries").map {
                    ScoreEntryEntity(
                        it.getLong("id"), it.getLong("eventId"), it.getLong("gameId"), it.getLong("teamId"),
                        it.getInt("points"), it.getString("note"), it.getString("round"), it.getString("source"),
                        it.getLong("batchId"), it.getLong("timestamp"),
                    )
                },
            )
        } catch (e: JSONException) {
            throw IllegalArgumentException("The file is damaged or is not a backup.", e)
        }
    }
}
