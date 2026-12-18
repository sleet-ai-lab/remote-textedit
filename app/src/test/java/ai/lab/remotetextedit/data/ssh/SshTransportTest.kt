package ai.lab.remotetextedit.data.ssh

import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 * The talk with a real server.
 *
 * The test needs a server to talk to, and it is told about one with three
 * system properties:
 *
 *     ./gradlew test -Prte.ssh.host=127.0.0.1 -Prte.ssh.port=2222 \
 *         -Prte.ssh.user=someone -Prte.ssh.password=secret
 *
 * without them the test is skipped rather than failed, because most
 * machines have no server to hand.
 */
class SshTransportTest {

    private val host: String? = System.getProperty("rte.ssh.host")
    private val user: String? = System.getProperty("rte.ssh.user")
    private val password: String? = System.getProperty("rte.ssh.password")
    private val port: Int = System.getProperty("rte.ssh.port")?.toIntOrNull() ?: 22

    private var session: Session? = null
    private var fs: RemoteFs? = null

    @Before
    fun setUp() {
        assumeTrue("no server was given, so the test is skipped", host != null && user != null)
    }

    @After
    fun tearDown() {
        fs?.close()
        session?.disconnect()
    }

    @Test
    fun `the home folder can be found and listed`() {
        open()

        val home = fs!!.homeDirectory()
        assertTrue("the home folder should be an absolute path", home.startsWith("/"))

        val entries = fs!!.list(home)
        assertTrue("a home folder has something in it, or at least it does not fail", entries.isNotEmpty())
        entries.forEach { entry ->
            assertTrue("the name of an entry should not be empty", entry.name.isNotEmpty())
            assertTrue("the path of an entry should be under the folder", entry.path.startsWith(home))
        }
    }

    @Test
    fun `a file can be written and read back`() {
        open()

        val home = fs!!.homeDirectory()
        val target = File(home, "remote-textedit-test.txt").absolutePath
        val text = "a line\nanother line\n"

        fs!!.writeBytes(target, text.toByteArray())

        val read = fs!!.readBytes(target)
        assertEquals(text, String(read))

        val decoded = TextCodec.decode(read)
        assertEquals(text, decoded.text)

        fs!!.delete(target)
    }

    @Test
    fun `a file that is written is whole on the server`() {
        open()

        val home = fs!!.homeDirectory()
        val target = File(home, "remote-textedit-test-2.txt").absolutePath
        val text = buildString {
            repeat(2000) { index -> append("line ").append(index).append('\n') }
        }

        fs!!.writeBytes(target, text.toByteArray())

        assertEquals(text.length, fs!!.readBytes(target).size)
        assertTrue(fs!!.exists(target))
        assertTrue("the size on the server should be right", (fs!!.stat(target)?.size ?: 0) == text.length.toLong())

        fs!!.delete(target)
    }

    @Test
    fun `a file whose name holds a wildcard can still be written and read`() {
        open()

        val home = fs!!.homeDirectory()
        val target = File(home, "remote-textedit-*wildcard?.txt").absolutePath
        val text = "a name with a star and a question mark\n"

        fs!!.writeBytes(target, text.toByteArray())

        assertEquals(text, String(fs!!.readBytes(target), Charsets.UTF_8))
        assertTrue(fs!!.exists(target))

        fs!!.delete(target)
    }

    private fun open() {
        val jsch = JSch()
        val fresh = jsch.getSession(user, host, port)
        if (password != null) {
            fresh.setPassword(password)
        }
        fresh.timeout = 20_000
        // the test server is a new one every time, so its key is let in the
        // first time it is met. the app itself writes the key down and
        // refuses a server whose key has changed.
        fresh.setConfig("StrictHostKeyChecking", "no")
        fresh.connect(20_000)
        session = fresh
        fs = RemoteFs(fresh)
    }
}
