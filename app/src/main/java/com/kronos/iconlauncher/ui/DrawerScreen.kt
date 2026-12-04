package com.kronos.iconlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.kronos.iconlauncher.LauncherViewModel
import com.kronos.iconlauncher.data.AppInfo
import com.kronos.iconlauncher.data.LauncherSettings
import java.text.Normalizer

private fun String.normalized(): String =
    Normalizer.normalize(lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")

@Composable
fun DrawerScreen(vm: LauncherViewModel, settings: LauncherSettings, apps: List<AppInfo>, epoch: Int) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val visible = remember(apps, settings.hiddenApps, settings.overrides, query) {
        val q = query.normalized()
        apps.filter { it.key !in settings.hiddenApps }
            .filter { q.isEmpty() || vm.labelFor(it, settings).normalized().contains(q) }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.82f)),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                IconButton(onClick = { vm.drawerOpen = false }) {
                    Icon(Icons.Default.KeyboardArrowDown, "Cerrar", tint = Color.White)
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar apps") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) { Icon(Icons.Default.Clear, "Borrar") }
                        }
                    },
                    singleLine = true,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        visible.firstOrNull()?.let {
                            AppActions.launch(context, it)
                            vm.goHome()
                        }
                    }),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { vm.openSettings() }) {
                    Icon(Icons.Default.Settings, "Ajustes de iconos", tint = Color.White)
                }
            }
            if (visible.isEmpty()) {
                Text(
                    "No hay apps que coincidan",
                    style = LabelStyle,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(32.dp),
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(settings.columns),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            ) {
                items(visible, key = { it.key }) { app ->
                    Box(contentAlignment = Alignment.Center) {
                        AppItem(app, vm, settings, epoch, onLaunched = { vm.goHome() })
                    }
                }
            }
        }
    }
}
