package com.example.securenotes.features.home.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import kotlinx.coroutines.launch

/** Titles of the tabs, in the order of [HomeTab]. */
private val tabs = listOf("All", "Recent", "Reminders", "Recordings")

@Composable
fun HomeScreen() {
    val navigationViewModel = LocalNavigationViewModel.current
    val pagerState = rememberPagerState(initialPage = 0) { tabs.size }
    val coroutineScope = rememberCoroutineScope()
    val currentTab = HomeTab.values()[pagerState.currentPage]
    var isNewReminderRequested by remember { mutableStateOf(false) }

    // A reminder's notification asks for the Reminders tab.
    val requestedTab by navigationViewModel.requestedHomeTab.collectAsStateWithLifecycle()
    LaunchedEffect(requestedTab) {
        requestedTab?.let { tab ->
            pagerState.scrollToPage(tab.ordinal)
            navigationViewModel.onHomeTabShown()
        }
    }

    Scaffold(
        containerColor = Nocturne.surface,
        floatingActionButton = {
            // "+" adds what the tab lists. Recordings are made inside a note, so that tab has none.
            if (currentTab != HomeTab.RECORDINGS) {
                val addsReminder = currentTab == HomeTab.REMINDERS
                FloatingActionButton(
                    onClick = {
                        if (addsReminder) {
                            isNewReminderRequested = true
                        } else {
                            navigationViewModel.navigateTo(Navigation.ToModifyNote(Consts.NO_ID))
                        }
                    },
                    shape = CircleShape,
                    containerColor = Nocturne.inversePrimary,
                    contentColor = Nocturne.onSurface,
                    modifier = Modifier.size(56.dp),
                ) {
                    Icon(Icons.Default.Add, contentDescription = if (addsReminder) "Add reminder" else "Add note")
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
            // Top bar: title + search
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Nocturnal Notes",
                    color = Nocturne.primary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    modifier = Modifier.weight(1f),
                )
                DriveStatusButton(onClick = { navigationViewModel.navigateTo(Navigation.ToBackup) })
                IconButton(onClick = { navigationViewModel.navigateTo(Navigation.ToSearch) }) {
                    Icon(Icons.Default.Search, contentDescription = "Search", tint = Nocturne.primary)
                }
            }

            // Pill segmented tabs — centered
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Nocturne.surfaceContainerLow)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    tabs.forEachIndexed { index, title ->
                        val isSelected = pagerState.currentPage == index
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .then(
                                    if (isSelected) {
                                        Modifier.background(
                                            Brush.horizontalGradient(
                                                listOf(Nocturne.primary, Nocturne.inversePrimary)
                                            )
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { coroutineScope.launch { pagerState.animateScrollToPage(index) } }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = title,
                                color = if (isSelected) Nocturne.onPrimaryFixed else Nocturne.onSurfaceVariant,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.2.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Pager
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                when (HomeTab.values()[page]) {
                    HomeTab.ALL -> AllNotesScreen()
                    HomeTab.RECENT -> RecentScreen()
                    HomeTab.REMINDERS -> RemindersScreen(
                        isNewReminderRequested = isNewReminderRequested,
                        onNewReminderHandled = { isNewReminderRequested = false },
                    )
                    HomeTab.RECORDINGS -> AllRecordingsScreen()
                }
            }
        }
    }
}
