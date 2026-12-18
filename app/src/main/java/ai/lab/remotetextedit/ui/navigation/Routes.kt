package ai.lab.remotetextedit.ui.navigation

import android.net.Uri

/**
 * The places the app can go.
 */
object Routes {
    const val SERVERS = "servers"
    const val KEYS = "keys"
    const val STARS = "stars"

    const val CONNECTION_NEW = "connection/new"
    const val CONNECTION_EDIT = "connection/{profileId}"
    const val KEY_DETAIL = "key/{keyId}"
    const val BROWSER = "browser/{profileId}?path={path}"
    const val EDITOR = "editor/{profileId}?path={path}"

    /** The screen for a server that is already saved. */
    fun connectionEdit(profileId: String): String = "connection/$profileId"

    /** The screen for one key. */
    fun keyDetail(keyId: String): String = "key/$keyId"

    /** The file browser of one server. */
    fun browser(profileId: String, path: String): String =
        "browser/$profileId?path=${Uri.encode(path)}"

    /** The editor for one file on one server. */
    fun editor(profileId: String, path: String): String =
        "editor/$profileId?path=${Uri.encode(path)}"
}

/**
 * The three tabs along the bottom of the app.
 */
enum class TopLevelDestination(
    val route: String,
    val label: String,
) {
    SERVERS(Routes.SERVERS, "Servers"),
    KEYS(Routes.KEYS, "Keys"),
    STARS(Routes.STARS, "Stars"),
}
