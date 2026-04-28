package com.kmp.base.core.common.review

import platform.StoreKit.SKStoreReviewController
import platform.UIKit.UIApplication
import platform.UIKit.UIWindowScene

public class IosInAppReviewManager : InAppReviewManager {
    public override suspend fun requestReview(): Boolean {
        // Attempt to find the active UIWindowScene to request review
        val scenes = UIApplication.sharedApplication.connectedScenes
        val activeScene = scenes.firstOrNull { 
            val scene = it as? UIWindowScene
            scene != null && scene.activationState == platform.UIKit.UISceneActivationStateForegroundActive
        } as? UIWindowScene
        
        return if (activeScene != null) {
            SKStoreReviewController.requestReviewInScene(activeScene)
            true
        } else {
            // Fallback for older iOS versions (deprecated in iOS 14 but kept for safety if needed)
            // SKStoreReviewController.requestReview() is deprecated, but we only target newer iOS usually.
            false
        }
    }
}
