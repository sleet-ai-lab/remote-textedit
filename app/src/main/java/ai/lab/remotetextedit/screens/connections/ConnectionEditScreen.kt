package ai.lab.remotetextedit.screens.connections

import ai.lab.remotetextedit.data.model.AuthType
import ai.lab.remotetextedit.screens.keys.GenerateKeyDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import ai.lab.remotetextedit.ui.appViewModel

/**
 * Where a server is written down.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectionEditScreen(
    navController: NavHostController,
    profileId: String?,
) {
    val viewModel = appViewModel(key = "connection-$profileId") { container, savedState ->
        ConnectionEditViewModel(container, savedState)
    }
    val keys by viewModel.keys.collectAsStateWithLifecycle()
    val form = viewModel.form
    val snackbars = remember { SnackbarHostState() }
    var showGenerate by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (viewModel.isNew) "New server" else "Edit server") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbars) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            OutlinedTextField(
                value = form.label,
                onValueChange = { value -> viewModel.update { it.copy(label = value) } },
                label = { Text("Name") },
                placeholder = { Text("home server") },
                supportingText = { Text("Only for you. The server does not see it.") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = form.host,
                onValueChange = { value -> viewModel.update { it.copy(host = value) } },
                label = { Text("Host") },
                placeholder = { Text("example.com") },
                isError = form.host.isNotEmpty() && !form.hostIsGood,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = form.username,
                    onValueChange = { value -> viewModel.update { it.copy(username = value) } },
                    label = { Text("User name") },
                    placeholder = { Text("root") },
                    isError = form.username.isNotEmpty() && !form.userIsGood,
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = form.port,
                    onValueChange = { value ->
                        viewModel.update { it.copy(port = value.filter(Char::isDigit).take(5)) }
                    },
                    label = { Text("Port") },
                    isError = form.port.isNotEmpty() && !form.portIsGood,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(0.6f),
                )
            }
            Spacer(Modifier.height(24.dp))

            Text("How to log in", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = form.authType == AuthType.PUBLIC_KEY,
                    onClick = { viewModel.update { it.copy(authType = AuthType.PUBLIC_KEY) } },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                ) { Text("Key") }
                SegmentedButton(
                    selected = form.authType == AuthType.PASSWORD,
                    onClick = { viewModel.update { it.copy(authType = AuthType.PASSWORD) } },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                ) { Text("Password") }
            }
            Spacer(Modifier.height(16.dp))

            if (form.authType == AuthType.PUBLIC_KEY) {
                KeyChooser(
                    keyId = form.keyId,
                    keyName = keys.firstOrNull { it.id == form.keyId }?.name,
                    onPick = { id -> viewModel.update { it.copy(keyId = id) } },
                    onMakeKey = { showGenerate = true },
                )
            } else {
                OutlinedTextField(
                    value = form.password,
                    onValueChange = { value -> viewModel.update { it.copy(password = value) } },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    supportingText = {
                        Text(
                            if (viewModel.isNew) {
                                "It is kept in the phone's lockbox, not in the clear."
                            } else {
                                "Leave it empty to keep the password that is already saved."
                            },
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(24.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = { viewModel.test() },
                    enabled = !viewModel.testing,
                ) {
                    if (viewModel.testing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("Try it")
                }
                Button(
                    onClick = {
                        val saved = viewModel.save()
                        if (saved != null) {
                            navController.popBackStack()
                        }
                    },
                    enabled = form.isComplete && !viewModel.testing,
                ) { Text("Save") }
            }

            viewModel.message?.let { message ->
                Spacer(Modifier.height(12.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message.startsWith("It did not work")) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            if (!viewModel.isNew) {
                Spacer(Modifier.height(32.dp))
                TextButton(
                    onClick = {
                        viewModel.delete()
                        navController.popBackStack()
                    },
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Remove this server")
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (showGenerate) {
        GenerateKeyDialog(
            onDismiss = { showGenerate = false },
            onGenerated = { id -> viewModel.update { it.copy(keyId = id) } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KeyChooser(
    keyId: String?,
    keyName: String?,
    onPick: (String) -> Unit,
    onMakeKey: () -> Unit,
) {
    val viewModel = appViewModel { container, savedState ->
        ai.lab.remotetextedit.screens.keys.KeysViewModel(container, savedState)
    }
    val keys by viewModel.keys.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf(false) }

    Row(verticalAlignment = Alignment.Top) {
        ExposedDropdownMenuBox(
            expanded = open,
            onExpandedChange = { open = it },
            modifier = Modifier.weight(1f),
        ) {
            OutlinedTextField(
                value = keyName ?: "No key chosen",
                onValueChange = {},
                readOnly = true,
                label = { Text("Key") },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = open)
                },
                modifier = Modifier
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth(),
            )
            ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                if (keys.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text("No keys yet") },
                        onClick = { open = false },
                    )
                }
                keys.forEach { record ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(record.name)
                                Text(
                                    text = record.algorithm.displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        onClick = {
                            onPick(record.id)
                            open = false
                        },
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        IconButton(onClick = onMakeKey, modifier = Modifier.padding(top = 8.dp)) {
            Icon(Icons.Filled.Add, contentDescription = "Make a key")
        }
    }
}
