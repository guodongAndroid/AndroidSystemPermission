package com.guodong.android.system.permission.remote;

oneway interface IProcessObserver {
    void onForegroundActivitiesChanged(
        int pid,
        int uid,
        boolean foregroundActivities,
        String processName,
        String packageName
    );

    void onProcessDied(int pid, int uid);

    void onForegroundServicesChanged(
        int pid,
        int uid,
        int serviceTypes,
        String processName,
        String packageName
    );

    void onProcessStarted(
        int pid,
        int processUid,
        int packageUid,
        String processName,
        String packageName
    );
}
