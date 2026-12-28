package com.kmp.base.debug

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kmp.base.core.feature.Feature
import com.kmp.base.core.feature.FeatureVariant
import com.kmp.base.core.feature.OverridableFeatureToggleService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FeatureRow(
    val feature: Feature,
    val resolvedBool: Boolean,
    val resolvedString: String,
    val resolvedLong: Long,
    val hasOverride: Boolean,
    val source: FeatureVariant.Source,
)

data class DebugFeatureState(
    val rows: List<FeatureRow> = emptyList(),
    val isLoading: Boolean = true,
)

class DebugFeatureViewModel(
    private val service: OverridableFeatureToggleService,
) : ViewModel() {
    private val _state = MutableStateFlow(DebugFeatureState())
    val state: StateFlow<DebugFeatureState> = _state.asStateFlow()

    init {
        loadRows()
    }

    fun toggleBool(
        feature: Feature,
        enabled: Boolean
    ) {
        viewModelScope.launch {
            service.overrides.setBoolOverride(feature, enabled)
            refreshRow(feature)
        }
    }

    fun clearOverride(feature: Feature) {
        viewModelScope.launch {
            service.overrides.clearOverride(feature)
            refreshRow(feature)
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            service.overrides.clearAllOverrides()
            loadRows()
        }
    }

    private fun loadRows() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            val rows = Feature.entries.map { feature -> buildRow(feature) }
            _state.update { DebugFeatureState(rows = rows, isLoading = false) }
        }
    }

    private fun refreshRow(feature: Feature) {
        _state.update { current ->
            val newRows = current.rows.map { row ->
                if (row.feature == feature) buildRow(feature) else row
            }
            current.copy(rows = newRows)
        }
    }

    private fun buildRow(feature: Feature): FeatureRow {
        val hasOverride = service.overrides.hasOverride(feature)
        val source = when {
            hasOverride -> FeatureVariant.Source.LOCAL_OVERRIDE
            else -> FeatureVariant.Source.DEFAULT
        }
        return FeatureRow(
            feature = feature,
            resolvedBool = service.isEnabled(feature),
            resolvedString = service.getString(feature),
            resolvedLong = service.getLong(feature),
            hasOverride = hasOverride,
            source = source,
        )
    }
}
