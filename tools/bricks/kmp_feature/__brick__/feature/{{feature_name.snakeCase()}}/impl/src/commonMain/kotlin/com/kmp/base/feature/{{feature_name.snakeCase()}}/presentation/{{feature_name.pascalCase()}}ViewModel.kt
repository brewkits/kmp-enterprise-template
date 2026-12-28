package com.kmp.base.feature.{{feature_name.snakeCase()}}.presentation

import com.kmp.base.core.common.mvi.BaseMviViewModel
import androidx.compose.runtime.Immutable

@Immutable
data class {{feature_name.pascalCase()}}State(
    val isLoading: Boolean = false
)

sealed class {{feature_name.pascalCase()}}SideEffect {
    data class ShowMessage(val message: String) : {{feature_name.pascalCase()}}SideEffect()
}

class {{feature_name.pascalCase()}}ViewModel : BaseMviViewModel<{{feature_name.pascalCase()}}State, {{feature_name.pascalCase()}}SideEffect>(
    initialState = {{feature_name.pascalCase()}}State()
) {
    fun loadInitialData() {
        execute {
            reduce { copy(isLoading = true) }
            // TODO: Call UseCase here
            reduce { copy(isLoading = false) }
        }
    }
}
