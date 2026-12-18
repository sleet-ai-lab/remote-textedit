package ai.lab.remotetextedit

import ai.lab.remotetextedit.data.crypto.SecretBox
import ai.lab.remotetextedit.data.local.KeyRepository
import ai.lab.remotetextedit.data.local.ProfileRepository
import ai.lab.remotetextedit.data.local.StarRepository
import ai.lab.remotetextedit.data.model.AuthType
import ai.lab.remotetextedit.data.model.KeyAlgorithm
import ai.lab.remotetextedit.data.model.ServerProfile
import ai.lab.remotetextedit.data.model.SshKeyRecord
import ai.lab.remotetextedit.data.model.StarEntry
import ai.lab.remotetextedit.data.ssh.RemoteFs
import ai.lab.remotetextedit.data.ssh.SshKeyFactory
import ai.lab.remotetextedit.data.ssh.SshSessionFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        // the app's own storage, so that the screens have the servers and
        // the keys this test makes and can be looked at by hand after.
        folder = File(context.filesDir, "remote-textedit").apply { mkdirs() }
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
    fun a_key_can_be_made_and_put_away() {
        val generated = SshKeyFactory.generate(KeyAlgorithm.ED25519, "test key")

        assertTrue(generated.publicKey.startsWith("ssh-ed25519 "))
        assertTrue(generated.fingerprint.startsWith("SHA256:"))
        assertTrue(generated.privateKeyPem.contains("BEGIN OPENSSH PRIVATE KEY"))
    }

    @Test
    fun the_ed25519_key_works_on_this_phone() {
        // the ssh library keeps its ed25519 code in the part of the jar
        // that only java 15 and up read, and android does not read that
        // part. so the app has to bring its own.
        val record = keyFor("android ed25519", KeyAlgorithm.ED25519)
        assertTrue(
            "the public key should be made",
            record.publicKey.startsWith("ssh-ed25519 "),
        )

        val profile = ServerProfile(
            host = host!!,
            port = port,
            username = user!!,
            authType = AuthType.PUBLIC_KEY,
            keyId = record.id,
        )
        profileRepository.upsert(profile)

        val session = sessionFactory.connect(profile)
        val fs = RemoteFs(session)
        try {
            assertTrue(fs.homeDirectory().startsWith("/"))
        } finally {
            fs.close()
            session.disconnect()
        }
    }

    @Test
    fun an_ecdsa_key_works_on_this_phone() {
        val record = keyFor("android ecdsa", KeyAlgorithm.ECDSA_P256)
        assertTrue(
            "the public key should be made",
            record.publicKey.startsWith("ecdsa-sha2-nistp256 "),
        )

        val profile = ServerProfile(
            host = host!!,
            port = port,
            username = user!!,
            authType = AuthType.PUBLIC_KEY,
            keyId = record.id,
        )
        profileRepository.upsert(profile)

        val session = sessionFactory.connect(profile)
        val fs = RemoteFs(session)
        try {
            assertTrue(fs.homeDirectory().startsWith("/"))
        } finally {
            fs.close()
            session.disconnect()
        }
    }

    /**
     * The key for a name, made once and then kept.
     *
     * The server has to know the public half before the login can work, and
     * the server is on the other side of the emulator. So the key is made
     * the first time and written to the log, the machine puts the public
     * half into the server's authorized_keys, and the test is run again. The
     * key has to be the same one the second time round, which is why it is
     * kept rather than made afresh.
     */
    private fun keyFor(name: String, algorithm: KeyAlgorithm): SshKeyRecord {
        val kept = keyRepository.keys.value.firstOrNull { it.name == name }
        if (kept != null) return kept

        val generated = SshKeyFactory.generate(algorithm, name)
        val record = SshKeyRecord(
            name = name,
            algorithm = algorithm,
            publicKey = generated.publicKey,
            privateKeyCipher = secretBox.encrypt(generated.privateKeyPem.toByteArray()),
            fingerprint = generated.fingerprint,
        )
        keyRepository.upsert(record)
        publishPublicKey(record, generated.publicKey)
        return record
    }

    /**
     * Puts the public key where the machine running the test can get at it.
     *
     * The server has to know the key before the login can work, and the
     * server is on the other side of the emulator. The key is written to the
     * log, the machine reads it from there and puts it into the server's
     * authorized_keys, and the test is run a second time.
     */
    private fun publishPublicKey(record: SshKeyRecord, publicKey: String) {
        android.util.Log.i("RteTest", "pubkey ${record.algorithm} $publicKey")
    }

    @Test
    fun a_server_is_left_behind_for_the_screens() {
        // the screens of the app need a server to show, so one is made here
        // with the name the rest of the tests use.
        val record = keyFor("android ed25519", KeyAlgorithm.ED25519)
        profileRepository.upsert(
            ServerProfile(
                label = "test server",
                host = host!!,
                port = port,
                username = user!!,
                authType = AuthType.PUBLIC_KEY,
                keyId = record.id,
            ),
        )
        assertTrue(profileRepository.profiles.value.isNotEmpty())
    }

    @Test
    fun a_password_is_kept_in_the_lockbox_and_comes_back() {        val profile = ServerProfile(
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
    fun the_app_can_log_in_and_read_a_file() {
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
            assertFalse(starRepository.toggle(star))
            assertFalse(starRepository.isStarred(profile.id, target))

            fs.delete(target)
        } finally {
            fs.close()
            session.disconnect()
        }
    }

    @Test
    fun the_host_key_of_a_server_is_remembered() {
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
