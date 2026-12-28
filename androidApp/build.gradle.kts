// The Android application. Shared code, UI and the iOS framework live in :composeApp (a Kotlin
// Multiplatform library); this module adds what only an installable Android app has: the
// manifest and launcher resources, MainActivity/MyApplication, build-time configuration
// (BuildConfig), signing, R8 and the Firebase Gradle plugins.
//
// AGP 9 no longer allows com.android.application together with Kotlin Multiplatform in one
// module, which is why this is separate. Kotlin is compiled by AGP itself (built-in Kotlin).
plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.dependencyGuard)

    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")
    id("com.google.firebase.appdistribution")
}

android {
    namespace = "com.kmp.base"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        // Permanent once published. Override it without touching the code (local.properties is not
        // read here): -Papp.id=... or app.id in ~/.gradle/gradle.properties. google-services.json
        // must list the same id.
        applicationId = (project.findProperty("app.id") as? String) ?: "com.kmp.base"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        // CI passes BUILD_NUMBER (run number) so every store upload has a strictly increasing
        // versionCode; local builds stay at 1. The marketing version is app.version in gradle.properties.
        versionCode = System.getenv("BUILD_NUMBER")?.toIntOrNull() ?: 1
        versionName = providers.gradleProperty("app.version").get()

        // SSL Certificate Pins — read priority: env var (CI) → local.properties → gradle.properties
        // CI:    export SSL_PIN_1="sha256/..."   export SSL_PIN_2="sha256/..."
        // Local: add ssl.pin1 / ssl.pin2 to local.properties (gitignored)
        val sslPin1 = System.getenv("SSL_PIN_1")?.takeIf { it.isNotBlank() }
            ?: (project.findProperty("ssl.pin1") as? String)
            ?: "sha256/PLACEHOLDER_NOT_CONFIGURED="
        val sslPin2 = System.getenv("SSL_PIN_2")?.takeIf { it.isNotBlank() }
            ?: (project.findProperty("ssl.pin2") as? String)
            ?: "sha256/PLACEHOLDER_NOT_CONFIGURED="
        buildConfigField("String", "SSL_PIN_1", "\"$sslPin1\"")
        buildConfigField("String", "SSL_PIN_2", "\"$sslPin2\"")

        // Which backend this binary targets: dev | staging | demo | prod.
        //   ./gradlew :androidApp:assembleDebug -Papp.env=dev
        //   APP_ENV=staging ./gradlew :androidApp:assembleRelease
        // Debug builds default to "demo" (offline MockNetworkEngine) so a forgotten flag cannot
        // point at production. Release builds MUST set it explicitly: silently defaulting to
        // "demo" would ship the mock engine with no SSL pinning.
        // Only Android release packaging consumes APP_ENV; iOS tasks such as
        // linkReleaseFrameworkIosArm64 also contain "Release" and must not be blocked.
        val androidReleaseTask = Regex("(assemble|bundle|install|package)Release", RegexOption.IGNORE_CASE)
        // `assemble`, `bundle` and `build` with no variant build the release variant too, and used
        // to slip past the check above with a silent "demo" release.
        val allVariantsTask = Regex("^(:?androidApp:)?(assemble|bundle|build)$")
        val isReleaseBuild = gradle.startParameter.taskNames.any {
            androidReleaseTask.containsMatchIn(it) || allVariantsTask.matches(it)
        }
        val appEnv = System.getenv("APP_ENV")
            ?: (project.findProperty("app.env") as? String)
            ?: if (isReleaseBuild) {
                error("Release builds require an explicit environment: -Papp.env=<dev|staging|demo|prod> or APP_ENV.")
            } else {
                "demo"
            }
        require(appEnv in setOf("dev", "staging", "demo", "prod")) {
            "Unknown app.env '$appEnv'. Expected one of: dev, staging, demo, prod."
        }
        buildConfigField("String", "APP_ENV", "\"$appEnv\"")

        // google-services.json is each developer's own file (gitignored). Without one, the
        // placeholder lets a fresh clone build and run on the demo backend. A release against a
        // real backend must never carry the placeholder.
        val firebaseConfig = file("google-services.json")
        val placeholder = rootProject.file(".github/ci/google-services.placeholder.json")
        val shipsToUsers = isReleaseBuild && appEnv in setOf("staging", "prod")
        if (!firebaseConfig.exists() && !shipsToUsers) {
            placeholder.copyTo(firebaseConfig)
            logger.warn("google-services.json was missing: copied the placeholder. Firebase services will not work.")
        }
        require(!shipsToUsers || !firebaseConfig.exists() || firebaseConfig.readText() != placeholder.readText()) {
            "A $appEnv release needs your real androidApp/google-services.json, not the placeholder."
        }

        // Google Cloud project number for Play Integrity; 0 leaves attestation switched off.
        val integrityProject = System.getenv("PLAY_INTEGRITY_PROJECT_NUMBER")?.takeIf { it.isNotBlank() }
            ?: (project.findProperty("play.integrity.project") as? String)
            ?: "0"
        buildConfigField("long", "PLAY_INTEGRITY_PROJECT_NUMBER", "${integrityProject.toLong()}L")
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        jniLibs {
            useLegacyPackaging = true
        }
    }
    signingConfigs {
        create("release") {
            // Priority: CI env vars → local.properties → gradle.properties
            // CI: export KEYSTORE_FILE=/path/to/keystore.jks
            //     export KEYSTORE_PASSWORD=... KEY_ALIAS=... KEY_PASSWORD=...
            // Local: add keystore.file / keystore.password / key.alias / key.password to local.properties
            storeFile = (System.getenv("KEYSTORE_FILE")
                ?: (project.findProperty("keystore.file") as? String))
                ?.let { file(it) }
            storePassword = System.getenv("KEYSTORE_PASSWORD")
                ?: (project.findProperty("keystore.password") as? String)
            keyAlias = System.getenv("KEY_ALIAS")
                ?: (project.findProperty("key.alias") as? String)
            keyPassword = System.getenv("KEY_PASSWORD")
                ?: (project.findProperty("key.password") as? String)
        }
    }
    buildTypes {
        getByName("debug") {
            // Firebase App Distribution — distributes debug APKs to internal testers automatically
            // when CI merges to main. Auth via GOOGLE_APPLICATION_CREDENTIALS env var (Service Account).
            // App ID: Firebase Console → Project Settings → Your Apps → App ID
            //   Set as FIREBASE_APP_ID in GitHub Secrets, or firebase.app.id in local.properties.
            configure<com.google.firebase.appdistribution.gradle.AppDistributionExtension> {
                artifactType = "APK"
                groups = "internal-qa"
                releaseNotesFile = "changelog.txt"
                val appId = System.getenv("FIREBASE_APP_ID")
                    ?: (project.findProperty("firebase.app.id") as? String)
                if (appId != null) this.appId = appId
            }
        }
        getByName("release") {
            isMinifyEnabled = true
            // Shrink unused resources too. Only legal alongside minification, and it is the
            // other half of the APK size budget the CI gate measures.
            isShrinkResources = true

            // Only attach the signing config when a keystore is actually available. Assigning
            // it unconditionally made `assembleRelease` fail at packageRelease with
            // 'SigningConfig "release" is missing required property "storeFile"' on any machine
            // without the secrets — which is exactly why the release path could never be used
            // as a CI build-verification gate. With this guard CI produces an unsigned release
            // APK (still fully minified, so R8 regressions are caught), and signs it only when
            // KEYSTORE_FILE and friends are present.
            signingConfig = signingConfigs.getByName("release").takeIf { it.storeFile != null }

            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // Target of the :benchmark macrobenchmarks: release code paths (R8, not debuggable) but
        // signed with the debug key so it installs on any test device.
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            isDebuggable = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    lint {
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        disable.add("RememberInComposition")
        disable.add("FrequentlyChangingValue")

        // Lint used to run with abortOnError = false and checkReleaseBuilds = false, which
        // means it could never fail anything — a third gate that reported but did not enforce.
        // A baseline scan at the time of this change found 0 errors and 41 warnings, all of
        // them dependency-version advisories, so turning enforcement on costs nothing today
        // and catches the next real error instead of burying it in a report nobody reads.
        abortOnError = true
        // Lint the library modules too: they have no lint run of their own in CI.
        checkDependencies = true
        checkReleaseBuilds = true

        // Version-update advisories are informational and would otherwise turn every new
        // library release into a red build.
        disable.add("NewerVersionAvailable")
        disable.add("GradleDependency")
        disable.add("AndroidGradlePluginVersion")
    }
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":composeApp"))
    // Used directly by MyApplication / MainActivity.
    implementation(project(":core:network"))
    implementation(project(":core:notifications"))
    implementation(project(":core:database"))

    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.compose.runtime)
    implementation(libs.koin.android)
    implementation(libs.kmpworkmanager)

    // Leak detection in debug builds only; auto-initialises via its ContentProvider.
    debugImplementation(libs.leakcanary.android)

    constraints {
        implementation(libs.guava) {
            because("GHSA-xxph-c9ww-hj94")
        }
    }
}

composeCompiler {
    reportsDestination.set(layout.buildDirectory.dir("compose_compiler"))
}

dependencyGuard {
    configuration("releaseRuntimeClasspath")
}

// App Links: https links to app.linkHost open the app, once the domain confirms it
// (doc/guides/APP_LINKS.md). Without a host there is no such intent filter at all.
val linkHost = (project.findProperty("app.linkHost") as? String).orEmpty()
if (linkHost.isNotBlank()) {
    android.defaultConfig.manifestPlaceholders["linkHost"] = linkHost
    androidComponents.onVariants { variant ->
        variant.sources.manifests.addStaticManifestFile("src/applinks/AndroidManifest.xml")
    }
}
