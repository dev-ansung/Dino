package dev.ansung.dino

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import dev.ansung.dino.ui.DinoNavigation
import dev.ansung.dino.ui.DinoScreen
import dev.ansung.dino.ui.theme.DinoTheme

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DinoTheme {
                var currentScreen by remember { mutableStateOf(DinoScreen.Main) }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    topBar = {
                        Column {
                            CenterAlignedTopAppBar(
                                title = { Text("🦖 DinoHub") }
                            )
                            PrimaryTabRow(selectedTabIndex = currentScreen.ordinal) {
                                DinoScreen.entries.forEach { screen ->
                                    Tab(
                                        selected = currentScreen == screen,
                                        onClick = { currentScreen = screen },
                                        text = { Text(screen.title) }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Column(modifier = Modifier.padding(innerPadding)) {
                        DinoNavigation(currentScreen = currentScreen, onScreenSelected = { currentScreen = it })
                    }
                }
            }
        }
    }
}
