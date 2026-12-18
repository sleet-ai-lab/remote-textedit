# =====================
# proguard
# =====================

# --- THE SSH CLIENT --- jsch reaches its ciphers, key factories and
# key agreement code by name, so the shrinker has to be told to keep
# them.
-keep class com.jcraft.jsch.** { *; }
-keep class com.jcraft.jzlib.** { *; }
-dontwarn com.jcraft.jsch.**
-dontwarn com.jcraft.jzlib.**

# --- THE KEY AGENT --- jsch asks the platform for an ssh agent when
# one is configured; the class is missing on android and that is fine.
-dontwarn com.jcraft.jsch.agentproxy.**
-dontwarn com.jcraft.jsch.jce.**

# --- THE SERIALIZER --- kotlinx.serialization generates a companion
# object per @Serializable class and looks it up by reflection.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class ai.lab.remotetextedit.**$$serializer { *; }
-keepclassmembers class ai.lab.remotetextedit.** {
    *** Companion;
}
-keepclasseswithmembers class ai.lab.remotetextedit.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# --- THE CRYPTOGRAPHY --- bouncycastle is here for ed25519. the parts of
# it that android has no answer for are only reached on a desktop jvm.
-keep class org.bouncycastle.crypto.params.** { *; }
-keep class org.bouncycastle.crypto.signers.** { *; }
-keep class org.bouncycastle.util.** { *; }
-dontwarn org.bouncycastle.**
-dontwarn org.bouncycastle.asn1.**
-dontwarn org.bouncycastle.openssl.**
-dontwarn org.bouncycastle.pkcs.**
-dontwarn org.bouncycastle.x509.**
-dontwarn org.bouncycastle.operator.**
-dontwarn org.bouncycastle.cert.**
-dontwarn org.bouncycastle.tsp.**
-dontwarn org.bouncycastle.cms.**
-dontwarn org.bouncycastle.ssl.**
-dontwarn org.bouncycastle.http.**
-dontwarn org.bouncycastle.iana.**
-dontwarn org.bouncycastle.oer.**
-dontwarn org.bouncycastle.math.**
-dontwarn org.bouncycastle.util.**
