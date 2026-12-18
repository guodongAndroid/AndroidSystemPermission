package com.guodong.android.system.permission.app

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.hardware.usb.UsbDevice
import android.os.Bundle
import android.os.IBinder
import android.os.ParcelFileDescriptor
import androidx.annotation.RequiresApi
import com.guodong.android.system.permission.api.IApplicationUserDataCleanObserver
import com.guodong.android.system.permission.api.IOTAPackageInstallObserver
import com.guodong.android.system.permission.api.IPackageDeleteObserver
import com.guodong.android.system.permission.api.IPackageInstallObserver
import com.guodong.android.system.permission.api.IProcessObserver
import com.guodong.android.system.permission.api.ISystemPermission
import com.guodong.android.system.permission.api.domain.NetworkAddress
import com.guodong.android.system.permission.remote.IApplicationUserDataCleanObserver as AidlIApplicationUserDataCleanObserver
import com.guodong.android.system.permission.remote.IOTAPackageInstallObserver as AidlIOTAPackageInstallObserver
import com.guodong.android.system.permission.remote.IPackageDeleteObserver as AidlIPackageDeleteObserver
import com.guodong.android.system.permission.remote.IPackageInstallObserver as AidlIPackageInstallObserver
import com.guodong.android.system.permission.remote.IProcessObserver as AidlIProcessObserver
import com.guodong.android.system.permission.remote.ISystemPermission.Stub
import com.guodong.android.system.permission.remote.RemoteNetworkAddress
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking

