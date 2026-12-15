@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.gamenight.scorer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gamenight.scorer.data.ScoringType
import com.gamenight.scorer.data.ordinal

/** Create or edit one game: name, rules, timer, scoring type and its options, rounds. */
@Composable
fun GameEditScreen(onClose: () -> Unit) {
    val vm: GameEditViewModel = viewModel()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (vm.gameId == 0L) "New game" else "Edit game") },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Cancel") } },
                actions = { TextButton(onClick = { vm.save(onClose) }, enabled = vm.loaded) { Text("Save", fontWeight = FontWeight.Bold) } },
            )
        },
    ) { pad ->
        if (!vm.loaded) return@Scaffold
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(vm.name, { vm.name = it }, label = { Text("Game name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                vm.rules, { vm.rules = it }, label = { Text("Rules (shown in the Rules sheet)") },
                minLines = 3, modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                vm.timer, { vm.timer = it.filter(Char::isDigit).take(5) },
                label = { Text("Timer length in seconds (empty = no timer)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
            )

            Text("How is this game scored?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScoringType.entries.forEach { t ->
                    FilterChip(selected = vm.type == t, onClick = { vm.type = t }, label = { Text(t.label) })
                }
            }
            Text(vm.type.help, color = MaterialTheme.colorScheme.onSurfaceVariant)

            when (vm.type) {
                ScoringType.TAP -> {
                    Text("Quick buttons", fontWeight = FontWeight.Bold)
                    vm.buttons.forEachIndexed { i, b ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                b.label, { vm.buttons[i] = b.copy(label = it) }, label = { Text("Label") },
                                singleLine = true, modifier = Modifier.weight(1f),
                            )
                            SignedNumberField(
                                b.points, { vm.buttons[i] = b.copy(points = it) }, "Points",
                                Modifier.weight(0.6f).padding(start = 8.dp),
                            )
                            IconButton(onClick = { vm.buttons.removeAt(i) }, enabled = vm.buttons.size > 1) {
                                Icon(Icons.Default.Close, "Remove button")
                            }
                        }
                    }
                    OutlinedButton(onClick = { vm.buttons.add(com.gamenight.scorer.ui.ButtonDraft("", "1")) }) { Text("+ Add button") }
                }
                ScoringType.RANK -> {
                    Text("Points for each place", fontWeight = FontWeight.Bold)
                    vm.ranks.forEachIndexed { i, p ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(ordinal(i + 1), Modifier.padding(end = 12.dp).weight(0.4f), fontWeight = FontWeight.Bold)
                            SignedNumberField(p, { vm.ranks[i] = it }, "Points", Modifier.weight(1f))
                            IconButton(onClick = { vm.ranks.removeAt(i) }, enabled = vm.ranks.size > 1) {
                                Icon(Icons.Default.Close, "Remove place")
                            }
                        }
                    }
                    OutlinedButton(onClick = { vm.ranks.add("0") }, enabled = vm.ranks.size < 8) { Text("+ Add place") }
                    Text("Teams placed lower than the table get 0 points.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                ScoringType.COUNT -> {
                    OutlinedTextField(
                        vm.countLabel, { vm.countLabel = it }, label = { Text("What is counted? (e.g. Balls caught)") },
                        singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                    SignedNumberField(vm.perItem, { vm.perItem = it }, "Points per item", Modifier.fillMaxWidth())
                }
                ScoringType.MANUAL -> Text("No options: on the scoring screen you type the points and tap + or −.")
            }

            OutlinedTextField(
                vm.rounds, { vm.rounds = it }, label = { Text("Rounds, separated by commas (optional)") },
                placeholder = { Text("Song, Company, Place") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )

            vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) }
        }
    }
}
