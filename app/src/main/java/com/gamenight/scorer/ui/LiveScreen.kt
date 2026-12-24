@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)

package com.gamenight.scorer.ui

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gamenight.scorer.data.EventEntity
import com.gamenight.scorer.data.GameEntity
import com.gamenight.scorer.data.ScoreEntryEntity
import com.gamenight.scorer.data.ScoringType
import com.gamenight.scorer.data.TeamEntity
import com.gamenight.scorer.data.buttons
import com.gamenight.scorer.data.ordinal
import com.gamenight.scorer.data.rankPoints
import com.gamenight.scorer.data.rounds
import com.gamenight.scorer.data.signed
import com.gamenight.scorer.data.type
import com.gamenight.scorer.logic.ScoreCalc
import kotlinx.coroutines.launch

/**
 * The live scoring screen: game name on top (swipe or tap to switch), a timer, one big card
 * per team with quick-score buttons, and Undo / Rules at the bottom.
 */
@Composable
fun LiveScreen(
    vm: MainViewModel,
    eventId: Long,
    onBack: () -> Unit,
    onSetup: () -> Unit,
    onHistory: () -> Unit,
    onBoard: () -> Unit,
) {
    val event by collect(eventId, null as EventEntity?) { vm.repo.dao.observeEvent(eventId) }
    val teams by collect(eventId, emptyList<TeamEntity>()) { vm.repo.dao.observeTeams(eventId) }
    val games by collect(eventId, emptyList<GameEntity>()) { vm.repo.dao.observeEventGames(eventId) }
    val entries by collect(eventId, emptyList<ScoreEntryEntity>()) { vm.repo.dao.observeEntries(eventId) }

    KeepScreenOn()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showRules by rememberSaveable { mutableStateOf(false) }
    val pager = rememberPagerState { games.size }
    val current = games.getOrNull(pager.currentPage.coerceIn(0, maxOf(0, games.lastIndex)))

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(event?.name ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    TextButton(onClick = onHistory) { Text("History") }
                    TextButton(onClick = onBoard) { Text("Scores") }
                },
            )
        },
        bottomBar = {
            if (current != null) {
                BottomActions(
                    enabledUndo = entries.isNotEmpty(),
                    onUndo = {
                        scope.launch {
                            val removed = vm.repo.undoLast(eventId)
                            snackbar.currentSnackbarData?.dismiss()
                            snackbar.showSnackbar(
                                if (removed.isEmpty()) "Nothing to undo" else
                                    "Undid: " + removed.take(2).joinToString(", ") { e ->
                                        "${teams.firstOrNull { it.id == e.teamId }?.name ?: "?"} ${signed(e.points)}"
                                    } + if (removed.size > 2) " …" else "",
                            )
                        }
                    },
                    onRules = { showRules = true },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        if (current == null) {
            Column(Modifier.fillMaxSize().padding(pad).padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("This event has no games yet.", style = MaterialTheme.typography.titleMedium)
                Button(onClick = onSetup, Modifier.padding(top = 16.dp)) { Text("Add games") }
            }
            return@Scaffold
        }

        // Point the countdown timer at the game on screen (does nothing if already set).
        LaunchedEffect(current.id, current.timerSeconds) { vm.timer.setup(current.id, current.timerSeconds) }

        Column(Modifier.fillMaxSize().padding(pad)) {
            GameHeader(games, pager.currentPage.coerceIn(0, games.lastIndex),
                onSelect = { i -> scope.launch { pager.animateScrollToPage(i) } })
            if (current.timerSeconds > 0) TimerBar(vm)

            HorizontalPager(
                state = pager, modifier = Modifier.weight(1f).fillMaxWidth(),
                key = { games.getOrNull(it)?.id ?: it },
            ) { page ->
                games.getOrNull(page)?.let { game ->
                    GamePage(vm, eventId, game, teams, entries)
                }
            }
        }

        if (showRules) {
            ModalBottomSheet(onDismissRequest = { showRules = false }) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
                    Text(current.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Rules", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 12.dp))
                    Text(
                        current.rules.ifBlank { "No rules written yet. Add them in the Game library." },
                        style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp),
                    )
                    Text("Scoring", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 16.dp))
                    Text(scoringSummary(current), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}


/** Bottom bar: Undo and Rules are always one tap away. Lives in the Scaffold so snackbars show above it. */
@Composable
private fun BottomActions(
    enabledUndo: Boolean,
    onUndo: () -> Unit,
    onRules: () -> Unit,
) {
    Surface(tonalElevation = 3.dp) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onUndo, enabled = enabledUndo, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
                Text("Undo last", style = MaterialTheme.typography.titleMedium)
            }
            OutlinedButton(onClick = onRules, modifier = Modifier.weight(1f).heightIn(min = 56.dp)) {
                Text("Rules", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** Keeps the display on while this screen is showing. */
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

/** "◀  Game name (2 of 6)  ▶" — tap the name to jump to any game. */
@Composable
private fun GameHeader(games: List<GameEntity>, index: Int, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onSelect(index - 1) }, enabled = index > 0) { Icon(Icons.Default.KeyboardArrowLeft, "Previous game") }
        Box(Modifier.weight(1f)) {
            TextButton(onClick = { open = true }, Modifier.fillMaxWidth()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(games[index].name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
                    Text("Game ${index + 1} of ${games.size}  ▾", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                games.forEachIndexed { i, g ->
                    DropdownMenuItem(
                        text = { Text("${i + 1}. ${g.name}", fontWeight = if (i == index) FontWeight.Bold else FontWeight.Normal) },
                        onClick = { open = false; onSelect(i) },
                    )
                }
            }
        }
        IconButton(onClick = { onSelect(index + 1) }, enabled = index < games.lastIndex) { Icon(Icons.Default.KeyboardArrowRight, "Next game") }
    }
}

/** Countdown with Start / Pause and Reset. Vibrates and beeps at zero (see [Alerts]). */
@Composable
private fun TimerBar(vm: MainViewModel) {
    val st by vm.timer.state.collectAsState()
    val secs = ((st.remainingMs + 999) / 1000).toInt()
    val finished = st.finished
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                if (finished) "Time's up!" else "%d:%02d".format(secs / 60, secs % 60),
                style = if (finished) MaterialTheme.typography.titleLarge else MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold,
                maxLines = 1,
                color = if (finished) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground,
            )
            LinearProgressIndicator(
                progress = { if (st.totalMs > 0) st.remainingMs.toFloat() / st.totalMs else 0f },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Button(
            onClick = { if (st.running) vm.timer.pause() else vm.timer.start() },
            modifier = Modifier.heightIn(min = 56.dp),
        ) { Text(if (st.running) "Pause" else if (finished) "Restart" else "Start") }
        OutlinedButton(onClick = { vm.timer.reset() }, Modifier.heightIn(min = 56.dp)) { Text("Reset") }
    }
}

/** Everything for one game: round chips, ranking save button, and the team cards. */
@Composable
private fun GamePage(
    vm: MainViewModel,
    eventId: Long,
    game: GameEntity,
    teams: List<TeamEntity>,
    entries: List<ScoreEntryEntity>,
) {
    val rounds = game.rounds
    var roundIdx by rememberSaveable(game.id) { mutableIntStateOf(0) }
    val round = rounds.getOrNull(roundIdx) ?: ""
    val type = game.type

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 320.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (rounds.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Text("Scoring round:", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rounds.forEachIndexed { i, r ->
                            FilterChip(selected = i == roundIdx, onClick = { roundIdx = i }, label = { Text(r, style = MaterialTheme.typography.titleSmall) })
                        }
                    }
                }
            }
        }
        if (type == ScoringType.RANK) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                val picked = teams.count { vm.rankDraft.containsKey(game.id to it.id) }
                val already = entries.any { it.gameId == game.id && it.source == "rank" && it.round == round }
                Column {
                    Text("Pick each team's place, then save the ranking.", style = MaterialTheme.typography.bodyMedium)
                    Button(
                        onClick = {
                            val places = teams.mapNotNull { t -> vm.rankDraft[game.id to t.id]?.let { t.id to it } }.toMap()
                            vm.launch { saveRanking(eventId, game, round, places) }
                            teams.forEach { vm.rankDraft.remove(game.id to it.id) }
                        },
                        enabled = picked > 0,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(top = 6.dp),
                    ) { Text(if (already) "Save ranking (replaces the saved one)" else "Save ranking", style = MaterialTheme.typography.titleMedium) }
                }
            }
        }
        items(teams, key = { it.id }) { team ->
            TeamCard(vm, eventId, game, team, entries, round, rounds, teams.size)
        }
    }
}

