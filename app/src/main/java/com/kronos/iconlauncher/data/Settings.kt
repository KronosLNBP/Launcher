package com.kronos.iconlauncher.data

import android.content.Context
import com.kronos.iconlauncher.icons.IconShape
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Personalización de una app concreta: icono de un pack, imagen de galería y/o nombre propio. */
data class IconOverride(
    val packPackage: String? = null,
    val drawable: String? = null,
    val imagePath: String? = null,
    val label: String? = null,
) {
    val hasCustomIcon: Boolean get() = imagePath != null || (packPackage != null && drawable != null)
    val iconSignature: String get() = "$packPackage/$drawable/$imagePath"
    val isEmpty: Boolean get() = !hasCustomIcon && label == null
}

data class LauncherSettings(
    val iconPack: String? = null,
    val shape: IconShape = IconShape.SQUIRCLE,
    val iconSizeDp: Int = 56,
    val columns: Int = 4,
    val showLabels: Boolean = true,
    val applyShapeToPackIcons: Boolean = false,
    val legacyBackground: Boolean = true,
    val homeApps: List<String> = emptyList(),
    val dockApps: List<String> = emptyList(),
    val hiddenApps: Set<String> = emptySet(),
    val overrides: Map<String, IconOverride> = emptyMap(),
)

class SettingsRepository(context: Context) {
    private val prefs = context.getSharedPreferences("launcher_settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<LauncherSettings> = _state.asStateFlow()

    @Synchronized
    fun update(transform: (LauncherSettings) -> LauncherSettings) {
        val next = transform(_state.value)
        write(next)
        _state.value = next
    }

    private fun read(): LauncherSettings {
        val defaults = LauncherSettings()
        return LauncherSettings(
            iconPack = prefs.getString(KEY_PACK, null),
            shape = runCatching { IconShape.valueOf(prefs.getString(KEY_SHAPE, null)!!) }
                .getOrDefault(defaults.shape),
            iconSizeDp = prefs.getInt(KEY_SIZE, defaults.iconSizeDp),
            columns = prefs.getInt(KEY_COLUMNS, defaults.columns),
            showLabels = prefs.getBoolean(KEY_LABELS, defaults.showLabels),
            applyShapeToPackIcons = prefs.getBoolean(KEY_SHAPE_PACK, defaults.applyShapeToPackIcons),
            legacyBackground = prefs.getBoolean(KEY_LEGACY_BG, defaults.legacyBackground),
            homeApps = readList(KEY_HOME),
            dockApps = readList(KEY_DOCK),
            hiddenApps = readList(KEY_HIDDEN).toSet(),
            overrides = readOverrides(),
        )
    }

    private fun write(s: LauncherSettings) {
        prefs.edit()
            .putString(KEY_PACK, s.iconPack)
            .putString(KEY_SHAPE, s.shape.name)
            .putInt(KEY_SIZE, s.iconSizeDp)
            .putInt(KEY_COLUMNS, s.columns)
            .putBoolean(KEY_LABELS, s.showLabels)
            .putBoolean(KEY_SHAPE_PACK, s.applyShapeToPackIcons)
            .putBoolean(KEY_LEGACY_BG, s.legacyBackground)
            .putString(KEY_HOME, JSONArray(s.homeApps).toString())
            .putString(KEY_DOCK, JSONArray(s.dockApps).toString())
            .putString(KEY_HIDDEN, JSONArray(s.hiddenApps.toList()).toString())
            .putString(KEY_OVERRIDES, writeOverrides(s.overrides))
            .apply()
    }

    private fun readList(key: String): List<String> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.getString(it) }
        }.getOrDefault(emptyList())
    }

    private fun readOverrides(): Map<String, IconOverride> {
        val raw = prefs.getString(KEY_OVERRIDES, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            obj.keys().asSequence().associateWith { k ->
                val o = obj.getJSONObject(k)
                IconOverride(
                    packPackage = o.optStringOrNull("pack"),
                    drawable = o.optStringOrNull("drawable"),
                    imagePath = o.optStringOrNull("image"),
                    label = o.optStringOrNull("label"),
                )
            }
        }.getOrDefault(emptyMap())
    }

    private fun writeOverrides(map: Map<String, IconOverride>): String {
        val obj = JSONObject()
        map.forEach { (k, v) ->
            obj.put(k, JSONObject().apply {
                v.packPackage?.let { put("pack", it) }
                v.drawable?.let { put("drawable", it) }
                v.imagePath?.let { put("image", it) }
                v.label?.let { put("label", it) }
            })
        }
        return obj.toString()
    }

    private fun JSONObject.optStringOrNull(name: String): String? =
        if (has(name) && !isNull(name)) getString(name) else null

    private companion object {
        const val KEY_PACK = "icon_pack"
        const val KEY_SHAPE = "shape"
        const val KEY_SIZE = "icon_size"
        const val KEY_COLUMNS = "columns"
        const val KEY_LABELS = "labels"
        const val KEY_SHAPE_PACK = "shape_pack_icons"
        const val KEY_LEGACY_BG = "legacy_background"
        const val KEY_HOME = "home_apps"
        const val KEY_DOCK = "dock_apps"
        const val KEY_HIDDEN = "hidden_apps"
        const val KEY_OVERRIDES = "overrides"
    }
}
