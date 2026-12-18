package com.guodong.android.system.permission.client

sealed class SystemPermissionConnectionState {

    data object Uninitialized : SystemPermissionConnectionState()

    data object Connecting : SystemPermissionConnectionState()

    data object Ready : SystemPermissionConnectionState()

    data class Failed(
        val cause: Throwable,
    ) : SystemPermissionConnectionState()

    data object Closed : SystemPermissionConnectionState()
}
