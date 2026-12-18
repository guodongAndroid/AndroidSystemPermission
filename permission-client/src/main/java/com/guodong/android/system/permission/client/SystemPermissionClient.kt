package com.guodong.android.system.permission.client

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.hardware.usb.UsbDevice
import android.os.Bundle
import android.os.IBinder
import android.os.ParcelFileDescriptor
import androidx.annotation.IntRange
import androidx.annotation.Keep
import androidx.annotation.RequiresApi
import com.guodong.android.system.permission.remote.IApplicationUserDataCleanObserver
import com.guodong.android.system.permission.remote.IOTAPackageInstallObserver
import com.guodong.android.system.permission.remote.IPackageDeleteObserver
import com.guodong.android.system.permission.remote.IPackageInstallObserver
import com.guodong.android.system.permission.remote.IProcessObserver
import com.guodong.android.system.permission.remote.ISystemPermission as AidlISystemPermission
import com.guodong.android.system.permission.remote.RemoteNetworkAddress
import java.util.Collections
import java.util.IdentityHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Keep
object SystemPermissionClient : AidlISystemPermission {

    private val lock = Any()
    private val processObservers =
        Collections.synchronizedMap(IdentityHashMap<IProcessObserver, IProcessObserver>())

    private var applicationContext: Context? = null
    private var targetServer: SystemPermissionServer? = null
    private var initialized = false
    private var generation = 0L
    private var remote: AidlISystemPermission? = null
    private var boundBinder: IBinder? = null
    private var deathRecipient: IBinder.DeathRecipient? = null
    private var serviceConnection: ServiceConnection? = null
    private var connectDeferred: CompletableDeferred<AidlISystemPermission>? = null

    private val _state =
        MutableStateFlow<SystemPermissionConnectionState>(
            SystemPermissionConnectionState.Uninitialized
        )

    val state: StateFlow<SystemPermissionConnectionState> = _state.asStateFlow()

    val isReady: Boolean
        get() = synchronized(lock) {
            remote != null && _state.value == SystemPermissionConnectionState.Ready
        }

    override fun asBinder(): IBinder {
        return synchronized(lock) {
            remote?.asBinder()
                ?: throw SystemPermissionNotReadyException(
                    "SystemPermissionClient is not ready"
                )
        }
    }

    /**
     * Starts binding immediately. Repeated calls with the same server are ignored.
     */
    fun initialize(context: Context, server: SystemPermissionServer) {
        val appContext = context.applicationContext

        val connection: Connection
        synchronized(lock) {
            if (initialized) {
                check(targetServer == server) {
                    "SystemPermissionClient is already initialized for $targetServer"
                }
                return
            }

            initialized = true
            generation += 1
            applicationContext = appContext
            targetServer = server
            connectDeferred = CompletableDeferred()
            _state.value = SystemPermissionConnectionState.Connecting
            connection = Connection(
                generation = generation,
                server = server,
                deferred = requireNotNull(connectDeferred),
            )
            serviceConnection = connection
        }

        val intent = Intent().apply {
            component = ComponentName(server.applicationId, SYSTEM_PERMISSION_SERVICE_CLASS)
        }

        val bound = try {
            appContext.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        } catch (error: RuntimeException) {
            failConnection(connection.generation, error)
            return
        }

        if (!bound) {
            failConnection(
                connection.generation,
                SystemPermissionConnectionException(
                    "Unable to bind ${server.applicationId}/$SYSTEM_PERMISSION_SERVICE_CLASS"
                )
            )
        }
    }

    /**
     * Waits for the singleton connection to become ready. Cancellation only cancels the caller.
     */
    suspend fun awaitReady() {
        val deferred = synchronized(lock) {
            if (remote != null) {
                return
            }

            when (val currentState = _state.value) {
                is SystemPermissionConnectionState.Failed -> {
                    throw SystemPermissionNotReadyException(
                        "SystemPermissionClient connection failed: ${currentState.cause.message}"
                    )
                }

                SystemPermissionConnectionState.Uninitialized,
                SystemPermissionConnectionState.Closed -> {
                    throw SystemPermissionNotReadyException(
                        "SystemPermissionClient.initialize() has not been called"
                    )
                }

                else -> Unit
            }

            connectDeferred
                ?: throw SystemPermissionNotReadyException("SystemPermissionClient is not ready")
        }

        deferred.await()
    }

