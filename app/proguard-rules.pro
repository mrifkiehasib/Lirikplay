# Add project specific ProGuard rules here.
# Preserve line numbers for readable crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Moshi & LRCLIB DTOs
-keep class com.example.data.remote.** { *; }
-keepclassmembers class com.example.data.remote.** { *; }

# Room entities
-keep class com.example.data.local.** { *; }

# Retrofit
-dontwarn retrofit2.**
-keep class retrofit2.** { *; }
-keepattributes Signature
-keepattributes Exceptions

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
