# =============================================================================
# core:logger consumer ProGuard / R8 rules
# =============================================================================

# LogTree implementations are planted by class name at app init — renaming them
# causes ClassNotFoundException at startup.
-keep interface com.kmp.base.core.logger.LogTree { *; }
-keep class * implements com.kmp.base.core.logger.LogTree { *; }

# AppLogger is a global singleton; its static members must not be inlined away.
-keep class com.kmp.base.core.logger.AppLogger { *; }

# AppLogLevel enum values are used in conditional log filtering.
-keepclassmembers enum com.kmp.base.core.logger.AppLogLevel { *; }

# BuildConfiguration is injected by Koin and checked in every tree.
-keep interface com.kmp.base.core.logger.BuildConfiguration { *; }
-keep class * implements com.kmp.base.core.logger.BuildConfiguration { *; }
