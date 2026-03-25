package com.example.securenotes.features.main.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun MainMenuFab(
    expanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    onAddNote: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    Box {
        FloatingActionButton(onClick = { onExpandChange(true) }) {
            Icon(Icons.Default.MoreVert, contentDescription = "More options")
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandChange(false) },
        ) {
            DropdownMenuItem(
                text = { Text("Search") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                onClick = {
                    onExpandChange(false)
                    onOpenSearch()
                },
            )
            DropdownMenuItem(
                text = { Text("Add note") },
                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                onClick = {
                    onExpandChange(false)
                    onAddNote()
                },
            )
        }
    }
}
