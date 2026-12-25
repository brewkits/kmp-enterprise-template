plugins {
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.skie) apply false
    alias(libs.plugins.roborazzi) apply false
    alias(libs.plugins.kover)
    alias(libs.plugins.spotless) apply false
    alias(libs.plugins.detekt)
    alias(libs.plugins.dependencyGuard) apply false

    // 🛡️ Firebase Infrastructure
    id("com.google.gms.google-services") version "4.5.0" apply false
    id("com.google.firebase.crashlytics") version "3.0.8" apply false
    id("com.google.firebase.appdistribution") version "5.3.0" apply false

    // Version update checker
    id("com.github.ben-manes.versions") version "0.64.0"
}

apply(plugin = "org.jetbrains.kotlinx.kover")
apply(plugin = "com.diffplug.spotless")

subprojects {
    if (path.startsWith(":core:") || path.startsWith(":feature:")) {
        apply(plugin = "org.jetbrains.kotlinx.kover")
    }

    // ktor-client-okhttp:3.6.0 pulls okhttp 5.5.0, whose AAR raised minCompileSdk to 37 — above
    // what this project's still-AGP-8.x module structure supports (max compileSdk 36 on 8.13.2).
    // Cap at the last okhttp release built against compileSdk 36 until the AGP 9 / Android-KMP
    // library plugin migration happens (see MultiplatformLibraryConventionPlugin.kt).
    configurations.all {
        resolutionStrategy.force("com.squareup.okhttp3:okhttp:5.4.0")
    }
}

dependencies {
    kover(project(":core:common"))
    kover(project(":core:database"))
    kover(project(":core:error"))
    kover(project(":core:feature-toggles"))
    kover(project(":core:logger"))
    kover(project(":core:navigation"))
    kover(project(":core:network"))
    kover(project(":core:notifications"))
    kover(project(":core:storage"))
    kover(project(":core:ui"))
    kover(project(":core:telemetry"))
    kover(project(":feature:login:api"))
    kover(project(":feature:login:impl"))
    kover(project(":feature:market:api"))
    kover(project(":feature:market:impl"))
    kover(project(":feature:portfolio:api"))
    kover(project(":feature:portfolio:impl"))
    kover(project(":feature:settings:api"))
    kover(project(":feature:settings:impl"))

    // Previously absent from the aggregation, so the "80% coverage" gate measured a
    // hand-picked subset that excluded — among others — :feature:user, the module guide
    // holds up as the reference api/impl implementation.
    kover(project(":feature:user:api"))
    kover(project(":feature:user:impl"))
    kover(project(":feature:auth-otp:api"))
    kover(project(":feature:auth-otp:impl"))
    kover(project(":feature:onboarding:api"))
    kover(project(":feature:onboarding:impl"))
    kover(project(":feature:synergy-demo:api"))
    kover(project(":feature:synergy-demo:impl"))
    kover(project(":core:miniapp-api"))
    kover(project(":core:miniapp-runtime"))
    kover(project(":mini_apps:booking:api"))
    kover(project(":mini_apps:booking:impl"))
    kover(project(":mini_apps:splitbill:impl"))
    kover(project(":feature:showcase:api"))
    kover(project(":feature:showcase:impl"))
    kover(project(":feature:wallet:api"))
    kover(project(":feature:wallet:impl"))
    kover(project(":feature:store:api"))
    kover(project(":feature:store:impl"))
}

kover {
    reports {
        filters {
            excludes {
                // Compose UI. Covered by Roborazzi screenshot tests, which assert rendered
                // output — line coverage of a @Composable measures almost nothing.
                classes(
                    "*Page", "*PageKt", "*Page\$*",
                    "*Screen", "*ScreenKt", "*Screen\$*",
                    "*ComposableSingletons*"
                )
                packages(
                    "com.kmp.base.core.ui.component",
                    "com.kmp.base.core.ui.components",
                    "com.kmp.base.core.ui.theme",
                    "com.kmp.base.core.ui.model",
                    "com.kmp.base.core.ui.interop"
                )
                // The showcase panel's composables (overlay, tabs), same reason as above. Its
                // view model and data classes stay measured.
                classes("com.kmp.base.feature.showcase.presentation.*Kt")
                // Koin DSL — declarations, not logic.
                classes("*Module", "*ModuleKt")
                packages("com.kmp.base.*.di")
                // Generated: Room implementations, serializers, Compose resource accessors,
                // BuildConfig. Testing generated code tests the generator, not this project.
                classes(
                    "*_Impl", "*_Impl\$*",
                    "*\$\$serializer",
                    "*String0_*", "*Res\$*",
                    "*BuildConfig*"
                )
                // Demo-only fake network engine; it exists to avoid a backend, not to be tested.
                classes("*MockNetworkEngine*")
                // Generated by the Compose resources plugin.
                classes("*ActualResourceCollectors*")
                // Thin wrappers over Android Keystore that a JVM test cannot run: they are
                // covered by the on-device suite instead (connectedAndroidDeviceTest, see
                // doc/guides/DEVICE_TESTING_GUIDE.md). Only classes with such a test belong here.
                classes(
                    "com.kmp.base.core.common.auth.AppLockKey*",
                    "com.kmp.base.core.storage.KeystoreEntryCipher*",
                    "com.kmp.base.core.storage.SecureStoreKeystore*"
                )
            }
        }

        verify {
            // A real gate at last. `koverVerify` has been running in CI under the label
            // "Threshold 80%" since the beginning while no verification rule existed anywhere
            // in the build — with no rules configured Kover always succeeds, so the step could
            // never fail. Measured line coverage at the time this rule was introduced was
            // 52.9% overall and 55.4% across the non-excluded (logic) classes above.
            //
            // This is a ratchet: it starts at the real measured value and is raised as tests
            // land, rather than being set to an aspirational 80% and then switched off the
            // first time it blocks a merge. Override for experiments with
            // `-Pcoverage.min.line=60`; raise the default here when coverage improves.
            //
            // Current: 67% floor. Measured 69.1% on a clean local build (2026-12-23, after the
            // mini-app lifecycle, user repository and money formatting tests); CI has read up to
            // ~1.3 points lower than local for the same code, so the floor trails by two.
            // Target:  80%. Closing that gap is tracked as its own work item — the largest
            //          contributors are feature/*/presentation ViewModels and the
            //          core/common packages that have no tests at all.
            rule {
                bound {
                    minValue = (providers.gradleProperty("coverage.min.line").orNull ?: "67").toInt()
                }
            }
        }
    }
}

