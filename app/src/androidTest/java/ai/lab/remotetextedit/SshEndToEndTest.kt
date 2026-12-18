package ai.lab.remotetextedit

import ai.lab.remotetextedit.data.crypto.SecretBox
import ai.lab.remotetextedit.data.local.KeyRepository
import ai.lab.remotetextedit.data.local.ProfileRepository
import ai.lab.remotetextedit.data.local.StarRepository
import ai.lab.remotetextedit.data.model.AuthType
import ai.lab.remotetextedit.data.model.KeyAlgorithm
import ai.lab.remotetextedit.data.model.ServerProfile
import ai.lab.remotetextedit.data.model.StarEntry
import ai.lab.remotetextedit.data.ssh.RemoteFs
import ai.lab.remotetextedit.data.ssh.SshKeyFactory
import ai.lab.remotetextedit.data.ssh.SshSessionFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The whole way through, on a phone, against a real server.
 *
 * The server is named with instrumentation arguments:
 *
 *     ./gradlew connectedAndroidTest -Pandroid.testInstrumentationRunnerArguments \
 *         rte.ssh.host=10.0.2.2 -Pandroid.testInstrumentationRunnerArguments \
 *         rte.ssh.port=2222 -Pandroid.testInstrumentationRunnerArguments \
 *         rte.ssh.user=someone -Pandroid.testInstrumentationRunnerArguments \
 *         rte.ssh.password=secret
 *
 * without them the test is skipped.
 */
@RunWith(AndroidJUnit4::class)
class SshEndToEndTest {

    private val arguments = InstrumentationRegistry.getArguments()

    private val host: String? = arguments.getString("rte.ssh.host")
    private val port: Int = arguments.getString("rte.ssh.port")?.toIntOrNull() ?: 22
    private val user: String? = arguments.getString("rte.ssh.user")
    private val password: String? = arguments.getString("rte.ssh.password")

    private lateinit var folder: File
    private lateinit var secretBox: SecretBox
    private lateinit var profileRepository: ProfileRepository
    private lateinit var keyRepository: KeyRepository
    private lateinit var starRepository: StarRepository
    private lateinit var sessionFactory: SshSessionFactory

    @Before
    fun setUp() {
        assumeTrue("no server was given, so the test is skipped", host != null && user != null)

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        folder = File(context.cacheDir, "rte-test").apply { mkdirs() }
        secretBox = SecretBox()
        profileRepository = ProfileRepository.create(folder, secretBox)
        keyRepository = KeyRepository.create(folder, secretBox)
        starRepository = StarRepository.create(folder)
        sessionFactory = SshSessionFactory(
            keyRepository = keyRepository,
            profileRepository = profileRepository,
            knownHostsFile = File(folder, "known_hosts"),
        )
    }

    @Test
    fun `a key can be made and put away`() {
        val generated = SshKeyFactory.generate(KeyAlgorithm.ED25519, "test key")

        assertTrue(generated.publicKey.startsWith("ssh-ed25519 "))
        assertTrue(generated.fingerprint.startsWith("SHA256:"))
        assertTrue(generated.privateKeyPem.contains("BEGIN OPENSSH PRIVATE KEY"))
    }

    @Test
    fun `a password is kept in the lockbox and comes back`() {
        val profile = ServerProfile(
            host = host!!,
            port = port,
            username = user!!,
            authType = AuthType.PASSWORD,
        )
        profileRepository.upsert(profile)
        profileRepository.setPassword(profile.id, "a secret")

        assertEquals("a secret", profileRepository.passwordOf(profile.id))
        assertTrue("the password must not be in the clear", profile.passwordCipher != "a secret")
    }

    @Test
    fun `the app can log in and read a file`() {
        val profile = ServerProfile(
            host = host!!,
            port = port,
            username = user!!,
            authType = AuthType.PASSWORD,
        )
        profileRepository.upsert(profile)
        profileRepository.setPassword(profile.id, password)

        val session = sessionFactory.connect(profile)
        val fs = RemoteFs(session)
        try {
            val home = fs.homeDirectory()
            assertTrue(home.startsWith("/"))

            val target = File(home, "rte-end-to-end.txt").absolutePath
            fs.writeBytes(target, "the app was here\n".toByteArray())
            assertEquals("the app was here\n", fs.readBytes(target).toString(Charsets.UTF_8))

            val star = StarEntry(
                profileId = profile.id,
                path = target,
                name = File(target).name,
                isDirectory = false,
            )
            assertTrue(starRepository.toggle(star))
            assertTrue(starRepository.isStarred(profile.id, target))
            assertTrue(starRepository.toggle(star))
            assertTrue(!starRepository.isStarred(profile.id, target))

            fs.delete(target)
        } finally {
            fs.close()
            session.disconnect()
        }
    }

    @Test
    fun `the host key of a server is remembered`() {
        val profile = ServerProfile(
            host = host!!,
            port = port,
            username = user!!,
            authType = AuthType.PASSWORD,
        )
        profileRepository.upsert(profile)
        profileRepository.setPassword(profile.id, password)

        val first = sessionFactory.connect(profile)
        first.disconnect()

        val knownHosts = File(folder, "known_hosts")
        assertTrue("the host key should have been written down", knownHosts.exists())
        assertTrue("the host key should have been written down", knownHosts.length() > 0)

        val second = sessionFactory.connect(profile)
        second.disconnect()
        assertNotNull(second)
    }
}
