package ai.lab.remotetextedit.screens.editor

import ai.lab.remotetextedit.ui.components.ErrorNote
import ai.lab.remotetextedit.ui.theme.EditorTypography
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import ai.lab.remotetextedit.ui.appViewModel

/**
 * The editor of one file.
 *
 * The file is shown as plain text. There is no colouring and no folding —
 * what is on the screen is what is in the file.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    profileId: String,
    path: String,
    navController: NavHostController,
) {
    val viewModel = appViewModel(key = "editor-$profileId-$path") { container, savedState ->
        EditorViewModel(container, savedState)
    }
    val state = viewModel.state
    var showFind by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var askToLeave by remember { mutableStateOf(false) }

    val leave = {
        if (state.isDirty) askToLeave = true else navController.popBackStack()
    }

    BackHandler(enabled = true) { leave() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = path.substringAfterLast('/'),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (state.preview) {
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    shape = MaterialTheme.shapes.small,
                                ) {
                                    Text(
                                        text = "reading",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(
                                            horizontal = 6.dp,
                                            vertical = 2.dp,
                                        ),
                                    )
                                }
                            }
                        }
                        Text(
                            text = path,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { leave() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.setPreview(!state.preview) },
                    ) {
                        Icon(
                            imageVector = if (state.preview) {
                                Icons.Filled.Edit
                            } else {
                                Icons.Outlined.Visibility
                            },
                            contentDescription = if (state.preview) {
                                "Go back to editing"
                            } else {
                                "Read the file without editing it"
                            },
                        )
                    }
                    IconButton(
                        onClick = { viewModel.save() },
                        enabled = state.isDirty && !state.saving && !state.preview,
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = "Save")
                    }
                    IconButton(
                        onClick = {
                            showFind = !showFind
                            if (!showFind) viewModel.clearFind()
                        },
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = "Find")
                    }
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "More")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = {
                                Text(if (state.wordWrap) "Do not wrap long lines" else "Wrap long lines")
                            },
                            onClick = {
                                menuOpen = false
                                viewModel.setWordWrap(!state.wordWrap)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Bigger text") },
                            onClick = {
                                menuOpen = false
                                viewModel.setFontSize(state.fontSize + 1)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Smaller text") },
                            onClick = {
                                menuOpen = false
                                viewModel.setFontSize(state.fontSize - 1)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Look again") },
                            onClick = {
                                menuOpen = false
                                viewModel.load()
                            },
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            state.error?.let { message ->
                ErrorNote(message = message, onRetry = { viewModel.load() })
            }

            if (showFind) {
                FindBar(
                    query = viewModel.findQuery,
                    onQueryChange = { viewModel.changeFindQuery(it) },
                    count = viewModel.matchCount,
                    index = viewModel.matchIndex,
                    onNext = { viewModel.findNext() },
                    onPrevious = { viewModel.findPrevious() },
                    onClose = {
                        showFind = false
                        viewModel.clearFind()
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            Box(Modifier.fillMaxSize()) {
                if (state.preview) {
                    // the same plain text, but there is nothing to type into
                    // and no cursor sitting in it.
                    BasicTextField(
                        value = state.value,
                        onValueChange = {},
                        readOnly = true,
                        textStyle = EditorTypography.copy(
                            fontSize = state.fontSize.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(Color.Transparent),
                        maxLines = Int.MAX_VALUE,
                        modifier = Modifier.fillMaxSize(),
                        decorationBox = { inner ->
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surface),
                            ) {
                                Box(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) { inner() }
                            }
                        },
                    )
                } else {
                    BasicTextField(
                        value = state.value,
                        onValueChange = viewModel::onValueChange,
                        textStyle = EditorTypography.copy(
                            fontSize = state.fontSize.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        maxLines = Int.MAX_VALUE,
                        modifier = if (state.wordWrap) {
                            Modifier.fillMaxSize()
                        } else {
                            // the width of the longest line, so the line does not
                            // break, and a scroll bar to get along it.
                            Modifier
                                .horizontalScroll(rememberScrollState())
                                .width(IntrinsicSize.Max)
                        },
                        decorationBox = { inner ->
                            Box(
                                modifier = if (state.wordWrap) {
                                    Modifier
                                        .fillMaxSize()
                                        .background(MaterialTheme.colorScheme.surface)
                                } else {
                                    Modifier.background(MaterialTheme.colorScheme.surface)
                                },
                            ) {
                                Box(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) { inner() }
                            }
                        },
                    )
                }
            }
        }
    }

    if (askToLeave) {
        AlertDialog(
            onDismissRequest = { askToLeave = false },
            title = { Text("There are changes that are not saved") },
            text = { Text("The file on the server is still the old one.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        askToLeave = false
                        navController.popBackStack()
                    },
                ) { Text("Leave it") }
            },
            dismissButton = {
                TextButton(onClick = { askToLeave = false }) { Text("Stay") }
            },
        )
    }
}

@Composable
private fun FindBar(
    query: String,
    onQueryChange: (String) -> Unit,
    count: Int,
    index: Int,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Find") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (count == 0) "none" else "${index + 1} of $count",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            IconButton(onClick = onPrevious, enabled = count > 0) {
                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "The one before")
            }
            IconButton(onClick = onNext, enabled = count > 0) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "The one after")
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close the find bar")
            }
        }
    }
}
