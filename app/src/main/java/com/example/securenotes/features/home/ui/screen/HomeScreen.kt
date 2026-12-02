package com.example.securenotes.features.home.ui.screen

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securenotes.R
import com.example.securenotes.features.allnotes.ui.screen.AllNotesScreen
import com.example.securenotes.features.backup.ui.components.DriveStatusButton
import com.example.securenotes.features.recent.ui.screen.RecentScreen
import com.example.securenotes.features.recordings.ui.AllRecordingsScreen
import com.example.securenotes.features.reminder.ui.RemindersScreen
import com.example.securenotes.navigation.HomeTab
import com.example.securenotes.navigation.Navigation
import com.example.securenotes.shared.ui.locals.LocalNavigationViewModel
import com.example.securenotes.shared.ui.theme.Nocturne
import com.example.securenotes.shared.utils.Consts
import com.example.securenotes.shared.utils.SPKeys
import kotlinx.coroutines.launch

/** Names of the places of the home screen, in the order of [HomeTab]. */
private val tabs = listOf("Notes", "Reminders", "Recordings")

/** Where the chosen list of the notes is kept, so it is the same the next time the app opens. */
private const val KEY_NOTES_RECENT_FIRST = "home_notes_recent_first"

@Composable
fun HomeScreen() {
    val navigationViewModel = LocalNavigationViewModel.current
    val pagerState = rememberPagerState(initialPage = 0) { tabs.size }
    val coroutineScope = rememberCoroutineScope()
    val currentTab = HomeTab.values()[pagerState.currentPage]
    var isNewReminderRequested by remember { mutableStateOf(false) }
    var isRecordRequested by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val preferences = remember {
        context.getSharedPreferences(SPKeys.SHARED_PREFERENCES_NAME, Context.MODE_PRIVATE)
    }
    var isRecentFirst by remember { mutableStateOf(preferences.getBoolean(KEY_NOTES_RECENT_FIRST, false)) }

    // A reminder's notification asks for the Reminders place.
    val requestedTab by navigationViewModel.requestedHomeTab.collectAsStateWithLifecycle()
    LaunchedEffect(requestedTab) {
        requestedTab?.let { tab ->
            pagerState.scrollToPage(tab.ordinal)
            navigationViewModel.onHomeTabShown()
        }
    }

    Scaffold(
        containerColor = Nocturne.surface,
        bottomBar = {
            HomeBottomBar(
                current = currentTab,
                onChoose = { tab -> coroutineScope.launch { pagerState.animateScrollToPage(tab.ordinal) } },
            )
        },
        floatingActionButton = {
            // The round button adds what the place lists: a note, a reminder, a recording.
            FloatingActionButton(
                onClick = {
                    when (currentTab) {
                        HomeTab.NOTES -> navigationViewModel.navigateTo(Navigation.ToModifyNote(Consts.NO_ID))
                        HomeTab.REMINDERS -> isNewReminderRequested = true
                        HomeTab.RECORDINGS -> isRecordRequested = true
                    }
                },
                shape = CircleShape,
                containerColor = Nocturne.inversePrimary,
                contentColor = Nocturne.onSurface,
                modifier = Modifier.size(56.dp),
            ) {
                when (currentTab) {
                    HomeTab.NOTES -> Icon(Icons.Default.Add, contentDescription = "Add note")
                    HomeTab.REMINDERS -> Icon(Icons.Default.Add, contentDescription = "Add reminder")
                    HomeTab.RECORDINGS -> Icon(painterResource(R.drawable.ic_mic), contentDescription = "Record")
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Nocturne.surface)
                .padding(innerPadding),
        ) {
            // Top bar: the name of the place, backup, search, settings
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = tabs[currentTab.ordinal],
                    color = Nocturne.primary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    modifier = Modifier.weight(1f),
                )
                DriveStatusButton(onClick = { navigationViewModel.navigateTo(Navigation.ToBackup) })
                IconButton(onClick = { navigationViewModel.navigateTo(Navigation.ToSearch) }) {
                    Icon(Icons.Default.Search, contentDescription = "Search", tint = Nocturne.primary)
                }
                IconButton(onClick = { navigationViewModel.navigateTo(Navigation.ToSettings) }) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Nocturne.primary)
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                when (HomeTab.values()[page]) {
                    HomeTab.NOTES -> Column(modifier = Modifier.fillMaxSize()) {
                        NotesOrderChips(
                            isRecentFirst = isRecentFirst,
                            onChoose = { recentFirst ->
                                isRecentFirst = recentFirst
                                preferences.edit().putBoolean(KEY_NOTES_RECENT_FIRST, recentFirst).apply()
                            },
                        )
                        if (isRecentFirst) RecentScreen() else AllNotesScreen()
                    }
                    HomeTab.REMINDERS -> RemindersScreen(
                        isNewReminderRequested = isNewReminderRequested,
                        onNewReminderHandled = { isNewReminderRequested = false },
                    )
                    HomeTab.RECORDINGS -> AllRecordingsScreen(
                        isRecordRequested = isRecordRequested,
                        onRecordHandled = { isRecordRequested = false },
                    )
                }
            }
        }
    }
}

/** What the Notes place lists: every note in the order the user gave them (favorites, dragging), or the last few notes that were opened. */
@Composable
private fun NotesOrderChips(isRecentFirst: Boolean, onChoose: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OrderChip("All", isChosen = !isRecentFirst, onClick = { onChoose(false) })
        OrderChip("Recently opened", isChosen = isRecentFirst, onClick = { onChoose(true) })
    }
}

@Composable
private fun OrderChip(text: String, isChosen: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (isChosen) Nocturne.inversePrimary else Nocturne.surfaceContainerLow)
            .selectable(selected = isChosen, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (isChosen) Nocturne.onSurface else Nocturne.onSurfaceVariant,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/** The three places of the home screen, at the bottom, where the thumb is. */
@Composable
private fun HomeBottomBar(current: HomeTab, onChoose: (HomeTab) -> Unit) {
    NavigationBar(containerColor = Nocturne.surfaceContainerLow) {
        HomeTab.values().forEach { tab ->
            NavigationBarItem(
                selected = tab == current,
                onClick = { onChoose(tab) },
                icon = {
                    Icon(
                        painter = when (tab) {
                            HomeTab.NOTES -> painterResource(R.drawable.ic_notes)
                            HomeTab.REMINDERS -> rememberVectorPainter(Icons.Default.Notifications)
                            HomeTab.RECORDINGS -> painterResource(R.drawable.ic_mic)
                        },
                        contentDescription = null,
                    )
                },
                label = { Text(tabs[tab.ordinal], maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Nocturne.onSurface,
                    selectedTextColor = Nocturne.onSurface,
                    indicatorColor = Nocturne.inversePrimary,
                    unselectedIconColor = Nocturne.onSurfaceVariant,
                    unselectedTextColor = Nocturne.onSurfaceVariant,
                ),
            )
        }
    }
}
