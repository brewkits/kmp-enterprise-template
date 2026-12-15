package com.kmp.base.mini_app.booking.impl

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kmp.base.core.miniapp.api.MiniApp
import com.kmp.base.core.miniapp.api.MiniAppBridge
import com.kmp.base.core.miniapp.api.MiniAppManifest
import com.kmp.base.core.ui.components.LocalFeatureErrorHandler
import com.kmp.base.core.ui.theme.AppTheme
import org.koin.compose.koinInject
import kotlinx.coroutines.launch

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
        val bridge = koinInject<MiniAppBridge>()
        val errorHandler = LocalFeatureErrorHandler.current
        val coroutineScope = rememberCoroutineScope()

        // 1. Collect Host Config
        val publicPrefs by bridge.getPublicPreferences().collectAsState(initial = emptyMap())

        // 2. Resolve Scope-bound ViewModel
        val viewModel = remember(scope) {
            scope?.get<BookingViewModel>()
        }
        val state by viewModel?.state?.collectAsState(initial = BookingState())
            ?: remember { mutableStateOf(BookingState()) }

        // 3. Keep local states for permission feedback
        var permissionStatus by remember { mutableStateOf("Ready to request") }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.backgroundPrimary)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header Section
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Booking Mini-App 🚀",
                    style = AppTheme.typography.h2,
                    color = colors.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Running inside secure Super-App Sandbox",
                    style = AppTheme.typography.caption,
                    color = colors.textSecondary
                )
            }

            // Card 1: Host App Context (Decoupled Bridge Communication)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = colors.backgroundSecondary)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "1. Host Context (Via Bridge Flow)",
                        style = AppTheme.typography.body,
                        color = colors.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Theme: ${publicPrefs["theme"] ?: "unknown"}",
                        style = AppTheme.typography.body,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Language: ${publicPrefs["language"] ?: "unknown"}",
                        style = AppTheme.typography.body,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Currency: ${publicPrefs["currency"] ?: "unknown"}",
                        style = AppTheme.typography.body,
                        color = colors.textPrimary
                    )
                }
            }

            // Card 2: Sandbox Security Demonstration
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = colors.backgroundSecondary)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "2. Sandboxed Runtime Permissions",
                        style = AppTheme.typography.body,
                        color = colors.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Permissions must be declared in the MiniAppManifest or they will be blocked by the host.",
                        style = AppTheme.typography.caption,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Status: $permissionStatus",
                        style = AppTheme.typography.body,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                coroutineScope.launch {
                                    permissionStatus = "Requesting Location..."
                                    val granted = bridge.requestPermission("android.permission.ACCESS_FINE_LOCATION")
                                    permissionStatus = if (granted) "✅ GPS Permission Granted" else "❌ GPS Permission Denied"
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("GPS (Allowed)", color = colors.textPrimary, style = AppTheme.typography.caption)
                        }

                        Button(
                            onClick = {
                                coroutineScope.launch {
                                    permissionStatus = "Requesting Camera..."
                                    val granted = bridge.requestPermission("android.permission.CAMERA")
                                    permissionStatus = if (granted) "✅ Camera Granted" else "⛔ Sandbox Blocked Camera!"
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.severityNegative),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Camera (Blocked)", color = colors.textPrimary, style = AppTheme.typography.caption)
                        }
                    }
                }
            }

            // Card 3: Scope-isolated State & Business Logic
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = colors.backgroundSecondary)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "3. Scoped ViewModel State",
                        style = AppTheme.typography.body,
                        color = colors.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Isolated business logic and memory scope. Purged automatically on exit.",
                        style = AppTheme.typography.caption,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    if (state.isLoading) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = colors.primary)
                        }
                    } else if (state.bookings.isEmpty()) {
                        Text(
                            text = "No active bookings loaded.",
                            style = AppTheme.typography.body,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(16.dp)
                        )
                    } else {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            state.bookings.forEach { booking ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(colors.backgroundPrimary)
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = booking,
                                        style = AppTheme.typography.body,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { viewModel?.fetchBookings() },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Fetch Booking Details", color = colors.textPrimary)
                    }
                }
            }

            // Card 4: Fault Isolation (Crash Simulator)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = colors.backgroundSecondary)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "4. Fault Isolation & Crash Resilience",
                        style = AppTheme.typography.body,
                        color = colors.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Crash will be intercepted by the host's FeatureErrorBoundary, keeping the main app alive.",
                        style = AppTheme.typography.caption,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            errorHandler?.invoke(RuntimeException("Simulated crash in Booking Mini-App Content"))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.severityNegative),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Simulate Mini-App Crash", color = colors.textPrimary)
                    }
                }
            }
        }
    }
}
