package com.guodong.android.system.permission.remote;

oneway interface IApplicationUserDataCleanObserver {
    void onApplicationUserDataCleaned(String packageName, boolean isSuccessful);
}
