# 05 — Architecture

The app is one process, one activity and a handful of long-lived objects.
The shape of it:

```
MainActivity
└── RemoteTextEditTheme                 the colours and the type, applied once
    └── AppNav                          Scaffold + NavigationBar + NavHost
        ├── ServersScreen          → ServersViewModel
        ├── KeysScreen             → KeysViewModel
        ├── StarsScreen            → StarsViewModel
        ├── ConnectionEditScreen   → ConnectionEditViewModel
        ├── KeyDetailScreen        → KeysViewModel
        ├── BrowserScreen          → BrowserViewModel
        └── EditorScreen           → EditorViewModel
                    │
                    ▼
              AppContainer                 made once, in RemoteTextEditApp
              ├── SecretBox                the keystore lockbox
              ├── ProfileRepository        the servers
              ├── KeyRepository            the ssh keys
              ├── StarRepository           the stars
              └── SshSessionFactory        opens the sessions
                        │
                        ▼
                  RemoteSessionHolder       one session per screen
                        │
                        ▼
                    RemoteFs                the file system, over sftp
```

## The container

`core/AppContainer` is the wiring. It is made once in
`RemoteTextEditApp.onCreate` and handed to everything that needs it.

```kotlin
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
```

There is no framework for it. The app is small enough that a plain container
that hands out the repositories is easier to follow than one set up by a
library, and there is nothing to configure.

## The repositories are state flows over JSON files

Each repository keeps a `MutableStateFlow` of its records, reads the file
once in its `init`, and writes the whole list back on every change. The
screens collect the flow and redraw.

| Repository | File | What is in it |
|---|---|---|
| `ProfileRepository` | `profiles.json` | the servers: host, port, user name, which key, the encrypted password |
| `KeyRepository` | `keys.json` | the key records: the public key, the encrypted private key, the fingerprint |
| `StarRepository` | `stars.json` | the starred files and folders, per server |

All three live in `filesDir/remote-textedit/`, which is the app's own
private storage. Nothing is written outside it, and `res/xml/data_extraction_rules.xml`
keeps the system from copying any of it into a backup or a device transfer.

The reading and writing is in `data/local/JsonFileStore.kt`. Two details
matter:

- A write goes to `<name>.tmp` first and is then moved over the real file.
  A write that is cut short leaves the old file whole rather than half a
  new one.
- A file that cannot be parsed is copied aside as `<name>.broken` and the
  app carries on with an empty list. Nothing the user typed is thrown away
  without a trace.

`SecretBox` is the one thing that touches the Android keystore. It holds
one AES-256-GCM key under the alias `remote-textedit.master.v1` and encrypts
the private keys and the passwords with it. The key itself is held by the
platform and can only be used while the screen is unlocked.

## The transport lives in data/ssh

| File | What it does |
|---|---|
| `SshSessionFactory` | opens the session: adds the identity, sets the host key policy, does the handshake |
| `RemoteFs` | the file system: list, stat, read, write, create, delete, rename |
| `RemoteSessionHolder` | keeps one session and one SFTP channel open for a screen |
| `SshKeyFactory` | makes the key pairs and prints the fingerprints |
| `TextCodec` | the bytes of a file in, text out, and back again |
| `RemoteEntry` | one file or folder, with its size, date and permissions |

`RemoteSessionHolder` is there so that a screen does not pay for the
handshake every time it looks at a file. It hands back the same open
`RemoteFs` while the session and the channel are alive, throws them away
when a call fails, and closes them when the view model is cleared.

Every call in this layer is blocking, so every call from a view model is
made on `Dispatchers.IO`. The view models hold their state in
`mutableStateOf` and the screens read it directly.

## The screens have a view model each

| Screen | View model | What the view model holds |
|---|---|---|
| Servers | `ServersViewModel` | the list of servers and the list of keys |
| New/edit server | `ConnectionEditViewModel` | the form, the "Try it" result, the message under the buttons |
| Keys, the key detail, the make-a-key sheet, the key chooser | `KeysViewModel` | the list of keys, whether one is being made, the error |
| Stars | `StarsViewModel` | the stars and the servers, for the grouping |
| Browser | `BrowserViewModel` | the folder being shown, its entries, the parent, the error |
| Editor | `EditorViewModel` | the text, the text as it was, the encoding, the wrap, the font size, the find bar, and whether the file is being read or written |

