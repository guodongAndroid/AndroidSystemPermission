package com.guodong.android.system.permission.remote;

import android.os.Bundle;

oneway interface IPackageDeleteObserver {
    void onPackageDeleted(
        String packageName,
        boolean isSuccessful,
        int status,
        String message,
        in Bundle extras
    );
}
