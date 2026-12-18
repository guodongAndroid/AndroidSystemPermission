package com.guodong.android.system.permission.client.app

import android.content.Context
import android.content.pm.ApplicationInfo
import com.guodong.android.system.permission.client.app.model.ApplicationModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

suspend fun Context.loadApplicationModels(): List<ApplicationModel> =
    withContext(Dispatchers.IO) {
        val pm = packageManager
        pm.getInstalledPackages(0).mapNotNull { pkg ->
            runCatching {
                val applicationInfo = pkg.applicationInfo ?: return@runCatching null
                ApplicationModel(
                    packageName = pkg.packageName,
                    icon = applicationInfo.loadIcon(pm),
                    name = applicationInfo.loadLabel(pm).toString(),
                    version = pkg.versionName ?: "Unknown",
                    isSystem = applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0
                )
            }.getOrNull()
        }.sortedWith(compareBy<ApplicationModel> { it.isSystem }.thenBy { it.name })
    }

fun Context.loadApplicationModel(packageName: String): ApplicationModel? {
    val pm = packageManager
    return runCatching {
        val pkg = pm.getPackageInfo(packageName, 0)
        val applicationInfo = pkg.applicationInfo ?: return null
        ApplicationModel(
            packageName = pkg.packageName,
            icon = applicationInfo.loadIcon(pm),
            name = applicationInfo.loadLabel(pm).toString(),
            version = pkg.versionName ?: "Unknown",
            isSystem = applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0
        )
    }.getOrNull()
}
