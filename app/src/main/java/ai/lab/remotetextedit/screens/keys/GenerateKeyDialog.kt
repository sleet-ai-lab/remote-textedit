package ai.lab.remotetextedit.screens.keys

import ai.lab.remotetextedit.data.model.KeyAlgorithm
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import ai.lab.remotetextedit.ui.appViewModel

/**
 * The sheet that makes a new key pair.
 *
 * The same sheet is used from the key list and from the server screen, so a
 * key can be made where it is needed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenerateKeyDialog(
    onDismiss: () -> Unit,
    onGenerated: (String) -> Unit = {},
) {
    val viewModel = appViewModel { container, savedState ->
        KeysViewModel(container, savedState)
    }

    var name by remember { mutableStateOf("") }
    var algorithm by remember { mutableStateOf(KeyAlgorithm.ED25519) }
    var passphrase by remember { mutableStateOf("") }
    var algorithmMenuOpen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!viewModel.busy) onDismiss() },
        icon = { Icon(Icons.Filled.Key, contentDescription = null) },
        title = { Text("Make a key pair") },
        text = {
            Column {
                Text(
                    text = "The public half goes into the server's authorized_keys. " +
                        "The private half stays on this phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    placeholder = { Text("home server") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                ExposedDropdownMenuBox(
                    expanded = algorithmMenuOpen,
                    onExpandedChange = { algorithmMenuOpen = it },
                ) {
                    OutlinedTextField(
                        value = algorithm.displayName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Kind of key") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = algorithmMenuOpen)
                        },
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = algorithmMenuOpen,
                        onDismissRequest = { algorithmMenuOpen = false },
                    ) {
                        KeyAlgorithm.entries.forEach { choice ->
                            DropdownMenuItem(
                                text = { Text(choice.displayName) },
                                onClick = {
                                    algorithm = choice
                                    algorithmMenuOpen = false
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Passphrase (optional)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    supportingText = {
                        Text("Leave it empty to keep the key in the phone's own lockbox.")
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                viewModel.error?.let { message ->
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (viewModel.busy) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(4.dp))
                }
                Button(
                    onClick = {
                        viewModel.generate(
                            name = name.trim(),
                            algorithm = algorithm,
                            passphrase = passphrase.trim(),
                        ) { record ->
                            onGenerated(record.id)
                            onDismiss()
                        }
                    },
                    enabled = !viewModel.busy,
                ) {
                    Text("Make it")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !viewModel.busy) { Text("Cancel") }
        },
    )
}
