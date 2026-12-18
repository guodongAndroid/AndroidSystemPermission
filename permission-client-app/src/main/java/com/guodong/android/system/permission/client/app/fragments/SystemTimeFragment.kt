package com.guodong.android.system.permission.client.app.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.guodong.android.system.permission.client.SystemPermissionClient
import com.guodong.android.system.permission.client.SystemPermissionConnectionState
import com.guodong.android.system.permission.client.app.BaseTestFragment
import com.guodong.android.system.permission.client.app.databinding.FragmentSystemTimeBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SystemTimeFragment : BaseTestFragment() {

    override val pageTitle: String = "SystemTime"

    private var _binding: FragmentSystemTimeBinding? = null
    private val binding: FragmentSystemTimeBinding
        get() = requireNotNull(_binding)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentSystemTimeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                while (isActive) {
                    binding.tvCurrentTime.text =
                        "当前时间：${formatter.format(Date())}"
                    delay(1_000L)
                }
            }
        }
        binding.btnSetTimeZone.setOnClickListener {
            val timeZone = binding.etTimeZone.text?.toString()?.trim().orEmpty()
            if (timeZone.isEmpty()) {
                validation("时区不能为空")
                return@setOnClickListener
            }
            runOperation("setTimeZone($timeZone)") {
                SystemPermissionClient.setTimeZone(timeZone)
            }
        }
        binding.btnSetDate.setOnClickListener {
            val year = requireInt(binding.etYear, "年", 1970, 9999)
                ?: return@setOnClickListener
            val month = requireInt(binding.etMonth, "月", 1, 12)
                ?: return@setOnClickListener
            val day = requireInt(binding.etDay, "日", 1, 31)
                ?: return@setOnClickListener
            runOperation("setDate($year-$month-$day)") {
                SystemPermissionClient.setDate(year, month, day)
            }
        }
        binding.btnSetTime.setOnClickListener {
            val hour = requireInt(binding.etHour, "时", 0, 23)
                ?: return@setOnClickListener
            val minute = requireInt(binding.etMinute, "分", 0, 59)
                ?: return@setOnClickListener
            val second = requireInt(binding.etSecond, "秒", 0, 59)
                ?: return@setOnClickListener
            runOperation("setTime($hour:$minute:$second)") {
                SystemPermissionClient.setTime(hour, minute, second)
            }
        }
        binding.switchTime24.setOnClickListener {
            val checked = binding.switchTime24.isChecked
            runOperation("enableTimeFormat24H($checked)") {
                SystemPermissionClient.enableTimeFormat24H(checked)
            }
        }
        binding.btnReadTime.setOnClickListener {
            runOperation("isTimeFormat24HEnabled") {
                SystemPermissionClient.isTimeFormat24HEnabled()
            }
        }
    }

    private fun requireInt(editText: EditText, name: String, min: Int, max: Int): Int? {
        val value = editText.text?.toString()?.trim()?.toIntOrNull()
        if (value == null || value !in min..max) {
            validation("$name 必须是 $min-$max 的整数")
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
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
