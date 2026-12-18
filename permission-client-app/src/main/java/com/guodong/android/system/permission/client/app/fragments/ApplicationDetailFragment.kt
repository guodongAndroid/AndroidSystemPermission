package com.guodong.android.system.permission.client.app.fragments

import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.guodong.android.system.permission.client.SystemPermissionClient
import com.guodong.android.system.permission.client.SystemPermissionConnectionState
import com.guodong.android.system.permission.client.app.BaseTestFragment
import com.guodong.android.system.permission.client.app.MainActivity
import com.guodong.android.system.permission.client.app.TestClientApplication
import com.guodong.android.system.permission.client.app.databinding.FragmentApplicationDetailBinding
import com.guodong.android.system.permission.client.app.loadApplicationModel
import com.guodong.android.system.permission.client.app.model.ApplicationModel
import com.guodong.android.system.permission.client.app.openApplicationDetailsSettings
import com.guodong.android.system.permission.client.app.openBatteryOptimizationsSettings
import com.guodong.android.system.permission.remote.IApplicationUserDataCleanObserver
import com.guodong.android.system.permission.remote.IPackageDeleteObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ApplicationDetailFragment : BaseTestFragment() {

    private var _binding: FragmentApplicationDetailBinding? = null
    private val binding: FragmentApplicationDetailBinding
        get() = requireNotNull(_binding)

    private var applicationModel: ApplicationModel? = null
    private val packageName: String
        get() = requireArguments().getString(ARG_PACKAGE_NAME).orEmpty()

    override val pageTitle: String
        get() = applicationModel?.name ?: "Application Detail"

    override val pageKey: String
        get() = "ApplicationDetail/$packageName"

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentApplicationDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewLifecycleOwner.lifecycleScope.launch {
            val model = withContext(Dispatchers.IO) {
                requireContext().loadApplicationModel(packageName)
            }
            if (model == null) {
                toast("应用不存在或不可见")
                parentFragmentManager.popBackStack()
                return@launch
            }
            applicationModel = model
            (requireActivity() as MainActivity).refreshToolbar()
            bindModel(model)
        }
        bindActions()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            binding.batteryOptimizationsDivider.isVisible = true
            binding.btnOpenBatteryOptimizations.isVisible = true
            binding.msDeviceIdle.isVisible = true
        }
    }

    private fun bindModel(model: ApplicationModel) {
        binding.ivAppIcon.setImageDrawable(model.icon)
        binding.tvAppName.text = model.name
        binding.tvAppVersion.text = "版本：${model.version}"
        binding.tvAppPackageName.text = model.packageName
    }

    private fun bindActions() {
        binding.btnOpenApp.setOnClickListener {
            val launchIntent = requireContext().packageManager
                .getLaunchIntentForPackage(packageName)
            if (launchIntent == null) {
                val message = "应用没有可启动的入口"
                record("openApp", message, false, 0L)
                toast(message)
                return@setOnClickListener
            }
            runCatching {
                startActivity(launchIntent)
            }.onSuccess {
                record("openApp", packageName, true, 0L)
            }.onFailure { error ->
                record("openApp", formatError(error), false, 0L)
                toast(formatError(error))
            }
        }
        binding.btnOpenDetail.setOnClickListener {
            requireContext().openApplicationDetailsSettings(packageName)
        }
        binding.btnUninstall.setOnClickListener {
            confirmAndRun(
                title = "uninstallPackage",
                message = confirmMessage(packageName)
            ) {
                SystemPermissionClient.uninstallPackage(
                    packageName,
                    object : IPackageDeleteObserver.Stub() {
                        override fun onPackageDeleted(
                            name: String?,
                            success: Boolean,
                            status: Int,
                            message: String?,
                            extras: android.os.Bundle?,
                        ) {
                            recordCallback(
                                "uninstallPackage callback",
                                "packageName=$name, success=$success, status=$status, " +
                                    "message=$message, extras=$extras",
                                success
                            )
                            if (success) {
                                activity?.runOnUiThread {
                                    parentFragmentManager.popBackStack()
                                }
                            }
                        }
                    }
                )
                "请求已提交"
            }
        }
        binding.btnKill.setOnClickListener {
            confirmAndRun("killBackgroundProcesses", confirmMessage(packageName)) {
                SystemPermissionClient.killBackgroundProcesses(packageName)
            }
        }
        binding.btnForceStop.setOnClickListener {
            confirmAndRun("forceStopPackage", confirmMessage(packageName)) {
                SystemPermissionClient.forceStopPackage(packageName)
            }
        }
        binding.btnClear.setOnClickListener {
            confirmAndRun("clearApplicationUserData", confirmMessage(packageName)) {
                SystemPermissionClient.clearApplicationUserData(
                    packageName,
                    object : IApplicationUserDataCleanObserver.Stub() {
                        override fun onApplicationUserDataCleaned(
                            name: String?,
                            success: Boolean,
                        ) {
                            recordCallback(
                                "clearApplicationUserData callback",
                                "packageName=$name, success=$success",
                                success
                            )
                        }
                    }
                )
                "请求已提交"
            }
        }
        binding.btnGrantPermission.setOnClickListener {
            confirmAndRun("grantRuntimePermission", confirmMessage(packageName)) {
                SystemPermissionClient.grantRuntimePermission(packageName)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            binding.btnOpenBatteryOptimizations.setOnClickListener {
                requireContext().openBatteryOptimizationsSettings()
            }
            binding.msDeviceIdle.setOnClickListener {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
                    return@setOnClickListener
                }
                val checked = binding.msDeviceIdle.isChecked
                runOperation(
                    title = if (checked) {
                        "addToPermanentPowerSaveAllowList"
                    } else {
                        "removeToPermanentPowerSaveAllowList"
                    },
                    onSuccess = { refreshDeviceIdleState() },
                    onFailure = { refreshDeviceIdleState() }
                ) {
                    if (checked) {
                        SystemPermissionClient.addToPermanentPowerSaveAllowList(packageName)
                    } else {
                        SystemPermissionClient.removeToPermanentPowerSaveAllowList(packageName)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshDeviceIdleState()
    }

    private fun refreshDeviceIdleState() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
            !SystemPermissionClient.isReady ||
            applicationModel == null
        ) {
            return
        }
        runOperation(
            title = "isPowerSaveWhitelistApp",
            onSuccess = { checked ->
                binding.msDeviceIdle.isChecked = checked as? Boolean ?: false
            }
        ) {
            SystemPermissionClient.isPowerSaveWhitelistApp(packageName)
        }
    }

    private fun confirmMessage(target: String): String {
        val vendor = TestClientApplication.selectedServer(requireContext()).name
        return "Vendor=$vendor\n应用=$target"
    }

    override fun onConnectionStateChanged(
        ready: Boolean,
        state: SystemPermissionConnectionState,
    ) {
        setButtonsEnabled(binding.root, ready)
        if (ready) {
            refreshDeviceIdleState()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_PACKAGE_NAME = "package_name"

        fun newInstance(packageName: String): ApplicationDetailFragment {
            return ApplicationDetailFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_PACKAGE_NAME, packageName)
                }
            }
        }
    }
}
