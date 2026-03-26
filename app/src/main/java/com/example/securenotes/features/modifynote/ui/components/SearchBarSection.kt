package com.example.securenotes.features.modifynote.ui.components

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

private val lightColor = Color(0xFFE2E0FC) // Nocturne.onSurface
private val dimColor = Color(0xFFC9C4D5).copy(alpha = 0.5f) // Nocturne.onSurfaceVariant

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

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { newText ->
                    query = newText
                    if (newText.isEmpty()) onClearSearch()
                },
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = TextStyle(color = lightColor),
                placeholder = { Text("Search in note...", color = dimColor) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = {
                            query = ""
                            onClearSearch()
                        }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search", tint = lightColor)
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = lightColor,
                    unfocusedBorderColor = dimColor,
                    cursorColor = lightColor,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
            )

            IconButton(onClick = { onSearch(query) }) {
                Icon(Icons.Default.Search, contentDescription = "Search", tint = lightColor)
            }

            IconButton(onClick = onCancelSearch) {
                Icon(Icons.Default.Close, contentDescription = "Cancel search", tint = lightColor)
            }
        }

        AnimatedVisibility(visible = showSearchNav) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = searchMatchText,
                    modifier = Modifier.weight(1f),
                    color = lightColor,
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(onClick = onSearchPrev) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Previous match", tint = lightColor)
                }
                IconButton(onClick = onSearchNext) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Next match", tint = lightColor)
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Search bar – empty")
@Composable
private fun SearchBarEmptyPreview() {
    MaterialTheme {
        SearchBarSection(
            searchMatchText = "",
            showSearchNav = false,
            onSearch = {}, onSearchNext = {}, onSearchPrev = {},
            onCancelSearch = {}, onClearSearch = {},
        )
    }
}

@Preview(showBackground = true, name = "Search bar – with results")
@Composable
private fun SearchBarWithResultsPreview() {
    MaterialTheme {
        SearchBarSection(
            searchMatchText = "2/5",
            showSearchNav = true,
            onSearch = {}, onSearchNext = {}, onSearchPrev = {},
            onCancelSearch = {}, onClearSearch = {},
        )
    }
}
