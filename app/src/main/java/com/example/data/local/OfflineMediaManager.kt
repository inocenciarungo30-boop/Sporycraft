package com.example.data.local

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import com.example.model.AudioTrack
import com.example.model.DownloadedTrack
import com.example.model.SourceType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class OfflineMediaManager(
    context: Context,
    private val dao: SonoraDao
) {
    private val appContext = context.applicationContext
    private val offlineDir: File by lazy {
        File(appContext.filesDir, "offline_audio").apply { mkdirs() }
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress.asStateFlow()

    private val _isDeviceOnline = MutableStateFlow(checkConnectivityNow())
    val isDeviceOnline: StateFlow<Boolean> = _isDeviceOnline.asStateFlow()

    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    init {
        registerNetworkObserver()
    }

    val downloadedTracksFlow: Flow<List<DownloadedTrack>> =
        dao.observeDownloadedTracks().map { entities ->
            entities.map { it.toModel() }
        }

    fun startObservingNetwork() {
        _isDeviceOnline.value = checkConnectivityNow()
    }

    fun isWifiConnected(): Boolean {
        return runCatching {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        }.getOrDefault(true)
    }

    private fun checkConnectivityNow(): Boolean {
        return runCatching {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }

    private fun registerNetworkObserver() {
        runCatching {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    _isDeviceOnline.value = true
                }

                override fun onLost(network: Network) {
                    _isDeviceOnline.value = checkConnectivityNow()
                }
            }
            networkCallback = callback
            cm.registerDefaultNetworkCallback(callback)
        }
    }

    fun release() {
        runCatching {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            networkCallback?.let { cm?.unregisterNetworkCallback(it) }
        }
    }

    suspend fun resolvePlayableAudioUrl(track: AudioTrack): String {
        if (track.sourceType == SourceType.LOCAL || track.audioUrl.startsWith("content://") || track.audioUrl.startsWith("file://")) {
            return track.audioUrl
        }
        val cached = dao.getDownloadedTrack(track.firestoreDocId)
        if (cached != null) {
            val file = File(cached.localFilePath)
            if (file.exists() && file.length() > 1024L) {
                return Uri.fromFile(file).toString()
            }
        }
        return track.audioUrl
    }

    suspend fun isTrackDownloaded(trackDocId: String): Boolean {
        val entity = dao.getDownloadedTrack(trackDocId) ?: return false
        val file = File(entity.localFilePath)
        return file.exists() && file.length() > 1024L
    }

    suspend fun downloadTrack(track: AudioTrack): Result<DownloadedTrack> = withContext(Dispatchers.IO) {
        val docId = track.firestoreDocId
        if (!track.audioUrl.startsWith("http", ignoreCase = true)) {
            return@withContext Result.failure(IllegalArgumentException("Faixa local já está disponível offline."))
        }

        val existing = dao.getDownloadedTrack(docId)
        if (existing != null) {
            val file = File(existing.localFilePath)
            if (file.exists() && file.length() > 1024L) {
                return@withContext Result.success(existing.toModel())
            }
        }

        val targetFile = File(offlineDir, "$docId.audio")
        val tempFile = File(offlineDir, "$docId.part")

        return@withContext try {
            _downloadProgress.update { it + (docId to 0.02f) }

            val downloadedBytes = performDownload(track.audioUrl, tempFile, docId)
                ?: if (track.audioUrl.contains("api.audius.co")) {
                    val fallbackUrl = track.audioUrl.replace("https://api.audius.co", "https://discoveryprovider.audius.co")
                    performDownload(fallbackUrl, tempFile, docId)
                } else {
                    null
                }

            if (downloadedBytes == null || downloadedBytes <= 1024L) {
                tempFile.delete()
                throw IllegalStateException("Não foi possível baixar o áudio desta faixa.")
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }

            val entity = DownloadedTrackEntity(
                trackId = docId,
                title = track.title.take(200).ifBlank { "Sem título" },
                artist = track.artist.take(150).ifBlank { "Artista" },
                album = track.album.take(150),
                artworkUrl = track.artworkUrl.take(600),
                remoteAudioUrl = track.audioUrl.take(1000),
                localFilePath = targetFile.absolutePath,
                durationMs = track.durationMs,
                sourceType = track.sourceType.name,
                genre = track.genre.take(80),
                fileSizeBytes = targetFile.length(),
                downloadedAtMs = System.currentTimeMillis()
            )
            dao.insertDownloadedTrack(entity)
            _downloadProgress.update { it - docId }
            Result.success(entity.toModel())
        } catch (e: CancellationException) {
            tempFile.delete()
            _downloadProgress.update { it - docId }
            throw e
        } catch (e: Exception) {
            tempFile.delete()
            _downloadProgress.update { it - docId }
            Result.failure(e)
        }
    }

    private fun performDownload(url: String, destFile: File, docId: String): Long? {
        return runCatching {
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body ?: return@use null
                val contentLength = body.contentLength()
                var totalRead = 0L
                val buffer = ByteArray(16 * 1024)
                body.byteStream().use { input ->
                    FileOutputStream(destFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            totalRead += read
                            val ratio = if (contentLength > 0L) {
                                (totalRead.toFloat() / contentLength.toFloat()).coerceIn(0.05f, 0.99f)
                            } else {
                                0.5f
                            }
                            _downloadProgress.update { it + (docId to ratio) }
                        }
                        output.flush()
                    }
                }
                totalRead
            }
        }.getOrNull()
    }

    suspend fun removeDownloadedTrack(trackDocId: String) = withContext(Dispatchers.IO) {
        val entity = dao.getDownloadedTrack(trackDocId)
        if (entity != null) {
            runCatching { File(entity.localFilePath).delete() }
        }
        File(offlineDir, "$trackDocId.audio").delete()
        dao.deleteDownloadedTrack(trackDocId)
    }

    suspend fun clearAllDownloads() = withContext(Dispatchers.IO) {
        offlineDir.listFiles()?.forEach { runCatching { it.delete() } }
        dao.clearDownloadedTracks()
        val playlists = dao.observePlaylists()
        // Callers update playlist offline flags via repository as needed
        Unit
    }
}
