package com.example.util

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight local crash recorder so crashes on physical devices without adb
 * can be displayed on the next launch with a copyable stack trace.
 */
object CrashLogStore {
    private const val PREFS_NAME = "credpix_crash_log"
    private const val KEY_REPORT = "last_crash_report"
    private const val TAG = "CredPixCrashGuard"
    private const val MAX_STACK_LINES = 22

    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            val appContext = context.applicationContext
            val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                try {
                    save(appContext, thread.name, throwable)
                } catch (e: Throwable) {
                    Log.e(TAG, "Failed to persist crash report", e)
                }
                previousHandler?.uncaughtException(thread, throwable)
            }
            installed = true
        }
    }

    fun save(context: Context, threadName: String, throwable: Throwable) {
        val report = formatReport(threadName, throwable)
        Log.e(TAG, report)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_REPORT, report)
            .commit()
    }

    fun read(context: Context): String? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_REPORT, null)
            ?.takeIf { it.isNotBlank() }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_REPORT)
            .commit()
    }

    private fun formatReport(threadName: String, throwable: Throwable): String {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val traceLines = sw.toString()
            .lineSequence()
            .take(MAX_STACK_LINES)
            .joinToString("\n")
        return buildString {
            appendLine("CredPix v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})")
            appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) • ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Data: $timestamp • Thread: $threadName")
            appendLine("Erro: ${throwable.javaClass.name}: ${throwable.message ?: "sem mensagem"}")
            appendLine()
            append(traceLines)
        }.take(4000)
    }
}
