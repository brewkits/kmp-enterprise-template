package com.kmp.base.core.error.normalizer

import com.kmp.base.core.error.model.ApiError

/**
 * Strategy interface for normalizing errors from different backend levels.
 *
 * Transforms raw error data (HTTP code + optional ApiError) into a fully populated
 * ApiError with severity and action, filling gaps based on client-side rules.
 *
 * This pattern allows:
 * - Different normalization strategies (base, app-specific, remote-config-based)
 * - Easy testing with mock implementations
 * - Dependency injection for flexibility
 */
interface ErrorNormalizer {
    /**
     * Normalizes an error by filling missing fields based on HTTP status code
     * and any provided ApiError data from the backend.
     *
     * @param httpStatusCode HTTP status code from response (e.g., 401, 500, null for network errors)
     * @param apiError Parsed ApiError from response body (may be null or incomplete)
     * @return Normalized ApiError with all fields populated (severity, action, messageKey)
     */
    fun normalize(
        httpStatusCode: Int?,
        apiError: ApiError?,
        throwable: Throwable? = null
    ): ApiError
}
