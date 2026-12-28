# =============================================================================
# core:navigation consumer ProGuard / R8 rules
# =============================================================================

# NavRoute constants are referenced as string literals across feature modules;
# the object and its fields must not be renamed.
-keepclassmembers class com.kmp.base.core.navigation.NavRoute { *; }

# Navigator interface is injected via Koin.
-keep interface com.kmp.base.core.navigation.Navigator { *; }
-keep class * implements com.kmp.base.core.navigation.Navigator { *; }

# DeepLinkRouter — deep link URIs matched at runtime against registered routes.
-keep class com.kmp.base.core.navigation.DeepLinkRouter { *; }
-keepclassmembers class com.kmp.base.core.navigation.DeepLinkRouter { *; }
