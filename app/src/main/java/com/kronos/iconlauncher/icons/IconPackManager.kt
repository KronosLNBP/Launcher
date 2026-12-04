package com.kronos.iconlauncher.icons

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.util.concurrent.ConcurrentHashMap

data class IconPackInfo(val packageName: String, val label: String)

/**
 * Lee packs de iconos de terceros con el formato estándar de ADW/Nova
 * (res/xml/appfilter.xml o assets/appfilter.xml).
 */
class IconPackManager(private val context: Context) {

    private val pm: PackageManager = context.packageManager
    private val loaded = ConcurrentHashMap<String, IconPack>()

    fun installedPacks(): List<IconPackInfo> {
        val found = LinkedHashMap<String, IconPackInfo>()
        val intents = THEME_ACTIONS.map { Intent(it) } +
            Intent(Intent.ACTION_MAIN).addCategory("com.anddoes.launcher.THEME")
        for (intent in intents) {
            @Suppress("DEPRECATION")
            val results = pm.queryIntentActivities(intent, PackageManager.GET_META_DATA)
            for (ri in results) {
                val pkg = ri.activityInfo.packageName
                if (pkg !in found) {
                    val label = runCatching {
                        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                    }.getOrDefault(pkg)
                    found[pkg] = IconPackInfo(pkg, label)
                }
            }
        }
        return found.values.sortedBy { it.label.lowercase() }
    }

    fun pack(packageName: String): IconPack? =
        loaded[packageName] ?: synchronized(this) {
            loaded[packageName] ?: runCatching { IconPack.load(context, packageName) }
                .getOrNull()
                ?.also { loaded[packageName] = it }
        }

    fun clearCache() = loaded.clear()

    companion object {
        val THEME_ACTIONS = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.teslacoilsw.launcher.THEME",
            "com.gau.go.launcherex.theme",
            "com.anddoes.launcher.THEME",
        )
    }
}

