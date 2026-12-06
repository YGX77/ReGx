# Keep line numbers for readable crash traces.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
# kotlinx.serialization is only used through JsonElement trees (no @Serializable classes),
# so no extra keep rules are needed.