/** One big, team-coloured card: total for this game plus the scoring controls for the game's type. */
@Composable
private fun TeamCard(
    vm: MainViewModel,
    eventId: Long,
    game: GameEntity,
    team: TeamEntity,
    entries: List<ScoreEntryEntity>,
    round: String,
    rounds: List<String>,
    teamCount: Int,
) {
    val bg = Color(team.color)
    val fg = onColorFor(bg)
    val total = ScoreCalc.total(entries, team.id, gameId = game.id)
    val btnColors = ButtonDefaults.buttonColors(containerColor = fg, contentColor = bg)
    val btnMod = Modifier.heightIn(min = 56.dp)

    Surface(shape = RoundedCornerShape(20.dp), color = bg, contentColor = fg) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(team.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(total.toString(), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.ExtraBold)
            }
            if (rounds.isNotEmpty()) {
                Text(
                    rounds.joinToString("  ·  ") { "$it ${ScoreCalc.total(entries, team.id, game.id, it)}" },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            when (game.type) {
                ScoringType.TAP -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    game.buttons.forEach { b ->
                        Button(
                            onClick = { vm.launch { addScore(eventId, game.id, team.id, b.points, b.label, round, "tap") } },
                            colors = btnColors, modifier = btnMod,
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        ) { Text("${b.label}  ${signed(b.points)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    }
                }

                ScoringType.RANK -> {
                    val table = game.rankPoints
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..teamCount).forEach { place ->
                            val key = game.id to team.id
                            ChoiceChip(
                                text = "${ordinal(place)} · ${ScoreCalc.pointsForPlace(table, place)}",
                                selected = vm.rankDraft[key] == place, fg = fg, bg = bg,
                                onClick = { if (vm.rankDraft[key] == place) vm.rankDraft.remove(key) else vm.rankDraft[key] = place },
                            )
                        }
                    }
                }

                ScoringType.COUNT -> {
                    var text by rememberSaveable(team.id, game.id) { mutableStateOf("") }
                    val n = text.toIntOrNull() ?: 0
                    Text(game.countLabel, style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { text = (n - 1).coerceAtLeast(0).toString() }, colors = btnColors, modifier = btnMod) { Text("−", style = MaterialTheme.typography.headlineSmall) }
                        OutlinedTextField(
                            value = text, onValueChange = { text = it.filter(Char::isDigit).take(5) },
                            singleLine = true, placeholder = { Text("0", color = fg.copy(alpha = 0.6f)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = fieldColorsOn(fg), textStyle = MaterialTheme.typography.headlineSmall.copy(textAlign = TextAlign.Center),
                            modifier = Modifier.weight(1f),
                        )
                        Button(onClick = { text = (n + 1).toString() }, colors = btnColors, modifier = btnMod) { Text("+", style = MaterialTheme.typography.headlineSmall) }
                    }
                    Button(
                        onClick = { vm.launch { addCountScore(eventId, game, team.id, n, round) }; text = "" },
                        enabled = n > 0, colors = btnColors,
                        modifier = btnMod.fillMaxWidth(),
                    ) { Text("Add $n × ${game.pointsPerItem} = ${signed(n * game.pointsPerItem)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                }

                ScoringType.MANUAL -> {
                    var text by rememberSaveable(team.id, game.id) { mutableStateOf("") }
                    val n = text.toIntOrNull() ?: 0
                    OutlinedTextField(
                        value = text, onValueChange = { text = it.filter(Char::isDigit).take(6) },
                        singleLine = true, label = { Text("Points") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColorsOn(fg), modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { vm.launch { addScore(eventId, game.id, team.id, n, "Manual", round, "manual") }; text = "" },
                            enabled = n > 0, colors = btnColors, modifier = btnMod.weight(1f),
                        ) { Text("+ Add", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                        Button(
                            onClick = { vm.launch { addScore(eventId, game.id, team.id, -n, "Manual", round, "manual") }; text = "" },
                            enabled = n > 0, colors = btnColors, modifier = btnMod.weight(1f),
                        ) { Text("− Subtract", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}
