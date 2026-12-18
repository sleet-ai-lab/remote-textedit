package ai.lab.remotetextedit.screens.stars

import ai.lab.remotetextedit.data.model.StarEntry
import ai.lab.remotetextedit.ui.components.EmptyState
import ai.lab.remotetextedit.ui.navigation.Routes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import ai.lab.remotetextedit.core.AppContainer
import ai.lab.remotetextedit.ui.appViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel

/**
 * The stars of every server.
 */
class StarsViewModel(
    private val container: AppContainer,
    @Suppress("unused") savedState: SavedStateHandle,
) : ViewModel() {

    val stars = container.starRepository.stars

    val profiles = container.profileRepository.profiles

    fun remove(id: String) = container.starRepository.remove(id)
}

/**
 * The list of starred files and folders.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StarsScreen(navController: NavHostController) {
    val viewModel = appViewModel { container, savedState ->
        StarsViewModel(container, savedState)
    }
    val stars by viewModel.stars.collectAsStateWithLifecycle()
    val profiles by viewModel.profiles.collectAsStateWithLifecycle()

    val grouped = profiles.mapNotNull { profile ->
        val entries = stars.filter { it.profileId == profile.id }
        if (entries.isEmpty()) null else profile to entries.sortedBy { it.name.lowercase() }
    }.toList()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Stars") }) },
    ) { padding ->
        if (grouped.isEmpty()) {
            Column(Modifier.padding(padding)) {
                EmptyState(
                    icon = Icons.Outlined.StarOutline,
                    title = "Nothing is starred",
                    message = "Put a star on a file or a folder in the browser and it will " +
                        "be waiting here.",
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(bottom = 32.dp),
            ) {
                grouped.forEach { (profile, entries) ->
                    item(key = "header-${profile.id}") {
                        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp)) {
                            Text(
                                text = profile.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "${profile.username}@${profile.endpoint}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(entries, key = { it.id }) { entry ->
                        StarRow(
                            entry = entry,
                            onOpen = {
                                if (entry.isDirectory) {
                                    navController.navigate(Routes.browser(profile.id, entry.path))
                                } else {
                                    navController.navigate(Routes.editor(profile.id, entry.path))
                                }
                            },
                            onRemove = { viewModel.remove(entry.id) },
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 72.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StarRow(
    entry: StarEntry,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (entry.isDirectory) Icons.Filled.Folder else Icons.Outlined.InsertDriveFile,
            contentDescription = null,
            tint = if (entry.isDirectory) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(20.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = entry.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = entry.path,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = "Take the star away",
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
