package fr.local.ps4server

import android.app.*
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.net.wifi.WifiManager
import androidx.core.app.NotificationCompat
import fi.iki.elonen.NanoHTTPD
import java.io.File
import java.net.URLConnection
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class ServerService : Service() {
    companion object {
        const val PORT = 8000
        const val ACTION_START = "fr.local.ps4server.START"
        const val ACTION_REFRESH = "fr.local.ps4server.REFRESH"
        const val ACTION_STOP = "fr.local.ps4server.STOP"
    }

    private var server: NanoHTTPD? = null
    private lateinit var siteRoot: File
    private var cpuLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var watchdog: java.util.concurrent.ScheduledExecutorService? = null
    @Volatile private var stopping = false

    override fun onCreate() {
        super.onCreate()
        siteRoot = File(filesDir, "site")
        stopping = false
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            // Close the listening socket immediately before stopping the service.
            stopping = true
            watchdog?.shutdownNow()
            watchdog = null
            server?.stop()
            server = null
            getSharedPreferences("afterglow", MODE_PRIVATE).edit().putBoolean("server_running", false).apply()
            releaseRuntimeLocks()
            if (Build.VERSION.SDK_INT >= 24) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
            stopSelf(startId)
            return START_NOT_STICKY
        }

        val channel = "ps4_local_server"
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(channel, "Afterglow", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val notification = NotificationCompat.Builder(this, channel)
            .setContentTitle("Afterglow")
            .setContentText("Serveur HTTP actif sur le port $PORT")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .build()
        try {
            startForeground(1, notification)
            acquireRuntimeLocks()

            // Refresh bundled web assets on every start so an app update cannot
            // leave an older cached payload or exploit page in filesDir.
            installAssets(overwrite = true)
            if (server?.isAlive != true) startHttpServer()
            if (server?.isAlive != true || !isHttpResponsive()) {
                throw IllegalStateException("Le serveur HTTP n'a pas répondu au contrôle de démarrage")
            }
            startWatchdog()
            getSharedPreferences("afterglow", MODE_PRIVATE).edit().putBoolean("server_running", true).apply()
        } catch (e: Exception) {
            server?.stop()
            server = null
            getSharedPreferences("afterglow", MODE_PRIVATE).edit().putBoolean("server_running", false).apply()
            releaseRuntimeLocks()
            if (Build.VERSION.SDK_INT >= 24) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
            stopSelf(startId)
        }
        return START_STICKY
    }

    // Keep the CPU and Wi-Fi radio awake while the user-started local server is active.
    // This improves reliability with the phone screen off; Android/OEM power policies may still vary.
    private fun acquireRuntimeLocks() {
        if (cpuLock?.isHeld != true) {
            val power = getSystemService(POWER_SERVICE) as PowerManager
            cpuLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Afterglow:LocalServer").apply {
                setReferenceCounted(false)
                acquire()
            }
        }
        if (wifiLock?.isHeld != true) {
            val wifi = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
            wifiLock = wifi.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "Afterglow:LocalServerWiFi").apply {
                setReferenceCounted(false)
                acquire()
            }
        }
    }

    private fun releaseRuntimeLocks() {
        try { if (wifiLock?.isHeld == true) wifiLock?.release() } catch (_: Exception) {}
        try { if (cpuLock?.isHeld == true) cpuLock?.release() } catch (_: Exception) {}
        wifiLock = null
        cpuLock = null
    }

    private fun installAssets(overwrite: Boolean) {
        if (!siteRoot.exists()) siteRoot.mkdirs()
        fun copyDir(assetPath: String, dest: File) {
            val children = assets.list(assetPath) ?: emptyArray()
            if (children.isEmpty()) {
                if (overwrite || !dest.exists()) {
                    assets.open(assetPath).use { input ->
                        dest.parentFile?.mkdirs()
                        dest.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                return
            }
            dest.mkdirs()
            for (child in children) copyDir("$assetPath/$child", File(dest, child))
        }
        copyDir("site", siteRoot)
    }

    // Check an actual HTTP response, not only NanoHTTPD's thread state.
    // A listener can remain alive while its socket or request handling is unusable.
    private fun isHttpResponsive(): Boolean {
        val connection = URL("http://127.0.0.1:$PORT/index.html").openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 3000
            connection.readTimeout = 3000
            connection.useCaches = false
            connection.instanceFollowRedirects = false
            connection.responseCode == HttpURLConnection.HTTP_OK
        } catch (_: Exception) {
            false
        } finally {
            connection.disconnect()
        }
    }

    // Monitor the real HTTP listener; the foreground-service flag alone is insufficient.
    // If the listener dies while Android keeps this service alive, recreate it automatically.
    private fun startWatchdog() {
        watchdog?.shutdownNow()
        watchdog = Executors.newSingleThreadScheduledExecutor { runnable ->
            Thread(runnable, "Afterglow-HTTP-watchdog").apply { isDaemon = true }
        }.also { executor ->
            executor.scheduleWithFixedDelay({
                if (stopping) return@scheduleWithFixedDelay
                try {
                    if (server?.isAlive != true || !isHttpResponsive()) {
                        synchronized(this) {
                            if (!stopping && (server?.isAlive != true || !isHttpResponsive())) {
                                try { server?.stop() } catch (_: Exception) {}
                                server = null
                                startHttpServer()
                                if (server?.isAlive != true || !isHttpResponsive()) {
                                    throw IllegalStateException("Le serveur HTTP ne répond toujours pas")
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                    // Keep the watchdog alive so a later pass can retry recovery.
                }
            }, 30, 30, TimeUnit.SECONDS)
        }
    }

    private fun startHttpServer() {
        server = object : NanoHTTPD(PORT) {
            override fun serve(session: IHTTPSession): Response {
                val requested = session.uri.trimStart('/').ifBlank { "index.html" }
                val target = File(siteRoot, requested).canonicalFile
                val base = siteRoot.canonicalFile
                if (target.path != base.path && !target.path.startsWith(base.path + File.separator)) {
                    return newFixedLengthResponse(Response.Status.FORBIDDEN, "text/plain", "Forbidden")
                }
                if (!target.isFile) {
                    return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Not found")
                }

                val mime = when (target.extension.lowercase()) {
                    "html", "htm" -> "text/html; charset=utf-8"
                    "js", "mjs" -> "text/javascript; charset=utf-8"
                    "css" -> "text/css; charset=utf-8"
                    "json", "map" -> "application/json"
                    "svg" -> "image/svg+xml"
                    "png" -> "image/png"
                    "jpg", "jpeg" -> "image/jpeg"
                    "gif" -> "image/gif"
                    "ico" -> "image/x-icon"
                    "bin", "iso" -> "application/octet-stream"
                    else -> URLConnection.guessContentTypeFromName(target.name) ?: "application/octet-stream"
                }
                val response = newChunkedResponse(Response.Status.OK, mime, target.inputStream())
                val isImage = target.extension.lowercase() in setOf("png", "jpg", "jpeg", "gif", "webp", "ico")
                response.addHeader("Cache-Control", if (isImage) "public, max-age=604800" else "no-store, must-revalidate")
                if (!isImage) {
                    response.addHeader("Pragma", "no-cache")
                    response.addHeader("Expires", "0")
                }
                response.addHeader("X-Content-Type-Options", "nosniff")
                return response
            }
        }.also { it.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false) }
    }

    override fun onDestroy() {
        stopping = true
        watchdog?.shutdownNow()
        watchdog = null
        server?.stop()
        server = null
        getSharedPreferences("afterglow", MODE_PRIVATE).edit().putBoolean("server_running", false).apply()
        releaseRuntimeLocks()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
