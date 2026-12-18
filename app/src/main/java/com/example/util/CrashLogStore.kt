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
    private const val BACKUP_FILE = "last_crash.txt"
    private const val TAG = "CredPixCrashGuard"
    private const val MAX_STACK_LINES = 26

    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            val appContext = try {
                context.applicationContext ?: context
            } catch (_: Throwable) {
                context
            }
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
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_REPORT, report)
                .commit()
        } catch (_: Throwable) {
            // Fall through to file backup
        }
        try {
            context.filesDir.resolve(BACKUP_FILE).writeText(report)
        } catch (_: Throwable) {
            // Ignore secondary storage errors
        }
    }

    fun read(context: Context): String? {
        val fromPrefs = try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_REPORT, null)
                ?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        }
        if (fromPrefs != null) return fromPrefs
        return try {
            val file = context.filesDir.resolve(BACKUP_FILE)
            if (file.exists()) file.readText().takeIf { it.isNotBlank() } else null
        } catch (_: Throwable) {
            null
        }
    }

    fun clear(context: Context) {
        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_REPORT)
                .commit()
        } catch (_: Throwable) {
            // Ignore
        }
        try {
            val file = context.filesDir.resolve(BACKUP_FILE)
            if (file.exists()) file.delete()
        } catch (_: Throwable) {
            // Ignore
        }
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
