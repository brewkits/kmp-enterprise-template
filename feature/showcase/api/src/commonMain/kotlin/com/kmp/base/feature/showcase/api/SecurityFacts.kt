package com.kmp.base.feature.showcase.api

/**
 * One line of the demo's Security tab: a protection as the running app reports it.
 *
 * @property title what is protected, e.g. "Session storage".
 * @property value what the platform answered, e.g. "Trusted execution environment".
 * @property source the call the value was read from, e.g. "KeyInfo.securityLevel", so a
 *   reader can check it rather than trust a label.
 */
public data class SecurityFact(
    val title: String,
    val value: String,
    val source: String,
    val status: SecurityStatus,
)

public enum class SecurityStatus {
    /** The protection is active in this build, on this device. */
    ACTIVE,

    /** Deliberately off in this build (demo and dev builds), on in staging and production. */
    OFF_IN_THIS_BUILD,

    /** Weaker than intended on this device, such as a software-only Keystore on an emulator. */
    WEAK,

    /** The platform gave no answer. */
    UNKNOWN,
}

/** Reads every [SecurityFact] afresh from the running app; never returns a secret. */
public fun interface SecurityFactsSource {
    public suspend fun read(): List<SecurityFact>
}
