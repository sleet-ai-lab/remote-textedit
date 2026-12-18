// =====================
// Top-level build file.
//
// --- WHY THE KOTLIN PLUGIN IS NOT HERE --- android gradle plugin 9
// has BUILT-IN KOTLIN: it brings the kotlin gradle plugin in itself,
// so the `org.jetbrains.kotlin.android` plugin must NOT be applied
// any more.
//
// the compose compiler plugin IS applied, because agp's built-in
// kotlin does not turn the compose compiler on by itself.
//
// the versions live in ONE place — this file — so a bump is one edit
// and not a hunt. see ./docs/02-project-structure.md for what each
// one is.
// =====================

plugins {
    id("com.android.application") version "9.5.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.5.0" apply false
}
