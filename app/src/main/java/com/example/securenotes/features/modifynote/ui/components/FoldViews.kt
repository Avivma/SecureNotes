package com.example.securenotes.features.modifynote.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.securenotes.R
import com.example.securenotes.features.modifynote.ui.FoldTitleViewModel
import com.example.securenotes.features.modifynote.ui.editor.fold.FoldHeader
import com.example.securenotes.shared.ui.components.AppDropdownMenu
import com.example.securenotes.shared.ui.components.AppMenuDivider
import com.example.securenotes.shared.ui.components.AppMenuItem
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import com.example.securenotes.shared.ui.theme.Nocturne
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** What can be done with a folded part from its short line. */
class FoldActions(
    val onToggle: () -> Unit,
    val onRename: () -> Unit,
    val onAiTitle: () -> Unit,
    val onUnfold: () -> Unit,
    val onDelete: () -> Unit,
)

/**
 * The short line of a folded part, shown in the note's text in place of the
 * part (closed) or above it (open). A tap opens or closes the part; a long
 * press opens its menu.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FoldHeaderItem(header: FoldHeader, actions: FoldActions) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val turn by animateFloatAsState(if (header.isOpen) 180f else 0f, label = "arrow")
    val isOutlined = isMenuOpen || header.isMarked
    val shape = RoundedCornerShape(16.dp)

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(shape)
                .background(Nocturne.surfaceContainerHigh)
                .border(2.dp, if (isOutlined) Nocturne.primary else androidx.compose.ui.graphics.Color.Transparent, shape)
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = if (header.isOpen) "Hide the full text" else "Show the full text",
                    onLongClickLabel = "More",
                    onLongClick = { isMenuOpen = true },
                    onClick = actions.onToggle,
                )
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = header.title.ifEmpty { "Folded text" },
                color = if (header.isOpen) Nocturne.primary else Nocturne.onSurface,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(if (header.isOpen) Nocturne.primary else Nocturne.surfaceContainerHighest, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = if (header.isOpen) Nocturne.onPrimaryFixed else Nocturne.primary,
                        modifier = Modifier.rotate(turn),
                    )
                }
            }
        }
        AppDropdownMenu(isOpen = isMenuOpen, onDismiss = { isMenuOpen = false }) {
            val close = { isMenuOpen = false }
            AppMenuItem("Rename", rememberVectorPainter(Icons.Default.Edit), close, onClick = actions.onRename)
            AppMenuItem("AI title", painterResource(R.drawable.ic_ai), close, onClick = actions.onAiTitle)
            AppMenuItem("Unfold", painterResource(R.drawable.ic_fold), close, onClick = actions.onUnfold)
            AppMenuDivider()
            AppMenuItem("Delete", rememberVectorPainter(Icons.Default.Delete), close, Nocturne.error, onClick = actions.onDelete)
        }
    }
}

private enum class TitlePhase { TYPE, ASK_TO_SEND, WAITING }

/**
 * Asks for the short line of a folded part. It opens with a line to start from
 * marked, so typing replaces it and one tap on the button keeps it. "Suggest
 * with AI" sends [textToTitle] to the AI service, after asking each time.
 *
 * @param firstWords the first words of the text, to fall back on.
 * @param isRename the fold exists already: the button says Save.
 * @param startWithAi go straight to asking the AI service ("AI title" in the fold's menu).
 */
