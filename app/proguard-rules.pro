# Keep Room-generated implementations and Compose entry points.
-keep class com.boycovd.quickworkout.data.db.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
-dontwarn androidx.compose.**
