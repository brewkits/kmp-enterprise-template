package com.kmp.base.platform

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

@Composable
actual fun NotificationPermissionEffect(
    mayAsk: Boolean,
    rationale: @Composable (answer: (Boolean) -> Unit) -> Unit,
    onResult: () -> Unit,
) {
    val context = LocalContext.current
    val currentOnResult = rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        currentOnResult.value()
    }
    var asking by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val needsRequest = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsRequest && mayAsk) asking = true else currentOnResult.value()
    }
    if (asking) {
        rationale { accepted ->
            asking = false
            if (accepted) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) else currentOnResult.value()
        }
    }
}
