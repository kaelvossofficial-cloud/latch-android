# Keep Kotlinx Serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.latch.btguard.data.**$$serializer { *; }
-keepclassmembers class com.latch.btguard.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.latch.btguard.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Chris Banes Haze blur runtime classes
-dontwarn dev.chrisbanes.haze.**
