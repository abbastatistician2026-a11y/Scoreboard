package com.gamenight.scorer.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gamenight.scorer.data.AppDatabase
import com.gamenight.scorer.data.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * One ViewModel shared by all screens. It owns the database access, the countdown timer
 * and a few things that must survive screen rotation.
 */
class MainViewModel(app: Application) : AndroidViewModel(app) {
    val repo = Repository(AppDatabase.get(app))
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Dark theme is the default. */
    var darkTheme by mutableStateOf(prefs.getBoolean("dark", true))
        private set

    fun updateDarkTheme(value: Boolean) {
        darkTheme = value
        prefs.edit().putBoolean("dark", value).apply()
    }

    /** Rank scoring: the places picked on screen but not saved yet. Key = (gameId, teamId) -> place. */
    val rankDraft = mutableStateMapOf<Pair<Long, Long>, Int>()

    val timer = TimerController(viewModelScope) { Alerts.timesUp(getApplication()) }

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    /** Short messages for a snackbar (e.g. "Backup saved"). */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        // First launch only: preload the six starter games (they stay editable/deletable).
        viewModelScope.launch {
            if (!prefs.getBoolean("seeded", false)) {
                repo.seedDefaultGames()
                prefs.edit().putBoolean("seeded", true).apply()
            }
        }
    }

    /** Runs a database action in the background: `vm.launch { addTeam(eventId) }` */
    fun launch(block: suspend Repository.() -> Unit) {
        viewModelScope.launch { repo.block() }
    }

    fun createEvent(name: String, onCreated: (Long) -> Unit) {
        viewModelScope.launch { onCreated(repo.createEvent(name)) }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            try {
                val json = repo.exportBackup()
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!
                        .use { it.write(json.toByteArray()) }
                }
                _messages.emit("Backup saved")
            } catch (e: Exception) {
                _messages.emit("Backup failed: ${e.message}")
            }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)!!
                        .use { String(it.readBytes()) }
                }
                repo.importBackup(text)
                _messages.emit("Backup restored")
            } catch (e: Exception) {
                _messages.emit("Could not restore: ${e.message}")
            }
        }
    }
}
