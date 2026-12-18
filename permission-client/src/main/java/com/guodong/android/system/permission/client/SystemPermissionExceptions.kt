package com.guodong.android.system.permission.client

class SystemPermissionNotReadyException(
    message: String,
) : IllegalStateException(message)

class SystemPermissionConnectionException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

class SystemPermissionRemoteException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)
