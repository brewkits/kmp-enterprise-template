package com.kmp.base.core.common.security

/**
 * Detects whether the device is rooted (Android) or jailbroken (iOS).
 *
 * Use at app startup to warn users or restrict sensitive features in
 * compromised environments (fintech, health, banking).
 *
 * Note: No detection method is 100% reliable. A determined attacker can
 * bypass all checks. Use this as a defence-in-depth layer, not as the
 * sole security control.
 */
expect open class SecurityChecker() {
    /**
     * @return List of detected security threats. Empty list = device is clean.
     */
    open fun detectThreats(): List<SecurityThreat>

    /** Convenience: true if any threat was detected. */
    open fun isCompromised(): Boolean
}

/**
 * Specific threat types detected by [SecurityChecker].
 */
enum class SecurityThreat(
    val description: String
) {
    ROOT_BINARY_FOUND("Root binary (su/busybox) detected"),
    DANGEROUS_APP_INSTALLED("Known root management app found (Magisk, SuperSU, KingRoot)"),
    TEST_KEYS_BUILD("Device built with test-keys — unofficial ROM"),
    WRITABLE_SYSTEM_PATH("System partition is writable"),
    CYDIA_INSTALLED("Cydia package manager detected"),
    JAILBREAK_PATHS_FOUND("Known jailbreak file paths exist"),
    SANDBOXING_VIOLATION("App can write outside its sandbox"),
    DEBUGGER_ATTACHED("Debugger is attached to the process"),
}
