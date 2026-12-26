package com.kmp.base.core.network.showcase

import com.kmp.base.core.network.AppFlavor
import com.kmp.base.core.network.Environment

/**
 * The showcase layer: the network inspector (DEMO and DEV) and fault injection (DEMO only,
 * because the faults are served by the in-process demo backend). Staging and production get
 * [DISABLED]: nothing is recorded and nothing can be injected.
 */
class ShowcaseTools(
    val chaos: ChaosController?,
    val inspector: NetworkInspector?,
    /** The demo backend's remote config (DEMO only). */
    val serverConfig: DemoServerConfig? = null,
) {
    val isEnabled: Boolean get() = inspector != null

    companion object {
        val DISABLED: ShowcaseTools = ShowcaseTools(chaos = null, inspector = null)

        fun forEnvironment(environment: Environment): ShowcaseTools =
            when (environment.flavor) {
                AppFlavor.DEMO -> ShowcaseTools(ChaosController(), NetworkInspector(), DemoServerConfig())
                AppFlavor.DEV -> ShowcaseTools(chaos = null, inspector = NetworkInspector())
                AppFlavor.STAGING, AppFlavor.PRODUCTION -> DISABLED
            }
    }
}
