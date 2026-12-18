package com.guodong.android.system.permission.client.app.fragments

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.guodong.android.system.permission.client.SystemPermissionClient
import com.guodong.android.system.permission.client.SystemPermissionConnectionState
import com.guodong.android.system.permission.client.app.BaseTestFragment
import com.guodong.android.system.permission.client.app.databinding.FragmentScreenshotBinding

class ScreenshotFragment : BaseTestFragment() {

    override val pageTitle: String = "Screenshot"

    private var _binding: FragmentScreenshotBinding? = null
    private val binding: FragmentScreenshotBinding
        get() = requireNotNull(_binding)

    private var previewBitmap: Bitmap? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentScreenshotBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.btnScreenshotBitmap.setOnClickListener {
            runOperation(
                title = "takeScreenShotBitmap(): Bitmap",
                onSuccess = ::showBitmap,
                block = {
                    SystemPermissionClient.takeScreenShotBitmap()?.let(::decodeBitmap)
                }
            )
        }
        binding.btnScreenshotPath.setOnClickListener {
            val path = binding.etScreenshotPath.text?.toString()?.trim().orEmpty()
            if (path.isEmpty()) {
                validation("截屏保存路径不能为空")
                return@setOnClickListener
            }
            runOperation("takeScreenShotToPath($path)") {
                SystemPermissionClient.takeScreenShotToPath(path)
            }
        }
    }

    private fun decodeBitmap(fileDescriptor: ParcelFileDescriptor): Bitmap? {
        return ParcelFileDescriptor.AutoCloseInputStream(fileDescriptor).use { input ->
            BitmapFactory.decodeStream(input)
        }
    }

    private fun showBitmap(value: Any?) {
        val bitmap = value as? Bitmap
        if (bitmap == null) {
            toast("截屏返回 null")
            return
        }
        previewBitmap?.recycle()
        previewBitmap = bitmap
        binding.ivScreenshot.setImageBitmap(bitmap)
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
        previewBitmap?.recycle()
        previewBitmap = null
        super.onDestroyView()
        _binding = null
    }
}
