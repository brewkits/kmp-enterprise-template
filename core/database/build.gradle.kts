plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidLibrary)
    alias(libs.plugins.room)
    alias(libs.plugins.ksp)
}

val sqlcipherSrcDir = file("src/nativeInterop/sqlcipher")
val sqlcipherDefFile = file("src/nativeInterop/cinterop/sqlcipher.def")
val isMacHost = System.getProperty("os.name").startsWith("Mac")

/**
 * Compiles the vendored SQLCipher amalgamation into `libkmpsqlcipher.a` for one Apple target.
 *
 * - `SQLCIPHER_CRYPTO_CC`: Apple CommonCrypto provider, so no OpenSSL is shipped.
 * - `-include kmp_sqlcipher_rename.h`: every exported symbol becomes `kmpsc_*`, so this copy
 *   can never collide with the system libsqlite3 that other SDKs link.
 * - Skipped off macOS; iOS compilations are disabled there anyway.
 */
fun registerSqlcipherBuild(
    targetName: String,
    sdk: String,
    triple: String,
    outDir: File
) = tasks.register<Exec>("buildSqlcipher$targetName") {
    val flags = listOf(
        "-DSQLITE_HAS_CODEC",
        "-DSQLCIPHER_CRYPTO_CC",
        "-DSQLITE_TEMP_STORE=2",
        "-DSQLITE_THREADSAFE=1",
        "-DSQLITE_EXTRA_INIT=sqlcipher_extra_init",
        "-DSQLITE_EXTRA_SHUTDOWN=sqlcipher_extra_shutdown",
        "-DSQLITE_ENABLE_FTS4",
        "-DSQLITE_ENABLE_FTS5",
        "-DSQLITE_ENABLE_RTREE",
        "-DSQLITE_DEFAULT_MEMSTATUS=0",
        "-DNDEBUG"
    ).joinToString(" ")
    val src = sqlcipherSrcDir.absolutePath
    val out = outDir.absolutePath
    inputs.dir(sqlcipherSrcDir)
    outputs.dir(outDir)
    enabled = isMacHost
    commandLine(
        "sh",
        "-c",
        "mkdir -p '$out' && " +
            "xcrun --sdk $sdk clang -c -O2 -w -target $triple $flags " +
            "-I '$src' -include '$src/kmp_sqlcipher_rename.h' '$src/sqlite3.c' -o '$out/sqlite3.o' && " +
            "xcrun --sdk $sdk libtool -static -o '$out/libkmpsqlcipher.a' '$out/sqlite3.o'"
    )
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

    // iOS bundles SQLCipher (see src/nativeInterop/sqlcipher and scripts/update_sqlcipher.sh):
    // compiled here into a static library per target and exposed through cinterop.
    listOf(
        Triple(iosArm64(), "iphoneos", "arm64-apple-ios15.0"),
        Triple(iosSimulatorArm64(), "iphonesimulator", "arm64-apple-ios15.0-simulator")
    ).forEach { (target, sdk, triple) ->
        val targetName = target.name.replaceFirstChar { it.uppercase() }
        val outDir = layout.buildDirectory.dir("sqlcipher/${target.name}").get().asFile
        val buildTask = registerSqlcipherBuild(targetName, sdk, triple, outDir)
        target.compilations.getByName("main").cinterops.create("sqlcipher") {
            defFile(sqlcipherDefFile)
            includeDirs(sqlcipherSrcDir)
            extraOpts("-libraryPath", outDir.absolutePath)
        }
        tasks.matching { it.name == "cinteropSqlcipher$targetName" }.configureEach { dependsOn(buildTask) }
    }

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
            // SQLiteDriver interfaces; the driver itself is SqlCipherDriver over the bundled SQLCipher.
            implementation(libs.androidx.sqlite)
            // SynchronizedObject — guards the memoised database key in IosDatabaseSecurityKeyProvider.
            // Kotlin/Native has no built-in `synchronized`, unlike the JVM side.
            implementation(libs.kotlinx.atomicfu)
        }
        iosTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            // Only to recreate a database exactly as pre-encryption builds wrote it, and to prove the
            // renamed SQLCipher symbols coexist with a plain SQLite in the same binary.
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
    add("kspIosArm64", libs.androidx.room.compiler)
    add("kspIosSimulatorArm64", libs.androidx.room.compiler)
}

android {
    namespace = "com.kmp.base.core.database"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
        // This module does not use the kmp.multiplatform.library convention plugin, which is
        // what wires consumer-rules.pro elsewhere — so it has to be declared explicitly here.
        consumerProguardFiles("consumer-rules.pro")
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
