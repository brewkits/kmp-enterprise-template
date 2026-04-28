#!/bin/bash

# 🚀 Professional KMP Feature Generator
# Usage: ./scripts/scaffold/generate_feature.sh <feature_name>

FEATURE_NAME=$1
if [ -z "$FEATURE_NAME" ]; then
    echo "❌ Error: Provide a feature name."
    exit 1
fi

UPPER_NAME="$(tr '[:lower:]' '[:upper:]' <<< ${FEATURE_NAME:0:1})${FEATURE_NAME:1}"
PKG_NAME="com.kmp.base.feature.$FEATURE_NAME"

echo "✨ Generating High-Performance Feature: $UPPER_NAME"

# 1. DIRECTORIES
mkdir -p "feature/$FEATURE_NAME/api/src/commonMain/kotlin/com/kmp/base/feature/$FEATURE_NAME/api"
mkdir -p "feature/$FEATURE_NAME/impl/src/commonMain/kotlin/com/kmp/base/feature/$FEATURE_NAME/presentation"
mkdir -p "feature/$FEATURE_NAME/impl/src/commonMain/kotlin/com/kmp/base/feature/$FEATURE_NAME/di"
mkdir -p "feature/$FEATURE_NAME/impl/src/commonMain/kotlin/com/kmp/base/feature/$FEATURE_NAME/data/repository"
mkdir -p "feature/$FEATURE_NAME/impl/src/commonMain/kotlin/com/kmp/base/feature/$FEATURE_NAME/presentation/component"

# 2. API CONTRACT
cat <<EOF > "feature/$FEATURE_NAME/api/src/commonMain/kotlin/com/kmp/base/feature/$FEATURE_NAME/api/${UPPER_NAME}Repository.kt"
package $PKG_NAME.api

import kotlinx.coroutines.flow.Flow
import com.kmp.base.core.common.model.DataResult

interface ${UPPER_NAME}Repository {
    // TODO: Define domain operations
    fun getData(): Flow<DataResult<String>>
}
EOF

# 3. IMPLEMENTATION (REPOSITORY)
cat <<EOF > "feature/$FEATURE_NAME/impl/src/commonMain/kotlin/com/kmp/base/feature/$FEATURE_NAME/data/repository/${UPPER_NAME}RepositoryImpl.kt"
package $PKG_NAME.data.repository

import $PKG_NAME.api.${UPPER_NAME}Repository
import com.kmp.base.core.common.model.DataResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

class ${UPPER_NAME}RepositoryImpl : ${UPPER_NAME}Repository {
    override fun getData(): Flow<DataResult<String>> {
        return flowOf(DataResult.Success("Success from $UPPER_NAME Repository"))
    }
}
EOF

# 4. VIEWMODEL (MVI)
cat <<EOF > "feature/$FEATURE_NAME/impl/src/commonMain/kotlin/com/kmp/base/feature/$FEATURE_NAME/presentation/${UPPER_NAME}ViewModel.kt"
package $PKG_NAME.presentation

import com.kmp.base.core.common.mvi.BaseMviViewModel
import $PKG_NAME.api.${UPPER_NAME}Repository
import androidx.compose.runtime.Immutable

@Immutable
data class ${UPPER_NAME}State(
    val data: String = "",
    val isLoading: Boolean = false
)

sealed class ${UPPER_NAME}SideEffect {
    data class ShowToast(val message: String) : ${UPPER_NAME}SideEffect()
}

class ${UPPER_NAME}ViewModel(
    private val repository: ${UPPER_NAME}Repository
) : BaseMviViewModel<${UPPER_NAME}State, ${UPPER_NAME}SideEffect>(${UPPER_NAME}State()) {

    fun loadData() = execute {
        reduce { copy(isLoading = true) }
        repository.getData().collect { result ->
            result.onSuccess { data ->
                reduce { copy(data = data, isLoading = false) }
            }.onFailure { error ->
                reduce { copy(isLoading = false) }
            }
        }
    }
}
EOF

# 5. UI SCREEN (COMPOSE)
cat <<EOF > "feature/$FEATURE_NAME/impl/src/commonMain/kotlin/com/kmp/base/feature/$FEATURE_NAME/presentation/${UPPER_NAME}Screen.kt"
package $PKG_NAME.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

@Composable
fun ${UPPER_NAME}Screen(viewModel: ${UPPER_NAME}ViewModel) {
    val state by viewModel.state.collectAsState()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (state.isLoading) {
            CircularProgressIndicator()
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "Feature: $UPPER_NAME", style = MaterialTheme.typography.headlineMedium)
                Text(text = state.data)
                Button(onClick = { viewModel.loadData() }) {
                    Text("Load Data")
                }
            }
        }
    }
}
EOF

# 6. DI MODULE (KOIN)
cat <<EOF > "feature/$FEATURE_NAME/impl/src/commonMain/kotlin/com/kmp/base/feature/$FEATURE_NAME/di/${UPPER_NAME}Module.kt"
package $PKG_NAME.di

import $PKG_NAME.api.${UPPER_NAME}Repository
import $PKG_NAME.data.repository.${UPPER_NAME}RepositoryImpl
import $PKG_NAME.presentation.${UPPER_NAME}ViewModel
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module

val ${FEATURE_NAME}Module = module {
    factoryOf(::${UPPER_NAME}RepositoryImpl) bind ${UPPER_NAME}Repository::class
    viewModelOf(::${UPPER_NAME}ViewModel)
}
EOF

# 7. GRADLE FILES (Simplified API/Impl)
# (Copying existing logic from make_feature.sh but cleaned up)
cat <<EOF > "feature/$FEATURE_NAME/api/build.gradle.kts"
plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidLibrary)
}

kotlin {
    androidTarget {
        compilations.all {
            compileTaskProvider.configure {
                compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21) }
            }
        }
    }
    jvmToolchain(21)
    iosX64(); iosArm64(); iosSimulatorArm64()
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:common"))
        }
    }
}

android {
    namespace = "$PKG_NAME.api"
    compileSdk = 35
}
EOF

cat <<EOF > "feature/$FEATURE_NAME/impl/build.gradle.kts"
plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    androidTarget {
        compilations.all {
            compileTaskProvider.configure {
                compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21) }
            }
        }
    }
    jvmToolchain(21)
    iosX64(); iosArm64(); iosSimulatorArm64()
    sourceSets {
        commonMain.dependencies {
            implementation(project(":feature:$FEATURE_NAME:api"))
            implementation(project(":core:common"))
            implementation(project(":core:ui"))
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(libs.koin.core)
        }
    }
}

android {
    namespace = "$PKG_NAME.impl"
    compileSdk = 35
}
EOF

# 8. SETTINGS REGISTRATION
if ! grep -q ":feature:$FEATURE_NAME:api" settings.gradle.kts; then
    echo "include(\":feature:$FEATURE_NAME:api\")" >> settings.gradle.kts
    echo "include(\":feature:$FEATURE_NAME:impl\")" >> settings.gradle.kts
fi

echo "✅ Feature $UPPER_NAME generated with full Clean Architecture scaffolding!"
echo "📍 Location: feature/$FEATURE_NAME"
echo "👉 Action: Register '${FEATURE_NAME}Module' in your Koin setup."
