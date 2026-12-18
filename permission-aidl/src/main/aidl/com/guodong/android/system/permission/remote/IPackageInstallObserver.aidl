package com.guodong.android.system.permission.remote;

import android.os.Bundle;

oneway interface IPackageInstallObserver {
    void onPackageInstalled(
        String packageName,
        boolean isSuccessful,
        int status,
        String message,
        in Bundle extras
    );
}
