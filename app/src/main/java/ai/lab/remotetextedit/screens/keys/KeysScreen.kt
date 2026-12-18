package ai.lab.remotetextedit.screens.keys

import ai.lab.remotetextedit.data.model.SshKeyRecord
import ai.lab.remotetextedit.ui.components.EmptyState
import ai.lab.remotetextedit.ui.navigation.Routes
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import ai.lab.remotetextedit.ui.appViewModel

/**
 * The list of ssh keys the app made.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeysScreen(navController: NavHostController) {
    val viewModel = appViewModel { container, savedState ->
        KeysViewModel(container, savedState)
    }
    val keys by viewModel.keys.collectAsStateWithLifecycle()
    var showGenerate by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Keys") }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showGenerate = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("New key") },
            )
        },
    ) { padding ->
        if (keys.isEmpty()) {
            Column(Modifier.padding(padding)) {
                EmptyState(
                    icon = Icons.Filled.Key,
                    title = "No keys yet",
                    message = "Make a key pair here, then put the public half on the server " +
                        "so the app can log in without a password.",
                    action = {
                        ExtendedFloatingActionButton(
                            onClick = { showGenerate = true },
                            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                            text = { Text("Make a key") },
                        )
                    },
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(keys, key = { it.id }) { record ->
                    KeyCard(
                        record = record,
                        onOpen = { navController.navigate(Routes.keyDetail(record.id)) },
                    )
                }
            }
        }
    }

    if (showGenerate) {
        GenerateKeyDialog(onDismiss = { showGenerate = false })
    }
}

@Composable
private fun KeyCard(record: SshKeyRecord, onOpen: () -> Unit) {
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Key,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = record.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = record.algorithm.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = record.fingerprint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
