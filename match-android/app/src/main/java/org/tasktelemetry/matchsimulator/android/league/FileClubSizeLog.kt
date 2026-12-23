package org.tasktelemetry.matchsimulator.android.league

import android.util.Log
import java.io.File

class FileClubSizeLog(
    private val file: File,
    private val header: String,
) : ClubSizeLog {

    override fun record(rows: List<String>) {
        if (rows.isEmpty()) {
            return
        }
        try {
            appendToTheFile(rows)
        } catch (failure: Exception) {
            Log.w(TAG, failureMessage(failure))
        }
    }

    private fun appendToTheFile(rows: List<String>) {
        val directory = file.parentFile
        directory?.mkdirs()
        val lines = if (file.exists()) rows else listOf(header) + rows
        val text = lines.joinToString(separator = "") { line -> line + LINE_END }
        file.appendText(text)
    }

    private fun failureMessage(failure: Exception): String {
        val reason = failure.message ?: failure.javaClass.simpleName
        return "club size log not written to $file: $reason"
    }

    private companion object {
        const val TAG = "ClubSizeLog"
        const val LINE_END = "\n"
    }
}
