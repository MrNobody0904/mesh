# MeshConnect ProGuard / R8 Rules
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room entities and DAOs
-keep class com.example.data.local.** { *; }

# Nearby Connections API
-keep class com.google.android.gms.nearby.** { *; }
-dontwarn com.google.android.gms.nearby.**

# Mesh protocol & crypto serialization models
-keep class com.example.mesh.MeshEnvelope { *; }
-keep class com.example.security.** { *; }
