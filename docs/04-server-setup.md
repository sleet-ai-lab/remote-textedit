# 04 — Server setup

This is the part on the other end: what the server has to have, what you run
on it, and how to check that the login works before you blame the app.

## 1. How the app's key pair works

The key pair is made **on the phone**, by the app, with the same library that
does the connecting. Nothing is copied in from a computer.

- The private half is written in the OpenSSH v1 format and then encrypted
  with a key held in the phone's Android keystore. It stays on the phone.
  You can take it out by hand from the key's own screen ("Export the
  private key"), and that is the only way it leaves.
- The public half is one line in the ordinary OpenSSH form:

  ```
  ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAI... home server
  ```

  The last part is a comment. The app uses the key's name as the comment,
  so you can tell your keys apart in `authorized_keys`.
- The fingerprint the app shows (`SHA256:...`) is the same one
  `ssh-keygen -lf` prints, so the two can be compared by eye.

When the server is set to log in with a key, the app asks for `publickey`
authentication and nothing else. When it is set to a password, the app asks
for `password,keyboard-interactive`. If the server has
`PasswordAuthentication no`, the key is the only way in.

## 2. What you run on the server

Log in to the server **as the user the app will use** — the same user, not
root — and run the command the app gives you. The key's own screen has it
ready to copy:

```bash
mkdir -p ~/.ssh && chmod 700 ~/.ssh && printf '%s\n' 'ssh-ed25519 AAAA... home server' >> ~/.ssh/authorized_keys && chmod 600 ~/.ssh/authorized_keys
```

Running it again with the same key adds a second copy of the line. That is
harmless, but if you would rather have only one, remove the old line first:

```bash
grep -v 'AAAAC3NzaC1lZDI1NTE5AAAAI...' ~/.ssh/authorized_keys > ~/.ssh/authorized_keys.new
mv ~/.ssh/authorized_keys.new ~/.ssh/authorized_keys
chmod 600 ~/.ssh/authorized_keys
```

## 3. The permissions that matter

`sshd` refuses to read `authorized_keys` if it is too open. The three rules
are:

| Path | Mode | Owner |
|---|---|---|
| the home folder | not group- or world-writable | the user |
| `~/.ssh` | `700` | the user |
| `~/.ssh/authorized_keys` | `600` | the user |

```bash
chmod go-w ~            # the home folder
chmod 700 ~/.ssh
chmod 600 ~/.ssh/authorized_keys
```

## 4. Checking that the login works

Before you look at the app, check it from a computer. Export the private key
from the app's key screen — "Export the private key" hands it to the share
sheet as text — and save it on the machine you are at as a file with nothing
after the last line. Then make sure only you can read it:

```bash
chmod 600 remote-textedit-key
ssh -i remote-textedit-key user@host
```

OpenSSH refuses a private key that other people can read, and says so:

```
UNPROTECTED PRIVATE KEY FILE! Permissions for 'remote-textedit-key' should be 600 or less
```

If the login works you land in the home folder of that user. If it does
not, the message says why:

| What it says | What it means |
|---|---|
| `Permission denied (publickey)` | the key is not in `authorized_keys`, or the permissions are wrong, or the user name is wrong |
| `Connection refused` | nothing is listening on that port |
| `Connection timed out` | the host is unreachable or a firewall is in the way |
| `Host key verification failed` | the server's host key is not the one this computer has seen before |

To check the fingerprint of the key you exported against the one the app
shows:

```bash
ssh-keygen -lf remote-textedit-key
```

The `SHA256:` line has to match the fingerprint on the app's key screen.

## 5. The server needs the SFTP subsystem

The file browser and the editor talk SFTP, not a shell. `sshd` has to offer
the subsystem, or the login succeeds and every file operation fails with
"the server does not do that".

Most distributions have it already. Check:

```bash
grep -i subsystem /etc/ssh/sshd_config
```

You want a line like this:

```
Subsystem sftp /usr/lib/openssh/sftp-server
```

On Debian and Ubuntu the path is `/usr/lib/openssh/sftp-server`; on Fedora
and RHEL it is `/usr/libexec/sftp-server`. If the line is missing, add it
and reload the server:

```bash
echo 'Subsystem sftp /usr/lib/openssh/sftp-server' | sudo tee -a /etc/ssh/sshd_config
sudo systemctl reload sshd
```

`Subsystem sftp internal-sftp` works too, and is the built-in one that needs
no separate binary.

The other thing `sshd` needs is a way in at all: `PubkeyAuthentication yes`
is the default, and it is what the app's key login needs. If the server has
been locked down to `AuthenticationMethods password`, the app's key login
will not get through.

## 6. A server whose host key has changed

The app remembers the host key of every server it has met, in the same way
OpenSSH does with `~/.ssh/known_hosts`: the first time a server is seen its
key is written down, and from then on a **different** key is refused. That
is the protection against a machine in the middle.

A server that was genuinely rebuilt has a new host key, so the app will
refuse it with `HostKey has been changed: <host>` until the old one is
forgotten. The file is in the app's own storage, so it is looked at over
ADB (`run-as` needs a debug build):

```bash
adb shell run-as ai.lab.remotetextedit cat files/remote-textedit/known_hosts
```

Delete the line for that host and try again. The blunt way out is to clear
the app's data, which throws the keys and the servers away as well:

```bash
adb shell pm clear ai.lab.remotetextedit
```

## 7. What the file browser can and cannot do

**It can:**

- list a folder, with folders first and the size and date on each row
- go up one folder, and look at the same folder again
- open a file and edit it as plain text
- read a file without changing it, which is the preview mode in the editor
- make a new empty file, which then opens for editing
- mark a file or a folder as a star, on the phone

**It cannot:**

- delete anything, or move or rename it
- change permissions or ownership
- upload or download a binary — the editor is for text, and a file that is
  not text is read as Latin-1 and written back the same way
- run anything on the server. The app opens an SFTP channel and nothing
  else; there is no shell and no command execution

**What a save does to the file** is worth knowing. The app does not write
into the file that is there. It writes the new contents to a scratch file
next to it and moves that over the original. The file therefore keeps its
path and its contents, but:

- it is owned by the user the app logged in as
- its permissions are the default ones for a new file, not the ones it had
- if the path was a symlink, the symlink is replaced by a regular file

That matters for a file that a service owns and reads, such as a unit file
in `/etc`. If the service must keep reading it, edit a copy elsewhere and
move it into place yourself, or fix the ownership and the mode afterwards.

The app logs in as an ordinary user and uses no `sudo`, so it can only write
where that user can write.
