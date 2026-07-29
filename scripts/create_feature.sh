#!/bin/bash
# ─────────────────────────────────────────────────────────────────────────────
# Feature Scaffold Script for kmp_base
# ─────────────────────────────────────────────────────────────────────────────
#
# Equivalent of flutter_base's `mason make feature`. Creates a new feature
# module pair (:feature:<name>:api + :feature:<name>:impl) with all boilerplate.
#
# Usage:
#   ./scripts/create_feature.sh <feature_name>
#
# Example:
#   ./scripts/create_feature.sh wallet
#   → Creates feature/wallet/api/ and feature/wallet/impl/
#   → Injects include() lines into settings.gradle.kts
#   → Generates stub files: WalletFeatureApi.kt, WalletFeatureImpl.kt, WalletScreen.kt
#
# Requirements:
#   - Run from the kmp_base project root
#   - Feature name must be lowercase with optional hyphens (e.g. "wallet", "auth-otp")
#
# ─────────────────────────────────────────────────────────────────────────────

set -euo pipefail

# ── Input validation ──────────────────────────────────────────────────────────

if [[ $# -lt 1 ]]; then
    echo "❌ Usage: $0 <feature_name>"
    echo "   Example: $0 wallet"
    exit 1
fi

FEATURE_NAME="$1"

# Validate: lowercase + hyphens only
if [[ ! "$FEATURE_NAME" =~ ^[a-z][a-z0-9-]*$ ]]; then
    echo "❌ Feature name must be lowercase alphanumeric with optional hyphens."
    echo "   Got: '$FEATURE_NAME'"
    echo "   Example: 'wallet', 'auth-otp', 'kyc-verification'"
    exit 1
fi

# Check we're in the right directory
if [[ ! -f "settings.gradle.kts" ]]; then
    echo "❌ Must run from the kmp_base project root (where settings.gradle.kts exists)."
    exit 1
fi

# Check feature doesn't already exist
if [[ -d "feature/$FEATURE_NAME" ]]; then
    echo "❌ Feature 'feature/$FEATURE_NAME' already exists."
    exit 1
fi

# ── Derived names ─────────────────────────────────────────────────────────────

# "auth-otp" → "AuthOtp"
PASCAL_CASE=$(echo "$FEATURE_NAME" | sed -E 's/(^|-)([a-z])/\U\2/g')
# "auth-otp" → "auth_otp" (for package name — Kotlin doesn't allow hyphens)
PACKAGE_PART=$(echo "$FEATURE_NAME" | tr '-' '_')

BASE_PACKAGE="com.kmp.base.feature.${PACKAGE_PART}"
API_DIR="feature/$FEATURE_NAME/api"
IMPL_DIR="feature/$FEATURE_NAME/impl"
API_SRC="$API_DIR/src/commonMain/kotlin/com/kmp/base/feature/${PACKAGE_PART}/api"
IMPL_SRC="$IMPL_DIR/src/commonMain/kotlin/com/kmp/base/feature/${PACKAGE_PART}/impl"
IMPL_TEST="$IMPL_DIR/src/commonTest/kotlin/com/kmp/base/feature/${PACKAGE_PART}/impl"

echo "🚀 Creating feature: $FEATURE_NAME (${PASCAL_CASE})"
echo "   API package:  ${BASE_PACKAGE}.api"
echo "   Impl package: ${BASE_PACKAGE}.impl"
echo ""

# ── Create directory structure ────────────────────────────────────────────────

mkdir -p "$API_SRC"
mkdir -p "$IMPL_SRC/data"
mkdir -p "$IMPL_SRC/domain"
mkdir -p "$IMPL_SRC/presentation"
mkdir -p "$IMPL_SRC/di"
mkdir -p "$IMPL_TEST"

echo "   ✅ Directory structure created"

# ── API build.gradle.kts ─────────────────────────────────────────────────────

cat > "$API_DIR/build.gradle.kts" << EOF
plugins {
    id("kmp.multiplatform.api")
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

android {
    namespace = "${BASE_PACKAGE}.api"
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:common"))
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
        }
    }
}
EOF

echo "   ✅ API build.gradle.kts"

# ── IMPL build.gradle.kts ────────────────────────────────────────────────────

cat > "$IMPL_DIR/build.gradle.kts" << EOF
plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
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
    jvmToolchain(21)

    iosX64()
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            implementation(project(":feature:${FEATURE_NAME}:api"))
            implementation(project(":core:common"))
            implementation(project(":core:ui"))
            implementation(project(":core:storage"))
            implementation(project(":core:navigation"))

            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(compose.components.resources)

            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)

            implementation(libs.androidx.lifecycle.viewmodel)
            implementation(libs.androidx.lifecycle.runtime)
            implementation(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
            implementation(libs.turbine)
        }
        val androidUnitTest by getting {
            dependencies {
                implementation(libs.mockk)
            }
        }
    }
}

