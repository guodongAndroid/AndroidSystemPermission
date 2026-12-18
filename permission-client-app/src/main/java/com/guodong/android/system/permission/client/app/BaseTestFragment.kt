package com.guodong.android.system.permission.client.app

import android.os.SystemClock
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.guodong.android.system.permission.client.SystemPermissionClient
import com.guodong.android.system.permission.client.SystemPermissionConnectionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

abstract class BaseTestFragment : Fragment() {

    protected val viewModel: TestClientViewModel by activityViewModels()
    abstract val pageTitle: String

    protected open val pageKey: String
        get() = pageTitle

    override fun onViewCreated(view: View, savedInstanceState: android.os.Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        bindPageLog()
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                SystemPermissionClient.state.collect { state ->
                    val ready = state == SystemPermissionConnectionState.Ready
                    onConnectionStateChanged(ready, state)
                }
            }
        }
    }

    private fun bindPageLog() {
        val logView = view?.findViewById<View>(R.id.pageLog) ?: return
        val logsView = logView.findViewById<TextView>(R.id.tvPageLogs)
        val clearButton = logView.findViewById<MaterialButton>(R.id.btnClearPageLogs)
        val copyButton = logView.findViewById<MaterialButton>(R.id.btnCopyPageLogs)

        clearButton.setOnClickListener {
            viewModel.clearLogs(pageKey)
        }
        copyButton.setOnClickListener {
            val clipboard = requireContext()
                .getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            clipboard.setPrimaryClip(
                android.content.ClipData.newPlainText(
                    "$pageTitle Logs",
                    viewModel.formatLogs(pageKey)
                )
            )
            toast("日志已复制")
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.logsFor(pageKey).collect { logs ->
                    logsView.text = if (logs.isEmpty()) {
                        "暂无日志"
                    } else {
                        logs.joinToString("\n\n") { entry ->
                            val status = if (entry.success) "PASS" else "FAIL"
                            val duration = if (entry.durationMs > 0) {
                                " (${entry.durationMs}ms)"
                            } else {
                                ""
                            }
                            "${entry.time} [$status] ${entry.title}$duration\n${entry.detail}"
                        }
                    }
                }
            }
        }
    }

    protected fun record(
        title: String,
        detail: String,
        success: Boolean,
        durationMs: Long,
    ) {
        viewModel.record(pageKey, title, detail, success, durationMs)
    }

    protected fun recordCallback(title: String, detail: String, success: Boolean = true) {
        viewModel.recordCallback(pageKey, title, detail, success)
    }

    protected open fun onConnectionStateChanged(
        ready: Boolean,
        state: SystemPermissionConnectionState,
    ) = Unit

    protected fun runOperation(
        title: String,
        onSuccess: (Any?) -> Unit = {},
        onFailure: (Throwable) -> Unit = {},
        block: suspend () -> Any?,
    ) {
        if (!ensureReady(title)) {
            return
        }

        viewLifecycleOwner.lifecycleScope.launch {
            val started = SystemClock.elapsedRealtime()
            try {
                val result = withContext(Dispatchers.IO) { block() }
                val duration = SystemClock.elapsedRealtime() - started
                record(title, formatResult(result), true, duration)
                onSuccess(result)
            } catch (error: Throwable) {
                val duration = SystemClock.elapsedRealtime() - started
                record(title, formatError(error), false, duration)
                toast(formatError(error))
                onFailure(error)
            }
        }
    }

    protected fun confirmAndRun(
        title: String,
        message: String,
        onSuccess: (Any?) -> Unit = {},
        block: suspend () -> Any?,
    ) {
        AlertDialog.Builder(requireContext())
            .setTitle("确认 $title")
            .setMessage(message)
            .setNegativeButton("取消", null)
            .setPositiveButton("确认执行") { _, _ ->
                runOperation(title = title, onSuccess = onSuccess, block = block)
            }
            .show()
    }

    protected fun ensureReady(title: String): Boolean {
        if (SystemPermissionClient.isReady) {
            return true
        }
        val detail = "客户端未就绪，请先在连接页完成初始化"
        record(title, detail, false, 0L)
        toast(detail)
        return false
    }

    protected fun setButtonsEnabled(root: View, enabled: Boolean) {
        fun visit(view: View) {
            when (view) {
                is MaterialButton -> view.isEnabled = enabled
                is MaterialSwitch -> view.isEnabled = enabled
                is android.view.ViewGroup -> {
                    for (index in 0 until view.childCount) {
                        visit(view.getChildAt(index))
                    }
                }
            }
        }
        visit(root)
    }

    protected fun toast(message: String) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
    }

    protected fun formatResult(value: Any?): String {
        return when (value) {
            null -> "null"
            is Unit -> "success"
            is Array<*> -> value.joinToString()
            is Iterable<*> -> value.joinToString()
            else -> value.toString()
        }
    }

    protected fun formatError(error: Throwable): String {
        val message = error.message?.takeIf { it.isNotBlank() } ?: error.javaClass.simpleName
        return "${error.javaClass.simpleName}: $message"
    }
}
