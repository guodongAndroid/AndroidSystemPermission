package com.guodong.android.system.permission.client.app.fragments

import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.core.content.getSystemService
import com.guodong.android.system.permission.client.SystemPermissionClient
import com.guodong.android.system.permission.client.SystemPermissionConnectionState
import com.guodong.android.system.permission.client.app.BaseTestFragment
import com.guodong.android.system.permission.client.app.TestClientApplication
import com.guodong.android.system.permission.client.app.databinding.FragmentDeviceBinding

class DeviceFragment : BaseTestFragment() {

    override val pageTitle: String = "Device"

    private var _binding: FragmentDeviceBinding? = null
    private val binding: FragmentDeviceBinding
        get() = requireNotNull(_binding)

    private var usbDevices: List<UsbDevice> = emptyList()
    private var selectedUsbIndex = -1

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentDeviceBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.etUsbPackage.setText(requireContext().packageName)
        binding.usbDropdown.setOnItemClickListener { _, _, position, _ ->
            selectedUsbIndex = position
        }

        binding.btnReboot.setOnClickListener {
            confirmAndRun("reboot", "Vendor=${selectedVendor()}\n确认重启当前设备？") {
                SystemPermissionClient.reboot()
            }
        }
        binding.btnShutdown.setOnClickListener {
            confirmAndRun("shutdown", "Vendor=${selectedVendor()}\n确认关闭当前设备？") {
                SystemPermissionClient.shutdown()
            }
        }
        binding.btnFactoryResetUser.setOnClickListener {
            confirmAndRun(
                "factoryReset(USER_DATA)",
                "Vendor=${selectedVendor()}\n确认执行保留系统数据的恢复出厂？"
            ) {
                SystemPermissionClient.factoryReset(FACTORY_RESET_USER_DATA)
            }
        }
        binding.btnFactoryResetFull.setOnClickListener {
            confirmAndRun(
                "factoryReset(FULL)",
                "Vendor=${selectedVendor()}\n确认执行完整恢复出厂？此操作会清除设备数据。"
            ) {
                SystemPermissionClient.factoryReset(FACTORY_RESET_FULL)
            }
        }
        binding.btnRefreshUsb.setOnClickListener {
            refreshUsbDevices()
        }
        binding.btnGrantUsb.setOnClickListener {
            val device = usbDevices.getOrNull(selectedUsbIndex)
            if (device == null) {
                validation("请先刷新并选择 USB 设备")
                return@setOnClickListener
            }
            val packageName = binding.etUsbPackage.text?.toString()?.trim().orEmpty()
            if (packageName.isEmpty()) {
                validation("USB 授权目标包名不能为空")
                return@setOnClickListener
            }
            runOperation("grantUsbPermission") {
                SystemPermissionClient.grantUsbPermission(device, packageName)
            }
        }
    }

    private fun refreshUsbDevices() {
        val manager = requireContext().getSystemService<UsbManager>()
        usbDevices = manager?.deviceList?.values?.sortedBy { it.deviceId }.orEmpty()
        val labels = if (usbDevices.isEmpty()) {
            listOf("未发现 USB 设备")
        } else {
            usbDevices.map {
                "id=${it.deviceId}, vendor=${it.vendorId}, product=${it.productId}, ${it.deviceName}"
            }
        }
        binding.usbDropdown.setAdapter(
            ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, labels)
        )
        selectedUsbIndex = if (usbDevices.isEmpty()) -1 else 0
        binding.usbDropdown.setText(labels.first(), false)
        record("refreshUsbDevices", "发现 ${usbDevices.size} 个设备", true, 0L)
    }

    private fun selectedVendor(): String {
        return TestClientApplication.selectedServer(requireContext()).name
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
            refreshUsbDevices()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val FACTORY_RESET_USER_DATA = 1
        const val FACTORY_RESET_FULL = 2
    }
}