// Detekt — static analysis with custom MVI rules.
//
// Applied PER MODULE rather than once at the root. The previous root-only setup passed glob
// patterns ("core/*/src/commonMain") to ConfigurableFileCollection.setFrom, which does NOT
// expand wildcards — Gradle treated each as a literal directory name, found nothing, and
// detekt silently analysed zero files (build/reports/detekt/detekt.xml was an empty
// <checkstyle/> document). The custom NoBlockingCallInExecute rule therefore never ran.
//
// Per-module application also fixes the second half of the problem: `src` here covers every
// source set (androidMain, iosMain, commonTest, ...), not just commonMain, and it reaches
// modules the old glob list omitted entirely — mini_apps/, feature/di-aggregator, tools/.
// ArchitectureGuard — enforces the module dependency rules at configuration time.
//
// The project guide stated these rules were "enforced at Gradle sync by ArchitectureGuard
// in build.gradle.kts". No such thing existed anywhere in the repo. The rules happen to be
// respected today (verified: zero violations), but nothing would have caught the first one.
//
//   * :core:*        must never depend on :feature:* or :mini_apps:*
//   * an :impl        must never depend on another :impl — only on its :api (this covers
//                     :mini_apps:*:impl as well as :feature:*:impl)
//   * an :api         must never depend on any :impl (it would drag the implementation into
//                     every consumer of the contract)
//   * :composeApp     must never depend on an :impl directly — only through the aggregator
//
// :feature:di-aggregator is the single sanctioned exception: aggregating every :impl in one
// place is exactly its purpose, and it is what keeps the impls off composeApp's classpath.
subprojects {
    if (path == ":feature:di-aggregator") return@subprojects

    // Inspect the configurations dependencies are DECLARED in (commonMainImplementation,
    // androidMainApi, ...). The resolvable *CompileClasspath configurations only inherit via
    // extendsFrom, so their own `dependencies` set is empty and checking those finds nothing.
    // Test configurations are exempt: a test fixture may legitimately reach for another impl.
    configurations
        .matching { !it.name.contains("Test", ignoreCase = true) }
        .configureEach {
            dependencies.withType<ProjectDependency>().configureEach {
                val from = this@subprojects.path
                val to = this.path
                check(!(from.startsWith(":core:") && (to.startsWith(":feature:") || to.startsWith(":mini_apps:")))) {
                    "ArchitectureGuard: $from is a core module and must not depend on $to. " +
                        "Move the shared type into :core: or an :api module."
                }
                check(!(from.endsWith(":api") && to.endsWith(":impl"))) {
                    "ArchitectureGuard: $from is a contract module and must not depend on $to."
                }
                check(!(from == ":composeApp" && to.endsWith(":impl"))) {
                    "ArchitectureGuard: :composeApp must not depend on $to directly; " +
                        "wire it through :feature:di-aggregator."
                }
                check(!(from.endsWith(":impl") && to.endsWith(":impl") && from != to)) {
                    "ArchitectureGuard: $from must not depend on $to. " +
                        "Depend on ${to.removeSuffix(":impl")}:api instead."
                }
            }
        }
}

subprojects {
    // :tools:detekt-rules provides the ruleset; making it depend on itself would be circular.
    if (path == ":tools:detekt-rules") return@subprojects

    apply(plugin = "io.gitlab.arturbosch.detekt")

    configure<io.gitlab.arturbosch.detekt.extensions.DetektExtension> {
        config.setFrom(rootProject.file("config/detekt.yml"))
        buildUponDefaultConfig = true
        parallel = true
        // Pre-existing violations are recorded per module so the gate can be switched on
        // immediately and the debt burned down separately, instead of blocking all work.
        baseline = file("detekt-baseline.xml")
    }

    dependencies {
        "detektPlugins"(project(":tools:detekt-rules"))
    }

    tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach {
        setSource(files("src"))
        include("**/*.kt")
        exclude("**/build/**", "**/resources/**")
        reports {
            xml.required.set(true)
            html.required.set(true)
        }
    }

    // DetektCreateBaselineTask is a separate task type and does NOT inherit the source set
    // configured above — without this the `detektBaseline` task analyses nothing and silently
    // writes no baseline file.
    tasks.withType<io.gitlab.arturbosch.detekt.DetektCreateBaselineTask>().configureEach {
        setSource(files("src"))
        include("**/*.kt")
        exclude("**/build/**", "**/resources/**")
        baseline.set(file("detekt-baseline.xml"))
    }
}

configure<com.diffplug.gradle.spotless.SpotlessExtension> {
    kotlin {
        target("**/*.kt")
        // Mustache scaffold templates (make_feature.sh) — package/class names contain
        // {{ }} placeholders and are never compiled as-is, so ktlint can't parse them.
        targetExclude("tools/bricks/**")
        ktlint(libs.versions.ktlint.get())
        trimTrailingWhitespace()
        indentWithSpaces()
        endWithNewline()
    }
}
