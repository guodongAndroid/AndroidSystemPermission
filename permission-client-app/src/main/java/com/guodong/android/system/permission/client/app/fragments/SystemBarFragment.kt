package com.guodong.android.system.permission.client.app.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.guodong.android.system.permission.client.SystemPermissionClient
import com.guodong.android.system.permission.client.SystemPermissionConnectionState
import com.guodong.android.system.permission.client.app.BaseTestFragment
import com.guodong.android.system.permission.client.app.databinding.FragmentSystemBarBinding

class SystemBarFragment : BaseTestFragment() {

    override val pageTitle: String = "SystemBar"

    private var _binding: FragmentSystemBarBinding? = null
    private val binding: FragmentSystemBarBinding
        get() = requireNotNull(_binding)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentSystemBarBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.switchSystemBar.setOnClickListener {
            val checked = binding.switchSystemBar.isChecked
            runOperation("enableSystemBar($checked)") {
                SystemPermissionClient.enableSystemBar(checked)
            }
        }
        binding.btnReadSystemBar.setOnClickListener {
            runOperation("isSystemBarEnabled") {
                SystemPermissionClient.isSystemBarEnabled()
            }
        }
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
