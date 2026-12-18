package com.guodong.android.system.permission.client.app.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.guodong.android.system.permission.client.SystemPermissionClient
import com.guodong.android.system.permission.client.SystemPermissionConnectionState
import com.guodong.android.system.permission.client.app.BaseTestFragment
import com.guodong.android.system.permission.client.app.databinding.FragmentNtpBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class NtpFragment : BaseTestFragment() {

    override val pageTitle: String = "NTP Time"

    private var _binding: FragmentNtpBinding? = null
    private val binding: FragmentNtpBinding
        get() = requireNotNull(_binding)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentNtpBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive) {
                    binding.tvCurrentTime.text = "当前时间：${formatter.format(Date())}"
                    delay(1_000L)
                }
            }
        }
        binding.timeUnitDropdown.setAdapter(
            ArrayAdapter(
                requireContext(),
                android.R.layout.simple_list_item_1,
                TimeUnit.values().map { it.name }
            )
        )
        binding.timeUnitDropdown.setText(TimeUnit.SECONDS.name, false)
        binding.btnGetNtpTime.setOnClickListener {
            val server = binding.etNtpServer.text?.toString()?.trim().orEmpty()
            val port = binding.etNtpPort.text?.toString()?.trim()?.toIntOrNull()
            val timeout = binding.etNtpTimeout.text?.toString()?.trim()?.toLongOrNull()
            if (server.isEmpty()) {
                validation("NTP 服务器不能为空")
                return@setOnClickListener
            }
            if (port == null || port !in 1..65535) {
                validation("NTP 端口必须是 1-65535 的整数")
                return@setOnClickListener
            }
            if (timeout == null || timeout <= 0) {
                validation("NTP 超时值必须是正整数")
                return@setOnClickListener
            }
            val timeUnit = runCatching {
                TimeUnit.valueOf(binding.timeUnitDropdown.text.toString())
            }.getOrNull()
            if (timeUnit == null) {
                validation("请选择 NTP 超时单位")
                return@setOnClickListener
            }
            runOperation(
                title = "getNtpTime($server:$port)",
                onSuccess = { value ->
                    val timestamp = value as? Long
                    binding.tvNtpTime.text = if (timestamp == null || timestamp < 0) {
                        "NTP 时间：获取失败"
                    } else {
                        "NTP 时间：${formatter.format(Date(timestamp))}"
                    }
                }
            ) {
                SystemPermissionClient.getNtpTime(server, port, timeout, timeUnit.name)
            }
        }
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
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
