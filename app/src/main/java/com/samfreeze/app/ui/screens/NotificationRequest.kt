package com.samfreeze.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.samfreeze.app.work.Notifier

/** Asks for permission to notify, where Android wants that (13 and newer) and it wasn't given yet. */
@Composable
fun rememberNotificationRequest(onDenied: () -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (!it) onDenied() }
    return {
        if (!Notifier.isAllowed(context)) {
            if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) else onDenied()
        }
    }
}
