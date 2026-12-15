package com.gamenight.scorer.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

/** Screen routes. Event screens receive the event id, the game editor receives the game id (0 = new). */
@Composable
fun AppNav() {
    val nav = rememberNavController()
    val vm: MainViewModel = viewModel()
    val longArg = { name: String -> navArgument(name) { type = NavType.LongType } }

    NavHost(nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                vm,
                onOpenEvent = { nav.navigate("live/$it") },
                onSetupEvent = { nav.navigate("setup/$it") },
                onBoard = { nav.navigate("board/$it") },
                onLibrary = { nav.navigate("library") },
            )
        }
        composable("setup/{eventId}", listOf(longArg("eventId"))) { e ->
            val id = e.arguments!!.getLong("eventId")
            SetupScreen(
                vm, id, onBack = { nav.popBackStack() },
                onStart = { nav.navigate("live/$id") { popUpTo("setup/$id") { inclusive = true } } },
            )
        }
        composable("live/{eventId}", listOf(longArg("eventId"))) { e ->
            val id = e.arguments!!.getLong("eventId")
            LiveScreen(
                vm, id, onBack = { nav.popBackStack() },
                onSetup = { nav.navigate("setup/$id") },
                onHistory = { nav.navigate("history/$id") },
                onBoard = { nav.navigate("board/$id") },
            )
        }
        composable("board/{eventId}", listOf(longArg("eventId"))) { e ->
            LeaderboardScreen(vm, e.arguments!!.getLong("eventId"), onBack = { nav.popBackStack() })
        }
        composable("history/{eventId}", listOf(longArg("eventId"))) { e ->
            HistoryScreen(vm, e.arguments!!.getLong("eventId"), onBack = { nav.popBackStack() })
        }
        composable("library") {
            LibraryScreen(vm, onBack = { nav.popBackStack() }, onEdit = { nav.navigate("game/$it") })
        }
        composable("game/{gameId}", listOf(longArg("gameId"))) {
            GameEditScreen(onClose = { nav.popBackStack() })
        }
    }
}
