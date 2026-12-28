package com.kmp.base.miniapp.booking.impl

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kmp.base.core.miniapp.api.MiniApp
import com.kmp.base.core.miniapp.api.MiniAppBridge
import com.kmp.base.core.miniapp.api.MiniAppManifest
import com.kmp.base.core.ui.components.LocalFeatureErrorHandler
import com.kmp.base.core.ui.theme.AppTheme
import org.koin.compose.koinInject
import org.koin.dsl.module

private const val SIMULATED_CRASH = "Simulated crash in Booking Mini-App Content"

public class BookingMiniApp : MiniApp {
    override val manifest: MiniAppManifest = MiniAppManifest(
        // Must equal the last segment of entryDeepLink: links are resolved by id.
        id = "booking",
        name = "Booking Services",
        version = "1.1.0",
        entryDeepLink = "kmpbase://miniapp/booking",
        requiredPermissions = listOf("android.permission.ACCESS_FINE_LOCATION"),
        // Demo signature, accepted by debug non-production builds only. A real release needs an
        // RSA-PSS signature from the publisher key.
        signature = "valid_sig_booking"
    )

    override val modules = listOf(module { single { BookingViewModel() } })

    override var scope: org.koin.core.scope.Scope? = null

    override fun onCreate(): Unit = Unit

    override fun onStart(): Unit = Unit

    override fun onStop(): Unit = Unit

    @Composable
    override fun Content(params: Map<String, String>) {
        val colors = AppTheme.colors
        val bridge = koinInject<MiniAppBridge>()
        val errorHandler = LocalFeatureErrorHandler.current

        // 1. Collect Host Config
        val publicPrefs by bridge.getPublicPreferences().collectAsState(initial = emptyMap())

        // 2. Resolve Scope-bound ViewModel
        val viewModel = remember(scope) {
            scope?.get<BookingViewModel>()
        }
        val state by viewModel?.state?.collectAsState(initial = BookingState())
            ?: remember { mutableStateOf(BookingState()) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.backgroundPrimary)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            BookingHeader()
            HostContextCard(publicPrefs)
            PermissionsCard(requestPermission = bridge::requestPermission)
            BookingsCard(state, onFetch = { viewModel?.fetchBookings() })
            CrashCard(onCrash = { errorHandler?.invoke(IllegalStateException(SIMULATED_CRASH)) })
        }
    }
}
