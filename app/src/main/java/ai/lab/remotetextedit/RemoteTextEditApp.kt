package ai.lab.remotetextedit

import ai.lab.remotetextedit.core.AppContainer
import android.app.Application

/**
 * The app itself.
 *
 * It holds the one container the rest of the app asks for its pieces.
 */
class RemoteTextEditApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
