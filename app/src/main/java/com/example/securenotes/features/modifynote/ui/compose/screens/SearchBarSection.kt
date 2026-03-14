package com.example.securenotes.features.modifynote.ui.compose.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme

@Composable
fun SearchBarSection(
    searchMatchText: String,
    showSearchNav: Boolean,
    onSearch: (String) -> Unit,
    onSearchNext: () -> Unit,
    onSearchPrev: () -> Unit,
    onCancelSearch: () -> Unit,
    onClearSearch: () -> Unit,
) {
    var query by remember { mutableStateOf("") }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { newText ->
                query = newText
                if (newText.isEmpty()) onClearSearch()
            },
            modifier = Modifier.weight(1f),
            singleLine = true,
            placeholder = { Text("Search in note...") },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = {
                        query = ""
                        onClearSearch()
                    }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch(query) })
        )

        IconButton(onClick = { onSearch(query) }) {
            Icon(Icons.Default.Search, contentDescription = "Search")
        }

        IconButton(onClick = onCancelSearch) {
            Icon(Icons.Default.Close, contentDescription = "Cancel search")
        }
    }

    AnimatedVisibility(visible = showSearchNav) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = searchMatchText, modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(onClick = onSearchPrev) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Previous match")
            }
            IconButton(onClick = onSearchNext) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Next match")
            }
        }
    }
}

@Preview(showBackground = true, name = "Search bar – empty")
@Composable
private fun SearchBarEmptyPreview() {
    MaterialTheme {
        Column {
            SearchBarSection(
                searchMatchText = "",
                showSearchNav = false,
                onSearch = {}, onSearchNext = {}, onSearchPrev = {},
                onCancelSearch = {}, onClearSearch = {},
            )
        }
    }
}

@Preview(showBackground = true, name = "Search bar – with results")
@Composable
private fun SearchBarWithResultsPreview() {
    MaterialTheme {
        Column {
            SearchBarSection(
                searchMatchText = "2/5",
                showSearchNav = true,
                onSearch = {}, onSearchNext = {}, onSearchPrev = {},
                onCancelSearch = {}, onClearSearch = {},
            )
        }
    }
}
