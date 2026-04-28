# =============================================================================
# core:database consumer ProGuard / R8 rules
# =============================================================================

# Room KMP generates DAO implementations at compile time (e.g. AppDatabase_Impl).
# The generated class names must not be renamed — Room resolves them via reflection.
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Database class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep @androidx.room.Entity class * { *; }
-keepclassmembers @androidx.room.Entity class * { *; }

# Room TypeConverters are invoked by name.
-keep @androidx.room.TypeConverters class * { *; }
-keepclassmembers @androidx.room.TypeConverters class * { *; }

# The database factory interface is injected via Koin.
-keep interface com.kmp.base.core.database.RoomDatabaseFactory { *; }
-keep class * implements com.kmp.base.core.database.RoomDatabaseFactory { *; }

# Suppress warnings from optional Room KMP stubs not present on all platforms.
-dontwarn androidx.room.**
