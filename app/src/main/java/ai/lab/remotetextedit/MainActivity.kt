package ai.lab.remotetextedit

import ai.lab.remotetextedit.ui.navigation.AppNav
import ai.lab.remotetextedit.ui.theme.RemoteTextEditTheme
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

/**
 * The one activity the app has.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            RemoteTextEditTheme {
                AppNav()
            }
        }
    }
}
