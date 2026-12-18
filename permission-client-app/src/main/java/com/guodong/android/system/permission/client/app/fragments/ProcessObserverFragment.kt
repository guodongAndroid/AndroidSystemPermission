package com.guodong.android.system.permission.client.app.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.guodong.android.system.permission.client.SystemPermissionClient
import com.guodong.android.system.permission.client.SystemPermissionConnectionState
import com.guodong.android.system.permission.client.app.BaseTestFragment
import com.guodong.android.system.permission.client.app.databinding.FragmentProcessObserverBinding
import com.guodong.android.system.permission.remote.IProcessObserver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ProcessObserverFragment : BaseTestFragment() {

    override val pageTitle: String = "Process Observer"

    private var _binding: FragmentProcessObserverBinding? = null
    private val binding: FragmentProcessObserverBinding
        get() = requireNotNull(_binding)

    private var processObserver: TestProcessObserver? = null
    private var observerRegistered = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentProcessObserverBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.btnRegisterObserver.setOnClickListener {
            val observer = processObserver ?: TestProcessObserver().also {
                processObserver = it
            }
            runOperation(
                title = "registerProcessObserver",
                block = { SystemPermissionClient.registerProcessObserver(observer) },
                onSuccess = {
                    observerRegistered = true
                    updateObserverUi()
                }
            )
        }
        binding.btnUnregisterObserver.setOnClickListener {
            val observer = processObserver ?: return@setOnClickListener
            runOperation(
                title = "unregisterProcessObserver",
                block = { SystemPermissionClient.unregisterProcessObserver(observer) },
                onSuccess = {
                    observerRegistered = false
                    updateObserverUi()
                }
            )
        }
    }

    private fun updateObserverUi() {
        binding.tvObserverState.text = if (observerRegistered) {
            "观察器状态：已注册"
        } else {
            "观察器状态：未注册"
        }
        binding.btnRegisterObserver.isEnabled =
            SystemPermissionClient.isReady && !observerRegistered
        binding.btnUnregisterObserver.isEnabled =
            SystemPermissionClient.isReady && observerRegistered
    }

    override fun onConnectionStateChanged(
        ready: Boolean,
        state: SystemPermissionConnectionState,
    ) {
        setButtonsEnabled(binding.root, ready)
        if (!ready) {
            observerRegistered = false
        }
        updateObserverUi()
    }

    override fun onDestroyView() {
        val observer = processObserver
        if (observerRegistered && observer != null) {
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { SystemPermissionClient.unregisterProcessObserver(observer) }
            }
        }
        super.onDestroyView()
        _binding = null
    }

    private inner class TestProcessObserver : IProcessObserver.Stub() {

        override fun onForegroundActivitiesChanged(
            pid: Int,
            uid: Int,
            foregroundActivities: Boolean,
            processName: String?,
            packageName: String?,
        ) {
            log(
                "onForegroundActivitiesChanged",
                "pid=$pid, uid=$uid, foreground=$foregroundActivities, " +
                    "process=$processName, package=$packageName"
            )
        }

        override fun onProcessDied(pid: Int, uid: Int) {
            log("onProcessDied", "pid=$pid, uid=$uid")
        }

        override fun onForegroundServicesChanged(
            pid: Int,
            uid: Int,
            serviceTypes: Int,
            processName: String?,
            packageName: String?,
        ) {
            log(
                "onForegroundServicesChanged",
                "pid=$pid, uid=$uid, serviceTypes=$serviceTypes, " +
                    "process=$processName, package=$packageName"
            )
        }

        override fun onProcessStarted(
            pid: Int,
            processUid: Int,
            packageUid: Int,
            processName: String?,
            packageName: String?,
        ) {
            log(
                "onProcessStarted",
                "pid=$pid, processUid=$processUid, packageUid=$packageUid, " +
                    "process=$processName, package=$packageName"
            )
        }

        private fun log(name: String, detail: String) {
            recordCallback("观察器/$name", detail)
        }
    }
}
