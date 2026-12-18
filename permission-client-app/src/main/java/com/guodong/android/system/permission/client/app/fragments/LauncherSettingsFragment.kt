package com.guodong.android.system.permission.client.app.fragments

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.lifecycle.lifecycleScope
import com.guodong.android.system.permission.client.SystemPermissionClient
import com.guodong.android.system.permission.client.SystemPermissionConnectionState
import com.guodong.android.system.permission.client.app.BaseTestFragment
import com.guodong.android.system.permission.client.app.databinding.FragmentLauncherSettingsBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LauncherSettingsFragment : BaseTestFragment() {

    override val pageTitle: String = "Launcher & Settings"

    private var _binding: FragmentLauncherSettingsBinding? = null
    private val binding: FragmentLauncherSettingsBinding
        get() = requireNotNull(_binding)

    private var launcherOptions: List<LauncherOption> = emptyList()
    private var selectedLauncherIndex = -1
    private var refreshJob: Job? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentLauncherSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.launcherDropdown.setOnItemClickListener { _, _, position, _ ->
            selectedLauncherIndex = position
        }
        binding.btnReadLauncher.setOnClickListener {
            refreshLauncherData()
        }
        binding.btnSetLauncher.setOnClickListener {
            val selected = launcherOptions.getOrNull(selectedLauncherIndex)
            if (selected == null) {
                validation("请先选择要设为桌面的应用")
                return@setOnClickListener
            }
            runOperation(
                title = "setLauncher(${selected.packageName})",
                onSuccess = {
                    refreshLauncherData()
                }
            ) {
                val result = SystemPermissionClient.setLauncher(selected.packageName)
                delay(300)
                result
            }
        }
        binding.btnOpenLauncher.setOnClickListener {
            runOperation("openSystemLauncher") {
                SystemPermissionClient.openSystemLauncher()
            }
        }
        binding.btnOpenSettings.setOnClickListener {
            runOperation("openSystemSettings") {
                SystemPermissionClient.openSystemSettings()
            }
        }
        binding.btnOpenDevelopment.setOnClickListener {
            runOperation("openSystemDevelopmentSettings") {
                SystemPermissionClient.openSystemDevelopmentSettings()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (SystemPermissionClient.isReady) {
            refreshLauncherData()
        }
    }

    private fun refreshLauncherData() {
        if (!SystemPermissionClient.isReady) {
            binding.tvCurrentLauncher.text = "当前默认桌面\n客户端未就绪"
            return
        }
        refreshJob?.cancel()
        refreshJob = viewLifecycleOwner.lifecycleScope.launch {
            try {
                val current = withContext(Dispatchers.IO) {
                    SystemPermissionClient.getLauncher()
                }
                val options = withContext(Dispatchers.IO) {
                    queryLauncherOptions()
                }
                launcherOptions = options
                val labels = options.map { "${it.label}  (${it.packageName})" }
                binding.launcherDropdown.setAdapter(
                    ArrayAdapter(
                        requireContext(),
                        android.R.layout.simple_list_item_1,
                        labels
                    )
                )
                val currentIndex = options.indexOfFirst { it.packageName == current?.packageName }
                selectedLauncherIndex = if (currentIndex >= 0) {
                    currentIndex
                } else {
                    if (options.isNotEmpty()) 0 else -1
                }
                if (selectedLauncherIndex >= 0) {
                    binding.launcherDropdown.setText(
                        labels[selectedLauncherIndex],
                        false
                    )
                }
                binding.tvCurrentLauncher.text = formatCurrentLauncher(current)
                record(
                    "launcherCandidates",
                    "current=$current, candidates=${options.joinToString { it.packageName }}",
                    true,
                    0L
                )
            } catch (error: Throwable) {
                binding.tvCurrentLauncher.text = "当前默认桌面\n读取失败"
                record("launcherCandidates", formatError(error), false, 0L)
            }
        }
    }

    private fun queryLauncherOptions(): List<LauncherOption> {
        val pm = requireContext().packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .mapNotNull { resolveInfo ->
                val activityInfo = resolveInfo.activityInfo ?: return@mapNotNull null
                val packageName = activityInfo.packageName
                val label = runCatching {
                    activityInfo.loadLabel(pm).toString()
                }.getOrDefault(packageName)
                LauncherOption(label = label, packageName = packageName)
            }
            .distinctBy { it.packageName }
            .sortedWith(compareBy<LauncherOption> { it.label }.thenBy { it.packageName })
    }

    private fun formatCurrentLauncher(componentName: android.content.ComponentName?): String {
        if (componentName == null) {
            return "当前默认桌面\n未检测到默认桌面"
        }
        val pm = requireContext().packageManager
        val label = runCatching {
            pm.getApplicationLabel(pm.getApplicationInfo(componentName.packageName, 0)).toString()
        }.getOrDefault(componentName.packageName)
        return "当前默认桌面\n$label\n${componentName.packageName}\n${componentName.className}"
    }

    private fun validation(message: String) {
        record("输入校验", message, false, 0L)
        toast(message)
    }

    override fun onConnectionStateChanged(
        ready: Boolean,
        state: SystemPermissionConnectionState,
    ) {
        setButtonsEnabled(binding.root, ready)
        if (ready) {
            refreshLauncherData()
        } else {
            binding.tvCurrentLauncher.text = "当前默认桌面\n客户端未就绪"
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private data class LauncherOption(
        val label: String,
        val packageName: String,
    )
}