    /**
     * Releases the current connection and allows a later initialize() call for another server.
     */
    fun close() {
        val remoteToRelease: AidlISystemPermission?
        val observers: List<IProcessObserver>
        val binderToUnlink: IBinder?
        val recipientToUnlink: IBinder.DeathRecipient?
        val connectionToUnbind: ServiceConnection?
        val contextToUnbind: Context?
        val deferredToCancel: CompletableDeferred<AidlISystemPermission>?

        synchronized(lock) {
            if (!initialized) {
                return
            }

            generation += 1
            initialized = false
            remoteToRelease = remote
            observers = synchronized(processObservers) {
                processObservers.values.toList()
            }
            processObservers.clear()
            binderToUnlink = boundBinder
            recipientToUnlink = deathRecipient
            connectionToUnbind = serviceConnection
            contextToUnbind = applicationContext
            deferredToCancel = connectDeferred
            remote = null
            boundBinder = null
            deathRecipient = null
            serviceConnection = null
            applicationContext = null
            targetServer = null
            connectDeferred = null
            _state.value = SystemPermissionConnectionState.Closed
        }

        observers.forEach { observer ->
            runCatching { remoteToRelease?.unregisterProcessObserver(observer) }
        }
        if (binderToUnlink != null && recipientToUnlink != null) {
            runCatching { binderToUnlink.unlinkToDeath(recipientToUnlink, 0) }
        }
        if (connectionToUnbind != null && contextToUnbind != null) {
            runCatching { contextToUnbind.unbindService(connectionToUnbind) }
        }
        deferredToCancel?.completeExceptionally(
            SystemPermissionConnectionException("SystemPermissionClient was closed")
        )
    }

    override fun getVendor(): String = callRemote { it.getVendor() }

    override fun getVersion(): String = callRemote { it.getVersion() }

    override fun enableEthernet(enable: Boolean) = callRemote {
        it.enableEthernet(enable)
    }

    override fun isEthernetEnabled(): Boolean = callRemote { it.isEthernetEnabled() }

    override fun setEthernetStaticAddress(
        ipAddress: String?,
        netmask: String?,
        gateway: String?,
        dns1: String?,
        dns2: String?,
    ): Boolean = callRemote {
        it.setEthernetStaticAddress(
            ipAddress.orEmpty(),
            netmask.orEmpty(),
            gateway.orEmpty(),
            dns1.orEmpty(),
            dns2.orEmpty()
        )
    }

    override fun setEthernetDhcpAddress(): Boolean = callRemote {
        it.setEthernetDhcpAddress()
    }

    override fun getEthernetNetworkAddress(): RemoteNetworkAddress =
        callRemote { it.getEthernetNetworkAddress() }

    override fun getEthernetMacAddress(): String = callRemote {
        it.getEthernetMacAddress()
    }

    override fun reboot() = callRemote { it.reboot() }

    override fun shutdown() = callRemote { it.shutdown() }

    override fun factoryReset(mode: Int) = callRemote { it.factoryReset(mode) }

    override fun grantRuntimePermission(packageName: String?): Boolean = callRemote {
        it.grantRuntimePermission(packageName.orEmpty())
    }

    override fun grantUsbPermission(device: UsbDevice?, packageName: String?) = callRemote {
        it.grantUsbPermission(device, packageName.orEmpty())
    }

    override fun getLauncher(): ComponentName? = callRemote { it.getLauncher() }

    override fun setLauncher(packageName: String?): Boolean = callRemote {
        it.setLauncher(packageName.orEmpty())
    }

    override fun openSystemLauncher() = callRemote { it.openSystemLauncher() }

    override fun openSystemSettings() = callRemote { it.openSystemSettings() }

    override fun openSystemDevelopmentSettings() = callRemote {
        it.openSystemDevelopmentSettings()
    }

    override fun setScreenBrightness(level: Int) = callRemote {
        it.setScreenBrightness(level)
    }

    override fun getScreenBrightness(): Int = callRemote { it.getScreenBrightness() }

    override fun enableAutoBrightness(enable: Boolean): Boolean = callRemote {
        it.enableAutoBrightness(enable)
    }

    override fun isAutoBrightnessEnabled(): Boolean = callRemote {
        it.isAutoBrightnessEnabled()
    }

    @RequiresApi(android.os.Build.VERSION_CODES.R)
    override fun enableDarkUI(enable: Boolean): Boolean = callRemote {
        it.enableDarkUI(enable)
    }

    @RequiresApi(android.os.Build.VERSION_CODES.R)
    override fun isDarkUIEnabled(): Boolean = callRemote { it.isDarkUIEnabled() }

    override fun enableScreenNeverOff(enable: Boolean) = callRemote {
        it.enableScreenNeverOff(enable)
    }