The editor has two modes and they show the same plain text. In the editing
mode the text field takes the keyboard and has a cursor in it. In the preview
mode the text field is read only, the cursor is hidden and the save button
goes quiet, so a file can be looked at without the risk of a stray key
changing it. The mode is a flag on the state, and the editor's menu turns it
on and off. The menu holds the less used things — the preview, the find bar,
the wrapping, the size of the text and a reload — so that the name of the
file has room in the bar above.

`ui/AppViewModel.kt` has the helper that makes them. It gives a view model
the `AppContainer` and the `SavedStateHandle` of the place the screen sits
in, so a view model knows both what it works with and which arguments it
was given:

```kotlin
val viewModel = appViewModel(key = "editor-$profileId-$path") { container, savedState ->
    EditorViewModel(container, savedState)
}
```

The `key` matters: the browser and the editor make one view model per
server and per file, so two files open at once do not share their text.

## The routes live in ui/navigation

`ui/navigation/Routes.kt` holds the route strings and the three tabs, and
`ui/navigation/AppNav.kt` holds the `NavHost` and the bottom bar.

| Route | Screen |
|---|---|
| `servers` | the servers (tab) |
| `keys` | the keys (tab) |
| `stars` | the stars (tab) |
| `connection/new` | a new server |
| `connection/{profileId}` | an existing server |
| `key/{keyId}` | one key in full |
| `browser/{profileId}?path={path}` | the file browser |
| `editor/{profileId}?path={path}` | the editor |

The path is put through `Uri.encode` when the route is built, so a file
name with a space or a slash in it does not break the route.

The bottom bar is only drawn for the three top-level routes. A pushed
screen takes the whole window, which is what you want for the editor.

## The write path of a saved file

This is the path a file takes when you press save, and it is the one part of
the app where a mistake would cost somebody their work, so it is worth
spelling out.

1. `EditorViewModel.save()` does nothing unless the text on the screen is
   different from the text that was read (`isDirty`).
2. The text is turned back into bytes by `TextCodec.encode(text, charset,
   byteOrderMark)`. The encoding is the one the file was read in — UTF-8,
   UTF-16 with or without a byte order mark, or Latin-1 — so a file that is
   not UTF-8 does not turn into mojibake after a save.
3. `RemoteFs.writeBytes(path, bytes)` puts the bytes on the server:
   - the path is resolved, so `~` becomes the home folder
   - the scratch file `<path>.remote-textedit.tmp` is removed if it is
     already there
   - the bytes are put into the scratch file
   - the scratch file is renamed over the real one. Some servers will not
     rename a file over one that is already there, so if the rename fails
     the old file is removed and the rename is tried a second time.
4. The state is updated: the text that was saved becomes the text that was
   read, so the file is no longer dirty and the save button goes quiet.

The scratch file is the point. A save that is cut short — a dropped
connection, the app being killed — leaves the old file intact instead of
half a new one. The cost is that the file is replaced rather than written
into, so it ends up owned by the user the app logged in as, with the
permissions of a new file, and a symlink at that path becomes a regular
file. See [04-server-setup.md](04-server-setup.md) for what that means in
practice.

The same trick is used for the JSON files on the phone, in `JsonFileStore`.

## The trust-on-first-use host key check

`SshSessionFactory.connect()` gives jsch the file
`filesDir/remote-textedit/known_hosts` — created empty if it is not there
— and sets `StrictHostKeyChecking` to `ask`. jsch then asks the `UserInfo`
object whether it should go ahead.

There are two different questions in there, and the answers are not the same:

- *"The authenticity of host 'x' can't be established. `ssh-ed25519` key
  fingerprint is `SHA256:...`. Are you sure you want to continue
  connecting?"* — a server that has never been seen. The answer is yes, and
  jsch writes the host key down, so from then on the same key is expected.
- *"WARNING: REMOTE HOST IDENTIFICATION HAS CHANGED! ... Do you want to
  delete the old key and insert the new key?"* — a server whose key has
  changed since it was first met. The answer is no, and the connection
  fails with `HostKey has been changed`.

The code tells them apart by the wording of the question:

```kotlin
override fun promptYesNo(message: String?): Boolean {
    val text = message ?: return false
    // the library asks two different questions here: one for a server
    // that has never been seen, and one for a server whose key has
    // changed. only the first one may be answered yes.
    return text.contains("can't be established")
}
```

So an unknown server is let in once and remembered, and a server whose key
has changed is refused. A server that was genuinely rebuilt has to be let
in by hand: the old line is removed from `known_hosts` first. See
[04-server-setup.md](04-server-setup.md) for how to look at that file.

What remembers the host key today is the `known_hosts` file, in the same
format OpenSSH uses. There is no separate fingerprint column on the server
record, because the file already holds the answer.
