package com.gamenight.scorer.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.gamenight.scorer.data.AppDatabase
import com.gamenight.scorer.data.GameCodec
import com.gamenight.scorer.data.GameEntity
import com.gamenight.scorer.data.Repository
import com.gamenight.scorer.data.ScoreButton
import com.gamenight.scorer.data.ScoringType
import com.gamenight.scorer.data.buttons
import com.gamenight.scorer.data.rankPoints
import com.gamenight.scorer.data.type
import kotlinx.coroutines.launch

/** A button row while it is being edited (points kept as text so "-" can be typed). */
data class ButtonDraft(val label: String, val points: String)

/**
 * Holds the half-edited game while the editor is open. Because it is a ViewModel, the edits
 * survive screen rotation. The game is only written to the database when "Save" is pressed.
 */
class GameEditViewModel(app: Application, handle: SavedStateHandle) : AndroidViewModel(app) {
    private val repo = Repository(AppDatabase.get(app))
    val gameId: Long = handle.get<Long>("gameId") ?: 0L
    private var original: GameEntity? = null

    var loaded by mutableStateOf(gameId == 0L)
    var name by mutableStateOf("")
    var rules by mutableStateOf("")
    var timer by mutableStateOf("")
    var type by mutableStateOf(ScoringType.TAP)
    var perItem by mutableStateOf("1")
    var countLabel by mutableStateOf("Count")
    var rounds by mutableStateOf("")
    var error by mutableStateOf<String?>(null)
    val buttons = mutableStateListOf<ButtonDraft>()
    val ranks = mutableStateListOf<String>()

    init {
        if (gameId == 0L) {
            buttons.add(ButtonDraft("Correct", "1"))
            ranks.addAll(listOf("10", "7", "5", "3"))
        } else {
            viewModelScope.launch {
                repo.dao.getGame(gameId)?.let { g ->
                    original = g
                    name = g.name; rules = g.rules
                    timer = if (g.timerSeconds > 0) g.timerSeconds.toString() else ""
                    type = g.type
                    perItem = g.pointsPerItem.toString(); countLabel = g.countLabel
                    rounds = g.roundsText.split(",").joinToString(", ") { it.trim() }.trim(' ', ',')
                    buttons.addAll(g.buttons.map { ButtonDraft(it.label, it.points.toString()) })
                    ranks.addAll(g.rankPoints.map { it.toString() })
                }
                loaded = true
            }
        }
    }

    /** Validates and saves. Calls [onDone] on success; otherwise sets [error]. */
    fun save(onDone: () -> Unit) {
        if (name.isBlank()) { error = "Please give the game a name."; return }
        val btns = buttons.filter { it.label.isNotBlank() }
            .mapNotNull { b -> b.points.toIntOrNull()?.let { ScoreButton(b.label.trim(), it) } }
        if (type == ScoringType.TAP && btns.isEmpty()) {
            error = "Add at least one button (with a label and a number)."; return
        }
        val rankList = ranks.map { it.toIntOrNull() ?: 0 }
        if (type == ScoringType.RANK && rankList.isEmpty()) {
            error = "Add at least one place to the points table."; return
        }
        val game = (original ?: GameEntity(name = "")).copy(
            name = name.trim(),
            rules = rules.trim(),
            timerSeconds = (timer.toIntOrNull() ?: 0).coerceAtLeast(0),
            scoringType = type.name,
            buttonsText = GameCodec.encodeButtons(btns),
            rankPointsText = GameCodec.encodeInts(rankList),
            pointsPerItem = perItem.toIntOrNull() ?: 1,
            countLabel = countLabel.trim().ifEmpty { "Count" },
            roundsText = GameCodec.decodeRounds(rounds).joinToString(",") { it.replace(',', ' ') },
        )
        viewModelScope.launch {
            repo.saveGame(game)
            onDone()
        }
    }
}
