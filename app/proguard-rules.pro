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

# Keep Shizuku & AIDL privileged user service
-keep class com.latch.btguard.ILatchBtPrivilegedService { *; }
-keep class com.latch.btguard.ILatchBtPrivilegedService$* { *; }
-keep class com.latch.btguard.service.LatchShizukuUserService { *; }
-keep class rikka.shizuku.** { *; }
-keep class org.lsposed.hiddenapibypass.** { *; }
-dontwarn rikka.shizuku.**
-dontwarn org.lsposed.hiddenapibypass.**
