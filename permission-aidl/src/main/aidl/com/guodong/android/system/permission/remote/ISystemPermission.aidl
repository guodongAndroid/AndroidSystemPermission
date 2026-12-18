package com.guodong.android.system.permission.remote;

import android.content.ComponentName;
import android.hardware.usb.UsbDevice;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import com.guodong.android.system.permission.remote.IApplicationUserDataCleanObserver;
import com.guodong.android.system.permission.remote.IOTAPackageInstallObserver;
import com.guodong.android.system.permission.remote.IPackageDeleteObserver;
import com.guodong.android.system.permission.remote.IPackageInstallObserver;
import com.guodong.android.system.permission.remote.IProcessObserver;
import com.guodong.android.system.permission.remote.RemoteNetworkAddress;

interface ISystemPermission {
    String getVendor();
    String getVersion();

    void enableEthernet(boolean enable);
    boolean isEthernetEnabled();
    boolean setEthernetStaticAddress(
        String ipAddress,
        String netmask,
        String gateway,
        String dns1,
        String dns2
    );
    boolean setEthernetDhcpAddress();
    RemoteNetworkAddress getEthernetNetworkAddress();
    String getEthernetMacAddress();

    void reboot();
    void shutdown();
    void factoryReset(int mode);

    boolean grantRuntimePermission(String packageName);
    void grantUsbPermission(in UsbDevice device, String packageName);

    ComponentName getLauncher();
    boolean setLauncher(String packageName);
    void openSystemLauncher();
    void openSystemSettings();
    void openSystemDevelopmentSettings();

    void setScreenBrightness(int level);
    int getScreenBrightness();
    boolean enableAutoBrightness(boolean enable);
    boolean isAutoBrightnessEnabled();
    boolean enableDarkUI(boolean enable);
    boolean isDarkUIEnabled();
    void enableScreenNeverOff(boolean enable);
    boolean isScreenNeverOffEnabled();
    void setScreenOn();
    void setScreenOff();
    void enableScreenAutoRotation(boolean enable);
    boolean isScreenAutoRotationEnabled();
    void setScreenRotation(int rotation);
    int getScreenRotation();

    void enableAdb(boolean enable);
    boolean isAdbEnabled();
    void setAdbPort(int port);
    int getAdbPort();

    void enableSystemBar(boolean enable);
    boolean isSystemBarEnabled();

    boolean setTimeZone(String timeZone);
    boolean setDate(int year, int month, int day);
    boolean setTime(int hour, int minute, int second);
    boolean enableTimeFormat24H(boolean enable);
    boolean isTimeFormat24HEnabled();

    void clearApplicationUserData(
        String packageName,
        IApplicationUserDataCleanObserver observer
    );
    void installPackage(String apkFilePath, IPackageInstallObserver observer);
    void uninstallPackage(String packageName, IPackageDeleteObserver observer);
    void killBackgroundProcesses(String packageName);
    void forceStopPackage(String packageName);
    void installOTAPackage(String otaFilePath, IOTAPackageInstallObserver observer);

    boolean takeScreenShotToPath(String savePath);
    ParcelFileDescriptor takeScreenShotBitmap();

    String getFirmwareVersion();
    long getNtpTime(String ntpServer, int ntpPort, long timeout, String timeUnit);

    void addToPermanentPowerSaveAllowList(String packageName);
    void removeToPermanentPowerSaveAllowList(String packageName);
    boolean isPowerSaveWhitelistApp(String packageName);

    void registerProcessObserver(IProcessObserver observer);
    void unregisterProcessObserver(IProcessObserver observer);
}