android {
    namespace = "${BASE_PACKAGE}.impl"
    compileSdk = 35
    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        multiDexEnabled = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}
EOF

echo "   ✅ IMPL build.gradle.kts"

# ── API stub: FeatureApi.kt ──────────────────────────────────────────────────

cat > "$API_SRC/${PASCAL_CASE}FeatureApi.kt" << EOF
package ${BASE_PACKAGE}.api

import androidx.compose.runtime.Composable

/**
 * Contract interface for the ${PASCAL_CASE} feature.
 *
 * Exposed to other features via Koin. Consumers depend on :feature:${FEATURE_NAME}:api
 * and never touch :feature:${FEATURE_NAME}:impl directly.
 */
interface ${PASCAL_CASE}FeatureApi {
    @Composable
    fun ${PASCAL_CASE}Screen()
}
EOF

echo "   ✅ ${PASCAL_CASE}FeatureApi.kt"

# ── Impl stub: FeatureImpl.kt ────────────────────────────────────────────────

cat > "$IMPL_SRC/${PASCAL_CASE}FeatureImpl.kt" << EOF
package ${BASE_PACKAGE}.impl

import androidx.compose.runtime.Composable
import ${BASE_PACKAGE}.api.${PASCAL_CASE}FeatureApi
import ${BASE_PACKAGE}.impl.presentation.${PASCAL_CASE}ScreenContent

class ${PASCAL_CASE}FeatureImpl : ${PASCAL_CASE}FeatureApi {
    @Composable
    override fun ${PASCAL_CASE}Screen() {
        ${PASCAL_CASE}ScreenContent()
    }
}
EOF

echo "   ✅ ${PASCAL_CASE}FeatureImpl.kt"

# ── Presentation stub: Screen.kt ─────────────────────────────────────────────

cat > "$IMPL_SRC/presentation/${PASCAL_CASE}ScreenContent.kt" << EOF
package ${BASE_PACKAGE}.impl.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

@Composable
fun ${PASCAL_CASE}ScreenContent() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text("${PASCAL_CASE} Screen — Replace this with real content")
    }
}
EOF

echo "   ✅ ${PASCAL_CASE}ScreenContent.kt"

# ── Presentation stub: ViewModel.kt ──────────────────────────────────────────

cat > "$IMPL_SRC/presentation/${PASCAL_CASE}ViewModel.kt" << EOF
package ${BASE_PACKAGE}.impl.presentation

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ${PASCAL_CASE}UiState(
    val isLoading: Boolean = false,
    val error: String? = null,
)

class ${PASCAL_CASE}ViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(${PASCAL_CASE}UiState())
    val uiState: StateFlow<${PASCAL_CASE}UiState> = _uiState.asStateFlow()
}
EOF

echo "   ✅ ${PASCAL_CASE}ViewModel.kt"

# ── Domain stub: Repository interface ─────────────────────────────────────────

cat > "$IMPL_SRC/domain/I${PASCAL_CASE}Repository.kt" << EOF
package ${BASE_PACKAGE}.impl.domain

/**
 * Repository contract for the ${PASCAL_CASE} feature.
 * Implement in data/ layer with actual API/DB calls.
 */
interface I${PASCAL_CASE}Repository {
    // TODO: Define repository methods
}
EOF

