package com.guodong.android.system.permission.app

import android.app.Service
import android.content.Intent
import android.os.IBinder
import com.guodong.android.system.permission.api.SystemPermissionCompat

class SystemPermissionService : Service() {

    private lateinit var binder: SystemPermissionBinder

    override fun onCreate() {
        super.onCreate()
        binder = SystemPermissionBinder(applicationContext) { SystemPermissionCompat }
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onDestroy() {
        binder.release()
        super.onDestroy()
    }
}
