# =============================================================================
# core:network consumer ProGuard / R8 rules
# These rules are automatically included by any app module that depends on this AAR.
# =============================================================================


# ── SSL Bypass Removal (DEV-only code) ───────────────────────────────────────
# The DEV-flavor SSL bypass (X509TrustManager "trust all") is gated behind:
#   if (environment.flavor == AppFlavor.DEV) { ... }
# In release builds AppFlavor.DEV is a compile-time constant = false.
# R8 performs dead-code elimination automatically when the condition is provably false.
#
# NO explicit -assumenosideeffects rule needed — and an empty body rule is a no-op anyway.
# Verify the bypass is stripped in release via APK Analyzer:
#   Build > Analyze APK > search "X509TrustManager" / "checkServerTrusted" → expect 0 results.


# ── Ktor client ──────────────────────────────────────────────────────────────
# Ktor ships its own consumer rules inside the AAR; no blanket keeps needed here.
# Avoid -keep class io.ktor.** { *; } — it prevents R8 from removing unused
# engines and inflates the APK by ~800KB unnecessarily.
#
# Only keep the content-negotiation and serialization integration that Ktor needs
# at runtime but can't self-declare in its AAR consumer rules:
-keep class io.ktor.serialization.kotlinx.** { *; }
-keepnames class io.ktor.client.plugins.** { *; }


# ── Suppress warnings from optional KMP stubs ────────────────────────────────
-dontwarn io.ktor.client.engine.cio.**
-dontwarn io.ktor.client.engine.apache.**
