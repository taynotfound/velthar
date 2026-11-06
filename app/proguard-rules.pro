# On-device AI runtime: called from native code via JNI and uses Gson reflection internally.
-keep class com.google.ai.edge.litertlm.** { *; }
-keepclassmembers class com.google.ai.edge.litertlm.** { native <methods>; }
-keep class com.google.gson.** { *; }
-keepattributes Signature, *Annotation*, InnerClasses, EnclosingMethod
-dontwarn com.google.ai.edge.litertlm.**

# kotlinx.serialization ships its own rules; keep our @Serializable models' companions just in case.
-keepclassmembers @kotlinx.serialization.Serializable class app.velthar.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}

# sherpa-onnx (offline voices): native code reads the config classes' fields by name via JNI.
-keep class com.k2fsa.sherpa.onnx.** { *; }

# Readable crash reports
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile

# The on-device runtime depends on kotlin-reflect, which needs Kotlin metadata.
-keep class kotlin.Metadata { *; }

# MediaPipe image generator: JNI + protobuf-lite reflection
-keep class com.google.mediapipe.** { *; }
-keep class com.google.protobuf.** { *; }
-dontwarn com.google.mediapipe.**
-dontwarn com.google.protobuf.**
-dontwarn com.google.auto.value.**
-dontwarn javax.annotation.**
-dontwarn com.google.errorprone.annotations.**
# MediaPipe logs through Flogger, which loads its backend by class name; renaming it breaks ImageGenerator's static init.
-keep class com.google.common.flogger.** { *; }
-dontwarn com.google.common.flogger.**