@Composable
fun FoldTitleDialog(
    initialTitle: String,
    firstWords: String,
    textToTitle: String,
    isRename: Boolean,
    startWithAi: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    viewModel: FoldTitleViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf(TitlePhase.TYPE) }
    var title by remember { mutableStateOf(TextFieldValue(initialTitle, TextRange(0, initialTitle.length))) }
    var isFromAi by remember { mutableStateOf(false) }
    var waiting by remember { mutableStateOf<Job?>(null) }

    fun askAi() {
        val whyNot = viewModel.whyNotAvailable
        if (whyNot != null) ToastHandler.toast(context, whyNot) else phase = TitlePhase.ASK_TO_SEND
    }
    fun send() {
        phase = TitlePhase.WAITING
        val notLike = if (isFromAi) title.text else ""
        waiting = scope.launch {
            val result = viewModel.suggest(textToTitle, notLike)
            result.onSuccess {
                title = TextFieldValue(it, TextRange(it.length))
                isFromAi = true
            }.onFailure { ToastHandler.toast(context, it.message ?: "Something went wrong") }
            phase = TitlePhase.TYPE
        }
    }
    fun stopWaiting() {
        waiting?.cancel()
        phase = TitlePhase.TYPE
    }
    fun confirm() = onConfirm(title.text.trim().ifEmpty { firstWords })

    LaunchedEffect(Unit) { if (startWithAi) askAi() }

    when (phase) {
        TitlePhase.TYPE -> {
            val focusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) { focusRequester.requestFocus() }
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = Nocturne.surfaceContainerHigh,
                title = { Text("Short line for the folded text", color = Nocturne.onSurface, fontSize = 18.sp) },
                text = {
                    Column {
                        OutlinedTextField(
                            value = title,
                            onValueChange = {
                                if (it.text != title.text) isFromAi = false
                                title = it
                            },
                            maxLines = 2,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { confirm() }),
                            trailingIcon = {
                                IconButton(onClick = { title = TextFieldValue("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear", tint = Nocturne.onSurfaceVariant)
                                }
                            },
                            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Nocturne.onSurface,
                                unfocusedTextColor = Nocturne.onSurface,
                                focusedBorderColor = if (isFromAi) Nocturne.tertiary else Nocturne.primary,
                                unfocusedBorderColor = Nocturne.outline,
                                cursorColor = Nocturne.primary,
                            ),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = when {
                                isFromAi -> "Suggested by Gemini. You can change it."
                                isRename -> "Type a new short line for this folded part."
                                else -> "Taken from the first words, so you can type over it."
                            },
                            color = Nocturne.onSurfaceVariant,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { askAi() }) {
                                Icon(
                                    painterResource(R.drawable.ic_ai),
                                    contentDescription = null,
                                    tint = Nocturne.tertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    if (isFromAi) "  Try again" else "  Suggest with AI",
                                    color = Nocturne.tertiary,
                                )
                            }
                            if (isFromAi) {
                                TextButton(onClick = {
                                    title = TextFieldValue(firstWords, TextRange(0, firstWords.length))
                                    isFromAi = false
                                }) { Text("First words", color = Nocturne.onSurfaceVariant) }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { confirm() }) { Text(if (isRename) "Save" else "Fold", color = Nocturne.primary) }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = Nocturne.onSurfaceVariant) }
                },
            )
        }

        TitlePhase.ASK_TO_SEND -> AlertDialog(
            onDismissRequest = { phase = TitlePhase.TYPE },
            containerColor = Nocturne.surfaceContainerHigh,
            title = { Text("Send this text to Gemini?", color = Nocturne.onSurface, fontSize = 18.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "The text of this folded part goes to Google's Gemini, which writes the short line. " +
                            "The rest of the note stays on this phone.",
                        color = Nocturne.onSurfaceVariant,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                    )
                    Text(
                        "\u201C" + excerptOf(textToTitle) + "\u201D",
                        color = Nocturne.onSurface,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Nocturne.surfaceContainerHighest, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                    )
                }
            },
            confirmButton = { TextButton(onClick = { send() }) { Text("Send", color = Nocturne.primary) } },
            dismissButton = {
                TextButton(onClick = { phase = TitlePhase.TYPE }) { Text("Not now", color = Nocturne.onSurfaceVariant) }
            },
        )

        TitlePhase.WAITING -> AlertDialog(
            onDismissRequest = { stopWaiting() },
            containerColor = Nocturne.surfaceContainerHigh,
            title = { Text("Short line for the folded text", color = Nocturne.onSurface, fontSize = 18.sp) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = Nocturne.tertiary, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    Text("Gemini is writing a short line\u2026", color = Nocturne.onSurfaceVariant, fontSize = 14.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { stopWaiting() }) { Text("Type it myself", color = Nocturne.primary) }
            },
        )
    }
}

/** The start and the end of a long text, so it is seen what is sent without filling the screen. */
private fun excerptOf(text: String): String {
    val oneLine = text.replace(Regex("\\s+"), " ").trim()
    return if (oneLine.length <= EXCERPT_START + EXCERPT_END + 5) oneLine
    else oneLine.take(EXCERPT_START).trimEnd() + " \u2026 " + oneLine.takeLast(EXCERPT_END).trimStart()
}

private const val EXCERPT_START = 110
private const val EXCERPT_END = 40

@Preview(showBackground = true, backgroundColor = 0xFF16162B)
@Composable
private fun FoldHeaderPreview() {
    val none = FoldActions({}, {}, {}, {}, {})
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(12.dp)) {
        FoldHeaderItem(FoldHeader(0, "Apartment: key, wifi, quiet hours", isOpen = false, isMarked = false), none)
        FoldHeaderItem(FoldHeader(1, "Open one", isOpen = true, isMarked = false), none)
        FoldHeaderItem(FoldHeader(2, "Marked by a backspace", isOpen = false, isMarked = true), none)
    }
}
