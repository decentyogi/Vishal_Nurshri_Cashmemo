# Keep generic signatures and annotations for Retrofit & Gson
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes *Annotation*

# Keep our DTOs and Domain Models used by Gson / Retrofit
-keep class com.vishalnursery.cashmemo.data.remote.dto.** { *; }
-keep class com.vishalnursery.cashmemo.data.ocr.** { *; }
-keep class com.vishalnursery.cashmemo.domain.model.** { *; }
-keep class com.vishalnursery.cashmemo.domain.sync.** { *; }
-keep class com.vishalnursery.cashmemo.data.sync.** { *; }
-keep class com.vishalnursery.cashmemo.data.local.*Draft* { *; }
-keep class com.vishalnursery.cashmemo.data.local.DraftStore { *; }
-keep class com.vishalnursery.cashmemo.ui.components.SavedPageSetupPayload { *; }
-keep class com.vishalnursery.cashmemo.ui.components.PageSetupExportAction { *; }
-keep class com.vishalnursery.cashmemo.domain.util.ParsedRateRow { *; }
-keep class com.vishalnursery.cashmemo.domain.util.AiTextParser$** { *; }
-keep class com.vishalnursery.cashmemo.ui.viewmodel.RateLink { *; }
-dontwarn io.grpc.**
-keep class io.grpc.** { *; }
-dontwarn com.google.errorprone.annotations.**
-dontwarn com.google.j2objc.annotations.**
-dontwarn org.checkerframework.**
-dontwarn sun.misc.Unsafe

# Retrofit
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn javax.annotation.**
-dontwarn kotlin.Unit
-dontwarn retrofit2.Platform$Java8
-keep class retrofit2.** { *; }

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**

# Gson
-keep class com.google.gson.** { *; }
-keep class * extends com.google.gson.TypeAdapter
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer
