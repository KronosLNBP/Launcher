package com.kronos.iconlauncher.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kronos.iconlauncher.LauncherViewModel
import com.kronos.iconlauncher.data.AppInfo
import com.kronos.iconlauncher.data.LauncherSettings
import android.content.pm.LauncherApps

val LabelStyle = TextStyle(
    color = Color.White,
    fontSize = 12.sp,
    shadow = Shadow(color = Color.Black.copy(alpha = 0.7f), blurRadius = 6f),
)

/** Icono de una app con todas las personalizaciones aplicadas (cargado en segundo plano). */
@Composable
fun AppIconImage(
    app: AppInfo,
    vm: LauncherViewModel,
    settings: LauncherSettings,
    epoch: Int,
    size: Dp = settings.iconSizeDp.dp,
    modifier: Modifier = Modifier,
) {
    val key = vm.iconKey(app, settings, epoch)
    val bitmap: ImageBitmap? by produceState(vm.cachedIcon(key), key) {
        value = vm.cachedIcon(key) ?: vm.loadIcon(app, settings, key)
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(bitmap = bmp, contentDescription = null, modifier = modifier.size(size))
    } else {
        Box(modifier.size(size))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppItem(
    app: AppInfo,
    vm: LauncherViewModel,
    settings: LauncherSettings,
    epoch: Int,
    showLabel: Boolean = settings.showLabels,
    onLaunched: () -> Unit = {},
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var menuOpen by remember { mutableStateOf(false) }

    Box {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .combinedClickable(
                    onClick = {
                        AppActions.launch(context, app)
                        onLaunched()
                    },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        menuOpen = true
                    },
                )
                .padding(vertical = 6.dp, horizontal = 2.dp),
        ) {
            AppIconImage(app, vm, settings, epoch)
            if (showLabel) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = vm.labelFor(app, settings),
                    style = LabelStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(settings.iconSizeDp.dp + 20.dp),
                )
            }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            AppMenuItems(app, vm, settings) { menuOpen = false }
        }
    }
}

@Composable
private fun AppMenuItems(app: AppInfo, vm: LauncherViewModel, s: LauncherSettings, dismiss: () -> Unit) {
    val context = LocalContext.current
    MenuItem("Personalizar icono", dismiss) { vm.openIconPicker(app) }
    HorizontalDivider()
    MenuItem(if (app.key in s.homeApps) "Quitar de inicio" else "Añadir a inicio", dismiss) { vm.toggleHome(app) }
    if (app.key in s.dockApps) {
        MenuItem("Quitar del dock", dismiss) { vm.toggleDock(app) }
    } else if (s.dockApps.size < LauncherViewModel.MAX_DOCK) {
        MenuItem("Añadir al dock", dismiss) { vm.toggleDock(app) }
    }
    MenuItem("Ocultar app", dismiss) { vm.hide(app) }
    HorizontalDivider()
    MenuItem("Información de la app", dismiss) { AppActions.details(context, app) }
    MenuItem("Desinstalar", dismiss) { AppActions.uninstall(context, app) }
}

@Composable
private fun MenuItem(text: String, dismiss: () -> Unit, action: () -> Unit) {
    DropdownMenuItem(text = { Text(text) }, onClick = { dismiss(); action() })
}

object AppActions {
    private fun launcherApps(context: Context) = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps

    fun launch(context: Context, app: AppInfo, bounds: Rect? = null) {
        try {
            launcherApps(context).startMainActivity(app.component, app.user, bounds, null)
        } catch (e: Exception) {
            Toast.makeText(context, "No se pudo abrir ${app.label}", Toast.LENGTH_SHORT).show()
        }
    }

    fun details(context: Context, app: AppInfo) {
        runCatching { launcherApps(context).startAppDetailsActivity(app.component, app.user, null, null) }
    }

    fun uninstall(context: Context, app: AppInfo) {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            details(context, app)
        }
    }
}
