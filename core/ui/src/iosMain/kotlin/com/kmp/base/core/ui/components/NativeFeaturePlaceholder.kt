package com.kmp.base.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kmp.base.core.common.model.AppUiType

@Composable
actual fun NativeFeaturePlaceholder(
    featureName: String,
    dataSummary: String,
    uiType: AppUiType
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF2F2F7)), // iOS Grouped Background
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(14.dp), // iOS Card radius
                shadowElevation = 0.dp,
                modifier = Modifier.drawBehind {
                    // Subtle iOS Shadow
                    drawRect(
                        color = Color.Black.copy(alpha = 0.05f),
                        size = size,
                        alpha = 1f
                    )
                }
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "SwiftUI Native",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF007AFF),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        featureName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )

                    if (dataSummary.isNotEmpty()) {
                        Spacer(Modifier.height(24.dp))
                        Text(
                            dataSummary,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color(0xFF007AFF), // iOS Blue for data highlight
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(Modifier.height(28.dp))
                    Text(
                        "Native performance driven by shared KMP Business Logic.",
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF8E8E93) // iOS Gray
                    )
                }
            }
        }
    }
}
