package com.guodong.android.system.permission.client.app.fragments

import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.lifecycle.lifecycleScope
import com.google.android.material.slider.Slider
import com.guodong.android.system.permission.client.SystemPermissionClient
import com.guodong.android.system.permission.client.SystemPermissionConnectionState
import com.guodong.android.system.permission.client.app.BaseTestFragment
import com.guodong.android.system.permission.client.app.databinding.FragmentScreenBrightnessBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ScreenBrightnessFragment : BaseTestFragment() {

    override val pageTitle: String = "ScreenBrightness"

    private var _binding: FragmentScreenBrightnessBinding? = null
    private val binding: FragmentScreenBrightnessBinding
        get() = requireNotNull(_binding)

    private var updatingUi = false
    private var sliderTracking = false
    private var refreshJob: Job? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentScreenBrightnessBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.sliderBrightness.addOnChangeListener { _, value, fromUser ->
            val level = value.toInt()
            binding.tvBrightness.text = "亮度：$level%"
            if (fromUser) {
                binding.tvBrightness.text = "亮度：$level%（松开后应用）"
            }
        }
        binding.sliderBrightness.addOnSliderTouchListener(
            object : Slider.OnSliderTouchListener {
                override fun onStartTrackingTouch(slider: Slider) {
                    sliderTracking = true
                }

                override fun onStopTrackingTouch(slider: Slider) {
                    if (sliderTracking && !updatingUi) {
                        sliderTracking = false
                        setBrightness(slider.value.toInt())
                    } else {
                        sliderTracking = false
                    }
                }
            }
        )
        binding.btnSetBrightness.setOnClickListener {
            setBrightness(binding.sliderBrightness.value.toInt())
        }
        binding.btnGetBrightness.setOnClickListener {
            refreshDisplayState()
        }
        binding.btnScreenOffAndOn.setOnClickListener {
            val level = binding.sliderBrightness.value.toInt()
            runOperation(
                title = "息屏，10 秒后恢复亮度($level%)",
                onSuccess = { refreshDisplayState() },
                onFailure = { refreshDisplayState() }
            ) {
                val autoBrightness = SystemPermissionClient.isAutoBrightnessEnabled()
                if (autoBrightness) {
                    SystemPermissionClient.enableAutoBrightness(false)
                }
                SystemPermissionClient.setScreenBrightness(level)
                SystemPermissionClient.setScreenOff()
                delay(10_000L)
                SystemPermissionClient.setScreenOn()
                SystemPermissionClient.setScreenBrightness(level)
                if (autoBrightness) {
                    SystemPermissionClient.enableAutoBrightness(true)
                }
                "level=$level, autoBrightness=$autoBrightness"
            }
        }
        binding.switchAutoBrightness.setOnClickListener {
            val checked = binding.switchAutoBrightness.isChecked
            runOperation(
                "enableAutoBrightness($checked)",
                onSuccess = { refreshDisplayState() },
                onFailure = { refreshDisplayState() }
            ) {
                SystemPermissionClient.enableAutoBrightness(checked)
            }
        }
        binding.switchDarkUi.setOnClickListener {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                validation("当前系统低于 Android 11")
                refreshDisplayState()
                return@setOnClickListener
            }
            val checked = binding.switchDarkUi.isChecked
            runOperation(
                "enableDarkUI($checked)",
                onSuccess = { refreshDisplayState() },
                onFailure = { refreshDisplayState() }
            ) {
                SystemPermissionClient.enableDarkUI(checked)
            }
        }
        binding.switchNeverOff.setOnClickListener {
            val checked = binding.switchNeverOff.isChecked
            runOperation(
                "enableScreenNeverOff($checked)",
                onSuccess = { refreshDisplayState() },
                onFailure = { refreshDisplayState() }
            ) {
                SystemPermissionClient.enableScreenNeverOff(checked)
            }
        }
        binding.btnScreenOn.setOnClickListener {
            runOperation("setScreenOn") { SystemPermissionClient.setScreenOn() }
        }
        binding.btnScreenOff.setOnClickListener {
            runOperation("setScreenOff") { SystemPermissionClient.setScreenOff() }
        }
        binding.btnReadBrightness.setOnClickListener {
            refreshDisplayState()
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            binding.switchDarkUi.visibility = View.GONE
        }
    }

    override fun onResume() {
        super.onResume()
        if (SystemPermissionClient.isReady) {
            refreshDisplayState()
        }
    }

    private fun setBrightness(level: Int) {
        runOperation(
            "setScreenBrightness($level)",
            onSuccess = { refreshDisplayState() },
            onFailure = { refreshDisplayState() }
        ) {
            SystemPermissionClient.setScreenBrightness(level)
        }
    }

    private fun refreshDisplayState() {
        if (!SystemPermissionClient.isReady) {
            return
        }
        refreshJob?.cancel()
        refreshJob = viewLifecycleOwner.lifecycleScope.launch {
            val started = SystemClock.elapsedRealtime()
            try {
                val state = withContext(Dispatchers.IO) {
                    DisplayState(
                        brightness = SystemPermissionClient.getScreenBrightness(),
                        autoBrightness = SystemPermissionClient.isAutoBrightnessEnabled(),
                        darkUi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            SystemPermissionClient.isDarkUIEnabled()
                        } else {
                            false
                        },
                        neverOff = SystemPermissionClient.isScreenNeverOffEnabled()
                    )
                }
                applyDisplayState(state)
                record(
                    "读取亮度状态",
                    state.toString(),
                    true,
                    SystemClock.elapsedRealtime() - started
                )
            } catch (error: Throwable) {
                record(
                    "读取亮度状态",
                    formatError(error),
                    false,
                    SystemClock.elapsedRealtime() - started
                )
            }
        }
    }

    private fun applyDisplayState(state: DisplayState) {
        updatingUi = true
        val clamped = state.brightness.coerceIn(1, 100)
        binding.sliderBrightness.value = clamped.toFloat()
        binding.tvBrightness.text = "亮度：$clamped%"
        binding.sliderBrightness.isEnabled = !state.autoBrightness
        binding.switchAutoBrightness.isChecked = state.autoBrightness
        binding.switchNeverOff.isChecked = state.neverOff
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            binding.switchDarkUi.isChecked = state.darkUi
        }
        updatingUi = false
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
            refreshDisplayState()
        } else {
            binding.tvBrightness.text = "亮度：客户端未就绪"
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private data class DisplayState(
        val brightness: Int,
        val autoBrightness: Boolean,
        val darkUi: Boolean,
        val neverOff: Boolean,
    )
}
