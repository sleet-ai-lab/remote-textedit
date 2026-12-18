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
