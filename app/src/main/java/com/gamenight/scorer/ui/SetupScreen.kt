@file:OptIn(ExperimentalMaterial3Api::class)

package com.gamenight.scorer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gamenight.scorer.data.EventEntity
import com.gamenight.scorer.data.GameEntity
import com.gamenight.scorer.data.Repository
import com.gamenight.scorer.data.TeamEntity

/** Event setup: name, date, teams (names / colours), and which games to play in what order. */
@Composable
fun SetupScreen(vm: MainViewModel, eventId: Long, onBack: () -> Unit, onStart: () -> Unit) {
    val event by collect(eventId, null as EventEntity?) { vm.repo.dao.observeEvent(eventId) }
    val teams by collect(eventId, emptyList<TeamEntity>()) { vm.repo.dao.observeTeams(eventId) }
    val eventGames by collect(eventId, emptyList<GameEntity>()) { vm.repo.dao.observeEventGames(eventId) }
    val library by collect(Unit, emptyList<GameEntity>()) { vm.repo.dao.observeGames() }

    // The name box edits instantly; we keep our own copy so typing is smooth.
    var name by rememberSaveable { mutableStateOf<String?>(null) }
    var showDate by rememberSaveable { mutableStateOf(false) }
    var showAddGames by rememberSaveable { mutableStateOf(false) }
    var removingTeam by rememberSaveable { mutableStateOf<Long?>(null) }
    var removingGame by rememberSaveable { mutableStateOf<Long?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Set up event") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
        bottomBar = {
            Button(
                onClick = onStart,
                enabled = eventGames.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().padding(16.dp).height(60.dp),
            ) { Text(if (eventGames.isEmpty()) "Add at least one game" else "Start scoring", style = MaterialTheme.typography.titleMedium) }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            // ---- Name & date ----
            OutlinedTextField(
                value = name ?: event?.name ?: "",
                onValueChange = { name = it; if (it.isNotBlank()) vm.launch { renameEvent(eventId, it) } },
                label = { Text("Event name") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(onClick = { showDate = true }, Modifier.padding(top = 8.dp)) {
                Text("Date: ${event?.let { formatDate(it.dateMillis) } ?: ""}")
            }

            // ---- Teams ----
            SectionTitle("Teams (${teams.size} of ${Repository.MAX_TEAMS})")
            teams.forEach { team ->
                TeamRow(team, canRemove = teams.size > Repository.MIN_TEAMS,
                    onChange = { updated -> vm.launch { updateTeam(updated) } },
                    onRemove = { removingTeam = team.id })
            }
            OutlinedButton(
                onClick = { vm.launch { addTeam(eventId) } },
                enabled = teams.size < Repository.MAX_TEAMS,
                modifier = Modifier.padding(top = 4.dp),
            ) { Text("+ Add team") }

            // ---- Games ----
            SectionTitle("Games in this event (play order)")
            if (eventGames.isEmpty()) Text("No games yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            eventGames.forEachIndexed { i, g ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}.", Modifier.padding(end = 8.dp), fontWeight = FontWeight.Bold)
                        Text(g.name, Modifier.weight(1f))
                        IconButton(onClick = { vm.launch { moveEventGame(eventId, g.id, -1) } }, enabled = i > 0) {
                            Icon(Icons.Default.KeyboardArrowUp, "Move up")
                        }
                        IconButton(onClick = { vm.launch { moveEventGame(eventId, g.id, 1) } }, enabled = i < eventGames.lastIndex) {
                            Icon(Icons.Default.KeyboardArrowDown, "Move down")
                        }
                        IconButton(onClick = { removingGame = g.id }) { Icon(Icons.Default.Close, "Remove from event") }
                    }
                }
            }
            OutlinedButton(
                onClick = { showAddGames = true },
                enabled = library.any { lg -> eventGames.none { it.id == lg.id } },
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
            ) { Text("+ Add games from library") }
        }
    }

    if (showDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = event?.let { localToPickerMillis(it.dateMillis) })
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { vm.launch { setEventDate(eventId, pickerToLocalMillis(it)) } }
                    showDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }

    if (showAddGames) {
        val available = library.filter { lg -> eventGames.none { it.id == lg.id } }
        val picked = remember { mutableStateListOf<Long>() }
        AlertDialog(
            onDismissRequest = { showAddGames = false },
            title = { Text("Add games") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    available.forEach { g ->
                        Row(
                            Modifier.fillMaxWidth().clickable { if (g.id in picked) picked.remove(g.id) else picked.add(g.id) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = g.id in picked, onCheckedChange = { if (it) picked.add(g.id) else picked.remove(g.id) })
                            Text(g.name)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val ids = picked.toList()
                    vm.launch { ids.forEach { addGameToEvent(eventId, it) } }
                    showAddGames = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddGames = false }) { Text("Cancel") } },
        )
    }

    removingTeam?.let { id ->
        ConfirmDialog(
            title = "Remove team?",
            text = "“${teams.firstOrNull { it.id == id }?.name ?: "This team"}” and all of its scores will be deleted.",
            confirmLabel = "Remove",
            onConfirm = { vm.launch { removeTeam(eventId, id) } },
            onDismiss = { removingTeam = null },
        )
    }
    removingGame?.let { id ->
        ConfirmDialog(
            title = "Remove game from event?",
            text = "“${eventGames.firstOrNull { it.id == id }?.name ?: "This game"}” stays in your library, " +
                "but scores recorded for it in this event will be deleted.",
            confirmLabel = "Remove",
            onConfirm = { vm.launch { removeGameFromEvent(eventId, id) } },
            onDismiss = { removingGame = null },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
    )
}

@Composable
private fun TeamRow(team: TeamEntity, canRemove: Boolean, onChange: (TeamEntity) -> Unit, onRemove: () -> Unit) {
    var text by rememberSaveable(team.id) { mutableStateOf(team.name) }
    var showColors by rememberSaveable(team.id) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(Color(team.color)).clickable { showColors = true },
        )
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; if (it.isNotBlank()) onChange(team.copy(name = it.trim())) },
            singleLine = true, label = { Text("Team name") },
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        )
        IconButton(onClick = onRemove, enabled = canRemove) { Icon(Icons.Default.Close, "Remove team") }
    }
    if (showColors) {
        ColorPickerDialog(
            colors = Repository.TEAM_COLORS, current = team.color,
            onPick = { onChange(team.copy(color = it, name = text.trim().ifEmpty { team.name })) },
            onDismiss = { showColors = false },
        )
    }
}
