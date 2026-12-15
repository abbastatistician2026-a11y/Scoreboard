@file:OptIn(ExperimentalMaterial3Api::class)

package com.gamenight.scorer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gamenight.scorer.data.GameEntity
import com.gamenight.scorer.data.ScoringType
import com.gamenight.scorer.data.buttons
import com.gamenight.scorer.data.ordinal
import com.gamenight.scorer.data.rankPoints
import com.gamenight.scorer.data.rounds
import com.gamenight.scorer.data.signed
import com.gamenight.scorer.data.type

/** One-line description of how a game is scored, e.g. "Tap buttons: Correct +10, Steal +5". */
fun scoringSummary(g: GameEntity): String {
    val base = when (g.type) {
        ScoringType.TAP -> "Tap buttons: " + g.buttons.joinToString(", ") { "${it.label} ${signed(it.points)}" }
        ScoringType.RANK -> "Rank: " + g.rankPoints.mapIndexed { i, p -> "${ordinal(i + 1)} $p" }.joinToString(", ")
        ScoringType.COUNT -> "Count: ${g.countLabel} × ${g.pointsPerItem}"
        ScoringType.MANUAL -> "Manual: type any + or − number"
    }
    val extras = buildList {
        if (g.timerSeconds > 0) add("${g.timerSeconds}s timer")
        if (g.rounds.isNotEmpty()) add("Rounds: " + g.rounds.joinToString("/"))
    }
    return (listOf(base) + extras).joinToString(" · ")
}

/** The reusable game library: add, edit, duplicate, reorder and delete games. */
@Composable
fun LibraryScreen(vm: MainViewModel, onBack: () -> Unit, onEdit: (Long) -> Unit) {
    val games by collect(Unit, emptyList<GameEntity>()) { vm.repo.dao.observeGames() }
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Game library") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onEdit(0) },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("New game") },
            )
        },
    ) { pad ->
        if (games.isEmpty()) {
            Text("No games. Tap “New game” to create one.", Modifier.padding(pad).padding(24.dp))
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(games, key = { _, g -> g.id }) { i, g ->
                var menu by remember { mutableStateOf(false) }
                Card(onClick = { onEdit(g.id) }, Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(g.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(scoringSummary(g), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { vm.launch { moveGame(g.id, -1) } }, enabled = i > 0) {
                            Icon(Icons.Default.KeyboardArrowUp, "Move up")
                        }
                        IconButton(onClick = { vm.launch { moveGame(g.id, 1) } }, enabled = i < games.lastIndex) {
                            Icon(Icons.Default.KeyboardArrowDown, "Move down")
                        }
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Edit") }, onClick = { menu = false; onEdit(g.id) })
                            DropdownMenuItem(text = { Text("Duplicate") }, onClick = { menu = false; vm.launch { duplicateGame(g.id) } })
                            DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; deleting = g.id })
                        }
                    }
                }
            }
        }
    }

    deleting?.let { id ->
        ConfirmDialog(
            title = "Delete game?",
            text = "“${games.firstOrNull { it.id == id }?.name ?: "This game"}” will be removed from the library AND from every event. " +
                "Scores recorded for it will be deleted.",
            onConfirm = { vm.launch { deleteGame(id) } },
            onDismiss = { deleting = null },
        )
    }
}
