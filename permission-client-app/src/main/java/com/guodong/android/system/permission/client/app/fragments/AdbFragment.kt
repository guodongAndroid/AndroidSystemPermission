package com.guodong.android.system.permission.client.app.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.guodong.android.system.permission.client.SystemPermissionClient
import com.guodong.android.system.permission.client.SystemPermissionConnectionState
import com.guodong.android.system.permission.client.app.BaseTestFragment
import com.guodong.android.system.permission.client.app.databinding.FragmentAdbBinding

class AdbFragment : BaseTestFragment() {

    override val pageTitle: String = "Adb"

    private var _binding: FragmentAdbBinding? = null
    private val binding: FragmentAdbBinding
        get() = requireNotNull(_binding)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentAdbBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.switchAdb.setOnClickListener {
            val checked = binding.switchAdb.isChecked
            runOperation("enableAdb($checked)") {
                SystemPermissionClient.enableAdb(checked)
            }
        }
        binding.btnSetAdbPort.setOnClickListener {
            val value = binding.etAdbPort.text?.toString()?.trim()?.toIntOrNull()
            if (value == null || value !in 5000..65535) {
                validation("ADB 端口必须是 5000-65535 的整数")
                return@setOnClickListener
            }
            runOperation("setAdbPort($value)") {
                SystemPermissionClient.setAdbPort(value)
            }
        }
        binding.btnReadAdb.setOnClickListener {
            runOperation("读取 ADB 状态") {
                "enabled=${SystemPermissionClient.isAdbEnabled()}, " +
                    "port=${SystemPermissionClient.getAdbPort()}"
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