    override fun isScreenNeverOffEnabled(): Boolean = callRemote {
        it.isScreenNeverOffEnabled()
    }

    override fun setScreenOn() = callRemote { it.setScreenOn() }

    override fun setScreenOff() = callRemote { it.setScreenOff() }

    override fun enableScreenAutoRotation(enable: Boolean) = callRemote {
        it.enableScreenAutoRotation(enable)
    }

    override fun isScreenAutoRotationEnabled(): Boolean = callRemote {
        it.isScreenAutoRotationEnabled()
    }

    override fun setScreenRotation(rotation: Int) = callRemote {
        it.setScreenRotation(rotation)
    }

    override fun getScreenRotation(): Int = callRemote { it.getScreenRotation() }

    override fun enableAdb(enable: Boolean) = callRemote { it.enableAdb(enable) }

    override fun isAdbEnabled(): Boolean = callRemote { it.isAdbEnabled() }

    override fun setAdbPort(port: Int) = callRemote { it.setAdbPort(port) }

    override fun getAdbPort(): Int = callRemote { it.getAdbPort() }

    override fun enableSystemBar(enable: Boolean) = callRemote {
        it.enableSystemBar(enable)
    }

    override fun isSystemBarEnabled(): Boolean = callRemote { it.isSystemBarEnabled() }

    override fun setTimeZone(timeZone: String?): Boolean = callRemote {
        it.setTimeZone(timeZone.orEmpty())
    }

    override fun setDate(year: Int, month: Int, day: Int): Boolean = callRemote {
        it.setDate(year, month, day)
    }

    override fun setTime(hour: Int, minute: Int, second: Int): Boolean = callRemote {
        it.setTime(hour, minute, second)
    }

    override fun enableTimeFormat24H(enable: Boolean): Boolean = callRemote {
        it.enableTimeFormat24H(enable)
    }

    override fun isTimeFormat24HEnabled(): Boolean = callRemote {
        it.isTimeFormat24HEnabled()
    }

    override fun clearApplicationUserData(
        packageName: String?,
        observer: IApplicationUserDataCleanObserver?,
    ) = callRemote {
        it.clearApplicationUserData(packageName.orEmpty(), observer)
    }

    override fun installPackage(
        apkFilePath: String?,
        observer: IPackageInstallObserver?,
    ) = callRemote {
        it.installPackage(apkFilePath.orEmpty(), observer)
    }

    override fun uninstallPackage(
        packageName: String?,
        observer: IPackageDeleteObserver?,
    ) = callRemote {
        it.uninstallPackage(packageName.orEmpty(), observer)
    }

    override fun killBackgroundProcesses(packageName: String?) = callRemote {
        it.killBackgroundProcesses(packageName.orEmpty())
    }

    override fun forceStopPackage(packageName: String?) = callRemote {
        it.forceStopPackage(packageName.orEmpty())
    }

    override fun installOTAPackage(
        otaFilePath: String?,
        observer: IOTAPackageInstallObserver?,
    ) = callRemote {
        it.installOTAPackage(otaFilePath.orEmpty(), observer)
    }

    override fun takeScreenShotToPath(savePath: String?): Boolean = callRemote {
        it.takeScreenShotToPath(savePath.orEmpty())
    }

    override fun takeScreenShotBitmap(): ParcelFileDescriptor? = callRemote {
        it.takeScreenShotBitmap()
    }

    override fun getFirmwareVersion(): String = callRemote { it.getFirmwareVersion() }

    override fun getNtpTime(
        ntpServer: String?,
        ntpPort: Int,
        timeout: Long,
        timeUnit: String?,
    ): Long = callRemote {
        it.getNtpTime(ntpServer.orEmpty(), ntpPort, timeout, timeUnit.orEmpty())
    }

    @RequiresApi(android.os.Build.VERSION_CODES.M)
    override fun addToPermanentPowerSaveAllowList(packageName: String?) = callRemote {
        it.addToPermanentPowerSaveAllowList(packageName.orEmpty())
    }

    @RequiresApi(android.os.Build.VERSION_CODES.M)
    override fun removeToPermanentPowerSaveAllowList(packageName: String?) = callRemote {
        it.removeToPermanentPowerSaveAllowList(packageName.orEmpty())
    }

    @RequiresApi(android.os.Build.VERSION_CODES.M)
    override fun isPowerSaveWhitelistApp(packageName: String?): Boolean = callRemote {
        it.isPowerSaveWhitelistApp(packageName.orEmpty())
    }

