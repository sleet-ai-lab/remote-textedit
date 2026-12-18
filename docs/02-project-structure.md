# 02 — Project structure

One Gradle module, Kotlin and Jetpack Compose, Material 3. The source is
grouped by what it does rather than by Android's old layers: there are no
Activities beyond the one, no Fragments and no XML layouts.

```
.
├── README.md
├── LICENSE
├── settings.gradle.kts          # repo name + include(":app")
├── build.gradle.kts             # AGP 9.5.3 + the Kotlin plugin versions
├── gradle.properties            # jvmargs, parallel, caching, AndroidX
├── gradlew / gradlew.bat        # the Gradle 9.9.4 wrapper (commit these)
├── gradle/wrapper/              # wrapper jar + properties (commit these)
├── local.properties             # your sdk.dir (gitignored, never commit)
├── app/
│   ├── build.gradle.kts         # applicationId, SDK levels, the dependencies
│   ├── proguard-rules.pro       # keeps jsch and the serializers alive
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/ai/lab/remotetextedit/
│       │   │   ├── MainActivity.kt            # the one activity
│       │   │   ├── RemoteTextEditApp.kt       # holds the AppContainer
│       │   │   ├── core/
│       │   │   │   └── AppContainer.kt        # the repositories, made once
│       │   │   ├── data/
│       │   │   │   ├── crypto/
│       │   │   │   │   └── SecretBox.kt       # the keystore lockbox
│       │   │   │   ├── local/
│       │   │   │   │   ├── JsonFileStore.kt   # read a json file, write it whole
│       │   │   │   │   ├── KeyRepository.kt   # the ssh keys
│       │   │   │   │   ├── ProfileRepository.kt # the servers
│       │   │   │   │   └── StarRepository.kt  # the starred files
│       │   │   │   ├── model/
│       │   │   │   │   └── Models.kt          # ServerProfile, SshKeyRecord, StarEntry
│       │   │   │   └── ssh/
│       │   │   │       ├── RemoteEntry.kt          # one file or folder
│       │   │   │       ├── RemoteFs.kt             # the file system over sftp
│       │   │   │       ├── RemoteSessionHolder.kt  # keeps one session open
│       │   │   │       ├── SshKeyFactory.kt        # makes the key pairs
│       │   │   │       ├── SshSessionFactory.kt    # opens the sessions
│       │   │   │       └── TextCodec.kt            # bytes in, text out
│       │   │   ├── screens/
│       │   │   │   ├── browser/BrowserScreen.kt + BrowserViewModel.kt
│       │   │   │   ├── connections/ConnectionEditScreen.kt + ConnectionEditViewModel.kt
│       │   │   │   ├── editor/EditorScreen.kt + EditorViewModel.kt
│       │   │   │   ├── keys/KeysScreen.kt + KeysViewModel.kt
│       │   │   │   │        + KeyDetailScreen.kt + GenerateKeyDialog.kt
│       │   │   │   ├── servers/ServersScreen.kt + ServersViewModel.kt
│       │   │   │   └── stars/StarsScreen.kt      # the view model lives in here too
│       │   │   └── ui/
│       │   │       ├── AppViewModel.kt          # appViewModel() helper
│       │   │       ├── components/Common.kt     # EmptyState, LoadingBox, ErrorNote
│       │   │       ├── navigation/AppNav.kt     # the Scaffold + NavHost
│       │   │       ├── navigation/Routes.kt     # the routes and the tabs
│       │   │       └── theme/Color.kt + Theme.kt + Type.kt
│       │   └── res/
│       │       ├── drawable/ic_launcher_foreground.xml
│       │       ├── mipmap-anydpi-v26/ic_launcher.xml + ic_launcher_round.xml
│       │       ├── values/ic_launcher_background.xml
│       │       ├── values/strings.xml           # the app name
│       │       ├── values/themes.xml            # the window theme only
│       │       └── xml/data_extraction_rules.xml # nothing is backed up
│       ├── test/java/ai/lab/remotetextedit/data/ssh/
│       │   ├── SshKeyFactoryTest.kt             # the shape of a public key
│       │   ├── SshTransportTest.kt              # talks to a real server
│       │   └── TextCodecTest.kt                 # bytes in, text out, and back
│       └── androidTest/java/ai/lab/remotetextedit/
│           └── SshEndToEndTest.kt               # the whole way through
└── docs/                        # these guides
```

