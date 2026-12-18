# 03 — Build, install, run

## Prerequisites

`JAVA_HOME` (JDK 17 or newer) and `ANDROID_HOME` set — see
[01-linux-setup.md](01-linux-setup.md).

```bash
export JAVA_HOME=$HOME/jdk/jdk-21.0.13.1+2
export ANDROID_HOME=$HOME/Android/Sdk
export ANDROID_SDK_ROOT=$HOME/Android/Sdk
export PATH=$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH
```

## Debug APK (the one you install on a phone)

```bash
./gradlew assembleDebug
```

It lands here:

```
app/build/outputs/apk/debug/app-debug.apk
```

Install it with ADB (USB debugging on, or an emulator running):

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`-r` replaces the copy that is already there and keeps its data, so the keys
and the servers survive an update. Or copy the APK to the phone and tap it,
with "install unknown apps" allowed for whatever you used to copy it.

The build and the install can also be done in one step:

```bash
./gradlew installDebug
```

## Release APK and bundle

```bash
./gradlew assembleRelease   # app/build/outputs/apk/release/app-release-unsigned.apk
./gradlew bundleRelease     # app/build/outputs/bundle/release/app-release.aab
```

The release build has no signing config, so the APK comes out unsigned and
will not install. `proguard-rules.pro` keeps the ssh library and the
serializers alive for when minification is turned on, but
`isMinifyEnabled` is `false` at the moment, so the rules do nothing yet.

For local work the debug build is enough. For a release that people install,
create a keystore **once**, keep it out of git, and point `signingConfigs`
in `app/build.gradle.kts` at it through environment variables or
`~/.gradle/gradle.properties`:

```properties
REMOTE_TEXTEDIT_STORE_FILE=/secure/path/remote-textedit.jks
REMOTE_TEXTEDIT_STORE_PASSWORD=...
REMOTE_TEXTEDIT_KEY_ALIAS=remote-textedit
REMOTE_TEXTEDIT_KEY_PASSWORD=...
```

The `.gitignore` already keeps `*.jks`, `*.key`, `id_*` and `*.pem` out of
the repository. Do not un-ignore them.

## Looking at the log

```bash
adb logcat -s RemoteTextEdit
```

The app itself does not write to logcat — there is no logging in the code —
so that filter is usually quiet. What you normally want is everything the
app's process said, crashes included:

```bash
adb logcat --pid=$(adb shell pidof -s ai.lab.remotetextedit)
```

Other useful ones:

```bash
adb devices                   # is the phone there?
adb shell dumpsys package ai.lab.remotetextedit | head -20
adb logcat -b crash           # only the crashes
```

## The unit tests

The JVM tests live in `app/src/test/java/ai/lab/remotetextedit/data/ssh/`
and run on the computer, with no phone and no server:

```bash
./gradlew test
```

| Test | What it holds down |
|---|---|
| `TextCodecTest` | the bytes of a file come back the way they went in, including a byte order mark and a file that is not UTF-8 |
| `SshKeyFactoryTest` | the public key has the shape openssh expects, and openssh itself can read the private key |
| `SshTransportTest` | the app can list a folder and write a file on a real server, and a file whose name holds a `*` can still be opened |

`SshTransportTest` needs a server to talk to, and it is skipped unless it is
told about one. The build file passes four project properties into the test
JVM, so they are given with `-P`:

```bash
./gradlew test \
  -Prte.ssh.host=127.0.0.1 \
  -Prte.ssh.port=2222 \
  -Prte.ssh.user=someone \
  -Prte.ssh.password=secret
```

`./gradlew testDebugUnitTest` runs the debug variant only. Without the
properties the transport test is skipped rather than failed, which is what
happens on a machine with no server to hand.

## The instrumented test

`app/src/androidTest/.../SshEndToEndTest.kt` runs the whole way through on
a device: the lockbox, the repositories, the session and the known hosts
file. It needs a phone and a server, and it is skipped without one.

```bash
./gradlew connectedAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.rte.ssh.host=10.0.2.2 \
  -Pandroid.testInstrumentationRunnerArguments.rte.ssh.port=2222 \
  -Pandroid.testInstrumentationRunnerArguments.rte.ssh.user=someone \
  -Pandroid.testInstrumentationRunnerArguments.rte.ssh.password=secret
```

`10.0.2.2` is the host machine as seen from the Android emulator. The
arguments go in with a dot after `RunnerArguments`, one for each name.

## Other commands

```bash
./gradlew tasks --all | grep -i assemble   # the build variants
./gradlew clean                            # throw the build output away
./gradlew lint                             # the android lint checks
```

## On a CI runner

Cache `~/.gradle` and `~/.android` between runs, export the same four
environment variables, and run the build with `--no-daemon` on a fresh
machine:

```bash
./gradlew assembleDebug --no-daemon
```
