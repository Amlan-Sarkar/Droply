package com.droply.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.util.Log
import com.droply.app.data.DownloadTracker
import com.droply.app.data.DroplyPreferences
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DroplyApplication : Application() {

    companion object {
        const val CHANNEL_ID = "droply_downloads_channel"
        private const val TAG = "DroplyApplication"
        var initError: String? = null
    }

    override fun onCreate() {
        super.onCreate()
        installCrashHandler()
        DroplyPreferences.init(this)
        DownloadTracker.init(this)
        initDownloadEngines()
        createNotificationChannel()
    }

    private fun installCrashHandler() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val trace = Log.getStackTraceString(throwable)
                Log.e(TAG, "Uncaught exception on ${thread.name}: $trace")
                val intent = android.content.Intent(this, CrashReportActivity::class.java).apply {
                    addFlags(
                        android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                            android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
                    )
                    putExtra(CrashReportActivity.EXTRA_TRACE, "${throwable::class.java.name}: ${throwable.message}\n\n$trace")
                }
                startActivity(intent)
                android.os.Process.killProcess(android.os.Process.myPid())
                kotlin.system.exitProcess(10)
            } catch (_: Throwable) {
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    private fun initDownloadEngines() {
        try {
            val tmpDir = java.io.File(cacheDir, "tmp").apply { mkdirs() }
            try {
                android.system.Os.setenv("TMPDIR", tmpDir.absolutePath, true)
                android.system.Os.setenv("TEMP", tmpDir.absolutePath, true)
                android.system.Os.setenv("TMP", tmpDir.absolutePath, true)
            } catch (envErr: Throwable) {
                Log.w(TAG, "Failed setting TMPDIR env: ${envErr.message}")
            }

            YoutubeDL.getInstance().init(this)
            Log.i(TAG, "YoutubeDL engine initialized.")

            FFmpeg.getInstance().init(this)
            Log.i(TAG, "Embedded FFmpeg engine initialized.")

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val prefs = getSharedPreferences("droply_engine_prefs", MODE_PRIVATE)
                    val lastCheck = prefs.getLong("last_ytdlp_check_ms", 0L)
                    val now = System.currentTimeMillis()
                    if (now - lastCheck >= 24L * 60L * 60L * 1000L) {
                        val useNightly = DroplyPreferences.settings.value.engineChannel == "nightly"
                        val channel = if (useNightly) YoutubeDL.UpdateChannel._NIGHTLY else YoutubeDL.UpdateChannel._STABLE
                        val status = YoutubeDL.getInstance().updateYoutubeDL(this@DroplyApplication, channel)
                        prefs.edit().putLong("last_ytdlp_check_ms", now).apply()
                        Log.i(TAG, "yt-dlp core background update status: $status")
                    }
                } catch (updateErr: Throwable) {
                    Log.w(TAG, "yt-dlp background update check: ${updateErr.message}")
                }
            }
        } catch (e: Throwable) {
            initError = e.message ?: e.toString()
            Log.e(TAG, "Failed to initialize embedded download engine: ${e.message}", e)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = getString(R.string.notification_channel_name)
            val descriptionText = getString(R.string.notification_channel_desc)
            val channel = NotificationChannel(CHANNEL_ID, name, NotificationManager.IMPORTANCE_LOW).apply {
                description = descriptionText
                setShowBadge(false)
            }
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager?.createNotificationChannel(channel)
        }
    }
}
