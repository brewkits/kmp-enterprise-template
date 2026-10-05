# =============================================================================
# composeApp ProGuard / R8 Rules
# =============================================================================
# R8 full mode is active for release builds (minifyEnabled = true).
# Most third-party libraries ship their own consumer rules inside the AAR;
# only add rules here when R8 strips something that breaks at runtime.
# Prefer -keepnames / -keep over blanket -keep class ** { *; } which defeats
# dead-code stripping and inflates APK/AAB size.
# =============================================================================


# ── Kotlin ────────────────────────────────────────────────────────────────────
# Kotlin metadata is required for reflection-based APIs (serialization, Koin).
-keep class kotlin.Metadata { *; }
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# Kotlin coroutines — keep debug info for crash-stack clarity.
-keepnames class kotlinx.coroutines.** { *; }
-keepclassmembers class kotlinx.coroutines.** { *; }
# DO NOT add "-assumenosideeffects class <pattern> { *; }" here. A rule removing the coroutine
# debug agent ("-assumenosideeffects class kotlinx.coroutines.debug.** { *; }") made every
# minified build crash at launch: FirebaseInitProvider threw "DependencyCycleException:
# Dependency cycle detected: []". The member wildcard also matches methods inherited from
# java.lang.Object (equals/hashCode/...), which is what Firebase's component graph relies on.
# Proven by bisection on an emulator: removing only that line fixes the launch. The debug
# agent is not part of the release classpath anyway, so the rule bought nothing.


# ── Kotlinx Serialization ─────────────────────────────────────────────────────
# @Serializable data classes need their constructors and fields to survive shrinking.
# The serialization plugin emits a companion object; it must not be renamed.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    static ** Companion;
    static ** serializer();
    kotlinx.serialization.descriptors.SerialDescriptor serialVersionUID;
}
-keepclasseswithmembers class ** {
    @kotlinx.serialization.Serializable <fields>;
}


# ── Koin ─────────────────────────────────────────────────────────────────────
# Koin 4.x uses class names as keys at runtime when using koinOf<T>() / inject<T>().
# Do NOT rename any class injected through Koin or you'll get NoClassDefFoundError.
-keepnames class org.koin.** { *; }
-keep class org.koin.core.** { *; }


# ── Ktor ─────────────────────────────────────────────────────────────────────
# Ktor ships consumer rules inside its AAR; most classes are kept automatically.
# Only add targeted keeps if runtime errors appear — avoid blanket -keep io.ktor.** { *; }
# which prevents R8 from removing unused engines and quadruples the Ktor footprint.
-keepnames class io.ktor.client.** { *; }
-keep class io.ktor.serialization.** { *; }


# ── Room KMP ─────────────────────────────────────────────────────────────────
# Room generates DAO implementations at compile time; the generated class names
# must survive renaming (e.g. AppDatabase_Impl).
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Database class * { *; }
-keep @androidx.room.Dao class * { *; }
-keep @androidx.room.Entity class * { *; }
-keepclassmembers @androidx.room.Entity class * { *; }


# ── SQLCipher ─────────────────────────────────────────────────────────────────
# SQLCipher loads the native library via JNI; keep the Java bridge.
# Modern SQLCipher (4.6.1+) uses net.zetetic.database.sqlcipher package.
-keep class net.zetetic.database.sqlcipher.** { *; }
-dontwarn net.zetetic.database.sqlcipher.**
# Legacy package kept for backward compatibility if needed by other libs
-keep class net.sqlcipher.** { *; }
-dontwarn net.sqlcipher.**


# ── App — Data / Network models ───────────────────────────────────────────────
# Ktor deserializes JSON directly into these classes via Kotlinx Serialization.
# Their field names must not be renamed (they mirror the JSON keys from the API).
-keep @kotlinx.serialization.Serializable class com.kmp.base.** { *; }
-keepclassmembers class com.kmp.base.**.data.model.** { *; }
-keepclassmembers class com.kmp.base.**.data.entity.** { *; }
-keep class com.kmp.base.core.ui.sdui.** { *; }


# ── App — MVI State classes ───────────────────────────────────────────────────
# States that opt into SavedStateHandle serialization must keep their fields
# (Json.encodeToString / decodeFromString uses field names as JSON keys).
-keepclassmembers @kotlinx.serialization.Serializable class ** extends com.kmp.base.core.common.mvi.** { *; }


# ── Compose ───────────────────────────────────────────────────────────────────
# Compose compiler generates stable group keys based on class names; renaming
# them breaks recomposition skip logic (StrongSkipping).
-keepnames class androidx.compose.** { *; }
-keepnames class org.jetbrains.compose.** { *; }


# ── Suppress noisy warnings from optional / KMP stubs ───────────────────────
-dontwarn kotlin.reflect.jvm.**
-dontwarn org.slf4j.**
-dontwarn javax.annotation.**
