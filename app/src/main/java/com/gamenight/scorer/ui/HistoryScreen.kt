@file:OptIn(ExperimentalMaterial3Api::class)

package com.gamenight.scorer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gamenight.scorer.data.GameEntity
import com.gamenight.scorer.data.ScoreEntryEntity
import com.gamenight.scorer.data.TeamEntity
import com.gamenight.scorer.data.signed

/** Every score entry, newest first. Tap one to edit (team, points, note) or delete it. */
@Composable
fun HistoryScreen(vm: MainViewModel, eventId: Long, onBack: () -> Unit) {
    val teams by collect(eventId, emptyList<TeamEntity>()) { vm.repo.dao.observeTeams(eventId) }
    val games by collect(eventId, emptyList<GameEntity>()) { vm.repo.dao.observeEventGames(eventId) }
    val entries by collect(eventId, emptyList<ScoreEntryEntity>()) { vm.repo.dao.observeEntries(eventId) }
    var filterGame by rememberSaveable { mutableStateOf(0L) } // 0 = all games
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }

    val shown = entries.filter { filterGame == 0L || it.gameId == filterGame }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("History") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(selected = filterGame == 0L, onClick = { filterGame = 0L }, label = { Text("All games") }) }
                items(games, key = { it.id }) { g ->
                    FilterChip(selected = filterGame == g.id, onClick = { filterGame = g.id }, label = { Text(g.name) })
                }
            }
            if (shown.isEmpty()) {
                Text("No scores yet.", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(shown, key = { it.id }) { e ->
                    val team = teams.firstOrNull { it.id == e.teamId }
                    val game = games.firstOrNull { it.id == e.gameId }
                    Card(onClick = { editing = e.id }, Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(14.dp).clip(CircleShape).background(Color(team?.color ?: 0xFF888888.toInt())))
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(team?.name ?: "?", fontWeight = FontWeight.Bold)
                                Text(
                                    listOf(game?.name ?: "", e.round, e.note).filter { it.isNotBlank() }.joinToString(" · ") + "  (${formatTime(e.timestamp)})",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(signed(e.points), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }

    editing?.let { id ->
        val entry = entries.firstOrNull { it.id == id }
        if (entry == null) editing = null else EditEntryDialog(
            entry, teams,
            onSave = { vm.launch { updateEntry(it) } },
            onDelete = { vm.launch { deleteEntry(entry.id) } },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun EditEntryDialog(
    entry: ScoreEntryEntity,
    teams: List<TeamEntity>,
    onSave: (ScoreEntryEntity) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var teamId by rememberSaveable { mutableStateOf(entry.teamId) }
    var points by rememberSaveable { mutableStateOf(entry.points.toString()) }
    var note by rememberSaveable { mutableStateOf(entry.note) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit entry") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Team", style = MaterialTheme.typography.labelLarge)
                teams.forEach { t ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.RadioButton(selected = teamId == t.id, onClick = { teamId = t.id })
                        Box(Modifier.size(12.dp).clip(CircleShape).background(Color(t.color)))
                        Text(t.name, Modifier.padding(start = 8.dp))
                    }
                }
                SignedNumberField(points, { points = it }, "Points", Modifier.fillMaxWidth())
                OutlinedTextField(note, { note = it }, label = { Text("Note") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(entry.copy(teamId = teamId, points = points.toIntOrNull() ?: entry.points, note = note.trim())); onDismiss() },
                enabled = points.toIntOrNull() != null,
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { confirmDelete = true }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete this entry?", text = "${signed(entry.points)} points will be removed from the totals.",
            onConfirm = { onDelete(); onDismiss() }, onDismiss = { confirmDelete = false },
        )
    }
}
