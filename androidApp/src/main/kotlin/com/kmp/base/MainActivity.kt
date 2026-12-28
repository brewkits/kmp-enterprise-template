package com.kmp.base

import android.os.Build
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.tooling.preview.Preview
import com.kmp.base.app.App
import com.kmp.base.app.AppViewModel
import com.kmp.base.core.network.AppFlavor
import com.kmp.base.core.network.Environment
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

import com.kmp.base.core.common.util.ActivityHolder

class MainActivity : AppCompatActivity() {
    private val environment: Environment by inject()
    private val appViewModel: AppViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Register this activity as the current active activity
        ActivityHolder.updateActivity(this)

        // Prevent screenshots and screen recordings in non-debug builds.
        if (environment.flavor != AppFlavor.DEV && environment.flavor != AppFlavor.DEMO) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
            blockOverlays()
        }

        // Handle deep link from cold-start (notification tap, OS launcher, share sheet).
        // Only for a fresh launch: a recreated activity (rotation, process restore) still holds the
        // original intent and would open the same link again.
        if (savedInstanceState == null) {
            intent?.let(::deepLinkOf)?.let { uri -> appViewModel.handleDeepLink(uri) }
        }

        setContent {
            // Exposes Compose testTags as resource ids so UiAutomator (the :benchmark
            // macrobenchmarks) can find "login_button" / "market_list". No effect on users.
            Box(Modifier.semantics { testTagsAsResourceId = true }) {
                App(viewModel = appViewModel)
            }
        }
    }

    /**
     * Tapjacking: another app's window over this one could hide what "Confirm" really confirms.
     * Android 12+ removes such windows; before that, touches that pass through one are ignored.
     */
    private fun blockOverlays() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.setHideOverlayWindows(true)
        } else {
            window.decorView.filterTouchesWhenObscured = true
        }
    }

    override fun onDestroy() {
        ActivityHolder.clearActivity(this)
        super.onDestroy()
    }

    /**
     * Called when the Activity is already running and a new deep link arrives
     * (e.g. user taps another push notification while the app is in foreground).
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Keep getIntent() current so a later recreation does not replay the launch intent's link.
        setIntent(intent)
        deepLinkOf(intent)?.let { uri -> appViewModel.handleDeepLink(uri) }
    }

    // Tapping a notification shown by the system (app in background) delivers the message data
    // as extras, not as intent data. DeepLinkRouter validates either source the same way.
    private fun deepLinkOf(intent: Intent): String? = intent.data?.toString() ?: intent.getStringExtra("deepLink")
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
