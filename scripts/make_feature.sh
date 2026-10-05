#!/bin/bash
# KMP Feature Scaffolder — Enterprise Grade
# Usage: ./scripts/make_feature.sh <feature_name>
#
# Generates a fully wired api/impl feature pair matching the project's real conventions:
#   - Correct build.gradle.kts (mirrors feature:login:api / feature:login:impl)
#   - Repository interface + impl template
#   - MVI State / SideEffect / ViewModel template
#   - Koin DI module
#   - Placeholder Compose screen
#   - commonTest source set with placeholder test
#   - Auto-registers in settings.gradle.kts
#   - Auto-registers in FeatureModules.kt

set -e

FEATURE_NAME=$1

if [ -z "$FEATURE_NAME" ]; then
    echo "Usage: ./scripts/make_feature.sh <feature_name>"
    echo "  Example: ./scripts/make_feature.sh payment"
    exit 1
fi

# ── Name variants ──────────────────────────────────────────────────────────────
FEATURE_LC=$(echo "$FEATURE_NAME" | tr '[:upper:]' '[:lower:]')
FEATURE_CC=$(echo "$FEATURE_NAME" | awk '{print toupper(substr($0,1,1)) substr($0,2)}')

BASE="feature/$FEATURE_LC"

# Guard: already exists?
if [ -d "$BASE" ]; then
    echo "❌  feature/$FEATURE_LC already exists. Aborting."
    exit 1
fi

echo "🚀  Scaffolding :feature:$FEATURE_LC:api and :feature:$FEATURE_LC:impl"

# ── Directory tree ─────────────────────────────────────────────────────────────
PKG_API="com/kmp/base/feature/$FEATURE_LC"
PKG_IMPL="com/kmp/base/feature/$FEATURE_LC"

mkdir -p "$BASE/api/src/commonMain/kotlin/$PKG_API"
mkdir -p "$BASE/impl/src/commonMain/kotlin/$PKG_IMPL/di"
mkdir -p "$BASE/impl/src/commonMain/kotlin/$PKG_IMPL/data/model"
mkdir -p "$BASE/impl/src/commonMain/kotlin/$PKG_IMPL/data/remote"
mkdir -p "$BASE/impl/src/commonMain/kotlin/$PKG_IMPL/data/repository"
mkdir -p "$BASE/impl/src/commonMain/kotlin/$PKG_IMPL/presentation"
mkdir -p "$BASE/impl/src/commonTest/kotlin/$PKG_IMPL/presentation"

# ── 1. API — build.gradle.kts ─────────────────────────────────────────────────
cat > "$BASE/api/build.gradle.kts" << GRADLE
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

    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:common"))
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
        }
    }
}

android {
    namespace = "com.kmp.base.feature.$FEATURE_LC.api"
    compileSdk = 35
    defaultConfig {
        minSdk = 26
        multiDexEnabled = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}
GRADLE

# ── 2. IMPL — build.gradle.kts ────────────────────────────────────────────────
cat > "$BASE/impl/build.gradle.kts" << GRADLE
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

    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            implementation(project(":feature:$FEATURE_LC:api"))
            implementation(project(":core:common"))
            implementation(project(":core:ui"))
            implementation(project(":core:navigation"))
            implementation(project(":core:error"))

            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)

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
            implementation(libs.turbine)
        }
    }
}

