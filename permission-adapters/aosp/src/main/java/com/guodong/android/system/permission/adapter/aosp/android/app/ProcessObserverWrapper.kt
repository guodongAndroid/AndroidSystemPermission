package com.guodong.android.system.permission.adapter.aosp.android.app

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.BinderThread
import androidx.annotation.RequiresApi
import androidx.core.content.getSystemService
import com.guodong.android.system.permission.api.IProcessObserver
import rikka.hidden.compat.adapter.ProcessObserverAdapter

/**
 * Created by guodongAndroid on 2025/12/12
 */
@BinderThread
class ProcessObserverWrapper(
    private val context: Context,
    private val observer: IProcessObserver
) : ProcessObserverAdapter() {

    private val handler = Handler(Looper.getMainLooper())

    override fun onForegroundActivitiesChanged(pid: Int, uid: Int, foregroundActivities: Boolean) {
        val (processName, packageName) = getNamesByPid(pid)
        handler.post {
            observer.onForegroundActivitiesChanged(
                pid,
                uid,
                foregroundActivities,
                processName,
                packageName
            )
        }
    }

    override fun onProcessDied(pid: Int, uid: Int) {
        handler.post { observer.onProcessDied(pid, uid) }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    override fun onForegroundServicesChanged(pid: Int, uid: Int, serviceTypes: Int) {
        val (processName, packageName) = getNamesByPid(pid)
        handler.post {
            observer.onForegroundServicesChanged(
                pid,
                uid,
                serviceTypes,
                processName,
                packageName
            )
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    override fun onProcessStarted(
        pid: Int,
        processUid: Int,
        packageUid: Int,
        packageName: String?,
        processName: String?,
    ) {
        handler.post {
            observer.onProcessStarted(
                pid,
                processUid,
                packageUid,
                processName.orEmpty(),
                packageName.orEmpty(),
            )
        }
    }

    private fun getNamesByPid(pid: Int): Pair<String, String> {
        val processes =
            context.getSystemService<ActivityManager>()?.runningAppProcesses?.filterNotNull()
                ?.filter { it.pid == pid }

        val processName = processes?.map { it.processName.orEmpty() }?.firstOrNull().orEmpty()
        val packageName = processes?.map { it.pkgList.firstOrNull() }?.firstOrNull().orEmpty()

        return processName to packageName
    }
}