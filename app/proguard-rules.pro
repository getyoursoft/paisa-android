# PAISA Release ProGuard / R8 Rules
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

# Kotlinx Serialization
-keepattributes RuntimeVisibleAnnotations, AnnotationDefault
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keep,includedescriptorclasses class com.paisa.finance.**$$serializer { *; }
-keepclassmembers class com.paisa.finance.** {
    *** Companion;
}
-keepclasseswithmembers class com.paisa.finance.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room entities
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }

# Ktor / OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.slf4j.**
-dontwarn io.ktor.**

# Firebase / Credentials
-keepattributes Signature
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**
