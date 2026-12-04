# Notevora (Notely) R8 / ProGuard rules
-keep class com.notevora.notely.core.speech.WhisperNativeBridge { *; }
-keep class com.notevora.notely.core.speech.NativeTranscriptSegment { *; }
-keep interface com.notevora.notely.core.speech.WhisperProgressCallback { *; }
-keepclassmembers class * implements com.notevora.notely.core.speech.WhisperProgressCallback {
    void onProgress(int);
}

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.SerializationKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.notevora.notely.**$$serializer { *; }
-keepclassmembers class com.notevora.notely.** { *** Companion; }
-keepclasseswithmembers class com.notevora.notely.** { kotlinx.serialization.KSerializer serializer(...); }

# BouncyCastle & JCA
-dontwarn org.bouncycastle.**
-keep class org.bouncycastle.crypto.generators.Argon2BytesGenerator { *; }
-keep class org.bouncycastle.crypto.params.Argon2Parameters** { *; }

# Firebase Components / ML Kit Text Recognition (keep ComponentRegistrar zero-arg constructors in R8 full mode)
-dontwarn com.google.mlkit.**
-dontwarn com.google.firebase.components.**
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    <init>();
    java.util.List getComponents();
}
-keep class com.google.firebase.components.** { *; }
-keep class com.google.mlkit.common.** { *; }
-keep class com.google.mlkit.vision.** { *; }
-keep class com.google.mlkit.vision.text.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text_bundled_common.** { *; }

# SQLCipher / SQLite
-dontwarn net.sqlcipher.**
-dontwarn net.zetetic.**
-keep class net.sqlcipher.** { *; }
-keep class net.zetetic.** { *; }

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
