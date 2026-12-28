# =============================================================================
# core:feature-toggles consumer ProGuard / R8 rules
# =============================================================================

# Feature enum values are looked up by name in remote config payloads.
-keepclassmembers enum com.kmp.base.core.feature.Feature { *; }

# FeatureToggleService is injected via Koin — interface must survive.
-keep interface com.kmp.base.core.feature.FeatureToggleService { *; }
-keep class * implements com.kmp.base.core.feature.FeatureToggleService { *; }

# LocalFeatureToggleService uses atomicfu under the hood; keep its fields.
-keepclassmembers class com.kmp.base.core.feature.LocalFeatureToggleService { *; }

# OverridableFeatureToggleService is injected as FeatureToggleService; keep it for Koin resolution.
-keep class com.kmp.base.core.feature.OverridableFeatureToggleService { *; }

# RemoteFeatureToggleService is referenced directly by featureToggleModule.
-keep class com.kmp.base.core.feature.RemoteFeatureToggleService { *; }

# FeatureVariant is a data class referenced in analytics exposure lambdas.
-keep class com.kmp.base.core.feature.FeatureVariant { *; }
-keepclassmembers enum com.kmp.base.core.feature.FeatureVariant$Source { *; }