internal class SystemPermissionBinder(
    context: Context,
    private val delegateProvider: () -> ISystemPermission,
) : Stub() {

    private val cacheDir = context.applicationContext.cacheDir
    private val processObserverLock = Any()
    private val processObservers = HashMap<IBinder, ProcessObserverEntry>()

    private val delegate: ISystemPermission
        get() = delegateProvider()

    override fun getVendor(): String = delegate.getVendor()

    override fun getVersion(): String = delegate.getVersion()

    override fun enableEthernet(enable: Boolean) {
        runBlocking { delegate.enableEthernet(enable) }
    }

    override fun isEthernetEnabled(): Boolean = runBlocking {
        delegate.isEthernetEnabled()
    }

    override fun setEthernetStaticAddress(
        ipAddress: String?,
        netmask: String?,
        gateway: String?,
        dns1: String?,
        dns2: String?,
    ): Boolean = runBlocking {
        delegate.setEthernetStaticAddress(
            ipAddress.orEmpty(),
            netmask.orEmpty(),
            gateway.orEmpty(),
            dns1.orEmpty(),
            dns2.orEmpty(),
        )
    }

    override fun setEthernetDhcpAddress(): Boolean = runBlocking {
        delegate.setEthernetDhcpAddress()
    }

    override fun getEthernetNetworkAddress(): RemoteNetworkAddress = runBlocking {
        delegate.getEthernetNetworkAddress().toRemote()
    }

    override fun getEthernetMacAddress(): String = runBlocking {
        delegate.getEthernetMacAddress()
    }

    override fun reboot() = delegate.reboot()

    override fun shutdown() = delegate.shutdown()

    override fun factoryReset(mode: Int) = delegate.factoryReset(mode)

    override fun grantRuntimePermission(packageName: String?): Boolean {
        return delegate.grantRuntimePermission(packageName.orEmpty())
    }

    override fun grantUsbPermission(device: UsbDevice?, packageName: String?) {
        device ?: return
        delegate.grantUsbPermission(device, packageName.orEmpty())
    }

    override fun getLauncher(): ComponentName? = delegate.getLauncher()

    override fun setLauncher(packageName: String?): Boolean {
        return delegate.setLauncher(packageName.orEmpty())
    }

    override fun openSystemLauncher() = delegate.openSystemLauncher()

    override fun openSystemSettings() = delegate.openSystemSettings()

    override fun openSystemDevelopmentSettings() = delegate.openSystemDevelopmentSettings()

    override fun setScreenBrightness(level: Int) = delegate.setScreenBrightness(level)

    override fun getScreenBrightness(): Int = delegate.getScreenBrightness()

    override fun enableAutoBrightness(enable: Boolean): Boolean {
        return delegate.enableAutoBrightness(enable)
    }

    override fun isAutoBrightnessEnabled(): Boolean = delegate.isAutoBrightnessEnabled()

    @RequiresApi(android.os.Build.VERSION_CODES.R)
    override fun enableDarkUI(enable: Boolean): Boolean = delegate.enableDarkUI(enable)

    @RequiresApi(android.os.Build.VERSION_CODES.R)
    override fun isDarkUIEnabled(): Boolean = delegate.isDarkUIEnabled()

    override fun enableScreenNeverOff(enable: Boolean) = delegate.enableScreenNeverOff(enable)

    override fun isScreenNeverOffEnabled(): Boolean = delegate.isScreenNeverOffEnabled()

    override fun setScreenOn() = delegate.setScreenOn()

    override fun setScreenOff() = delegate.setScreenOff()

    override fun enableScreenAutoRotation(enable: Boolean) {
        delegate.enableScreenAutoRotation(enable)
    }

    override fun isScreenAutoRotationEnabled(): Boolean {
        return delegate.isScreenAutoRotationEnabled()
    }

    override fun setScreenRotation(rotation: Int) = delegate.setScreenRotation(rotation)

    override fun getScreenRotation(): Int = delegate.getScreenRotation()

    override fun enableAdb(enable: Boolean) = delegate.enableAdb(enable)

    override fun isAdbEnabled(): Boolean = delegate.isAdbEnabled()

    override fun setAdbPort(port: Int) = delegate.setAdbPort(port)

    override fun getAdbPort(): Int = delegate.getAdbPort()

    override fun enableSystemBar(enable: Boolean) = delegate.enableSystemBar(enable)

    override fun isSystemBarEnabled(): Boolean = delegate.isSystemBarEnabled()

    override fun setTimeZone(timeZone: String?): Boolean = runBlocking {
        delegate.setTimeZone(timeZone.orEmpty())
    }

    override fun setDate(year: Int, month: Int, day: Int): Boolean = runBlocking {
        delegate.setDate(year, month, day)
    }

    override fun setTime(hour: Int, minute: Int, second: Int): Boolean = runBlocking {
        delegate.setTime(hour, minute, second)
    }

    override fun enableTimeFormat24H(enable: Boolean): Boolean = runBlocking {
        delegate.enableTimeFormat24H(enable)
    }

    override fun isTimeFormat24HEnabled(): Boolean = runBlocking {
        delegate.isTimeFormat24HEnabled()
    }

    override fun clearApplicationUserData(
        packageName: String?,
        observer: AidlIApplicationUserDataCleanObserver?,
    ) {
        observer ?: return
        delegate.clearApplicationUserData(
            packageName.orEmpty(),
            object : IApplicationUserDataCleanObserver {
                override fun onApplicationUserDataCleaned(
                    packageName: String,
                    isSuccessful: Boolean,
                ) {
                    runCatching {
                        observer.onApplicationUserDataCleaned(packageName, isSuccessful)
                    }
                }
            }
        )
    }

    override fun installPackage(
        apkFilePath: String?,
        observer: AidlIPackageInstallObserver?,
    ) {
        observer ?: return
        delegate.installPackage(
            apkFilePath.orEmpty(),
            object : IPackageInstallObserver {
                override fun onPackageInstalled(
                    packageName: String,
                    isSuccessful: Boolean,
                    status: Int,
                    message: String?,
                    extras: Bundle?,
                ) {
                    runCatching {
                        observer.onPackageInstalled(
                            packageName,
                            isSuccessful,
                            status,
                            message,
                            extras
                        )
                    }
                }
            }
        )
    }

    override fun uninstallPackage(
        packageName: String?,
        observer: AidlIPackageDeleteObserver?,
    ) {
        observer ?: return
        delegate.uninstallPackage(
            packageName.orEmpty(),
            object : IPackageDeleteObserver {
                override fun onPackageDeleted(
                    packageName: String,
                    isSuccessful: Boolean,
                    status: Int,
                    message: String?,
                    extras: Bundle?,
                ) {
                    runCatching {
                        observer.onPackageDeleted(
                            packageName,
                            isSuccessful,
                            status,
                            message,
                            extras
                        )
                    }
                }
            }
        )
    }

    override fun killBackgroundProcesses(packageName: String?) {
        delegate.killBackgroundProcesses(packageName.orEmpty())
    }

    override fun forceStopPackage(packageName: String?) {
        delegate.forceStopPackage(packageName.orEmpty())
    }

    override fun installOTAPackage(
        otaFilePath: String?,
        observer: AidlIOTAPackageInstallObserver?,
    ) {
        observer ?: return
        delegate.installOTAPackage(
            otaFilePath.orEmpty(),
            object : IOTAPackageInstallObserver {
                override fun onPackageInstalled(isSuccessful: Boolean, message: String) {
                    runCatching { observer.onPackageInstalled(isSuccessful, message) }
                }
            }
        )
    }

    override fun takeScreenShotToPath(savePath: String?): Boolean = runBlocking {
        delegate.takeScreenShot(savePath.orEmpty())
    }

    override fun takeScreenShotBitmap(): ParcelFileDescriptor? {
        val bitmap = delegate.takeScreenShot() ?: return null
        val file = try {
            File.createTempFile("permission-screenshot-", ".png", cacheDir)
        } catch (error: Exception) {
            bitmap.recycle()
            throw IllegalStateException("Unable to create screenshot file", error)
        }

        try {
            val compressed = FileOutputStream(file).use { output ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
            }
            if (!compressed) {
                return null
            }
            return try {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            } catch (error: Exception) {
                throw IllegalStateException("Unable to open screenshot file", error)
            }
        } finally {
            bitmap.recycle()
            file.delete()
        }
    }

    override fun getFirmwareVersion(): String = runBlocking {
        delegate.getFirmwareVersion()
    }

    override fun getNtpTime(
        ntpServer: String?,
        ntpPort: Int,
        timeout: Long,
        timeUnit: String?,
    ): Long {
        val unit = try {
            TimeUnit.valueOf(timeUnit.orEmpty())
        } catch (error: IllegalArgumentException) {
            throw IllegalArgumentException("Unknown time unit: $timeUnit", error)
        }
        return runBlocking {
            delegate.getNtpTime(ntpServer.orEmpty(), ntpPort, timeout, unit)
        }
    }

    @RequiresApi(android.os.Build.VERSION_CODES.M)
    override fun addToPermanentPowerSaveAllowList(packageName: String?) {
        delegate.addToPermanentPowerSaveAllowList(packageName.orEmpty())
    }

    @RequiresApi(android.os.Build.VERSION_CODES.M)
    override fun removeToPermanentPowerSaveAllowList(packageName: String?) {
        delegate.removeToPermanentPowerSaveAllowList(packageName.orEmpty())
    }

    @RequiresApi(android.os.Build.VERSION_CODES.M)
    override fun isPowerSaveWhitelistApp(packageName: String?): Boolean {
        return delegate.isPowerSaveWhitelistApp(packageName.orEmpty())
    }

    override fun registerProcessObserver(observer: AidlIProcessObserver?) {
        observer ?: return
        val binder = observer.asBinder()

        synchronized(processObserverLock) {
            if (processObservers.containsKey(binder)) {
                return
            }

            val deathRecipient: IBinder.DeathRecipient = IBinder.DeathRecipient {
                removeProcessObserver(binder)
            }

            val localObserver = object : IProcessObserver {
                override fun onForegroundActivitiesChanged(
                    pid: Int,
                    uid: Int,
                    foregroundActivities: Boolean,
                    processName: String,
                    packageName: String,
                ) {
                    forwardProcessCallback(binder) {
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
                    forwardProcessCallback(binder) {
                        observer.onProcessDied(pid, uid)
                    }
                }

                override fun onForegroundServicesChanged(
                    pid: Int,
                    uid: Int,
                    serviceTypes: Int,
                    processName: String,
                    packageName: String,
                ) {
                    forwardProcessCallback(binder) {
                        observer.onForegroundServicesChanged(
                            pid,
                            uid,
                            serviceTypes,
                            processName,
                            packageName
                        )
                    }
                }

                override fun onProcessStarted(
                    pid: Int,
                    processUid: Int,
                    packageUid: Int,
                    processName: String,
                    packageName: String,
                ) {
                    forwardProcessCallback(binder) {
                        observer.onProcessStarted(
                            pid,
                            processUid,
                            packageUid,
                            processName,
                            packageName
                        )
                    }
                }
            }

            val entry = ProcessObserverEntry(
                binder = binder,
                localObserver = localObserver,
                deathRecipient = deathRecipient,
            )

            try {
                binder.linkToDeath(deathRecipient, 0)
                processObservers[binder] = entry
                delegate.registerProcessObserver(localObserver)
            } catch (error: Exception) {
                processObservers.remove(binder)
                runCatching { binder.unlinkToDeath(deathRecipient, 0) }
                throw error
            }
        }
    }

    override fun unregisterProcessObserver(observer: AidlIProcessObserver?) {
        observer ?: return
        removeProcessObserver(observer.asBinder())
    }

    fun release() {
        val entries = synchronized(processObserverLock) {
            processObservers.values.toList().also {
                processObservers.clear()
            }
        }
        entries.forEach { entry ->
            runCatching { entry.binder.unlinkToDeath(entry.deathRecipient, 0) }
            runCatching { delegate.unregisterProcessObserver(entry.localObserver) }
        }
    }

    private fun forwardProcessCallback(
        binder: IBinder,
        callback: () -> Unit,
    ) {
        try {
            callback()
        } catch (_: android.os.RemoteException) {
            removeProcessObserver(binder)
        }
    }

    private fun removeProcessObserver(binder: IBinder) {
        val entry = synchronized(processObserverLock) {
            processObservers.remove(binder)
        } ?: return

        runCatching { entry.binder.unlinkToDeath(entry.deathRecipient, 0) }
        runCatching { delegate.unregisterProcessObserver(entry.localObserver) }
    }

    private fun NetworkAddress.toRemote(): RemoteNetworkAddress {
        return RemoteNetworkAddress(
            ipAssignment = ipAssignment,
            address = address,
            netmask = netmask,
            gateway = gateway,
            dns1 = dns1,
            dns2 = dns2,
        )
    }

    private data class ProcessObserverEntry(
        val binder: IBinder,
        val localObserver: IProcessObserver,
        val deathRecipient: IBinder.DeathRecipient,
    )
}