echo "   ✅ I${PASCAL_CASE}Repository.kt"

# ── DI stub: Module.kt ───────────────────────────────────────────────────────

cat > "$IMPL_SRC/di/${PASCAL_CASE}Module.kt" << EOF
package ${BASE_PACKAGE}.impl.di

import ${BASE_PACKAGE}.api.${PASCAL_CASE}FeatureApi
import ${BASE_PACKAGE}.impl.${PASCAL_CASE}FeatureImpl
import ${BASE_PACKAGE}.impl.presentation.${PASCAL_CASE}ViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val ${FEATURE_NAME//-/}Module = module {
    factory<${PASCAL_CASE}FeatureApi> { ${PASCAL_CASE}FeatureImpl() }
    viewModelOf(::${PASCAL_CASE}ViewModel)
}
EOF

echo "   ✅ ${PASCAL_CASE}Module.kt"

# ── Test stub ─────────────────────────────────────────────────────────────────

cat > "$IMPL_TEST/${PASCAL_CASE}ViewModelTest.kt" << EOF
package ${BASE_PACKAGE}.impl

import ${BASE_PACKAGE}.impl.presentation.${PASCAL_CASE}ViewModel
import ${BASE_PACKAGE}.impl.presentation.${PASCAL_CASE}UiState
import kotlin.test.Test
import kotlin.test.assertEquals

class ${PASCAL_CASE}ViewModelTest {

    @Test
    fun \`initial state is not loading\`() {
        val viewModel = ${PASCAL_CASE}ViewModel()
        assertEquals(${PASCAL_CASE}UiState(), viewModel.uiState.value)
    }
}
EOF

echo "   ✅ ${PASCAL_CASE}ViewModelTest.kt"

# ── Inject into settings.gradle.kts ──────────────────────────────────────────

# Find the last include(":feature:*") line and append after it
SETTINGS_FILE="settings.gradle.kts"
LAST_FEATURE_LINE=$(grep -n 'include(":feature:' "$SETTINGS_FILE" | tail -1 | cut -d: -f1)

if [[ -z "$LAST_FEATURE_LINE" ]]; then
    echo "⚠️  Could not find existing feature includes in settings.gradle.kts."
    echo "   Please manually add:"
    echo "     include(\":feature:${FEATURE_NAME}:api\")"
    echo "     include(\":feature:${FEATURE_NAME}:impl\")"
else
    # Insert after the last feature include line
    sed -i '' "${LAST_FEATURE_LINE}a\\
include(\":feature:${FEATURE_NAME}:api\")\\
include(\":feature:${FEATURE_NAME}:impl\")" "$SETTINGS_FILE"
    echo "   ✅ settings.gradle.kts updated"
fi

# ── Summary ───────────────────────────────────────────────────────────────────

echo ""
echo "✅ Feature '${FEATURE_NAME}' created successfully!"
echo ""
echo "📁 Structure:"
echo "   feature/${FEATURE_NAME}/"
echo "   ├── api/"
echo "   │   ├── build.gradle.kts"
echo "   │   └── src/commonMain/.../api/${PASCAL_CASE}FeatureApi.kt"
echo "   └── impl/"
echo "       ├── build.gradle.kts"
echo "       └── src/commonMain/.../impl/"
echo "           ├── ${PASCAL_CASE}FeatureImpl.kt"
echo "           ├── data/                   (empty — add your DTOs & data sources)"
echo "           ├── domain/"
echo "           │   └── I${PASCAL_CASE}Repository.kt"
echo "           ├── presentation/"
echo "           │   ├── ${PASCAL_CASE}ScreenContent.kt"
echo "           │   └── ${PASCAL_CASE}ViewModel.kt"
echo "           └── di/"
echo "               └── ${PASCAL_CASE}Module.kt"
echo ""
echo "📋 Next steps:"
echo "   1. Register ${FEATURE_NAME//-/}Module in :feature:di-aggregator"
echo "   2. Add route in :core:navigation"
echo "   3. Run: ./gradlew :feature:${FEATURE_NAME}:impl:allTests"
echo ""
