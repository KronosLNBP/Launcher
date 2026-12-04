package com.kronos.iconlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kronos.iconlauncher.LauncherViewModel
import com.kronos.iconlauncher.data.AppInfo
import com.kronos.iconlauncher.data.LauncherSettings
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(vm: LauncherViewModel, settings: LauncherSettings, apps: List<AppInfo>, epoch: Int) {
    val byKey = remember(apps) { apps.associateBy { it.key } }
    val homeApps = settings.homeApps.mapNotNull { byKey[it] }
    val dockApps = settings.dockApps.mapNotNull { byKey[it] }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInputDragUp { vm.drawerOpen = true }
            .pointerInputLongPress { vm.openSettings() },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Clock()
            Spacer(Modifier.height(24.dp))
            AppGrid(homeApps, settings.columns) { app -> AppItem(app, vm, settings, epoch) }
            if (homeApps.isEmpty() && dockApps.isEmpty()) {
                Text(
                    "Desliza hacia arriba para ver tus apps.\n" +
                        "Mantén pulsado un icono para añadirlo aquí o personalizarlo.\n" +
                        "Mantén pulsado el fondo para abrir los ajustes de iconos.",
                    style = LabelStyle.copy(fontSize = 14.sp),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Icon(
                Icons.Default.KeyboardArrowUp,
                contentDescription = "Abrir cajón de apps",
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clickable { vm.drawerOpen = true }
                    .padding(8.dp),
            )
            if (dockApps.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.18f), RoundedCornerShape(28.dp))
                        .padding(vertical = 6.dp),
                ) {
                    dockApps.forEach { app -> AppItem(app, vm, settings, epoch, showLabel = false) }
                }
            }
        }
    }
}

/** Cuadrícula sencilla (sin scroll) para la pantalla de inicio. */
@Composable
fun AppGrid(apps: List<AppInfo>, columns: Int, item: @Composable (AppInfo) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        apps.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { app ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { item(app) }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Clock() {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000L - now % 1000L)
        }
    }
    val time = android.text.format.DateFormat.getTimeFormat(context).format(Date(now))
    val date = SimpleDateFormat("EEEE, d 'de' MMMM", Locale.getDefault()).format(Date(now))
        .replaceFirstChar { it.titlecase(Locale.getDefault()) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(time, style = LabelStyle.copy(fontSize = 56.sp, fontWeight = FontWeight.Light))
        Text(date, style = LabelStyle.copy(fontSize = 16.sp))
    }
}

private fun Modifier.pointerInputDragUp(onSwipeUp: () -> Unit): Modifier =
    this.then(Modifier.pointerInput("dragUp") {
        var total = 0f
        detectVerticalDragGestures(
            onDragStart = { total = 0f },
            onDragEnd = { if (total < -120f) onSwipeUp() },
            onVerticalDrag = { _, amount -> total += amount },
        )
    })

private fun Modifier.pointerInputLongPress(onLongPress: () -> Unit): Modifier =
    this.then(Modifier.pointerInput("longPress") {
        detectTapGestures(onLongPress = { onLongPress() })
    })
