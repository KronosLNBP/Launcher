package com.kronos.iconlauncher

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kronos.iconlauncher.ui.DrawerScreen
import com.kronos.iconlauncher.ui.HomeScreen
import com.kronos.iconlauncher.ui.IconPickerScreen
import com.kronos.iconlauncher.ui.SettingsScreen
import com.kronos.iconlauncher.ui.theme.LauncherTheme

class MainActivity : ComponentActivity() {

    private val vm: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LauncherTheme {
                LauncherRoot(vm)
            }
        }
    }

    /** Pulsar "Inicio" estando ya en el launcher vuelve a la pantalla principal. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        vm.goHome()
    }
}

@Composable
private fun LauncherRoot(vm: LauncherViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsStateWithLifecycle()
    val epoch by vm.epoch.collectAsStateWithLifecycle()

    BackHandler(enabled = vm.screen != Screen.Home || vm.drawerOpen) { vm.back() }

    when (val screen = vm.screen) {
        Screen.Home -> Box(Modifier.fillMaxSize()) {
            HomeScreen(vm, settings, apps, epoch)
            AnimatedVisibility(
                visible = vm.drawerOpen,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                DrawerScreen(vm, settings, apps, epoch)
            }
        }
        Screen.Settings -> SettingsScreen(vm, settings, apps, epoch)
        is Screen.IconPicker -> IconPickerScreen(vm, settings, apps, epoch, screen.appKey)
    }
}
