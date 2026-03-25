package com.example.securenotes.features.home.ui.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.securenotes.features.allnotes.ui.screen.AllNotesScreen
import com.example.securenotes.features.home.ui.components.HomeMenuFab
import com.example.securenotes.features.recent.ui.screen.RecentScreen
import com.example.securenotes.navigation.Navigation
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.utils.Consts

private val tabs = listOf("Recent", "All")

@Composable
fun HomeScreen() {
    val navigationViewModel = LocalNavigationViewModel.current
    var menuExpanded by remember { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        floatingActionButton = {
            HomeMenuFab(
                expanded = menuExpanded,
                onExpandChange = { menuExpanded = it },
                onAddNote = { navigationViewModel.navigateTo(Navigation.ToModifyNote(Consts.NO_ID)) },
                onOpenSearch = { navigationViewModel.navigateTo(Navigation.ToSearch) },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title) },
                    )
                }
            }

            when (selectedTab) {
                0 -> RecentScreen()
                1 -> AllNotesScreen()
            }
        }
    }
}
