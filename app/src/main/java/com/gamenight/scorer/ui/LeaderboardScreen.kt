@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.gamenight.scorer.ui

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gamenight.scorer.data.EventEntity
import com.gamenight.scorer.data.GameEntity
import com.gamenight.scorer.data.ScoreEntryEntity
import com.gamenight.scorer.data.TeamEntity
import com.gamenight.scorer.logic.Export
import com.gamenight.scorer.logic.ScoreCalc

/** Overall ranking, bar chart, per-game table, share buttons and the "Reveal winner" screen. */
@Composable
fun LeaderboardScreen(vm: MainViewModel, eventId: Long, onBack: () -> Unit) {
    val event by collect(eventId, null as EventEntity?) { vm.repo.dao.observeEvent(eventId) }
    val teams by collect(eventId, emptyList<TeamEntity>()) { vm.repo.dao.observeTeams(eventId) }
    val games by collect(eventId, emptyList<GameEntity>()) { vm.repo.dao.observeEventGames(eventId) }
    val entries by collect(eventId, emptyList<ScoreEntryEntity>()) { vm.repo.dao.observeEntries(eventId) }
    val context = LocalContext.current
    var reveal by rememberSaveable { mutableStateOf(false) }

    val standings = ScoreCalc.standings(teams, entries)
    val maxTotal = maxOf(1, standings.maxOfOrNull { it.total } ?: 1)
    val eventName = event?.name ?: "Game night"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Leaderboard") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = { reveal = true }, enabled = standings.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().height(60.dp),
            ) { Text("🏆  Reveal winner", style = MaterialTheme.typography.titleMedium) }

            // ---- Ranked list with bars (the simple bar chart) ----
            standings.forEach { s ->
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${s.rank}", Modifier.width(32.dp), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Box(Modifier.size(16.dp).clip(CircleShape).background(Color(s.team.color)))
                        Text(s.team.name, Modifier.weight(1f).padding(start = 10.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(s.total.toString(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    }
                    Box(Modifier.fillMaxWidth().padding(top = 6.dp).height(18.dp).clip(RoundedCornerShape(9.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                        val fraction = (maxOf(0, s.total).toFloat() / maxTotal)
                        if (fraction > 0f) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).clip(RoundedCornerShape(9.dp)).background(Color(s.team.color)))
                        }
                    }
                }
            }

            // ---- Per-game breakdown table ----
            Text("Points per game", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
            Column(Modifier.horizontalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("Team", Modifier.width(110.dp), fontWeight = FontWeight.Bold)
                    games.forEach { g ->
                        Text(g.name, Modifier.width(96.dp).padding(horizontal = 4.dp), fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 3, lineHeight = 14.sp)
                    }
                    Text("Total", Modifier.width(64.dp), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                }
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                standings.forEach { s ->
                    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.width(110.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(12.dp).clip(CircleShape).background(Color(s.team.color)))
                            Text(s.team.name, Modifier.padding(start = 6.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        games.forEach { g ->
                            Text(ScoreCalc.total(entries, s.team.id, g.id).toString(), Modifier.width(96.dp), textAlign = TextAlign.Center)
                        }
                        Text(s.total.toString(), Modifier.width(64.dp), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                }
            }

            // ---- Share (Android share sheet; works offline) ----
            Text("Share results", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    Export.shareCsv(context, eventName, Export.buildCsv(eventName, teams, games, entries))
                }) { Text("Share as CSV") }
                OutlinedButton(onClick = {
                    val date = event?.let { formatDate(it.dateMillis) } ?: ""
                    Export.shareImage(context, eventName, Export.renderLeaderboard(eventName, date, standings))
                }) { Text("Share as image") }
            }
        }
    }

    if (reveal) WinnerReveal(ScoreCalc.winners(standings), onClose = { reveal = false })
}

/** Full-screen winner announcement with confetti. Shows several names if the top score is tied. */
@Composable
private fun WinnerReveal(winners: List<ScoreCalc.Standing>, onClose: () -> Unit) {
    if (winners.isEmpty()) return
    val bg = Color(winners.first().team.color)
    val fg = onColorFor(bg)
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(bg)) {
            Confetti()
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("🏆", fontSize = 96.sp)
                Text(if (winners.size > 1) "It's a tie!" else "The winner is", color = fg, style = MaterialTheme.typography.headlineMedium)
                Text(
                    winners.joinToString(" & ") { it.team.name }, color = fg, textAlign = TextAlign.Center,
                    fontSize = 52.sp, lineHeight = 58.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(vertical = 12.dp),
                )
                Text("${winners.first().total} points", color = fg, style = MaterialTheme.typography.headlineMedium)
                Button(
                    onClick = onClose, modifier = Modifier.padding(top = 40.dp).height(56.dp),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = fg, contentColor = bg),
                ) { Text("Close", style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}
