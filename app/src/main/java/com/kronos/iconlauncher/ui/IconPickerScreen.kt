package com.kronos.iconlauncher.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kronos.iconlauncher.LauncherViewModel
import com.kronos.iconlauncher.data.AppInfo
import com.kronos.iconlauncher.data.LauncherSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IconPickerScreen(
    vm: LauncherViewModel,
    settings: LauncherSettings,
    apps: List<AppInfo>,
    epoch: Int,
    appKey: String,
) {
    val app = apps.find { it.key == appKey }
    if (app == null) {
        LaunchedEffect(Unit) { vm.goHome() }
        return
    }
    val packs by vm.iconPacks.collectAsStateWithLifecycle()
    var selectedPack by remember(packs) {
        mutableStateOf(settings.iconPack?.takeIf { p -> packs.any { it.packageName == p } } ?: packs.firstOrNull()?.packageName)
    }
    var query by remember { mutableStateOf("") }
    var label by remember(appKey) { mutableStateOf(settings.overrides[appKey]?.label ?: "") }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.setGalleryIcon(appKey, uri)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Personalizar icono") },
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
                .padding(horizontal = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconImage(app, vm, settings, epoch, size = 72.dp)
                Spacer(Modifier.width(16.dp))
                OutlinedTextField(
                    value = label,
                    onValueChange = {
                        label = it
                        vm.setLabel(appKey, it)
                    },
                    label = { Text("Nombre") },
                    placeholder = { Text(app.label) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Desde galería") }
                OutlinedButton(onClick = { vm.resetIcon(appKey) }, modifier = Modifier.weight(1f)) {
                    Text("Icono original")
                }
            }

            Text(
                "Elegir de un pack de iconos",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
            )
            if (packs.isEmpty()) {
                Text(
                    "No hay packs de iconos instalados. Instala uno desde Google Play para elegir iconos de él, " +
                        "o usa una imagen de tu galería.",
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(packs, key = { it.packageName }) { pack ->
                        FilterChip(
                            selected = selectedPack == pack.packageName,
                            onClick = { selectedPack = pack.packageName },
                            label = { Text(pack.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    placeholder = { Text("Buscar icono") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                )
                selectedPack?.let { pack -> PackIconGrid(vm, app, pack, query) }
            }
        }
    }
}

@Composable
private fun PackIconGrid(vm: LauncherViewModel, app: AppInfo, pack: String, query: String) {
    val names by produceState(emptyList<String>(), pack) { value = vm.packDrawableNames(pack) }
    val suggestions by produceState(emptyList<String>(), pack, app.key) { value = vm.packSuggestions(pack, app) }
    val filtered = remember(names, query) {
        val q = query.trim().lowercase().replace(" ", "_")
        if (q.isEmpty()) names else names.filter { it.contains(q) }
    }
    val cellPx = with(LocalDensity.current) { 52.dp.roundToPx() }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(72.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (query.isBlank() && suggestions.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { GridHeader("Sugeridos") }
            items(suggestions, key = { "s_$it" }) { name ->
                PackIconCell(vm, pack, name, cellPx) { vm.setPackIcon(app.key, pack, name) }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { GridHeader("Todos (${names.size})") }
        }
        items(filtered, key = { "a_$it" }) { name ->
            PackIconCell(vm, pack, name, cellPx) { vm.setPackIcon(app.key, pack, name) }
        }
    }
}

@Composable
private fun GridHeader(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(vertical = 8.dp))
}

@Composable
private fun PackIconCell(vm: LauncherViewModel, pack: String, name: String, sizePx: Int, onClick: () -> Unit) {
    val bmp: ImageBitmap? by produceState<ImageBitmap?>(null, pack, name) {
        value = vm.packDrawable(pack, name, sizePx)
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(6.dp),
    ) {
        Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
            bmp?.let { Image(it, contentDescription = name, modifier = Modifier.size(52.dp)) }
        }
        Text(
            name.replace('_', ' '),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