## Key decisions

- **Single `:app` module.** The app is small enough that splitting it into
  `:feature/*` and `:core/*` would be ceremony. One module means one build
  file to read and one place to look.
- **Compose and Material 3, no XML layouts.** Every screen is a function in
  `screens/`. The only XML left is the window theme in `res/values/themes.xml`,
  which the manifest needs and Compose does not provide.
- **Navigation Compose.** One `NavHost` in `ui/navigation/AppNav.kt` and the
  routes in `ui/navigation/Routes.kt`. Three of them sit in the bottom bar
  (Servers, Keys, Stars) and the rest are pushed on top of it. The bottom
  bar uses `launchSingleTop` with `saveState` and `restoreState`, so each
  tab keeps its place.
- **Theme hoisting.** `RemoteTextEditTheme` is applied once at the root of
  `MainActivity`'s `setContent`, and every screen reads its colours and
  type from `MaterialTheme` rather than choosing its own. The dark flag
  follows the system by default, and on Android 12 and up the colours come
  from the phone's wallpaper. Older phones get the teal scheme in
  `ui/theme/Color.kt`, which is a full set of Material 3 roles rather than
  only the primary ones.
- **No database.** There is no Room, no SQLite and no schema to migrate.
  The servers, the keys and the stars are three JSON files in the app's own
  storage, read whole and written whole. The data is small, the shape is
  fixed, and a file that can be read with `cat` is worth a lot when
  something goes wrong. `JsonFileStore` writes to a scratch file and moves
  it over the real one, so a write that is cut short leaves the old file
  intact, and a file that cannot be parsed is kept aside as
  `*.broken` rather than thrown away.
- **The keystore lockbox.** `data/crypto/SecretBox.kt` is the only thing
  that touches the Android keystore. It holds one AES-256-GCM key under the
  alias `remote-textedit.master.v1`, and everything secret is encrypted
  with it: the private keys and the server passwords. The key itself never
  leaves the platform, and it can only be used while the screen is
  unlocked. A private key is written by jsch in the OpenSSH v1 format and
  then encrypted again with the keystore key, so the file on disk is
  useless to anybody who copies it off the phone.
- **BouncyCastle for the ed25519 keys.** Android has no ed25519 of its own.
  The ssh library does that work through BouncyCastle, and the jar does not
  carry it, so `org.bouncycastle:bcprov-jdk18on` is on the classpath. Without
  it an ed25519 key can neither be made nor used to log in, and the x25519
  key exchange has nothing to fall back on. The tests on a phone cover both
  kinds of key for this reason.
- **`minSdk 26`.** The floor is `java.nio.file`: the ssh library reads key
  files through it, and API 26 is the first release that ships the package.
  API 26 is Android 8.0, which covers the overwhelming majority of phones
  in use.
- **Backups are off.** `android:allowBackup="false"` in the manifest and
  `res/xml/data_extraction_rules.xml` exclude everything from the cloud
  backup and from device transfer. The private keys must never be carried
  off the phone by the system.

## Versions

The versions live in two places on purpose: the plugin versions in the root
`build.gradle.kts`, and the library versions in `app/build.gradle.kts`.

| What | Version |
|---|---|
| Kotlin | 2.5.0 |
| Android Gradle Plugin | 9.5.3 |
| Gradle (wrapper) | 9.9.4 |
| Compose BOM | 2026.12.00 |
| Navigation Compose | 2.10.2 |
| kotlinx.serialization | 1.11.0 |
| kotlinx.coroutines | 1.11.0 |
| JSch (the mwiede fork) | 2.28.9 |
| BouncyCastle (for ed25519) | 1.86 |
| `minSdk` / `targetSdk` / `compileSdk` | 26 / 37 / 37.2 |
| Java and Kotlin bytecode | 17 |

There is no version catalog. There are a dozen versions and they move at
different speeds; the Compose BOM already pins the Compose libraries, so a
catalog would mostly be a list of one.

## Naming

The package is `ai.lab.remotetextedit`, and it is the `namespace` and the
`applicationId` in `app/build.gradle.kts` as well as the `package` line of
every Kotlin file. The app is called **Remote Text Edit** on the launcher.
