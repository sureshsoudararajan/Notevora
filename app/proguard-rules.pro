# Notevora (Notely) R8 / ProGuard rules
-keep class com.notevora.notely.core.speech.WhisperNativeBridge { *; }
-keep class com.notevora.notely.core.speech.NativeTranscriptSegment { *; }

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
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

# ML Kit Text Recognition
-dontwarn com.google.mlkit.**
-keep class com.google.mlkit.vision.text.** { *; }
