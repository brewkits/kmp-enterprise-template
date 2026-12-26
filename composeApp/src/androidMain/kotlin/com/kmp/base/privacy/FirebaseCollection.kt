package com.kmp.base.privacy

import android.content.Context
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.kmp.base.core.common.privacy.ConsentChoices

/**
 * Turns Firebase collection on or off to match the user's choices. The manifest disables both
 * by default, so nothing is collected before the stored choice has been applied.
 */
internal fun applyFirebaseCollection(
    context: Context,
    choices: ConsentChoices,
) {
    val analytics = FirebaseAnalytics.getInstance(context)
    analytics.setAnalyticsCollectionEnabled(choices.analytics)
    // Revoking consent also deletes what Analytics stored on the device but has not sent.
    if (!choices.analytics) analytics.resetAnalyticsData()
    FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled = choices.crashReports
}
