# Keep Kotlin metadata for reflection-free coroutines & DataStore safety
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep DataStore preferences protobuf rules handled by AAR consumer rules,
# plus defensive rules for DroidStorage domain models if needed
-keep class com.droidstorage.app.domain.model.** { *; }
