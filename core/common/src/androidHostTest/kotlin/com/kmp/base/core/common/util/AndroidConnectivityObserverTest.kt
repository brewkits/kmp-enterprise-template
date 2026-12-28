package com.kmp.base.core.common.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowNetworkCapabilities
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class AndroidConnectivityObserverTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = context.getSystemService(ConnectivityManager::class.java)

    @Test
    fun `the state follows the default network`() {
        val internet = ShadowNetworkCapabilities.newInstance()
        shadowOf(internet).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val network = manager.activeNetwork!!
        shadowOf(manager).setNetworkCapabilities(network, internet)
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val online = AndroidConnectivityObserver(context, scope).isConnected

        assertTrue(online.value)
        val callback = shadowOf(manager).networkCallbacks.single()
        callback.onLost(network)
        assertFalse(online.value)
        callback.onAvailable(network)
        assertTrue(online.value)

        scope.cancel()
        assertTrue(shadowOf(manager).networkCallbacks.isEmpty())
    }
}
