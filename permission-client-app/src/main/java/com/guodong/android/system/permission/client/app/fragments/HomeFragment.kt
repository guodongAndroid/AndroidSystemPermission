package com.guodong.android.system.permission.client.app.fragments

import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import androidx.lifecycle.lifecycleScope
import com.guodong.android.system.permission.client.SystemPermissionClient
import com.guodong.android.system.permission.client.SystemPermissionConnectionState
import com.guodong.android.system.permission.client.SystemPermissionServer
import com.guodong.android.system.permission.client.app.BaseTestFragment
import com.guodong.android.system.permission.client.app.MainActivity
import com.guodong.android.system.permission.client.app.TestClientApplication
import com.guodong.android.system.permission.client.app.databinding.FragmentHomeBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HomeFragment : BaseTestFragment() {

    override val pageTitle: String = "连接与首页"

    private var _binding: FragmentHomeBinding? = null
    private val binding: FragmentHomeBinding
        get() = requireNotNull(_binding)

    private var loadedForCurrentConnection = false
    private var selectedServer = SystemPermissionServer.AOSP

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val servers = SystemPermissionServer.entries
        binding.serverSpinner.adapter =
            ArrayAdapter(
                requireContext(),
                android.R.layout.simple_list_item_1,
                servers.map { it.name }
            )
        selectedServer = TestClientApplication.selectedServer(requireContext())
        binding.serverSpinner.setSelection(servers.indexOf(selectedServer), false)
        binding.serverSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long,
            ) {
                selectedServer = servers[position]
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        binding.btnReconnect.setOnClickListener {
            reconnect()
        }
        binding.btnClose.setOnClickListener {
            SystemPermissionClient.close()
            record("close", "客户端连接已断开", true, 0L)
        }
        binding.btnReadInfo.setOnClickListener {
            readBasicInfo()
        }
        binding.btnSelfCheck.setOnClickListener {
            runSelfCheck()
        }
        binding.btnEthernet.setOnClickListener { openFeature(EthernetFragment()) }
        binding.btnDevice.setOnClickListener { openFeature(DeviceFragment()) }
        binding.btnLauncherSettings.setOnClickListener { openFeature(LauncherSettingsFragment()) }
        binding.btnScreenBrightness.setOnClickListener { openFeature(ScreenBrightnessFragment()) }
        binding.btnScreenRotation.setOnClickListener { openFeature(ScreenRotationFragment()) }
        binding.btnAdb.setOnClickListener { openFeature(AdbFragment()) }
        binding.btnSystemBar.setOnClickListener { openFeature(SystemBarFragment()) }
        binding.btnSystemTime.setOnClickListener { openFeature(SystemTimeFragment()) }
        binding.btnApplications.setOnClickListener { openFeature(ApplicationsFragment()) }
        binding.btnScreenshot.setOnClickListener { openFeature(ScreenshotFragment()) }
        binding.btnNtpTime.setOnClickListener { openFeature(NtpFragment()) }
        binding.btnProcessObserver.setOnClickListener { openFeature(ProcessObserverFragment()) }
    }

    override fun onConnectionStateChanged(
        ready: Boolean,
        state: SystemPermissionConnectionState,
    ) {
        binding.tvConnectionState.text = when (state) {
            SystemPermissionConnectionState.Uninitialized -> "状态：未初始化"
            SystemPermissionConnectionState.Connecting -> "状态：连接中"
            SystemPermissionConnectionState.Ready -> "状态：已就绪"
            SystemPermissionConnectionState.Closed -> "状态：已断开"
            is SystemPermissionConnectionState.Failed -> "状态：连接失败"
        }

        val error = (state as? SystemPermissionConnectionState.Failed)?.cause
        binding.tvConnectionError.text = error?.let(::formatError)
        binding.tvConnectionError.visibility = if (error == null) View.GONE else View.VISIBLE
        binding.btnReadInfo.isEnabled = ready
        binding.btnSelfCheck.isEnabled = ready

        if (!ready) {
            loadedForCurrentConnection = false
            binding.tvVendor.text = "Vendor：-"
            binding.tvVersion.text = "SDK 版本：-"
            binding.tvFirmware.text = "固件版本：-"
        } else if (!loadedForCurrentConnection) {
            loadedForCurrentConnection = true
            readBasicInfo()
        }
    }

    private fun reconnect() {
        val server = selectedServer
        val appContext = requireContext().applicationContext
        record("reconnect", "开始连接 $server", true, 0L)

        viewLifecycleOwner.lifecycleScope.launch {
            val started = SystemClock.elapsedRealtime()
            try {
                withContext(Dispatchers.IO) {
                    SystemPermissionClient.close()
                    TestClientApplication.saveSelectedServer(appContext, server)
                    SystemPermissionClient.initialize(appContext, server)
                    SystemPermissionClient.awaitReady()
                }
                record(
                    "reconnect",
                    "$server 连接成功",
                    true,
                    SystemClock.elapsedRealtime() - started
                )
            } catch (error: Throwable) {
                record(
                    "reconnect",
                    formatError(error),
                    false,
                    SystemClock.elapsedRealtime() - started
                )
                toast(formatError(error))
            }
        }
    }

    private fun readBasicInfo() {
        viewLifecycleOwner.lifecycleScope.launch {
            val started = SystemClock.elapsedRealtime()
            try {
                val info = withContext(Dispatchers.IO) {
                    Triple(
                        SystemPermissionClient.getVendor(),
                        SystemPermissionClient.getVersion(),
                        SystemPermissionClient.getFirmwareVersion()
                    )
                }
                binding.tvVendor.text = "Vendor：${info.first}"
                binding.tvVersion.text = "SDK 版本：${info.second}"
                binding.tvFirmware.text = "固件版本：${info.third}"
                record(
                    "读取基础信息",
                    "vendor=${info.first}, version=${info.second}, firmware=${info.third}",
                    true,
                    SystemClock.elapsedRealtime() - started
                )
            } catch (error: Throwable) {
                record(
                    "读取基础信息",
                    formatError(error),
                    false,
                    SystemClock.elapsedRealtime() - started
                )
                toast(formatError(error))
            }
        }
    }

    private fun runSelfCheck() {
        if (!ensureReady("只读自检")) {
            return
        }

        viewLifecycleOwner.lifecycleScope.launch {
            val summary = StringBuilder()
            val clientPackageName = requireContext().packageName
            val checks = createSelfChecks(clientPackageName)
            for (check in checks) {
                val started = SystemClock.elapsedRealtime()
                try {
                    val result = withContext(Dispatchers.IO) { check.block() }
                    val duration = SystemClock.elapsedRealtime() - started
                    val detail = if (result is Skipped) result.reason else formatResult(result)
                    val status = if (result is Skipped) "SKIPPED" else "PASS"
                    summary.append("$status  ${check.name}: $detail\n")
                    record("自检/${check.name}", detail, true, duration)
                } catch (error: Throwable) {
                    val duration = SystemClock.elapsedRealtime() - started
                    summary.append("FAIL  ${check.name}: ${formatError(error)}\n")
                    record(
                        "自检/${check.name}",
                        formatError(error),
                        false,
                        duration
                    )
                }
            }
            binding.tvSelfCheck.text = summary.toString().trimEnd()
        }
    }

    private fun createSelfChecks(clientPackageName: String): List<SelfCheck> {
        val checks = mutableListOf(
            SelfCheck("getVendor") { SystemPermissionClient.getVendor() },
            SelfCheck("getVersion") { SystemPermissionClient.getVersion() },
            SelfCheck("getFirmwareVersion") { SystemPermissionClient.getFirmwareVersion() },
            SelfCheck("isEthernetEnabled") { SystemPermissionClient.isEthernetEnabled() },
            SelfCheck("getEthernetNetworkAddress") {
                SystemPermissionClient.getEthernetNetworkAddress()
            },
            SelfCheck("getEthernetMacAddress") {
                SystemPermissionClient.getEthernetMacAddress()
            },
            SelfCheck("getLauncher") { SystemPermissionClient.getLauncher() },
            SelfCheck("getScreenBrightness") { SystemPermissionClient.getScreenBrightness() },
            SelfCheck("isAutoBrightnessEnabled") {
                SystemPermissionClient.isAutoBrightnessEnabled()
            },
            SelfCheck("isScreenNeverOffEnabled") {
                SystemPermissionClient.isScreenNeverOffEnabled()
            },
            SelfCheck("isScreenAutoRotationEnabled") {
                SystemPermissionClient.isScreenAutoRotationEnabled()
            },
            SelfCheck("getScreenRotation") { SystemPermissionClient.getScreenRotation() },
            SelfCheck("isAdbEnabled") { SystemPermissionClient.isAdbEnabled() },
            SelfCheck("getAdbPort") { SystemPermissionClient.getAdbPort() },
            SelfCheck("isSystemBarEnabled") { SystemPermissionClient.isSystemBarEnabled() },
            SelfCheck("isTimeFormat24HEnabled") {
                SystemPermissionClient.isTimeFormat24HEnabled()
            }
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            checks += SelfCheck("isDarkUIEnabled") {
                SystemPermissionClient.isDarkUIEnabled()
            }
        } else {
            checks += SelfCheck("isDarkUIEnabled") {
                Skipped("需要 Android 11")
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            checks += SelfCheck("isPowerSaveWhitelistApp") {
                SystemPermissionClient.isPowerSaveWhitelistApp(clientPackageName)
            }
        } else {
            checks += SelfCheck("isPowerSaveWhitelistApp") {
                Skipped("需要 Android 6.0")
            }
        }
        return checks
    }

    private fun openFeature(fragment: BaseTestFragment) {
        (requireActivity() as MainActivity).openFeature(fragment)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private data class SelfCheck(
        val name: String,
        val block: suspend () -> Any?,
    )

    private data class Skipped(val reason: String)
}
