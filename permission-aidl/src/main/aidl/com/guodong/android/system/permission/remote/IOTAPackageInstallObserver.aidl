package com.guodong.android.system.permission.remote;

oneway interface IOTAPackageInstallObserver {
    void onPackageInstalled(boolean isSuccessful, String message);
}
