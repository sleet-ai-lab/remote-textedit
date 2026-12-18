package ai.lab.remotetextedit.ui

import ai.lab.remotetextedit.RemoteTextEditApp
import ai.lab.remotetextedit.core.AppContainer
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.createSavedStateHandle

/**
 * Makes a view model that can reach the app's pieces.
 *
 * The container comes from the application and the saved state comes from
 * the place the screen sits in, so a view model knows both what it works
 * with and which arguments it was given.
 */
@Composable
inline fun <reified T : ViewModel> appViewModel(
    key: String? = null,
    crossinline create: (AppContainer, SavedStateHandle) -> T,
): T {
    val application = LocalContext.current.applicationContext as RemoteTextEditApp
    return viewModel(
        key = key,
        factory = viewModelFactory {
            initializer { create(application.container, createSavedStateHandle()) }
        },
    )
}
