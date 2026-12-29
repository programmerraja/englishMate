package com.englishmate.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.englishmate.app.data.VocabStore
import com.englishmate.app.ui.FlashcardsScreen
import com.englishmate.app.ui.LibraryScreen
import com.englishmate.app.ui.QuickAddActivity
import com.englishmate.app.ui.SettingsScreen
import com.englishmate.app.ui.theme.EnglishMateTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        VocabStore.load(this)
        setContent {
            EnglishMateTheme {
                EnglishMateApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        VocabStore.load(this)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EnglishMateApp() {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val titles = listOf("Library", "Flashcards", "Settings")

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("EnglishMate · ${titles[selectedTab]}") })
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    context.startActivity(Intent(context, QuickAddActivity::class.java))
                },
            ) {
                Icon(Icons.Default.Search, contentDescription = "Quick Lookup")
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Book, contentDescription = null) },
                    label = { Text("Library") },
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Style, contentDescription = null) },
                    label = { Text("Flashcards") },
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text("Settings") },
                )
            }
        },
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            when (selectedTab) {
                0 -> LibraryScreen()
                1 -> FlashcardsScreen()
                2 -> SettingsScreen()
            }
        }
    }
}
