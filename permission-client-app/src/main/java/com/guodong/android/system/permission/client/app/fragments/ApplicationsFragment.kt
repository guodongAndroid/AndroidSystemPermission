package com.guodong.android.system.permission.client.app.fragments

import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DividerItemDecoration
import com.guodong.android.system.permission.client.SystemPermissionClient
import com.guodong.android.system.permission.client.SystemPermissionConnectionState
import com.guodong.android.system.permission.client.app.BaseTestFragment
import com.guodong.android.system.permission.client.app.MainActivity
import com.guodong.android.system.permission.client.app.TestClientApplication
import com.guodong.android.system.permission.client.app.adapter.ApplicationAdapter
import com.guodong.android.system.permission.client.app.databinding.FragmentApplicationsBinding
import com.guodong.android.system.permission.client.app.loadApplicationModels
import com.guodong.android.system.permission.client.app.model.ApplicationModel
import com.guodong.android.system.permission.remote.IPackageInstallObserver
import java.io.File
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ApplicationsFragment : BaseTestFragment() {

    override val pageTitle: String = "Applications"

    private var _binding: FragmentApplicationsBinding? = null
    private val binding: FragmentApplicationsBinding
        get() = requireNotNull(_binding)

    private val models = mutableListOf<ApplicationModel>()
    private val adapter = ApplicationAdapter(models)
    private val openApkDocument = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            importApk(uri)
        } else {
            binding.btnChooseApk.isEnabled = SystemPermissionClient.isReady
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentApplicationsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.rvApps.adapter = adapter
        binding.rvApps.addItemDecoration(
            DividerItemDecoration(requireContext(), DividerItemDecoration.VERTICAL)
        )
        binding.rvApps.itemAnimator = null
        adapter.setOnApplicationItemClickListener { model ->
            (requireActivity() as MainActivity).openFeature(
                ApplicationDetailFragment.newInstance(model.packageName)
            )
        }
        binding.srLayout.setOnRefreshListener {
            refreshApplications()
        }
        binding.btnChooseApk.setOnClickListener {
            binding.btnChooseApk.isEnabled = false
            openApkDocument.launch(arrayOf("*/*"))
        }
        refreshApplications()
    }

    private fun refreshApplications() {
        viewLifecycleOwner.lifecycleScope.launch {
            binding.srLayout.isRefreshing = true
            val loaded = requireContext().loadApplicationModels()
            models.clear()
            models.addAll(loaded)
            adapter.notifyDataSetChanged()
            binding.srLayout.isRefreshing = false
        }
    }

    private fun importApk(uri: Uri) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val path = withContext(Dispatchers.IO) {
                    copyApkToSharedStorage(uri)
                }
                Toast.makeText(requireContext(), "APK：$path", Toast.LENGTH_SHORT).show()
                binding.btnChooseApk.isEnabled = SystemPermissionClient.isReady
                confirmAndRun(
                    title = "installPackage",
                    message = "Vendor=${TestClientApplication.selectedServer(requireContext()).name}\nAPK=$path"
                ) {
                    SystemPermissionClient.installPackage(
                        path,
                        object : IPackageInstallObserver.Stub() {
                            override fun onPackageInstalled(
                                packageName: String?,
                                success: Boolean,
                                status: Int,
                                message: String?,
                                extras: android.os.Bundle?,
                            ) {
                                recordCallback(
                                    "installPackage callback",
                                    "packageName=$packageName, success=$success, status=$status, " +
                                        "message=$message, extras=$extras",
                                    success
                                )
                                if (success) {
                                    refreshApplications()
                                }
                            }
                        }
                    )
                    "请求已提交"
                }
            } catch (error: Throwable) {
                binding.btnChooseApk.isEnabled = SystemPermissionClient.isReady
                validation(formatError(error))
            }
        }
    }

    private fun copyApkToSharedStorage(uri: Uri): String {
        val resolver = requireContext().contentResolver
        val originalName = resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
        val fileName = (originalName ?: "SystemPermissionTest.apk")
            .takeIf { it.endsWith(".apk", ignoreCase = true) }
            ?: "${originalName ?: "SystemPermissionTest"}.apk"

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                put(
                    MediaStore.Downloads.RELATIVE_PATH,
                    "${Environment.DIRECTORY_DOWNLOADS}/SystemPermissionTest"
                )
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val collection = MediaStore.Downloads.getContentUri(
                MediaStore.VOLUME_EXTERNAL_PRIMARY
            )
            val destination = resolver.insert(collection, values)
                ?: error("无法创建共享 APK 文件")
            try {
                resolver.openInputStream(uri).use { input ->
                    requireNotNull(input) { "无法读取所选 APK" }
                    resolver.openOutputStream(destination).use { output ->
                        requireNotNull(output) { "无法写入共享 APK" }
                        input.copyTo(output)
                    }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(destination, values, null, null)
            } catch (error: Throwable) {
                resolver.delete(destination, null, null)
                throw error
            }
            File(
                File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "SystemPermissionTest"
                ),
                fileName
            ).absolutePath
        } else {
            val directory = File(
                requireContext().getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                "SystemPermissionTest"
            ).apply { mkdirs() }
            val destination = File(directory, fileName)
            resolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "无法读取所选 APK" }
                destination.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            destination.absolutePath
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
        binding.btnChooseApk.isEnabled = ready
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

}
