package com.kronos.iconlauncher

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kronos.iconlauncher.data.AppInfo
import com.kronos.iconlauncher.data.AppRepository
import com.kronos.iconlauncher.data.IconOverride
import com.kronos.iconlauncher.data.LauncherSettings
import com.kronos.iconlauncher.data.SettingsRepository
import com.kronos.iconlauncher.icons.IconPackInfo
import com.kronos.iconlauncher.icons.IconPackManager
import com.kronos.iconlauncher.icons.IconRenderer
import com.kronos.iconlauncher.icons.IconShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

sealed interface Screen {
    data object Home : Screen
    data object Settings : Screen
    data class IconPicker(val appKey: String) : Screen
}

class LauncherViewModel(app: Application) : AndroidViewModel(app) {

    private val context get() = getApplication<Application>()
    private val settingsRepo = SettingsRepository(app)
    private val appRepo = AppRepository(app, viewModelScope)
    val packManager = IconPackManager(app)

    val settings: StateFlow<LauncherSettings> = settingsRepo.state
    val apps: StateFlow<List<AppInfo>> = appRepo.apps
    val epoch: StateFlow<Int> = appRepo.epoch

    private val _iconPacks = MutableStateFlow<List<IconPackInfo>>(emptyList())
    val iconPacks: StateFlow<List<IconPackInfo>> = _iconPacks.asStateFlow()

    var screen by mutableStateOf<Screen>(Screen.Home)
    var drawerOpen by mutableStateOf(false)

    private val density get() = context.resources.displayMetrics.density
    private val densityDpi get() = context.resources.displayMetrics.densityDpi

