package com.kmp.base.miniapp.booking.impl

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kmp.base.core.ui.theme.AppTheme
import kotlinx.coroutines.launch

@Composable
internal fun BookingHeader() {
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "Booking Mini-App 🚀",
            style = AppTheme.typography.h2,
            color = AppTheme.colors.primary,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Caption("Running inside secure Super-App Sandbox")
    }
}

/** What the host shares through the bridge: preferences, never its own objects. */
@Composable
internal fun HostContextCard(preferences: Map<String, String>) =
    DemoCard("1. Host Context (Via Bridge Flow)") {
        Spacer(modifier = Modifier.height(8.dp))
        for ((label, key) in listOf("Theme" to "theme", "Language" to "language", "Currency" to "currency")) {
            Body("$label: ${preferences[key] ?: "unknown"}")
        }
    }

@Composable
internal fun PermissionsCard(requestPermission: suspend (String) -> Boolean) {
    var status by remember { mutableStateOf("Ready to request") }
    val scope = rememberCoroutineScope()

    fun request(
        name: String,
        permission: String,
        refused: String,
    ) = scope.launch {
        status = "Requesting $name..."
        status = if (requestPermission(permission)) "✅ $name Granted" else refused
    }

    DemoCard(
        title = "2. Sandboxed Runtime Permissions",
        note = "Permissions must be declared in the MiniAppManifest or they will be blocked by the host.",
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Body("Status: $status", fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DemoButton("GPS (Allowed)", Modifier.weight(1f)) {
                request("Location", "android.permission.ACCESS_FINE_LOCATION", refused = "❌ Location Denied")
            }
            DemoButton("Camera (Blocked)", Modifier.weight(1f), AppTheme.colors.severityNegative) {
                request("Camera", "android.permission.CAMERA", refused = "⛔ Sandbox Blocked Camera!")
            }
        }
    }
}

@Composable
internal fun BookingsCard(
    state: BookingState,
    onFetch: () -> Unit,
) = DemoCard(
    title = "3. Scoped ViewModel State",
    note = "Isolated business logic and memory scope. Purged automatically on exit.",
) {
    Spacer(modifier = Modifier.height(12.dp))
    when {
        state.isLoading -> {
            Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AppTheme.colors.primary)
            }
        }

        state.bookings.isEmpty() -> {
            Text(
                text = "No active bookings loaded.",
                style = AppTheme.typography.body,
                color = AppTheme.colors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            )
        }

        else -> {
            BookingList(state.bookings)
        }
    }
    DemoButton("Fetch Booking Details", Modifier.fillMaxWidth(), onClick = onFetch)
}

@Composable
private fun BookingList(bookings: List<String>) =
    Column(modifier = Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (booking in bookings) {
            Body(booking, Modifier.fillMaxWidth().background(AppTheme.colors.backgroundPrimary).padding(8.dp))
        }
    }

@Composable
internal fun CrashCard(onCrash: () -> Unit) =
    DemoCard(
        title = "4. Fault Isolation & Crash Resilience",
        note = "Crash will be intercepted by the host's FeatureErrorBoundary, keeping the main app alive.",
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        DemoButton(
            text = "Simulate Mini-App Crash",
            modifier = Modifier.fillMaxWidth(),
            color = AppTheme.colors.severityNegative,
            onClick = onCrash,
        )
    }

@Composable
private fun DemoCard(
    title: String,
    note: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) = Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = AppTheme.colors.backgroundSecondary)
) {
    Column(modifier = Modifier.padding(16.dp)) {
        Text(
            text = title,
            style = AppTheme.typography.body,
            color = AppTheme.colors.primary,
            fontWeight = FontWeight.Bold
        )
        if (note != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Caption(note)
        }
        content()
    }
}

@Composable
private fun DemoButton(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = AppTheme.colors.primary,
    onClick: () -> Unit,
) = Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = color), modifier = modifier) {
    Text(text, color = AppTheme.colors.textColorOnPrimary)
}

@Composable
private fun Body(
    text: String,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight? = null,
) = Text(
    text = text,
    modifier = modifier,
    style = AppTheme.typography.body,
    color = AppTheme.colors.textPrimary,
    fontWeight = fontWeight,
)

@Composable
private fun Caption(text: String) {
    Text(text = text, style = AppTheme.typography.caption, color = AppTheme.colors.textSecondary)
}
