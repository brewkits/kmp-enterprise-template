package com.kmp.base.core.common.security

import platform.Foundation.NSProcessInfo
import platform.Foundation.NSFileManager
import platform.Foundation.NSHomeDirectory
import platform.Foundation.NSURL
import platform.UIKit.UIApplication

actual open class SecurityChecker actual constructor() {
    actual open fun detectThreats(): List<SecurityThreat> {
        // A simulator has /bin/bash and a writable parent directory; it would always look jailbroken.
        if (NSProcessInfo.processInfo.environment.containsKey("SIMULATOR_DEVICE_NAME")) return emptyList()

        val threats = mutableListOf<SecurityThreat>()

        if (hasCydia()) threats += SecurityThreat.CYDIA_INSTALLED
        if (hasJailbreakPaths()) threats += SecurityThreat.JAILBREAK_PATHS_FOUND
        if (hasSandboxingViolation()) threats += SecurityThreat.SANDBOXING_VIOLATION

        return threats
    }

    actual open fun isCompromised(): Boolean = detectThreats().isNotEmpty()

    private fun hasCydia(): Boolean {
        val url = NSURL.URLWithString("cydia://") ?: return false
        return if (platform.Foundation.NSThread.isMainThread) {
            UIApplication.sharedApplication.canOpenURL(url)
        } else {
            var canOpen = false
            platform.darwin.dispatch_sync(platform.darwin.dispatch_get_main_queue()) {
                canOpen = UIApplication.sharedApplication.canOpenURL(url)
            }
            canOpen
        }
    }

    private fun hasJailbreakPaths(): Boolean {
        val suspiciousPaths = listOf(
            "/Applications/Cydia.app",
            "/Library/MobileSubstrate/MobileSubstrate.dylib",
            "/bin/bash",
            "/usr/sbin/sshd",
            "/etc/apt",
            "/private/var/lib/apt/",
            "/usr/bin/ssh"
        )
        val fileManager = NSFileManager.defaultManager
        return suspiciousPaths.any { fileManager.fileExistsAtPath(it) }
    }

    private fun hasSandboxingViolation(): Boolean {
        // Attempt to create a file outside the app sandbox — this succeeds only on jailbroken devices
        return try {
            val testPath = "${NSHomeDirectory()}/../test_jb_write.txt"
            NSFileManager.defaultManager.createFileAtPath(testPath, null, null)
        } catch (_: Exception) {
            false
        }
    }
}
