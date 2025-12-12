package com.guodong.android.system.permission.api

import android.os.Build
import androidx.annotation.Keep
import androidx.annotation.MainThread
import androidx.annotation.RequiresApi

/**
 * Created by guodongAndroid on 2025/12/12
 */
@Keep
@MainThread
interface IProcessObserver {

    fun onForegroundActivitiesChanged(
        pid: Int,
        uid: Int,
        foregroundActivities: Boolean,
        processName: String,
        packageName: String,
    )

    fun onProcessDied(pid: Int, uid: Int)

    @RequiresApi(Build.VERSION_CODES.Q)
    fun onForegroundServicesChanged(
        pid: Int,
        uid: Int,
        serviceTypes: Int,
        processName: String,
        packageName: String,
    )

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    fun onProcessStarted(
        pid: Int,
        processUid: Int,
        packageUid: Int,
        processName: String,
        packageName: String,
    )
}