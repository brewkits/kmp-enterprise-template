plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidLibrary)
    alias(libs.plugins.room)
    alias(libs.plugins.ksp)
}

kotlin {
    androidTarget {
        compilations.all {
            compileTaskProvider.configure {
                compilerOptions {
                    jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
                }
            }
        }
    }

    iosX64()
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            api(project(":core:common"))
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.datetime)
            api(libs.androidx.room.runtime)
        }
        androidMain.dependencies {
            // SQLCipher: encrypted SQLite driver for Android
            implementation(libs.sqlcipher.android)
            // SQLCipher 4.6.1+ requires androidx.sqlite:sqlite explicitly
            implementation(libs.androidx.sqlite)
            // BundledSQLiteDriver not needed on Android — SQLCipher provides its own driver
        }
        // androidUnitTest uses Robolectric — see CLAUDE.md "Testing Conventions"
        val androidUnitTest by getting {
            dependencies {
                implementation(libs.androidx.room.testing)
                implementation(libs.robolectric)
                implementation(libs.androidx.test.core)
                implementation(libs.kotlinx.coroutines.test)
                implementation(kotlin("test"))
            }
        }
        iosMain.dependencies {
            // BundledSQLiteDriver is used on iOS; file-level encryption via NSFileProtectionComplete
            implementation(libs.androidx.sqlite.bundled)
        }
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    // Room schema + actual generation is driven by platform-specific KSP targets.
    // kspCommonMainMetadata is intentionally omitted: Room 2.7.0 + Kotlin 2.1.x generates
    // an `actual AppDatabaseConstructor` in the metadata output which conflicts with the
    // `expect` in source when both are in the same compilation unit.
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspIosX64", libs.androidx.room.compiler)
    add("kspIosArm64", libs.androidx.room.compiler)
    add("kspIosSimulatorArm64", libs.androidx.room.compiler)
}

android {
    namespace = "com.kmp.base.core.database"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    // isIncludeAndroidResources lets Robolectric load Android assets (including the
    // Room schema JSON files) during unit tests. Without this flag, MigrationTestHelper
    // throws FileNotFoundException because it reads schemas via AssetManager.
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
    // Make the exported Room schema JSON files available to MigrationTestHelper
    // at test time. Room writes them to schemas/ during compilation; pointing the
    // unit-test asset path here lets MigrationTestHelper read them without needing
    // an additional copy step.
    sourceSets.getByName("test") {
        assets.srcDirs("$projectDir/schemas")
    }
}
