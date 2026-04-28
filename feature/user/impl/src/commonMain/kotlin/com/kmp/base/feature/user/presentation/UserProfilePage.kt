package com.kmp.base.feature.user.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kmp.base.core.ui.component.PermissionButton
import com.kmp.base.core.common.permission.AppPermission

@Composable
fun UserProfilePage(
    viewModel: UserViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsState()

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Welcome, ${state.username}")

        Spacer(modifier = Modifier.height(24.dp))

        // 🚀 Magic Component: PermissionButton
        PermissionButton(
            title = "Change Avatar",
            permission = AppPermission.CAMERA,
            permissionManager = viewModel.permissionManager,
            isLoading = state.isUploading,
            onClicked = {
                viewModel.onUploadAvatarClicked()
            },
            onPermissionDenied = {
                viewModel.handlePermissionDenied()
            }
        )
    }
}
