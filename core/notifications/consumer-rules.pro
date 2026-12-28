# =============================================================================
# core:notifications consumer ProGuard / R8 rules
# =============================================================================

# PushPayload is deserialized from JSON push notification data — field names
# must match the incoming payload keys exactly.
-keep @kotlinx.serialization.Serializable class com.kmp.base.core.notifications.** { *; }
-keepclassmembers class com.kmp.base.core.notifications.** { *; }

# PushNotificationHandler is invoked by platform callbacks — keep all members.
-keep class com.kmp.base.core.notifications.PushNotificationHandler { *; }
-keep class * implements com.kmp.base.core.notifications.PushNotificationHandler { *; }