class IconPack private constructor(
    val packageName: String,
    private val res: Resources,
    /** componente aplanado -> nombre del drawable */
    private val componentMap: Map<String, String>,
    /** paquete -> primer drawable encontrado (respaldo si cambió la actividad) */
    private val packageMap: Map<String, String>,
    private val iconBacks: List<String>,
    private val iconMask: String?,
    private val iconUpon: String?,
    private val scale: Float,
    private val allDrawables: List<String>,
) {
    fun drawableNameFor(component: ComponentName): String? =
        componentMap[component.flattenToString()] ?: packageMap[component.packageName]

    @SuppressLint("DiscouragedApi")
    fun getDrawable(name: String): Drawable? {
        var id = res.getIdentifier(name, "drawable", packageName)
        if (id == 0) id = res.getIdentifier(name, "mipmap", packageName)
        if (id == 0) return null
        return runCatching { res.getDrawable(id, null) }.getOrNull()
    }

    fun iconFor(component: ComponentName): Drawable? = drawableNameFor(component)?.let { getDrawable(it) }

    /** Todos los iconos del pack (para elegir uno a mano). */
    fun drawableNames(): List<String> = allDrawables

    /** Nombres que probablemente correspondan a una app (para mostrarlos primero). */
    fun suggestionsFor(component: ComponentName, label: String): List<String> {
        val exact = listOfNotNull(drawableNameFor(component))
        val words = (label.lowercase().split(" ", "-", "_") + component.packageName.split(".").last())
            .filter { it.length >= 3 }
        val fuzzy = allDrawables.filter { name -> words.any { name.contains(it) } }
        return (exact + fuzzy).distinct().take(24)
    }

    val hasFallbackTheme: Boolean get() = iconBacks.isNotEmpty() || iconMask != null || iconUpon != null

    /**
     * Para apps sin icono en el pack: usa iconback / iconmask / iconupon del pack
     * para "vestir" el icono original y que combine con el resto.
     */
    fun themeFallback(original: Drawable, size: Int, seed: Int): Drawable? {
        if (!hasFallbackTheme) return null
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        if (iconBacks.isNotEmpty()) {
            val back = getDrawable(iconBacks[Math.floorMod(seed, iconBacks.size)])
            back?.mutate()?.apply { setBounds(0, 0, size, size); draw(canvas) }
        }
        val inner = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val innerCanvas = Canvas(inner)
        val pad = ((size - size * scale) / 2f).toInt()
        original.mutate().apply { setBounds(pad, pad, size - pad, size - pad); draw(innerCanvas) }
        iconMask?.let { getDrawable(it) }?.let { mask ->
            val maskBmp = IconRenderer.drawableToBitmap(mask, size)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
            innerCanvas.drawBitmap(maskBmp, 0f, 0f, p)
        }
        canvas.drawBitmap(inner, 0f, 0f, null)
        iconUpon?.let { getDrawable(it) }?.mutate()?.apply { setBounds(0, 0, size, size); draw(canvas) }
        return BitmapDrawable(res, out)
    }

    companion object {
        @SuppressLint("DiscouragedApi")
        fun load(context: Context, packageName: String): IconPack {
            val res = context.packageManager.getResourcesForApplication(packageName)
            val componentMap = HashMap<String, String>()
            val packageMap = HashMap<String, String>()
            val backs = ArrayList<String>()
            var mask: String? = null
            var upon: String? = null
            var scale = 1f

            openXml(context, res, packageName, "appfilter")?.withParser { parser ->
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG) {
                        when (parser.name) {
                            "item" -> {
                                val comp = parser.attr("component")
                                val drawable = parser.attr("drawable")
                                if (comp != null && !drawable.isNullOrBlank()) {
                                    parseComponent(comp)?.let { cn ->
                                        componentMap.putIfAbsent(cn.flattenToString(), drawable)
                                        packageMap.putIfAbsent(cn.packageName, drawable)
                                    }
                                }
                            }
                            "iconback" -> for (i in 0 until parser.attributeCount) {
                                if (parser.getAttributeName(i).startsWith("img")) backs += parser.getAttributeValue(i)
                            }
                            "iconmask" -> mask = parser.attr("img1") ?: mask
                            "iconupon" -> upon = parser.attr("img1") ?: upon
                            "scale" -> scale = parser.attr("factor")?.toFloatOrNull() ?: scale
                        }
                    }
                    event = parser.next()
                }
            }

            // Lista de iconos: res/xml/drawable.xml si existe; si no, los del appfilter.
            val names = LinkedHashSet<String>()
            openXml(context, res, packageName, "drawable")?.withParser { parser ->
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && parser.name == "item") {
                        parser.attr("drawable")?.takeIf { it.isNotBlank() }?.let { names += it }
                    }
                    event = parser.next()
                }
            }
            if (names.isEmpty()) names += componentMap.values.sorted()

            return IconPack(
                packageName = packageName,
                res = res,
                componentMap = componentMap,
                packageMap = packageMap,
                iconBacks = backs,
                iconMask = mask,
                iconUpon = upon,
                scale = scale.coerceIn(0.3f, 1f),
                allDrawables = names.toList(),
            )
        }

        private fun XmlPullParser.attr(name: String): String? = getAttributeValue(null, name)

        /** "ComponentInfo{paquete/clase}" -> ComponentName */
        private fun parseComponent(raw: String): ComponentName? {
            val inner = raw.substringAfter("{", "").substringBefore("}", "")
            if (!inner.contains("/")) return null
            return ComponentName.unflattenFromString(inner)
        }

        /** Abre un XML del pack desde res/xml o, si no existe, desde assets. */
        @SuppressLint("DiscouragedApi")
        private fun openXml(context: Context, res: Resources, pkg: String, name: String): ClosableParser? {
            val id = res.getIdentifier(name, "xml", pkg)
            if (id != 0) {
                val p = res.getXml(id)
                return ClosableParser(p) { p.close() }
            }
            return runCatching {
                val stream = res.assets.open("$name.xml")
                val p = XmlPullParserFactory.newInstance().newPullParser()
                p.setInput(stream, "utf-8")
                ClosableParser(p) { stream.close() }
            }.getOrNull()
        }
    }
}

class ClosableParser(val parser: XmlPullParser, private val onClose: () -> Unit) : AutoCloseable {
    override fun close() = onClose()
}

private inline fun <R> ClosableParser.withParser(block: (XmlPullParser) -> R): R? =
    try {
        block(parser)
    } catch (e: Exception) {
        null
    } finally {
        close()
    }