    private val iconCache = object : LruCache<String, ImageBitmap>(
        (Runtime.getRuntime().maxMemory() / 8).toInt(),
    ) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.asAndroidBitmap().byteCount
    }

    init {
        refreshIconPacks()
    }

    // ---------- Navegación ----------

    fun goHome() {
        drawerOpen = false
        screen = Screen.Home
    }

    fun back() {
        when {
            screen is Screen.IconPicker -> screen = Screen.Home
            screen != Screen.Home -> screen = Screen.Home
            drawerOpen -> drawerOpen = false
        }
    }

    fun openSettings() {
        refreshIconPacks()
        screen = Screen.Settings
    }

    fun openIconPicker(app: AppInfo) {
        refreshIconPacks()
        screen = Screen.IconPicker(app.key)
    }

    // ---------- Iconos ----------

    fun iconSizePx(s: LauncherSettings): Int = max(24, (s.iconSizeDp * density).roundToInt())

    fun iconKey(app: AppInfo, s: LauncherSettings, epoch: Int): String =
        listOf(
            app.key, s.iconPack, s.shape, s.iconSizeDp, s.applyShapeToPackIcons,
            s.legacyBackground, s.overrides[app.key]?.iconSignature, epoch,
        ).joinToString("|")

    fun cachedIcon(key: String): ImageBitmap? = iconCache.get(key)

    suspend fun loadIcon(app: AppInfo, s: LauncherSettings, key: String): ImageBitmap? =
        withContext(Dispatchers.Default) {
            iconCache.get(key) ?: runCatching { renderIcon(app, s) }.getOrNull()
                ?.asImageBitmap()
                ?.also { iconCache.put(key, it) }
        }

    private fun renderIcon(app: AppInfo, s: LauncherSettings): Bitmap {
        val size = iconSizePx(s)
        val override = s.overrides[app.key]

        // 1) Imagen elegida de la galería: siempre se recorta con la forma elegida.
        override?.imagePath?.let { path ->
            BitmapFactory.decodeFile(path)?.let { bmp ->
                val d = BitmapDrawable(context.resources, bmp)
                return IconRenderer.render(d, size, s.shape, applyShape = true, legacyBackground = false)
            }
        }
        // 2) Icono concreto de un pack elegido a mano.
        if (override?.packPackage != null && override.drawable != null) {
            packManager.pack(override.packPackage)?.getDrawable(override.drawable)?.let { d ->
                return IconRenderer.render(d, size, s.shape, s.applyShapeToPackIcons, legacyBackground = false)
            }
        }
        // 3) Pack de iconos global.
        val original: Drawable = app.activityInfo.getIcon(densityDpi)
        s.iconPack?.let { packManager.pack(it) }?.let { pack ->
            pack.iconFor(app.component)?.let { d ->
                return IconRenderer.render(d, size, s.shape, s.applyShapeToPackIcons, legacyBackground = false)
            }
            pack.themeFallback(original, size, app.key.hashCode())?.let { d ->
                return IconRenderer.render(d, size, s.shape, s.applyShapeToPackIcons, legacyBackground = false)
            }
        }
        // 4) Icono del sistema con la forma elegida.
        return IconRenderer.render(original, size, s.shape, applyShape = true, legacyBackground = s.legacyBackground)
    }

    suspend fun packDrawable(packPackage: String, name: String, sizePx: Int): ImageBitmap? =
        withContext(Dispatchers.Default) {
            val key = "pack|$packPackage|$name|$sizePx"
            iconCache.get(key) ?: packManager.pack(packPackage)?.getDrawable(name)
                ?.let { IconRenderer.drawableToBitmap(it, sizePx).asImageBitmap() }
                ?.also { iconCache.put(key, it) }
        }

    suspend fun packDrawableNames(packPackage: String): List<String> =
        withContext(Dispatchers.IO) { packManager.pack(packPackage)?.drawableNames().orEmpty() }

    suspend fun packSuggestions(packPackage: String, app: AppInfo): List<String> =
        withContext(Dispatchers.IO) {
            packManager.pack(packPackage)?.suggestionsFor(app.component, app.label).orEmpty()
        }

    fun refreshIconPacks() {
        viewModelScope.launch(Dispatchers.IO) {
            _iconPacks.value = packManager.installedPacks()
        }
    }

    // ---------- Ajustes ----------

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) = settingsRepo.update(transform)

    fun setIconPack(pkg: String?) = updateSettings { it.copy(iconPack = pkg) }
    fun setShape(shape: IconShape) = updateSettings { it.copy(shape = shape) }

    fun labelFor(app: AppInfo, s: LauncherSettings): String = s.overrides[app.key]?.label ?: app.label

    fun toggleHome(app: AppInfo) = updateSettings { s ->
        s.copy(homeApps = if (app.key in s.homeApps) s.homeApps - app.key else s.homeApps + app.key)
    }

    fun toggleDock(app: AppInfo) = updateSettings { s ->
        when {
            app.key in s.dockApps -> s.copy(dockApps = s.dockApps - app.key)
            s.dockApps.size >= MAX_DOCK -> s
            else -> s.copy(dockApps = s.dockApps + app.key)
        }
    }

    fun hide(app: AppInfo) = updateSettings { s ->
        s.copy(
            hiddenApps = s.hiddenApps + app.key,
            homeApps = s.homeApps - app.key,
            dockApps = s.dockApps - app.key,
        )
    }

    fun unhideAll() = updateSettings { it.copy(hiddenApps = emptySet()) }

    private fun editOverride(appKey: String, transform: (IconOverride) -> IconOverride) =
        updateSettings { s ->
            val current = s.overrides[appKey] ?: IconOverride()
            val next = transform(current)
            if (current.imagePath != null && current.imagePath != next.imagePath) File(current.imagePath).delete()
            s.copy(overrides = if (next.isEmpty) s.overrides - appKey else s.overrides + (appKey to next))
        }

    fun setPackIcon(appKey: String, packPackage: String, drawable: String) = editOverride(appKey) {
        it.copy(packPackage = packPackage, drawable = drawable, imagePath = null)
    }

    fun resetIcon(appKey: String) = editOverride(appKey) {
        it.copy(packPackage = null, drawable = null, imagePath = null)
    }

    fun setLabel(appKey: String, label: String?) = editOverride(appKey) {
        it.copy(label = label?.trim()?.takeIf { l -> l.isNotEmpty() })
    }

    fun resetAllCustomIcons() {
        settings.value.overrides.values.mapNotNull { it.imagePath }.forEach { File(it).delete() }
        updateSettings { s ->
            s.copy(overrides = s.overrides
                .mapValues { (_, o) -> o.copy(packPackage = null, drawable = null, imagePath = null) }
                .filterValues { !it.isEmpty })
        }
    }

    /** Copia la imagen elegida a almacenamiento interno (256x256) y la usa como icono. */
    fun setGalleryIcon(appKey: String, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val bmp = decodeSquare(uri, 256) ?: return@launch
            val dir = File(context.filesDir, "custom_icons").apply { mkdirs() }
            val file = File(dir, "${appKey.hashCode()}_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            withContext(Dispatchers.Main) {
                editOverride(appKey) { it.copy(imagePath = file.absolutePath, packPackage = null, drawable = null) }
            }
        }
    }

    private fun decodeSquare(uri: Uri, target: Int): Bitmap? = runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= target && bounds.outHeight / (sample * 2) >= target) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        val side = minOf(raw.width, raw.height)
        val cropped = Bitmap.createBitmap(raw, (raw.width - side) / 2, (raw.height - side) / 2, side, side)
        Bitmap.createScaledBitmap(cropped, target, target, true)
    }.getOrNull()

    override fun onCleared() {
        appRepo.close()
        super.onCleared()
    }

    companion object {
        const val MAX_DOCK = 5
    }
}
