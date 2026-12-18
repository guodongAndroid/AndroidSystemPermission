package com.guodong.android.system.permission.client.app.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.guodong.android.system.permission.client.SystemPermissionClient
import com.guodong.android.system.permission.client.SystemPermissionConnectionState
import com.guodong.android.system.permission.client.app.BaseTestFragment
import com.guodong.android.system.permission.client.app.databinding.FragmentScreenRotationBinding

class ScreenRotationFragment : BaseTestFragment() {

    override val pageTitle: String = "ScreenRotation"

    private var _binding: FragmentScreenRotationBinding? = null
    private val binding: FragmentScreenRotationBinding
        get() = requireNotNull(_binding)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentScreenRotationBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.switchAutoRotation.setOnClickListener {
            val checked = binding.switchAutoRotation.isChecked
            runOperation("enableScreenAutoRotation($checked)") {
                SystemPermissionClient.enableScreenAutoRotation(checked)
            }
        }
        binding.btnRotation0.setOnClickListener { setRotation(0) }
        binding.btnRotation90.setOnClickListener { setRotation(1) }
        binding.btnRotation180.setOnClickListener { setRotation(2) }
        binding.btnRotation270.setOnClickListener { setRotation(3) }
        binding.btnReadRotation.setOnClickListener {
            runOperation("读取旋转状态") {
                "autoRotation=${SystemPermissionClient.isScreenAutoRotationEnabled()}, " +
                    "rotation=${SystemPermissionClient.getScreenRotation()}"
            }
        }
    }

    private fun setRotation(rotation: Int) {
        runOperation("setScreenRotation($rotation)") {
            SystemPermissionClient.setScreenRotation(rotation)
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
