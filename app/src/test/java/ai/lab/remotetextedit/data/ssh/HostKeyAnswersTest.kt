package ai.lab.remotetextedit.data.ssh

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The host key of a server is only let in once, and a server whose key has
 * changed is never let in. The library asks the same question both times
 * and only the wording tells them apart, so the wording is what is tested
 * here.
 */
class HostKeyAnswersTest {

    @Test
    fun `a server that has never been seen may be let in`() {
        val question = "The authenticity of host 'example.com' can't be established.\n" +
            "ssh-ed25519 key fingerprint is SHA256:abcdef.\n" +
            "Are you sure you want to continue connecting?"

        assertTrue(HostKeyAnswers.acceptUnknownHost(question))
    }

    @Test
    fun `a server whose key has changed is refused`() {
        val question = "WARNING: REMOTE HOST IDENTIFICATION HAS CHANGED!\n" +
            "IT IS POSSIBLE THAT SOMEONE IS DOING SOMETHING NASTY!\n" +
            "Someone could be eavesdropping on you right now (man-in-the-middle attack)!\n" +
            "It is also possible that the ssh-ed25519 host key has just been changed.\n" +
            "The fingerprint for the ssh-ed25519 key sent by the remote host example.com is\n" +
            "SHA256:abcdef.\n" +
            "Please contact your system administrator.\n" +
            "Add correct host key in /data/data/known_hosts to get rid of this message.\n" +
            "Do you want to delete the old key and insert the new key?"

        assertFalse(HostKeyAnswers.acceptUnknownHost(question))
    }

    @Test
    fun `nothing at all is refused`() {
        assertFalse(HostKeyAnswers.acceptUnknownHost(null))
        assertFalse(HostKeyAnswers.acceptUnknownHost(""))
        assertFalse(HostKeyAnswers.acceptUnknownHost("something else entirely"))
    }
}
