package com.kronos.iconlauncher.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.Collator

data class AppInfo(
    /** Clave estable: componente aplanado (paquete/clase). */
    val key: String,
    val label: String,
    val packageName: String,
    val component: ComponentName,
    val user: UserHandle,
    val activityInfo: LauncherActivityInfo,
)

/** Lista de apps instaladas que se pueden abrir, actualizada cuando se instalan, quitan o actualizan apps. */
class AppRepository(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()

    /** Se incrementa en cada cambio de paquetes para invalidar la caché de iconos. */
    private val _epoch = MutableStateFlow(0)
    val epoch: StateFlow<Int> = _epoch.asStateFlow()

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String?, user: UserHandle?) = reload()
        override fun onPackageAdded(packageName: String?, user: UserHandle?) = reload()
        override fun onPackageChanged(packageName: String?, user: UserHandle?) = reload()
        override fun onPackagesAvailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = reload()
        override fun onPackagesUnavailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = reload()
    }

    init {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        reload()
    }

    fun reload() {
        scope.launch(Dispatchers.IO) {
            val collator = Collator.getInstance()
            val list = launcherApps.getActivityList(null, Process.myUserHandle())
                .filter { it.componentName.packageName != context.packageName }
                .map { info ->
                    AppInfo(
                        key = info.componentName.flattenToString(),
                        label = info.label?.toString() ?: info.componentName.packageName,
                        packageName = info.componentName.packageName,
                        component = info.componentName,
                        user = info.user,
                        activityInfo = info,
                    )
                }
                .sortedWith { a, b -> collator.compare(a.label, b.label) }
            _apps.value = list
            _epoch.value = _epoch.value + 1
        }
    }

    fun close() {
        launcherApps.unregisterCallback(callback)
    }
}
