package ai.lab.remotetextedit.data.ssh

import com.jcraft.jsch.JSch
import com.jcraft.jsch.KeyPair
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * The key maker has to produce keys that openssh is happy with, because
 * the public half of one of them ends up in the server's authorized_keys.
 */
class SshKeyFactoryTest {

    @Test
    fun `the ed25519 public key has the shape openssh expects`() {
        val generated = SshKeyFactory.generate(
            algorithm = ai.lab.remotetextedit.data.model.KeyAlgorithm.ED25519,
            comment = "home server",
        )

        assertTrue(
            "the public key should start with the type of the key",
            generated.publicKey.startsWith("ssh-ed25519 "),
        )
        assertTrue("the public key should end with the comment", generated.publicKey.endsWith(" home server"))
        assertTrue(
            "the fingerprint should be the way ssh-keygen prints it",
            generated.fingerprint.startsWith("SHA256:"),
        )
        assertFalse(
            "the fingerprint should not carry the padding of a base64 encoder",
            generated.fingerprint.contains("="),
        )
    }

    @Test
    fun `every kind of key can be made`() {
        val algorithms = ai.lab.remotetextedit.data.model.KeyAlgorithm.entries
        algorithms.forEach { algorithm ->
            val generated = SshKeyFactory.generate(algorithm = algorithm, comment = "test")
            assertTrue("${algorithm.displayName} should have a public key", generated.publicKey.isNotEmpty())
            assertTrue(
                "${algorithm.displayName} should have a private key",
                generated.privateKeyPem.contains("BEGIN OPENSSH PRIVATE KEY"),
            )
        }
    }

    @Test
    fun `the private key can be read back by the ssh library`() {
        val generated = SshKeyFactory.generate(
            algorithm = ai.lab.remotetextedit.data.model.KeyAlgorithm.ED25519,
            comment = "round trip",
        )

        val jsch = JSch()
        val key = KeyPair.load(
            jsch,
            generated.privateKeyPem.toByteArray(),
            null,
        )

        assertNotNull("the private key should load", key)
        assertEquals("ssh-ed25519", key.keyTypeString)
    }

    @Test
    fun `the private key opens with openssh itself`() {
        val openssh = which("ssh-keygen")
        org.junit.Assume.assumeTrue("ssh-keygen is not on this machine", openssh != null)

        val generated = SshKeyFactory.generate(
            algorithm = ai.lab.remotetextedit.data.model.KeyAlgorithm.ED25519,
            comment = "openssh",
        )

        val folder = Files.createTempDirectory("rte-key").toFile()
        val privateKey = File(folder, "id_ed25519")
        val publicKey = File(folder, "id_ed25519.pub")
        privateKey.writeText(generated.privateKeyPem)
        publicKey.writeText(generated.publicKey + "\n")
        privateKey.setReadable(false, false)
        privateKey.setWritable(false, false)
        privateKey.setExecutable(false, false)
        privateKey.setReadable(true, true)

        val fingerprint = run(listOf(openssh!!, "-l", "-f", privateKey.absolutePath))
        assertTrue(
            "openssh should read the key: ${fingerprint.output}",
            fingerprint.exitCode == 0 && fingerprint.output.contains("SHA256:"),
        )

        val derived = run(listOf(openssh, "-y", "-f", privateKey.absolutePath))
        assertEquals(
            "openssh should derive the public key: ${derived.output}",
            0,
            derived.exitCode,
        )
        assertTrue(
            "the public key openssh derives should be the one the app made",
            derived.output.trim() == generated.publicKey.trim(),
        )
    }

    private fun which(tool: String): String? {
        val path = System.getenv("PATH") ?: return null
        path.split(":").forEach { folder ->
            val candidate = File(folder, tool)
            if (candidate.canExecute()) return candidate.absolutePath
        }
        return null
    }

    private fun run(command: List<String>): ProcessResult {
        val process = ProcessBuilder(command).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText()
        process.waitFor()
        return ProcessResult(process.exitValue(), output)
    }

    private data class ProcessResult(val exitCode: Int, val output: String)
}
