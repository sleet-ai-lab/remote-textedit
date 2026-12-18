package ai.lab.remotetextedit.data.ssh

/**
 * The answers the ssh library asks for about the host key of a server.
 *
 * The library asks two different questions and they do not have the same
 * answer. A server that has never been seen is let in once and its key is
 * written down. A server whose key has changed since it was first met is
 * refused, because that is what a man in the middle looks like.
 */
object HostKeyAnswers {

    /**
     * Whether a server that has not been met before may be let in.
     *
     * The wording of the question is what tells the two apart:
     *
     * - *"The authenticity of host 'x' can't be established..."* — a server
     *   that has never been seen. The answer is yes.
     * - *"WARNING: REMOTE HOST IDENTIFICATION HAS CHANGED! ... Do you want to
     *   delete the old key and insert the new key?"* — a server whose key
     *   has changed. The answer is no.
     */
    fun acceptUnknownHost(message: String?): Boolean =
        message?.contains("can't be established") == true
}
