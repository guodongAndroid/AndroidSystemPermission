package com.guodong.android.system.permission.app.activities

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.LayoutInflater
import androidx.core.content.getSystemService
import androidx.lifecycle.lifecycleScope
import com.guodong.android.system.permission.api.IProcessObserver
import com.guodong.android.system.permission.api.SystemPermissionCompat
import com.guodong.android.system.permission.app.BaseActivity
import com.guodong.android.system.permission.app.databinding.ActivityProcessObserverBinding
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Created by guodongAndroid on 2025/12/12
 */
class ProcessObserverActivity : BaseActivity<ActivityProcessObserverBinding>(), IProcessObserver {

    companion object {
        private const val TAG = "ProcessObserverActivity"

        fun start(context: Context) {
            context.startActivity(Intent(context, ProcessObserverActivity::class.java))
        }
    }

    private var job: Job? = null

    override fun getViewBinding(): ActivityProcessObserverBinding {
        return ActivityProcessObserverBinding.inflate(LayoutInflater.from(this))
    }

    override fun ActivityProcessObserverBinding.initViews() {
        register.setOnClickListener {
            SystemPermissionCompat.registerProcessObserver(this@ProcessObserverActivity)
        }

        unregister.setOnClickListener {
            SystemPermissionCompat.unregisterProcessObserver(this@ProcessObserverActivity)
        }
    }

    override fun onDestroy() {
        SystemPermissionCompat.unregisterProcessObserver(this@ProcessObserverActivity)
        super.onDestroy()
    }

    override fun onForegroundActivitiesChanged(
        pid: Int,
        uid: Int,
        foregroundActivities: Boolean,
        processName: String,
        packageName: String
    ) {
        Log.d(
            TAG,
            "onForegroundActivitiesChanged: pid($pid), uid($uid), foregroundActivities($foregroundActivities), processName($processName), packageName($packageName)"
        )

        if (this.packageName == packageName) {
            if (foregroundActivities) {
                job?.cancel()
            }

            if (!foregroundActivities) {
                job = lifecycleScope.launch {
                    delay(5_000)

                    this@ProcessObserverActivity.getSystemService<ActivityManager>()
                        ?.appTasks?.firstOrNull()?.moveToFront()
                }
            }
        }
    }

    override fun onProcessDied(
        pid: Int,
        uid: Int
    ) {
        Log.d(
            TAG,
            "onProcessDied: pid($pid), uid($uid)"
        )
    }

    override fun onForegroundServicesChanged(
        pid: Int,
        uid: Int,
        serviceTypes: Int,
        processName: String,
        packageName: String
    ) {
        Log.d(
            TAG,
            "onForegroundServicesChanged: pid($pid), uid($uid), serviceTypes($serviceTypes), processName($processName), packageName($packageName)"
        )
    }

    override fun onProcessStarted(
        pid: Int,
        processUid: Int,
        packageUid: Int,
        processName: String,
        packageName: String
    ) {
        Log.d(
            TAG,
            "onProcessStarted: pid($pid), processUid($processUid), packageUid($packageUid), processName($processName), packageName($packageName)"
        )
    }
}