# Room, Hilt, WorkManager, and Retrofit all ship their own consumer ProGuard rules
# bundled in their AARs, so they don't need manual keep rules here. The blocks below
# cover the libraries that specifically need help, or that are security-critical
# enough to be worth guaranteeing rather than assuming R8 leaves them alone.

# --- kotlinx.serialization ---------------------------------------------------
# Every @Serializable DTO under data/remote/dto needs its generated $serializer
# companion kept, or the JSON converter breaks silently at runtime instead of at
# compile time. Standard rules recommended by the kotlinx.serialization project,
# scoped to our own package so we're not blanket-keeping third-party serializers.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.sadaqayejariyah.app.**$$serializer { *; }
-keepclassmembers class com.sadaqayejariyah.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.sadaqayejariyah.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# --- androidx.security-crypto (Tink) ------------------------------------------
# EncryptedSharedPreferences (used for auth token storage) is backed by Google
# Tink, which does some of its own registry/reflection work internally. This is
# the credential-storage layer, so keep it explicitly rather than risk R8
# silently breaking token encryption in a way that's hard to notice until a
# user's session mysteriously stops surviving app restarts.
-keep class com.google.crypto.tink.** { *; }
-keep interface com.google.crypto.tink.** { *; }
-dontwarn com.google.crypto.tink.**

# --- OkHttp / Retrofit ----------------------------------------------------------
# Belt-and-suspenders on top of their bundled consumer rules; harmless if redundant.
-dontwarn okhttp3.**
-dontwarn retrofit2.**
-keepattributes Signature, Exceptions
