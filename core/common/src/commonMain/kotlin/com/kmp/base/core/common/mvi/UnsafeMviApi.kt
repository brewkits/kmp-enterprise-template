package com.kmp.base.core.common.mvi

@RequiresOptIn(
    level = RequiresOptIn.Level.ERROR,
    message = "reduceState bypasses the MVI Intent Queue, potentially causing race conditions. " +
        "Only use this inside launchEffect for high-frequency Flow collectors where ordering " +
        "relative to user intents is not required. You MUST opt-in using " +
        "@OptIn(UnsafeMviApi::class) to acknowledge the risks."
)
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.CLASS)
annotation class UnsafeMviApi
