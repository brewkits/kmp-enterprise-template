package com.kmp.base.core.common.util

object HeaderKeys {
    const val IDEMPOTENCY_KEY = "X-Idempotency-Key"
    const val AUTHORIZATION = "Authorization"
    const val CONTENT_TYPE = "Content-Type"
}

object StorageKeys {
    const val KEY_STATE = "saved_state_json"

    // The keys the session is stored under. Anything that reads the session directly must use
    // these.
    const val USER_ACCESS_TOKEN = "access_token"
    const val USER_REFRESH_TOKEN = "refresh_token"
    const val USER_ID = "user_id"
    const val APP_THEME = "app_theme"
    const val APP_LANGUAGE = "app_language"
}

object DatabaseConstants {
    const val DATABASE_NAME = "app_database.db"
}