    override fun registerProcessObserver(observer: IProcessObserver?) {
        observer ?: return
        val added = synchronized(processObservers) {
            processObservers.put(observer, observer) == null
        }
        if (!added) {
            return
        }
        try {
            callRemote { it.registerProcessObserver(observer) }
        } catch (error: RuntimeException) {
            synchronized(processObservers) {
                processObservers.remove(observer)
            }
            throw error
        }
    }

    override fun unregisterProcessObserver(observer: IProcessObserver?) {
        observer ?: return
        val removed = synchronized(processObservers) {
            processObservers.remove(observer)
        } ?: return
        callRemote { it.unregisterProcessObserver(removed) }
    }

    private inline fun <T> callRemote(block: (AidlISystemPermission) -> T): T {
        val currentRemote = requireRemote()
        return try {
            block(currentRemote)
        } catch (error: android.os.RemoteException) {
            failRemoteCall(currentRemote, error)
            throw SystemPermissionRemoteException("Remote permission call failed", error)
        }
    }

    private fun requireRemote(): AidlISystemPermission {
        synchronized(lock) {
            return remote ?: throw SystemPermissionNotReadyException(
                "SystemPermissionClient is not ready. Call awaitReady() first"
            )
        }
    }

    private fun failRemoteCall(
        failedRemote: AidlISystemPermission,
        cause: android.os.RemoteException,
    ) {
        val failedGeneration = synchronized(lock) {
            if (remote !== failedRemote) {
                return
            }
            generation
        }
        failConnection(failedGeneration, cause)
    }

    private fun failConnection(failedGeneration: Long, cause: Throwable) {
        val deferred: CompletableDeferred<AidlISystemPermission>?
        val binderToUnlink: IBinder?
        val recipientToUnlink: IBinder.DeathRecipient?
        val connectionToUnbind: ServiceConnection?
        val contextToUnbind: Context?

        synchronized(lock) {
            if (!initialized || failedGeneration != generation) {
                return
            }

            remote = null
            binderToUnlink = boundBinder
            recipientToUnlink = deathRecipient
            connectionToUnbind = serviceConnection
            contextToUnbind = applicationContext
            deferred = connectDeferred
            boundBinder = null
            deathRecipient = null
            serviceConnection = null
            connectDeferred = null
            processObservers.clear()
            _state.value = SystemPermissionConnectionState.Failed(cause)
        }

        deferred?.completeExceptionally(cause)
        if (binderToUnlink != null && recipientToUnlink != null) {
            runCatching { binderToUnlink.unlinkToDeath(recipientToUnlink, 0) }
        }
        if (connectionToUnbind != null && contextToUnbind != null) {
            runCatching { contextToUnbind.unbindService(connectionToUnbind) }
        }
    }

    private class Connection(
        val generation: Long,
        private val server: SystemPermissionServer,
        private val deferred: CompletableDeferred<AidlISystemPermission>,
    ) : ServiceConnection {

        override fun onServiceConnected(name: ComponentName?, service: IBinder) {
            val newRemote = AidlISystemPermission.Stub.asInterface(service)
            if (newRemote == null) {
                failConnection(
                    generation,
                    SystemPermissionConnectionException("Permission service returned a null binder")
                )
                return
            }

            val recipient = IBinder.DeathRecipient {
                failConnection(
                    generation,
                    SystemPermissionConnectionException("Permission service binder died")
                )
            }

            try {
                service.linkToDeath(recipient, 0)
            } catch (error: android.os.RemoteException) {
                failConnection(generation, error)
                return
            }

            val accepted = synchronized(lock) {
                if (!initialized || generation != this@SystemPermissionClient.generation) {
                    false
                } else {
                    remote = newRemote
                    boundBinder = service
                    deathRecipient = recipient
                    _state.value = SystemPermissionConnectionState.Ready
                    connectDeferred = null
                    true
                }
            }

            if (!accepted) {
                runCatching { service.unlinkToDeath(recipient, 0) }
                return
            }

            deferred.complete(newRemote)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            failConnection(
                generation,
                SystemPermissionConnectionException(
                    "Permission service disconnected: ${server.applicationId}"
                )
            )
        }

        override fun onBindingDied(name: ComponentName?) {
            failConnection(
                generation,
                SystemPermissionConnectionException(
                    "Permission service binding died: ${server.applicationId}"
                )
            )
        }

        override fun onNullBinding(name: ComponentName?) {
            failConnection(
                generation,
                SystemPermissionConnectionException(
                    "Permission service returned a null binding: ${server.applicationId}"
                )
            )
        }
    }
}