android {
    namespace = "com.kmp.base.feature.$FEATURE_LC.impl"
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
GRADLE

# ── 3. API — Repository interface ─────────────────────────────────────────────
cat > "$BASE/api/src/commonMain/kotlin/$PKG_API/${FEATURE_CC}Repository.kt" << KOTLIN
package com.kmp.base.feature.$FEATURE_LC

import com.kmp.base.core.common.model.DataResult
import kotlinx.coroutines.flow.Flow

interface ${FEATURE_CC}Repository {
    fun getItems(): Flow<DataResult<List<${FEATURE_CC}Item>>>
}
KOTLIN

# ── 4. API — Domain model ─────────────────────────────────────────────────────
cat > "$BASE/api/src/commonMain/kotlin/$PKG_API/${FEATURE_CC}Item.kt" << KOTLIN
package com.kmp.base.feature.$FEATURE_LC

import kotlinx.serialization.Serializable

@Serializable
data class ${FEATURE_CC}Item(
    val id: String,
    val name: String,
)
KOTLIN

# ── 5. IMPL — Remote data source ──────────────────────────────────────────────
cat > "$BASE/impl/src/commonMain/kotlin/$PKG_IMPL/data/remote/${FEATURE_CC}RemoteDataSource.kt" << KOTLIN
package com.kmp.base.feature.$FEATURE_LC.data.remote

import com.kmp.base.core.error.normalizer.ErrorNormalizer
import com.kmp.base.core.network.BaseRemoteDataSource
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.NetworkResult
import com.kmp.base.feature.$FEATURE_LC.${FEATURE_CC}Item

class ${FEATURE_CC}RemoteDataSource(
    networkClient: NetworkClient,
    errorNormalizer: ErrorNormalizer,
) : BaseRemoteDataSource(networkClient, errorNormalizer) {
    // Replace with the real endpoint.
    suspend fun fetchItems(): NetworkResult<List<${FEATURE_CC}Item>> = get("/api/$FEATURE_LC/items")
}
KOTLIN

# ── 6. IMPL — Repository implementation ───────────────────────────────────────
cat > "$BASE/impl/src/commonMain/kotlin/$PKG_IMPL/data/repository/${FEATURE_CC}RepositoryImpl.kt" << KOTLIN
package com.kmp.base.feature.$FEATURE_LC.data.repository

import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.repository.BaseRepository
import com.kmp.base.feature.$FEATURE_LC.${FEATURE_CC}Item
import com.kmp.base.feature.$FEATURE_LC.${FEATURE_CC}Repository
import com.kmp.base.feature.$FEATURE_LC.data.remote.${FEATURE_CC}RemoteDataSource
import kotlinx.coroutines.flow.Flow

class ${FEATURE_CC}RepositoryImpl(
    private val remoteDataSource: ${FEATURE_CC}RemoteDataSource,
) : BaseRepository(),
    ${FEATURE_CC}Repository {
    // requestApi emits Loading, then maps the NetworkResult to DataResult.
    override fun getItems(): Flow<DataResult<List<${FEATURE_CC}Item>>> = requestApi { remoteDataSource.fetchItems() }
}
KOTLIN

# ── 7. IMPL — MVI State + SideEffect + ViewModel ──────────────────────────────
cat > "$BASE/impl/src/commonMain/kotlin/$PKG_IMPL/presentation/${FEATURE_CC}ViewModel.kt" << KOTLIN
package com.kmp.base.feature.$FEATURE_LC.presentation

import androidx.compose.runtime.Immutable
import com.kmp.base.core.common.mvi.BaseMviViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import com.kmp.base.core.common.util.onError
import com.kmp.base.core.common.util.onSuccess
import com.kmp.base.core.error.model.ApiError
import com.kmp.base.feature.$FEATURE_LC.${FEATURE_CC}Item
import com.kmp.base.feature.$FEATURE_LC.${FEATURE_CC}Repository

@Immutable
data class ${FEATURE_CC}State(
    val items: List<${FEATURE_CC}Item> = emptyList(),
    val isLoading: Boolean = false,
    val error: ApiError? = null,
)

sealed class ${FEATURE_CC}SideEffect {
    data class ShowError(val error: ApiError) : ${FEATURE_CC}SideEffect()
}

class ${FEATURE_CC}ViewModel(
    private val repository: ${FEATURE_CC}Repository,
    backgroundDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : BaseMviViewModel<${FEATURE_CC}State, ${FEATURE_CC}SideEffect>(
    initialState = ${FEATURE_CC}State(),
    backgroundDispatcher = backgroundDispatcher,
) {
    init {
        loadItems()
    }

    fun loadItems() = execute {
        reduce { copy(isLoading = true, error = null) }
        launchEffect {
            repository.getItems().collect { result ->
                execute {
                    result.onSuccess { items ->
                        reduce { copy(items = items, isLoading = false) }
                    }.onError { error ->
                        reduce { copy(isLoading = false, error = error) }
                        postSideEffect(${FEATURE_CC}SideEffect.ShowError(error))
                    }
                }
            }
        }
    }
}
KOTLIN

# ── 8. IMPL — Compose Screen ──────────────────────────────────────────────────
cat > "$BASE/impl/src/commonMain/kotlin/$PKG_IMPL/presentation/${FEATURE_CC}Screen.kt" << KOTLIN
package com.kmp.base.feature.$FEATURE_LC.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ${FEATURE_CC}Screen(viewModel: ${FEATURE_CC}ViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when {
            state.isLoading -> CircularProgressIndicator()
            state.error != null -> Text("Error: \${state.error?.messageKey}")
            else -> Text("${FEATURE_CC}: \${state.items.size} items")
        }
    }
}
KOTLIN

# ── 9. IMPL — Koin DI Module ──────────────────────────────────────────────────
cat > "$BASE/impl/src/commonMain/kotlin/$PKG_IMPL/di/${FEATURE_CC}Module.kt" << KOTLIN
package com.kmp.base.feature.$FEATURE_LC.di

import com.kmp.base.feature.$FEATURE_LC.${FEATURE_CC}Repository
import com.kmp.base.feature.$FEATURE_LC.data.remote.${FEATURE_CC}RemoteDataSource
import com.kmp.base.feature.$FEATURE_LC.data.repository.${FEATURE_CC}RepositoryImpl
import com.kmp.base.feature.$FEATURE_LC.presentation.${FEATURE_CC}ViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val ${FEATURE_LC}Module = module {
    single { ${FEATURE_CC}RemoteDataSource(get(), get()) }
    single<${FEATURE_CC}Repository> { ${FEATURE_CC}RepositoryImpl(get()) }
    viewModel { ${FEATURE_CC}ViewModel(get()) }
}
KOTLIN

# ── 10. IMPL — Placeholder ViewModel test ─────────────────────────────────────
cat > "$BASE/impl/src/commonTest/kotlin/$PKG_IMPL/presentation/${FEATURE_CC}ViewModelTest.kt" << KOTLIN
package com.kmp.base.feature.$FEATURE_LC.presentation

import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.error.model.ApiError
import com.kmp.base.feature.$FEATURE_LC.${FEATURE_CC}Item
import com.kmp.base.feature.$FEATURE_LC.${FEATURE_CC}Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ${FEATURE_CC}ViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun repositoryReturning(result: DataResult<List<${FEATURE_CC}Item>>) =
        object : ${FEATURE_CC}Repository {
            override fun getItems() = flowOf(result)
        }

    @Test
    fun \`loads items on start\`() =
        runTest(testDispatcher) {
            val item = ${FEATURE_CC}Item(id = "1", name = "Test")
            val viewModel = ${FEATURE_CC}ViewModel(repositoryReturning(DataResult.Success(listOf(item))), testDispatcher)

            advanceUntilIdle()

            assertEquals(listOf(item), viewModel.state.value.items)
            assertFalse(viewModel.state.value.isLoading)
        }

    @Test
    fun \`exposes the error when loading fails\`() =
        runTest(testDispatcher) {
            val error = ApiError(messageKey = "error.network_failed")
            val viewModel = ${FEATURE_CC}ViewModel(repositoryReturning(DataResult.Error(error)), testDispatcher)

            advanceUntilIdle()

            assertEquals(error, viewModel.state.value.error)
            assertFalse(viewModel.state.value.isLoading)
        }
}
KOTLIN

# ── 11. Register in settings.gradle.kts ───────────────────────────────────────
SETTINGS="settings.gradle.kts"
if grep -q ":feature:$FEATURE_LC:api" "$SETTINGS" 2>/dev/null; then
    echo "⚠️   Already in settings.gradle.kts — skipping"
else
    # Insert before :feature:di-aggregator line
    sed -i '' "/include(\":feature:di-aggregator\")/i\\
include(\":feature:$FEATURE_LC:api\")\\
include(\":feature:$FEATURE_LC:impl\")\\
" "$SETTINGS"
    echo "✅  Registered in settings.gradle.kts"
fi

# ── 12. Register in FeatureModules.kt ─────────────────────────────────────────
FEATURE_MODULES="feature/di-aggregator/src/commonMain/kotlin/com/kmp/base/feature/di/FeatureModules.kt"
if [ -f "$FEATURE_MODULES" ]; then
    if grep -q "${FEATURE_LC}Module" "$FEATURE_MODULES" 2>/dev/null; then
        echo "⚠️   Already in FeatureModules.kt — skipping"
    else
        # Import after the last import line; module appended to featureImplementationModules,
        # adding the missing comma to the previous last entry. (The previous sed version appended
        # the import at the end of the file and the entry without a comma: it never compiled.)
        awk -v imp="import com.kmp.base.feature.$FEATURE_LC.di.${FEATURE_LC}Module" \
            -v entry="    ${FEATURE_LC}Module," '
            { line[NR] = $0 }
            /^import / { lastImport = NR }
            /^val featureImplementationModules/ { inList = 1 }
            inList && /^\)$/ && !closeAt { closeAt = NR }
            END {
                prev = closeAt - 1
                if (line[prev] !~ /,[[:space:]]*$/) line[prev] = line[prev] ","
                for (i = 1; i <= NR; i++) {
                    if (i == closeAt) print entry
                    print line[i]
                    if (i == lastImport) print imp
                }
            }' "$FEATURE_MODULES" > "$FEATURE_MODULES.tmp" && mv "$FEATURE_MODULES.tmp" "$FEATURE_MODULES"
        echo "✅  Registered in FeatureModules.kt"
    fi
fi

# ── 13. Register in feature/di-aggregator/build.gradle.kts ────────────────────
DI_GRADLE="feature/di-aggregator/build.gradle.kts"
if [ -f "$DI_GRADLE" ]; then
    if grep -q "\":feature:$FEATURE_LC:impl\"" "$DI_GRADLE" 2>/dev/null; then
        echo "⚠️   Already in di-aggregator/build.gradle.kts — skipping"
    else
        # Insert implementation inside commonMain.dependencies block
        sed -i '' "/commonMain.dependencies {/a\\
            implementation(project(\":feature:$FEATURE_LC:impl\"))
" "$DI_GRADLE"
        echo "✅  Registered in feature/di-aggregator/build.gradle.kts"
    fi
fi

# ── Format the generated code (it must pass the same spotless gate as the rest) ─
./gradlew spotlessApply -q >/dev/null 2>&1 || echo "⚠️   spotlessApply failed — run it manually."

# ── Done ───────────────────────────────────────────────────────────────────────
echo ""
echo "🎉  :feature:$FEATURE_LC:api + :feature:$FEATURE_LC:impl created!"
echo ""
echo "   Files created:"
echo "   ├── $BASE/api/src/commonMain/.../  ${FEATURE_CC}Repository.kt  ${FEATURE_CC}Item.kt"
echo "   └── $BASE/impl/src/commonMain/.../ ${FEATURE_CC}ViewModel.kt  ${FEATURE_CC}Screen.kt"
echo "                                       ${FEATURE_CC}RepositoryImpl.kt  ${FEATURE_CC}Module.kt"
echo ""
echo "   Next steps:"
echo "   1. Sync Gradle (./gradlew :feature:$FEATURE_LC:impl:build)"
echo "   2. Implement fetchItems() in ${FEATURE_CC}RemoteDataSource"
echo "   3. Wire the screen into NavHost in composeApp"
