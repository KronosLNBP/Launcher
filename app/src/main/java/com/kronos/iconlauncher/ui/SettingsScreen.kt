package com.kronos.iconlauncher.ui

import android.content.Intent
import android.graphics.Paint
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kronos.iconlauncher.LauncherViewModel
import com.kronos.iconlauncher.data.AppInfo
import com.kronos.iconlauncher.data.LauncherSettings
import com.kronos.iconlauncher.icons.IconShape
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: LauncherViewModel, settings: LauncherSettings, apps: List<AppInfo>, epoch: Int) {
    val context = LocalContext.current
    val packs by vm.iconPacks.collectAsStateWithLifecycle()
    val previewApps = remember(apps, settings.homeApps) {
        val home = settings.homeApps.mapNotNull { k -> apps.find { it.key == k } }
        (home + apps).distinctBy { it.key }.take(5)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Aspecto de los iconos") },
                navigationIcon = {
                    IconButton(onClick = { vm.goHome() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            // Vista previa en vivo
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(24.dp))
                    .padding(vertical = 16.dp),
            ) {
                previewApps.forEach { AppIconImage(it, vm, settings, epoch) }
            }

            SectionTitle("Forma")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(IconShape.entries) { shape ->
                    ShapeOption(shape, selected = settings.shape == shape) { vm.setShape(shape) }
                }
            }

            SectionTitle("Tamaño: ${settings.iconSizeDp} dp")
            var size by remember(settings.iconSizeDp) { mutableFloatStateOf(settings.iconSizeDp.toFloat()) }
            Slider(
                value = size,
                onValueChange = { size = it },
                onValueChangeFinished = { vm.updateSettings { s -> s.copy(iconSizeDp = size.roundToInt()) } },
                valueRange = 36f..80f,
                steps = 10,
            )

            SectionTitle("Columnas: ${settings.columns}")
            Slider(
                value = settings.columns.toFloat(),
                onValueChange = { v -> vm.updateSettings { s -> s.copy(columns = v.roundToInt()) } },
                valueRange = 3f..6f,
                steps = 2,
            )

            SwitchRow("Mostrar nombres de las apps", settings.showLabels) { v ->
                vm.updateSettings { it.copy(showLabels = v) }
            }
            SwitchRow(
                "Fondo blanco para iconos antiguos",
                settings.legacyBackground,
                "Los iconos no adaptativos se colocan sobre un fondo para que encajen en la forma.",
            ) { v -> vm.updateSettings { it.copy(legacyBackground = v) } }

            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            SectionTitle("Pack de iconos")
            PackRow("Iconos del sistema", settings.iconPack == null) { vm.setIconPack(null) }
            packs.forEach { pack ->
                PackRow(pack.label, settings.iconPack == pack.packageName) { vm.setIconPack(pack.packageName) }
            }
            if (packs.isEmpty()) {
                Text(
                    "No hay packs de iconos instalados. Instala cualquiera compatible con Nova/ADW " +
                        "desde Google Play (busca \"icon pack\") y aparecerá aquí.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
            SwitchRow(
                "Aplicar la forma también a los iconos del pack",
                settings.applyShapeToPackIcons,
            ) { v -> vm.updateSettings { it.copy(applyShapeToPackIcons = v) } }

            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            SectionTitle("Más opciones")
            Text(
                "Para cambiar el icono o el nombre de una app concreta, mantén pulsado su icono y elige " +
                    "\"Personalizar icono\".",
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { vm.resetAllCustomIcons() }, modifier = Modifier.fillMaxWidth()) {
                Text("Quitar todos los iconos personalizados (${settings.overrides.count { it.value.hasCustomIcon }})")
            }
            OutlinedButton(onClick = { vm.unhideAll() }, modifier = Modifier.fillMaxWidth()) {
                Text("Mostrar apps ocultas (${settings.hiddenApps.size})")
            }
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Elegir launcher predeterminado")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, subtitle: String? = null, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun PackRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 4.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, modifier = Modifier.padding(start = 12.dp))
    }
}

@Composable
private fun ShapeOption(shape: IconShape, selected: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(4.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(64.dp)
                .border(
                    width = if (selected) 2.dp else 0.dp,
                    color = if (selected) primary else onSurface.copy(alpha = 0f),
                    shape = RoundedCornerShape(16.dp),
                )
                .padding(8.dp),
        ) {
            Canvas(Modifier.size(44.dp)) {
                val px = size.minDimension
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = (if (selected) primary else onSurface).toArgb()
                    if (shape == IconShape.ORIGINAL) {
                        style = Paint.Style.STROKE
                        strokeWidth = px * 0.06f
                        pathEffect = android.graphics.DashPathEffect(floatArrayOf(px * 0.12f, px * 0.08f), 0f)
                    } else {
                        pathEffect = shape.pathEffect(px)
                    }
                }
                drawIntoCanvas { it.nativeCanvas.drawPath(shape.path(px), paint) }
            }
        }
        Text(shape.label, style = MaterialTheme.typography.labelSmall)
    }
}
