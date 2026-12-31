package com.samfreeze.app.ui

import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samfreeze.app.R
import com.samfreeze.app.SamFreezeApp
import com.samfreeze.app.ui.oneui.ProvideHaptics
import com.samfreeze.app.ui.theme.SamFreezeTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(application as SamFreezeApp) as T
        }
    }

    private var tabRequest by mutableStateOf<TabRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // After a rotation the tab is restored by itself.
        if (savedInstanceState == null) requestTab(intent)
        publishShortcuts()
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            if (state.settingsLoaded) SamFreezeTheme(state.settings) {
                ProvideHaptics(state.settings.vibrate) { App(state, viewModel, tabRequest) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        requestTab(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.onResume()
    }

    private fun requestTab(intent: Intent) {
        val tab = intent.getIntExtra(EXTRA_TAB, -1)
        if (tab >= 0) tabRequest = TabRequest(tab, (tabRequest?.count ?: 0) + 1)
    }

    /** Long-press menu on the home screen icon. */
    private fun publishShortcuts() {
        fun shortcut(id: String, label: Int, tab: Int) = ShortcutInfo.Builder(this, id)
            .setShortLabel(getString(label))
            .setIcon(Icon.createWithResource(this, R.mipmap.ic_launcher))
            .setIntent(Intent(this, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra(EXTRA_TAB, tab))
            .build()
        runCatching {
            getSystemService(ShortcutManager::class.java).dynamicShortcuts = listOf(
                shortcut("quick_stop", R.string.quick_stop, TAB_QUICK_STOP),
                shortcut("care", R.string.app_care, TAB_CARE)
            )
        }
    }

    private companion object {
        const val EXTRA_TAB = "tab"
    }
}
