@file:OptIn(ExperimentalMaterial3Api::class)

package com.gamenight.scorer.ui

import androidx.compose.ui.text.style.TextAlign
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gamenight.scorer.data.EventEntity

/** Home: the list of events, a "New event" button, and the backup / theme menu. */
@Composable
fun HomeScreen(
    vm: MainViewModel,
    onOpenEvent: (Long) -> Unit,
    onSetupEvent: (Long) -> Unit,
    onBoard: (Long) -> Unit,
    onLibrary: () -> Unit,
) {
    val events by collect(Unit, emptyList<EventEntity>()) { vm.repo.dao.observeEvents() }
    val snackbar = remember { SnackbarHostState() }
    var menuOpen by remember { mutableStateOf(false) }
    var showNew by rememberSaveable { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingImport by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    // Android's file pickers (work offline, no permissions needed).
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportBackup(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingImport = uri.toString()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Game Night Scorer", fontWeight = FontWeight.Bold) },
                actions = {
                    TextButton(onClick = onLibrary) { Text("Games") }
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "More") }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Save backup (JSON)") },
                            onClick = { menuOpen = false; exportLauncher.launch("game-night-backup.json") },
                        )
                        DropdownMenuItem(
                            text = { Text("Restore backup") },
                            onClick = { menuOpen = false; importLauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
                        )
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Dark theme", Modifier.weight(1f))
                                    Switch(checked = vm.darkTheme, onCheckedChange = { vm.updateDarkTheme(it) })
                                }
                            },
                            onClick = { vm.updateDarkTheme(!vm.darkTheme) },
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showNew = true },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("New event") },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        if (events.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(pad).padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("No events yet", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Tap “New event” to start your first game night.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(pad),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(events, key = { it.id }) { ev ->
                    EventCard(
                        ev,
                        onOpen = { onOpenEvent(ev.id) },
                        onSetup = { onSetupEvent(ev.id) },
                        onBoard = { onBoard(ev.id) },
                        onRename = { renaming = ev.id },
                        onDelete = { deleting = ev.id },
                    )
                }
            }
        }
    }

    if (showNew) {
        TextInputDialog(
            title = "New event", initial = "Game Night", label = "Event name", confirmLabel = "Create",
            onConfirm = { name -> vm.createEvent(name) { id -> onSetupEvent(id) } },
            onDismiss = { showNew = false },
        )
    }
    renaming?.let { id ->
        TextInputDialog(
            title = "Rename event", initial = events.firstOrNull { it.id == id }?.name ?: "",
            label = "Event name", confirmLabel = "Save",
            onConfirm = { name -> vm.launch { renameEvent(id, name) } },
            onDismiss = { renaming = null },
        )
    }
    deleting?.let { id ->
        val ev = events.firstOrNull { it.id == id }
        ConfirmDialog(
            title = "Delete event?",
            text = "“${ev?.name ?: "This event"}” and all of its teams and scores will be deleted. This cannot be undone.",
            onConfirm = { vm.launch { deleteEvent(id) } },
            onDismiss = { deleting = null },
        )
    }
    pendingImport?.let { uriText ->
        ConfirmDialog(
            title = "Restore backup?",
            text = "This REPLACES all events, scores and games currently in the app with the contents of the backup file.",
            confirmLabel = "Restore",
            onConfirm = { vm.importBackup(android.net.Uri.parse(uriText)) },
            onDismiss = { pendingImport = null },
        )
    }
}

@Composable
private fun EventCard(
    ev: EventEntity,
    onOpen: () -> Unit,
    onSetup: () -> Unit,
    onBoard: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Card(onClick = onOpen, Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 20.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(ev.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(formatDate(ev.dateMillis), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onOpen) { Text("Open") }
            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Event options") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Leaderboard") }, onClick = { menu = false; onBoard() })
                DropdownMenuItem(text = { Text("Set up teams & games") }, onClick = { menu = false; onSetup() })
                DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; onRename() })
                DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; onDelete() })
            }
        }
    }
}
