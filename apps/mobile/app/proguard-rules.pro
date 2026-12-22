# R8 rules for the release build.
# kotlinx-serialization, OkHttp, Coil and Compose ship their own consumer rules; these cover the app itself.

# Keep line numbers so crash reports stay readable
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# @Serializable models: keep the generated serializers and companions (belt and braces next to the library rules)
-keepclassmembers @kotlinx.serialization.Serializable class io.github.salihcimen.kite.** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class io.github.salihcimen.kite.**$$serializer { *; }

# OkHttp optional platform classes
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
