# Compose, Room and kotlinx.serialization ship their own rules.
# Enum names are stored in the database and in backups.
-keepclassmembers enum com.pocketshul.gabbai.** { *; }
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
