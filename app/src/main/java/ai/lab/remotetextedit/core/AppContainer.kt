package ai.lab.remotetextedit.core

import ai.lab.remotetextedit.data.crypto.SecretBox
import ai.lab.remotetextedit.data.local.KeyRepository
import ai.lab.remotetextedit.data.local.ProfileRepository
import ai.lab.remotetextedit.data.local.StarRepository
import ai.lab.remotetextedit.data.ssh.SshSessionFactory
import android.content.Context
import java.io.File

/**
 * The pieces the app is made of, made once and shared.
 *
 * There is no framework for the wiring: the app is small enough that a
 * container that hands out the repositories is easier to follow than one
 * that is set up by a library.
 */
class AppContainer(context: Context) {

    private val directory: File = File(context.filesDir, "remote-textedit").apply { mkdirs() }

    val secretBox = SecretBox()

    val profileRepository = ProfileRepository.create(directory, secretBox)

    val keyRepository = KeyRepository.create(directory, secretBox)

    val starRepository = StarRepository.create(directory)

    val sshSessionFactory = SshSessionFactory(
        keyRepository = keyRepository,
        profileRepository = profileRepository,
        knownHostsFile = SshSessionFactory.knownHostsFile(directory),
    )
}
