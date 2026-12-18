# remote-textedit — a text editor for the files on your own server

remote-textedit is a native Android app for editing text files on a remote
Linux server over SSH. It makes its own key pair on the phone, talks to the
server with SFTP, and writes the file back when you save it. Nothing runs on
the server except sshd itself: there is no agent to install, no sync folder
to mount and no account to create. It is for the person whose configuration,
notes and scripts live on a box somewhere else, and who wants to fix a line
of it from a phone.

## What it does

- **Key pairs made on the phone.** ED25519, ECDSA (NIST P-256), RSA 4096 or
  RSA 2048. The private half is kept in the phone's own keystore, and the
  public half is one line that can be copied or shared.
- **SSH connections.** By key or by password. The server screen has a "Try
  it" button that opens a session and tells you the home folder before
  anything is saved.
- **SFTP browsing.** Folders first, size and date on every row, one folder
  up, a refresh, and the path in the app bar.
- **Plain text editing.** A monospace text field with word wrap on or off, a
  find bar that counts the matches, and a save that puts the file back on
  the server the way it was.
- **Read without writing.** The editor's menu has a "read without editing" entry
  that turns the file into a plain text view: the same text, no cursor, no
  keyboard, and the save button goes quiet. Pick it again to go back to
  editing.
- **Stars.** Mark the files and folders that matter. The list is kept on the
  phone and grouped by server, so it is there even when the server is not.

There is no syntax highlighting and no markdown rendering. What is on the
screen is what is in the file.

## Getting the app onto the phone

Build the debug APK and put it on a connected device over ADB:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The APK is at `app/build/outputs/apk/debug/app-debug.apk` after a build. See
[docs/03-build-and-run.md](docs/03-build-and-run.md) for the rest of the
commands.

## Setting up a server

1. Make a key in the app. Open the **Keys** tab, press **New key**, give it
   a name and pick the kind of key. ED25519 is the one to choose unless the
   server says otherwise. Leave the passphrase empty: the private half is
   encrypted with the phone's keystore either way, and the passphrase is
   only one more lock on top of that.

2. Open the key you just made and press **Copy** next to the public key, or
   press **Copy the command** to get the whole `authorized_keys` line with
   the permissions and all.

3. On the server, log in as the user the app will use and run the command
   the app gave you:

   ```bash
   mkdir -p ~/.ssh && chmod 700 ~/.ssh && printf '%s\n' 'ssh-ed25519 AAAA... home server' >> ~/.ssh/authorized_keys && chmod 600 ~/.ssh/authorized_keys
   ```

4. In the app, open the **Servers** tab and press **New server**. Fill in
   the host, the user name and the port. Leave "How to log in" on **Key** and
   pick the key you made. Press **Try it**: it answers with the home folder
   when the login works. Press **Save**.

5. Tap the server card to open the file browser, then tap a file to edit it.

If you would rather log in with a password, choose **Password** on the
server screen instead. The password is kept in the phone's keystore, the
same way the private key is.

## Building it

The build needs a JDK and the Android SDK. Both live in `$HOME` on this
machine, so no `sudo` is involved.

```bash
export JAVA_HOME=$HOME/jdk/jdk-21.0.13.1+2
export ANDROID_HOME=$HOME/Android/Sdk
export ANDROID_SDK_ROOT=$HOME/Android/Sdk
export PATH=$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH

./gradlew assembleDebug
```

The build targets Java 17 bytecode, but JDK 21 is what this machine runs
Gradle with. See [docs/01-linux-setup.md](docs/01-linux-setup.md) for how
the JDK and the SDK got there.

## How it is put together

The app is one Gradle module. `core/AppContainer` makes the repositories
once and hands them out, the repositories keep their state in JSON files in
the app's own storage, and `data/ssh` does the talking to the server.

- [01 — Linux setup](docs/01-linux-setup.md) — the JDK, the SDK and the
  environment variables
- [02 — Project structure](docs/02-project-structure.md) — the file tree and
  the decisions behind it
- [03 — Build and run](docs/03-build-and-run.md) — the build commands, the
  APKs, ADB and the tests
- [04 — Server setup](docs/04-server-setup.md) — what the server needs, and
  what to run on it
- [05 — Architecture](docs/05-architecture.md) — how the pieces fit
  together, the write path and the host key check

## The tools

| Tool | Version |
|---|---|
| Kotlin | 2.5.0 |
| Android Gradle Plugin | 9.5.3 |
| Gradle (wrapper) | 9.9.4 |
| JDK used to build | 21 (bytecode target 17) |
| Compose BOM | 2026.12.00 |
| Navigation Compose | 2.10.2 |
| kotlinx.serialization | 1.11.0 |
| kotlinx.coroutines | 1.11.0 |
| JSch, the mwiede fork | 2.28.9 |
| `minSdk` / `targetSdk` / `compileSdk` | 26 / 37 / 37.2 |

Android Gradle Plugin 9 has Kotlin built in, so the
`org.jetbrains.kotlin.android` plugin is not applied. The Compose compiler
plugin is applied separately, because the built-in Kotlin does not turn it
on by itself.

## Licence

MIT. Copyright 2026 sleet.near. The full text is in
[LICENSE](LICENSE).
