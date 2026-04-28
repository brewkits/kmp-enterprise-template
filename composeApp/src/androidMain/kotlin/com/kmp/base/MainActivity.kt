package com.kmp.base

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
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

        // 🚀 BUG FIX: Register this activity as the current active activity
        ActivityHolder.updateActivity(this)

        // Prevent screenshots and screen recordings in non-debug builds.
        if (environment.flavor != AppFlavor.DEV && environment.flavor != AppFlavor.DEMO) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        }

        // Handle deep link from cold-start (notification tap, OS launcher, share sheet).
        intent?.data?.toString()?.let { uri -> appViewModel.handleDeepLink(uri) }

        setContent {
            App(viewModel = appViewModel)
        }
    }

    /**
     * Called when the Activity is already running and a new deep link arrives
     * (e.g. user taps another push notification while the app is in foreground).
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.data?.toString()?.let { uri -> appViewModel.handleDeepLink(uri) }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
