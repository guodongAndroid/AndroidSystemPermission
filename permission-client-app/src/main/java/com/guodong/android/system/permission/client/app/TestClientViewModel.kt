package com.guodong.android.system.permission.client.app

import androidx.lifecycle.ViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

data class OperationLogEntry(
    val id: Long,
    val time: String,
    val title: String,
    val success: Boolean,
    val detail: String,
    val durationMs: Long,
)

class TestClientViewModel : ViewModel() {

    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
    private val _logs = MutableStateFlow<Map<String, List<OperationLogEntry>>>(emptyMap())
    private var nextId = 1L

    val logs: StateFlow<Map<String, List<OperationLogEntry>>> = _logs.asStateFlow()

    fun record(
        pageKey: String,
        title: String,
        detail: String,
        success: Boolean,
        durationMs: Long,
    ) {
        val entry = OperationLogEntry(
            id = nextId++,
            time = timeFormat.format(Date()),
            title = title,
            success = success,
            detail = detail,
            durationMs = durationMs,
        )
        val current = _logs.value[pageKey].orEmpty()
        _logs.value = _logs.value + (pageKey to (listOf(entry) + current).take(MAX_LOG_ENTRIES))
    }

    fun recordCallback(
        pageKey: String,
        title: String,
        detail: String,
        success: Boolean = true,
    ) {
        record(pageKey, title, detail, success, 0L)
    }

    fun clearLogs(pageKey: String) {
        _logs.value = _logs.value + (pageKey to emptyList())
    }

    fun logsFor(pageKey: String) = logs.map { it[pageKey].orEmpty() }

    fun formatLogs(pageKey: String): String {
        return _logs.value[pageKey].orEmpty().joinToString(separator = "\n\n") { entry ->
            val status = if (entry.success) "PASS" else "FAIL"
            val duration = if (entry.durationMs > 0) " (${entry.durationMs}ms)" else ""
            "${entry.time} [$status] ${entry.title}$duration\n${entry.detail}"
        }
    }

    private companion object {
        const val MAX_LOG_ENTRIES = 300
    }
}
