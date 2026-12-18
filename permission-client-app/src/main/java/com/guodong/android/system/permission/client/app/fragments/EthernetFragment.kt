package com.guodong.android.system.permission.client.app.fragments

import android.os.Bundle
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.lifecycle.lifecycleScope
import com.guodong.android.system.permission.client.SystemPermissionClient
import com.guodong.android.system.permission.client.SystemPermissionConnectionState
import com.guodong.android.system.permission.client.app.BaseTestFragment
import com.guodong.android.system.permission.client.app.databinding.FragmentEthernetBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class EthernetFragment : BaseTestFragment() {

    override val pageTitle: String = "Ethernet"

    private var _binding: FragmentEthernetBinding? = null
    private val binding: FragmentEthernetBinding
        get() = requireNotNull(_binding)
    private var updatingEthernetSwitch = false
    private var refreshJob: Job? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentEthernetBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.switchEthernet.setOnCheckedChangeListener { _, checked ->
            if (updatingEthernetSwitch) {
                return@setOnCheckedChangeListener
            }
            runOperation(
                title = "enableEthernet($checked)",
                onSuccess = { result ->
                    applyEthernetState(result as? Boolean ?: checked)
                },
                onFailure = {
                    refreshEthernetState()
                }
            ) {
                SystemPermissionClient.enableEthernet(checked)
                delay(300)
                SystemPermissionClient.isEthernetEnabled()
            }
        }

        val ipAddress = binding.etIpAddress
        val netmask = binding.etNetmask
        val gateway = binding.etGateway
        val dns1 = binding.etDns1
        val dns2 = binding.etDns2
        binding.btnApplyStaticIp.setOnClickListener {
            val ip = requireField(ipAddress, "IP 地址") ?: return@setOnClickListener
            val mask = requireField(netmask, "子网掩码") ?: return@setOnClickListener
            val gw = requireField(gateway, "网关") ?: return@setOnClickListener
            val dnsA = requireField(dns1, "DNS 1") ?: return@setOnClickListener
            val dnsB = requireField(dns2, "DNS 2") ?: return@setOnClickListener
            runOperation("setEthernetStaticAddress") {
                SystemPermissionClient.setEthernetStaticAddress(ip, mask, gw, dnsA, dnsB)
            }
        }
        binding.btnDhcp.setOnClickListener {
            runOperation("setEthernetDhcpAddress") {
                SystemPermissionClient.setEthernetDhcpAddress()
            }
        }
        binding.btnReadEthernet.setOnClickListener {
            runOperation("读取以太网状态") {
                val enabled = SystemPermissionClient.isEthernetEnabled()
                val address = SystemPermissionClient.getEthernetNetworkAddress()
                val mac = SystemPermissionClient.getEthernetMacAddress()
                "enabled=$enabled, networkAddress=$address, mac=$mac"
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (SystemPermissionClient.isReady) {
            refreshEthernetState()
        }
    }

    private fun refreshEthernetState() {
        if (!SystemPermissionClient.isReady) {
            return
        }
        refreshJob?.cancel()
        refreshJob = viewLifecycleOwner.lifecycleScope.launch {
            val started = SystemClock.elapsedRealtime()
            runCatching {
                withContext(Dispatchers.IO) {
                    SystemPermissionClient.isEthernetEnabled()
                }
            }.onSuccess { enabled ->
                applyEthernetState(enabled)
                record(
                    "isEthernetEnabled",
                    enabled.toString(),
                    true,
                    SystemClock.elapsedRealtime() - started
                )
            }.onFailure { error ->
                record(
                    "isEthernetEnabled",
                    formatError(error),
                    false,
                    SystemClock.elapsedRealtime() - started
                )
            }
        }
    }

    private fun applyEthernetState(enabled: Boolean) {
        updatingEthernetSwitch = true
        binding.switchEthernet.isChecked = enabled
        updatingEthernetSwitch = false
        binding.tvEthernetState.text = if (enabled) {
            "当前状态：已启用"
        } else {
            "当前状态：已关闭"
        }
    }

    private fun requireField(editText: EditText, name: String): String? {
        val value = editText.text?.toString()?.trim().orEmpty()
        if (value.isEmpty()) {
            validation("$name 不能为空")
            return null
        }
        return value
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
            refreshEthernetState()
        } else {
            binding.switchEthernet.isChecked = false
            binding.tvEthernetState.text = "当前状态：客户端未就绪"
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
