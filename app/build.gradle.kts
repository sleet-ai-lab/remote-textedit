import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// =====================
// The app module.
//
// --- WHY THE VERSIONS ARE WRITTEN OUT AND NOT IN A VERSION CATALOG ---
// there are a dozen of them and they move at different speeds. a
// catalog is a right answer when there are more than a handful of
// libraries that move together; here the compose bom already pins the
// compose libraries, so a catalog would mostly be a list of one.
// =====================

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "ai.lab.remotetextedit"

    // android 17 (api 37) — the newest platform the build tools know.
    //
    // the minor version is written out because compose 1.13 asks for
    // api 37.1 or later, and the platform is shipped as the minor
    // release of api 37. `compileSdkMinor` is the second half of the
    // platform's version — 37 and 2 is `platforms;android-37.2`.
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "ai.lab.remotetextedit"

        // api 26 — the oldest android the app runs on.
        //
        // the floor is java.nio.file: the ssh library reads key files
        // through it, and api 26 is the first release that ships the
        // package. api 26 is android 8.0 and covers the overwhelming
        // majority of phones in use.
        minSdk = 26

        // the api the app is tested against.
        targetSdk = 37

        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

// --- THE SSH TESTS ---
// the tests that talk to a real server are told about one with project
// properties, so the test jvm can be given a host it may talk to:
//
//     ./gradlew testDebugUnitTest -Prte.ssh.host=127.0.0.1 \
//         -Prte.ssh.port=2222 -Prte.ssh.user=someone -Prte.ssh.password=secret
//
// without them those tests are skipped rather than failed.
tasks.withType<Test>().configureEach {
    listOf("rte.ssh.host", "rte.ssh.port", "rte.ssh.user", "rte.ssh.password").forEach { name ->
        (project.findProperty(name) as String?)?.let { systemProperty(name, it) }
    }
}

dependencies {
    // --- THE COMPOSE BOM --- one version for every compose library:
    // ui, foundation, material3 and the icons. the bom is the only
    // version of the compose libraries that is written here — the rest
    // follow it.
    val composeBom = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    // --- THE ICONS --- the star, the folder and the file glyphs the
    // browser draws are not in the core set.
    implementation("androidx.compose.material:material-icons-extended")

    // --- THE NAVIGATION --- the bottom bar and the pages behind it.
    implementation("androidx.navigation:navigation-compose:2.10.2")

    // --- THE SSH CLIENT --- the transport the whole app is built on.
    // it speaks ssh2 and sftp, and it is the maintained fork of the
    // original jsch, so it understands the key exchange algorithms a
    // current openssh server offers.
    implementation("com.github.mwiede:jsch:2.28.9")

    // --- THE CRYPTOGRAPHY BEHIND ED25519 --- the ssh library does its
    // ed25519 work through bouncycastle, because android has no ed25519
    // of its own. without this on the classpath an ed25519 key cannot be
    // made and an ed25519 key cannot be used to log in.
    implementation("org.bouncycastle:bcprov-jdk18on:1.86")

    // --- THE JSON --- the connections, the keys and the stars are kept
    // as json files in the app's own storage.
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")

    // --- THE COROUTINES --- every ssh call is blocking, and the calls
    // are made off the main thread.
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    // --- THE TESTS --- the pages are drawn on the jvm by robolectric,
    // so the ui can be tested without a phone or an emulator.
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("androidx.test.ext:junit:1.3.0")
    testImplementation("androidx.compose.ui:ui-test-junit4")

    // --- THE TESTS ON A PHONE --- the ssh tests that need the phone's own
    // keystore and a real server to talk to.
    androidTestImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.6.2")

    // --- THE COROUTINES IN THE TESTS --- the tests that wait for the
    // app's own work need a clock they can hold still.
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")

    // --- THE JSON IN THE TESTS --- android's own json is a stub in a
    // test that does not boot android, and a stub that throws is no
    // use to a test of the app's own json. this is the real thing.
    testImplementation("org.json:json:20260814")
}
