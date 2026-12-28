package com.kmp.base.feature.{{feature_name.snakeCase()}}.di

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import com.kmp.base.feature.{{feature_name.snakeCase()}}.api.{{feature_name.pascalCase()}}FeatureApi
import com.kmp.base.feature.{{feature_name.snakeCase()}}.impl.{{feature_name.pascalCase()}}FeatureImpl
import com.kmp.base.feature.{{feature_name.snakeCase()}}.presentation.{{feature_name.pascalCase()}}ViewModel

val {{feature_name.camelCase()}}Module = module {
    // ViewModel
    viewModel {
        {{feature_name.pascalCase()}}ViewModel()
    }

    // Feature API
    single<{{feature_name.pascalCase()}}FeatureApi> { {{feature_name.pascalCase()}}FeatureImpl() }

    // UseCases, Repositories, DataSources...
}
