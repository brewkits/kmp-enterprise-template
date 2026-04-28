package com.kmp.base.mini_app.booking.impl

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kmp.base.core.miniapp.api.MiniApp
import com.kmp.base.core.miniapp.api.MiniAppManifest
import com.kmp.base.core.ui.theme.AppTheme

class BookingMiniApp : MiniApp {
    override val manifest = MiniAppManifest(
        id = "mini-app-booking",
        name = "Booking Services",
        version = "1.0.0",
        entryDeepLink = "kmpbase://miniapp/booking"
    )

    override var scope: org.koin.core.scope.Scope? = null

    override fun onCreate() {
        println("BookingMiniApp: onCreate")
    }

    override fun onStart() {
        println("BookingMiniApp: onStart")
    }

    override fun onStop() {
        println("BookingMiniApp: onStop")
    }

    @Composable
    override fun Content(params: Map<String, String>) {
        val colors = AppTheme.colors
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Welcome to Booking Mini-App",
                style = AppTheme.typography.h2,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "This is an isolated feature running as a Super-App plugin.",
                style = AppTheme.typography.body,
                color = colors.textSecondary
            )
        }
    }
}
