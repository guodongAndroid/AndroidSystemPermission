package com.guodong.android.system.permission.client

/**
 * Selects the installed vendor application that hosts the permission service.
 */
enum class SystemPermissionServer(
    internal val applicationId: String,
) {
    AOSP("com.guodong.android.system.permission.app.aosp"),
    HIKVISION("com.guodong.android.system.permission.app.hikvision"),
    DWIN("com.guodong.android.system.permission.app.dwin"),
    SIGNWAY("com.guodong.android.system.permission.app.signway"),
}

internal const val SYSTEM_PERMISSION_SERVICE_CLASS =
    "com.guodong.android.system.permission.app.SystemPermissionService"
