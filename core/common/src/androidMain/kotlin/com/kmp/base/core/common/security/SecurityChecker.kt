package com.kmp.base.core.common.security

import com.kmp.base.core.common.platform.AppContextProvider

import java.io.File

actual open class SecurityChecker actual constructor() {
    actual open fun detectThreats(): List<SecurityThreat> {
        val threats = mutableListOf<SecurityThreat>()

        if (hasRootBinary()) threats += SecurityThreat.ROOT_BINARY_FOUND
        if (hasDangerousApps()) threats += SecurityThreat.DANGEROUS_APP_INSTALLED
        if (hasTestKeysBuild()) threats += SecurityThreat.TEST_KEYS_BUILD
        if (hasWritableSystemPath()) threats += SecurityThreat.WRITABLE_SYSTEM_PATH
        if (isDebuggerAttached()) threats += SecurityThreat.DEBUGGER_ATTACHED

        return threats
    }

    actual open fun isCompromised(): Boolean = detectThreats().isNotEmpty()

    // ── Heuristic checks ────────────────────────────────────────────────────

    private fun hasRootBinary(): Boolean {
        val paths = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/system/app/Superuser.apk",
            "/system/bin/busybox"
        )
        return paths.any { File(it).exists() }
    }

    private fun hasDangerousApps(): Boolean {
        val packages = listOf(
            "com.topjohnwu.magisk",
            "com.noshufou.android.su",
            "com.koushikdutta.superuser",
            "com.zachspong.temprootremovejb",
            "com.ramdroid.appquarantine",
            "com.kingroot.kinguser",
            "com.kingo.root",
            "com.smedialink.oneclickroot",
            "com.zhiqupk.root.global",
            "com.alephzain.framaroot"
        )
        val packageManager = runCatching { AppContextProvider.context.packageManager }.getOrNull() ?: return false
        // Visible only because each name is listed under <queries> in the manifest.
        return packages.any { name -> runCatching { packageManager.getPackageInfo(name, 0) }.isSuccess }
    }

    private fun hasTestKeysBuild(): Boolean =
        try {
            val tags = android.os.Build.TAGS ?: ""
            tags.contains("test-keys")
        } catch (_: Exception) {
            false
        }

    private fun hasWritableSystemPath(): Boolean =
        try {
            File("/system").canWrite()
        } catch (_: Exception) {
            false
        }

    private fun isDebuggerAttached(): Boolean = android.os.Debug.isDebuggerConnected()
}
