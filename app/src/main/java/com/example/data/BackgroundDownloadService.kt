package com.example.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class BackgroundDownloadService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = mutableMapOf<String, Job>()
    private var observerJob: Job? = null

    private val downloader: MediaFireDownloader by lazy {
        DownloadCoordinator.getDownloader(applicationContext)
    }

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> {
                val packId = intent.getStringExtra(EXTRA_PACK_ID).orEmpty()
                if (packId.isNotEmpty()) {
                    activeJobs.remove(packId)?.cancel()
                    downloader.cancelDownload(packId)
                }
                if (activeJobs.isEmpty()) {
                    stopForegroundAndSelf()
                }
                return START_NOT_STICKY
            }

            ACTION_START_PACK -> {
                val packId = intent.getStringExtra(EXTRA_PACK_ID) ?: return START_NOT_STICKY
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Gói mod"
                val fileName = intent.getStringExtra(EXTRA_FILE_NAME) ?: "mod.zip"
                val url = intent.getStringExtra(EXTRA_URL) ?: return START_NOT_STICKY
                val autoResolve = intent.getBooleanExtra(EXTRA_AUTO_RESOLVE, true)

                promoteForeground(packId, fileName, -1, 0L, -1L)
                startPackJob(
                    SkinPackItem(
                        id = packId,
                        title = title,
                        heroName = "",
                        category = ModCategoryKey.SKIN_LQ,
                        downloadUrl = url,
                        displayUrl = url,
                        fileName = fileName,
                        versionTag = "",
                        description = ""
                    ),
                    autoResolve = autoResolve
                )
            }

            ACTION_START_DIRECT -> {
                val packId = intent.getStringExtra(EXTRA_PACK_ID) ?: return START_NOT_STICKY
                val fileName = intent.getStringExtra(EXTRA_FILE_NAME) ?: "mod.tar"
                val directUrl = intent.getStringExtra(EXTRA_URL) ?: return START_NOT_STICKY
                val fallbackUrl = intent.getStringExtra(EXTRA_FALLBACK_URL) ?: directUrl
                val cookie = intent.getStringExtra(EXTRA_COOKIE)
                val userAgent = intent.getStringExtra(EXTRA_USER_AGENT)

                promoteForeground(packId, fileName, -1, 0L, -1L)
                startDirectJob(packId, fileName, directUrl, fallbackUrl, cookie, userAgent)
            }
        }
        return START_NOT_STICKY
    }

    private fun startPackJob(pack: SkinPackItem, autoResolve: Boolean) {
        observeProgress()
        activeJobs.remove(pack.id)?.cancel()
        activeJobs[pack.id] = serviceScope.launch {
            val res = downloader.downloadPack(pack, autoResolve)
            res.onSuccess { completed ->
                val ds = SettingsDataStore(applicationContext)
                ds.markPackDownloaded(pack.id)
                if (completed.fileName.equals(LqEnvironmentBridge.MOD_TAR_FILENAME, ignoreCase = true) ||
                    pack.id == "fix_auto_pro_mod_tar"
                ) {
                    ds.setModTarUri(completed.contentUri?.toString())
                }
                postResultNotification(
                    title = "Tải xong: ${completed.fileName}",
                    body = "Đã lưu tại ${completed.savedPathLabel}",
                    notifId = NOTIFICATION_DONE_ID
                )
            }.onFailure { err ->
                if (err !is kotlinx.coroutines.CancellationException &&
                    err.message?.contains("Canceled", ignoreCase = true) != true
                ) {
                    postResultNotification(
                        title = "Tải thất bại: ${pack.fileName}",
                        body = err.localizedMessage ?: "Không thể tải tệp.",
                        notifId = NOTIFICATION_DONE_ID
                    )
                }
            }
            activeJobs.remove(pack.id)
            if (activeJobs.isEmpty()) {
                stopForegroundAndSelf()
            }
        }
    }

    private fun startDirectJob(
        packId: String,
        fileName: String,
        directUrl: String,
        fallbackUrl: String,
        cookie: String?,
        userAgent: String?
    ) {
        observeProgress()
        activeJobs.remove(packId)?.cancel()
        activeJobs[packId] = serviceScope.launch {
            val res = downloader.downloadDirectUrlToDownloads(
                packId = packId,
                fileName = fileName,
                directUrl = directUrl,
                fallbackPageUrl = fallbackUrl,
                cookieHeader = cookie,
                userAgent = userAgent
            )
            res.onSuccess { completed ->
                val ds = SettingsDataStore(applicationContext)
                ds.markPackDownloaded(packId)
                if (fileName.equals(LqEnvironmentBridge.MOD_TAR_FILENAME, ignoreCase = true) ||
                    packId == "fix_auto_pro_mod_tar"
                ) {
                    ds.setModTarUri(completed.contentUri?.toString())
                }
                postResultNotification(
                    title = "Tải xong: ${completed.fileName}",
                    body = "Mở Pro Mod Skin để tự động giải nén vào game.",
                    notifId = NOTIFICATION_DONE_ID
                )
            }.onFailure { err ->
                if (err !is kotlinx.coroutines.CancellationException &&
                    err.message?.contains("Canceled", ignoreCase = true) != true
                ) {
                    postResultNotification(
                        title = "Tải thất bại: $fileName",
                        body = err.localizedMessage ?: "Không thể tải tệp.",
                        notifId = NOTIFICATION_DONE_ID
                    )
                }
            }
            activeJobs.remove(packId)
            if (activeJobs.isEmpty()) {
                stopForegroundAndSelf()
            }
        }
    }

    private fun observeProgress() {
        if (observerJob != null) return
        var lastNotifMs = 0L
        var lastPercent = -2
        observerJob = serviceScope.launch {
            downloader.states.collectLatest { map ->
                val active = map.values.firstOrNull {
                    it is DownloadState.Downloading || it is DownloadState.Resolving
                }
                val now = System.currentTimeMillis()
                when (active) {
                    is DownloadState.Downloading -> {
                        if (active.progressPercent != lastPercent || now - lastNotifMs >= 450L) {
                            lastPercent = active.progressPercent
                            lastNotifMs = now
                            updateNotification(
                                packId = active.packId,
                                fileName = active.fileName.ifBlank { "Tệp mod" },
                                percent = active.progressPercent,
                                downloaded = active.downloadedBytes,
                                total = active.totalBytes
                            )
                        }
                    }
                    is DownloadState.Resolving -> {
                        if (now - lastNotifMs >= 450L) {
                            lastNotifMs = now
                            updateNotification(
                                packId = active.packId,
                                fileName = active.fileName.ifBlank { "Tệp mod" },
                                percent = -1,
                                downloaded = 0L,
                                total = -1L
                            )
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun promoteForeground(
        packId: String,
        fileName: String,
        percent: Int,
        downloaded: Long,
        total: Long
    ) {
        val notification = buildProgressNotification(packId, fileName, percent, downloaded, total)
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgType)
    }

    private fun updateNotification(
        packId: String,
        fileName: String,
        percent: Int,
        downloaded: Long,
        total: Long
    ) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(
            NOTIFICATION_ID,
            buildProgressNotification(packId, fileName, percent, downloaded, total)
        )
    }

    private fun buildProgressNotification(
        packId: String,
        fileName: String,
        percent: Int,
        downloaded: Long,
        total: Long
    ): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cancelIntent = PendingIntent.getService(
            this,
            packId.hashCode(),
            Intent(this, BackgroundDownloadService::class.java).apply {
                action = ACTION_CANCEL
                putExtra(EXTRA_PACK_ID, packId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = if (percent >= 0) {
            "$percent% • ${formatCompactSize(downloaded)}" +
                if (total > 0L) " / ${formatCompactSize(total)}" else ""
        } else {
            "Đang tải chạy ngầm... ${formatCompactSize(downloaded)}"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("Đang tải: $fileName")
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .setProgress(100, percent.coerceIn(0, 100), percent < 0)
            .addAction(0, "Hủy", cancelIntent)
            .build()
    }

    private fun postResultNotification(title: String, body: String, notifId: Int) {
        val openAppIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .build()
        nm.notify(notifId, notif)
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Tải gói mod chạy ngầm",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Hiển thị tiến độ tải tệp mod và mod.tar chạy ngầm"
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun stopForegroundAndSelf() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun formatCompactSize(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024.0) {
            String.format(Locale.US, "%.2f GB", mb / 1024.0)
        } else {
            String.format(Locale.US, "%.1f MB", mb)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "pro_mod_background_downloads"
        private const val NOTIFICATION_ID = 7001
        private const val NOTIFICATION_DONE_ID = 7002

        private const val ACTION_START_PACK = "com.example.action.START_PACK_DOWNLOAD"
        private const val ACTION_START_DIRECT = "com.example.action.START_DIRECT_DOWNLOAD"
        private const val ACTION_CANCEL = "com.example.action.CANCEL_DOWNLOAD"

        private const val EXTRA_PACK_ID = "pack_id"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_FILE_NAME = "file_name"
        private const val EXTRA_URL = "url"
        private const val EXTRA_FALLBACK_URL = "fallback_url"
        private const val EXTRA_COOKIE = "cookie"
        private const val EXTRA_USER_AGENT = "user_agent"
        private const val EXTRA_AUTO_RESOLVE = "auto_resolve"

        fun enqueuePackDownload(
            context: Context,
            pack: SkinPackItem,
            autoResolve: Boolean
        ) {
            val intent = Intent(context, BackgroundDownloadService::class.java).apply {
                action = ACTION_START_PACK
                putExtra(EXTRA_PACK_ID, pack.id)
                putExtra(EXTRA_TITLE, pack.title)
                putExtra(EXTRA_FILE_NAME, pack.fileName)
                putExtra(EXTRA_URL, pack.downloadUrl)
                putExtra(EXTRA_AUTO_RESOLVE, autoResolve)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun enqueueDirectDownload(
            context: Context,
            packId: String,
            fileName: String,
            directUrl: String,
            fallbackUrl: String,
            cookie: String?,
            userAgent: String?
        ) {
            val intent = Intent(context, BackgroundDownloadService::class.java).apply {
                action = ACTION_START_DIRECT
                putExtra(EXTRA_PACK_ID, packId)
                putExtra(EXTRA_FILE_NAME, fileName)
                putExtra(EXTRA_URL, directUrl)
                putExtra(EXTRA_FALLBACK_URL, fallbackUrl)
                putExtra(EXTRA_COOKIE, cookie)
                putExtra(EXTRA_USER_AGENT, userAgent)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun cancelDownload(context: Context, packId: String) {
            val intent = Intent(context, BackgroundDownloadService::class.java).apply {
                action = ACTION_CANCEL
                putExtra(EXTRA_PACK_ID, packId)
            }
            context.startService(intent)
        }
    }
}
