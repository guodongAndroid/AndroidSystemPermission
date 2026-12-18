package com.guodong.android.system.permission.client.app

import android.app.Application
import android.content.Context
import com.guodong.android.system.permission.client.SystemPermissionClient
import com.guodong.android.system.permission.client.SystemPermissionServer

class TestClientApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        SystemPermissionClient.initialize(this, selectedServer(this))
    }

    companion object {
        private const val PREFERENCES_NAME = "test_client"
        private const val KEY_SERVER = "server"

        fun selectedServer(context: Context): SystemPermissionServer {
            val value = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
                .getString(KEY_SERVER, SystemPermissionServer.AOSP.name)
            return runCatching {
                SystemPermissionServer.valueOf(value ?: SystemPermissionServer.AOSP.name)
            }.getOrDefault(SystemPermissionServer.AOSP)
        }

        fun saveSelectedServer(context: Context, server: SystemPermissionServer) {
            context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SERVER, server.name)
                .apply()
        }
    }
}
