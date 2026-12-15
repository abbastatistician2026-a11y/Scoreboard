package com.gamenight.scorer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gamenight.scorer.ui.AppNav
import com.gamenight.scorer.ui.GameNightTheme
import com.gamenight.scorer.ui.MainViewModel

/** The app's single activity; every screen is a Compose destination (see AppNav). */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: MainViewModel = viewModel()
            GameNightTheme(dark = vm.darkTheme) {
                Surface(color = MaterialTheme.colorScheme.background) { AppNav() }
            }
        }
    }
}
