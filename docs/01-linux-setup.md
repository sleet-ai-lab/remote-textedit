# 01 — Linux setup (userspace, no sudo required)

This guide sets up an Android build environment in **userspace**: the JDK and
the Android SDK both live in `$HOME`, and nothing is installed with `apt` or
as root. This is the layout the machine this project is built on already has.

## 1. What gets installed

| Tool | Version used | Install location |
|---|---|---|
| Eclipse Temurin JDK | 21.0.13.1+2 | `~/jdk/jdk-21.0.13.1+2` |
| Android cmdline-tools | 12.0 (build 11076708) | `~/Android/Sdk/cmdline-tools/latest` |
| Android SDK packages | platform-tools, platforms;android-37.2, build-tools;37.0.0 | `~/Android/Sdk` |
| Gradle | 9.9.4 (through the wrapper, `./gradlew`) | `~/.gradle/wrapper/dists` |

The JDK is 21 and the code is compiled to Java 17 bytecode. Those are two
different things: `compileOptions` and `jvmTarget` in `app/build.gradle.kts`
say 17, and the JDK that runs Gradle is 21. Gradle 9.9.4 and AGP 9.5.3 both
run happily on 21, and the older JDK on the machine (`~/tools/jdk-17`) works
too if you prefer it.

## 2. Install the JDK (userspace)

Temurin is downloaded as a tarball and unpacked, so there is nothing to
install and nothing to keep up to date.

```bash
mkdir -p ~/jdk /tmp/android-setup && cd /tmp/android-setup

curl -L -o jdk21.tar.gz \
  "https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/OpenJDK21U-jdk_x64_linux_hotspot_21.0.13.1_2.tar.gz"

mkdir -p ~/jdk/jdk-21.0.13.1+2
tar xzf jdk21.tar.gz -C ~/jdk/jdk-21.0.13.1+2 --strip-components=1
~/jdk/jdk-21.0.13.1+2/bin/java -version
```

The last line should say `openjdk version "21.0.13.1"`. The build number in
the folder name has to match the one in the download URL, because the
`%2B` in the URL is a `+` in the release tag.

## 3. Install the Android cmdline-tools (userspace)

```bash
cd /tmp/android-setup

curl -L -o cmdtools.zip \
  "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"

rm -rf ~/Android/Sdk/cmdline-tools/latest
mkdir -p ~/Android/Sdk/cmdline-tools
unzip -q cmdtools.zip -d ~/Android/Sdk/cmdline-tools/tmp
mkdir -p ~/Android/Sdk/cmdline-tools/latest
mv ~/Android/Sdk/cmdline-tools/tmp/cmdline-tools/* ~/Android/Sdk/cmdline-tools/latest/
rm -rf ~/Android/Sdk/cmdline-tools/tmp
```

The zip holds a `cmdline-tools` folder inside it, so it is unpacked twice:
once out of the zip, and once out of that folder into `latest`.

## 4. Install the SDK packages and accept the licences

```bash
export JAVA_HOME=$HOME/jdk/jdk-21.0.13.1+2
export PATH=$JAVA_HOME/bin:$PATH
export ANDROID_HOME=$HOME/Android/Sdk
export ANDROID_SDK_ROOT=$HOME/Android/Sdk
export PATH=$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH

yes | sdkmanager --licenses
sdkmanager "platform-tools" "platforms;android-37.2" "build-tools;37.0.0"
```

`yes | sdkmanager --licenses` answers the prompts for you. It has to be run
once per machine, or the build stops with a licence error on the first
dependency it wants to fetch.

The platform is `android-37.2` and not `android-37`, because the build file
asks for API 37 with the minor release:

```kotlin
compileSdk = 37
compileSdkMinor = 2
```

`platforms;android-37.2` is the package that provides it. The emulator and
the system images are not needed to build the app.

## 5. Persist the environment variables

Add this to `~/.bashrc` (or `~/.zshrc`):

```bash
export JAVA_HOME=$HOME/jdk/jdk-21.0.13.1+2
export ANDROID_HOME=$HOME/Android/Sdk
export ANDROID_SDK_ROOT=$HOME/Android/Sdk
export PATH=$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH
```

Then `source ~/.bashrc` and check that it took:

```bash
java -version
sdkmanager --version
adb --version
```

## 6. local.properties

Gradle finds the SDK through `ANDROID_HOME`, so `local.properties` is not
needed. It is written anyway, because it is the one thing that makes the
error message "SDK location not found" go away for good:

```properties
sdk.dir=/home/YOU/Android/Sdk
```

The file sits in the repo root and is **gitignored** — it holds an absolute
path that is only true on one machine.

## Troubleshooting

- `JAVA_HOME is not set` — export it before running Gradle. The build needs
  a JDK of 17 or newer; the one in step 2 is 21.
- `SDK location not found` — either `ANDROID_HOME` is not exported, or
  `local.properties` is missing or points at the wrong folder. Check it
  with `echo $ANDROID_HOME` and `ls $ANDROID_HOME/platforms`.
- `Failed to find target with hash string 'android-37.2'` — the platform
  package is not installed. Run `sdkmanager "platforms;android-37.2"`.
- `Could not find method ... for arguments` on a `-D` flag — that is Gradle
  telling you it does not know the property. The project sets no extra
  properties, so a typo in a flag is the usual cause.
- Licences not accepted — run `yes | sdkmanager --licenses` again.

No `sudo` and no admin rights are needed for any of it. Everything lives in
`$HOME`.
