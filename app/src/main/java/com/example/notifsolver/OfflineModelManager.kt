package com.example.notifsolver

import android.content.Context
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request

sealed interface OfflineDownloadState {
  data object Idle : OfflineDownloadState

  data class Downloading(
    val modelId: String,
    val bytesRead: Long,
    val totalBytes: Long,
    val bytesPerSecond: Long,
  ) : OfflineDownloadState

  data class Error(
    val modelId: String,
    val message: String,
  ) : OfflineDownloadState
}

object OfflineModelManager {
  private const val MIN_VALID_MODEL_BYTES = 50L * 1024L * 1024L
  private const val STORAGE_SAFETY_MARGIN_BYTES = 150L * 1024L * 1024L

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val downloadClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .followRedirects(true)
      .followSslRedirects(true)
      .retryOnConnectionFailure(true)
      .connectTimeout(30, TimeUnit.SECONDS)
      .readTimeout(60, TimeUnit.SECONDS)
      .writeTimeout(30, TimeUnit.SECONDS)
      .build()
  }

  private val _downloadState = MutableStateFlow<OfflineDownloadState>(OfflineDownloadState.Idle)
  val downloadState: StateFlow<OfflineDownloadState> = _downloadState.asStateFlow()

  private val _downloadedModelIds = MutableStateFlow<Set<String>>(emptySet())
  val downloadedModelIds: StateFlow<Set<String>> = _downloadedModelIds.asStateFlow()

  @Volatile private var activeJob: Job? = null
  @Volatile private var activeCall: Call? = null

  fun refreshDownloadedModels(context: Context) {
    val appContext = context.applicationContext
    val readyIds =
      OfflineModelCatalog.models
        .filter { isModelDownloaded(appContext, it) }
        .map { it.id }
        .toSet()
    _downloadedModelIds.value = readyIds
  }

  fun isModelDownloaded(context: Context, model: OfflineModelSpec): Boolean {
    val file = OfflineModelCatalog.modelFile(context, model)
    return file.exists() && file.isFile && file.length() >= MIN_VALID_MODEL_BYTES
  }

  fun downloadedFileSizeBytes(context: Context, model: OfflineModelSpec): Long {
    val file = OfflineModelCatalog.modelFile(context, model)
    return if (file.exists() && file.isFile) file.length() else 0L
  }

  fun startDownload(context: Context, model: OfflineModelSpec) {
    val appContext = context.applicationContext
    if (_downloadState.value is OfflineDownloadState.Downloading) return

    refreshDownloadedModels(appContext)
    if (isModelDownloaded(appContext, model)) {
      _downloadState.value = OfflineDownloadState.Idle
      return
    }

    val resourceInfo = OfflineModelCatalog.inspectDevice(appContext)
    if (!resourceInfo.isAbiSupported) {
      _downloadState.value =
        OfflineDownloadState.Error(
          modelId = model.id,
          message = "Perangkat ini tidak mendukung arsitektur ARM64/x86_64 untuk AI Offline.",
        )
      return
    }

    val requiredSpace = model.approxBytes + STORAGE_SAFETY_MARGIN_BYTES
    if (resourceInfo.availableStorageBytes < requiredSpace) {
      val needMb = (requiredSpace / (1024 * 1024))
      _downloadState.value =
        OfflineDownloadState.Error(
          modelId = model.id,
          message = "Penyimpanan internal penuh. Sediakan minimal ${needMb} MB ruang kosong.",
        )
      return
    }

    activeJob =
      scope.launch {
        _downloadState.value =
          OfflineDownloadState.Downloading(
            modelId = model.id,
            bytesRead = 0L,
            totalBytes = model.approxBytes,
            bytesPerSecond = 0L,
          )

        val modelsDir = OfflineModelCatalog.modelsDir(appContext)
        if (!modelsDir.exists()) {
          modelsDir.mkdirs()
        }

        val targetFile = OfflineModelCatalog.modelFile(appContext, model)
        val partFile = OfflineModelCatalog.partialFile(appContext, model)
        if (partFile.exists()) {
          partFile.delete()
        }

        val request =
          Request.Builder()
            .url(model.downloadUrl)
            .addHeader("User-Agent", "AcodeTerminal/1.5 Android")
            .get()
            .build()

        val call = downloadClient.newCall(request)
        activeCall = call

        try {
          call.execute().use { response ->
            if (!response.isSuccessful) {
              throw IOException("Server gagal merespons (HTTP ${response.code}).")
            }
            val body = response.body ?: throw IOException("File model kosong dari server.")
            val contentLength = body.contentLength().takeIf { it > 0L } ?: model.approxBytes

            body.byteStream().use { input ->
              FileOutputStream(partFile).use { output ->
                val buffer = ByteArray(64 * 1024)
                var downloaded = 0L
                var lastEmitTimeMs = System.currentTimeMillis()
                var bytesSinceEmit = 0L

                while (true) {
                  val read = input.read(buffer)
                  if (read == -1) break
                  output.write(buffer, 0, read)
                  downloaded += read
                  bytesSinceEmit += read

                  val nowMs = System.currentTimeMillis()
                  val elapsedMs = nowMs - lastEmitTimeMs
                  if (elapsedMs >= 250L) {
                    val speed = (bytesSinceEmit * 1000L) / elapsedMs.coerceAtLeast(1L)
                    _downloadState.value =
                      OfflineDownloadState.Downloading(
                        modelId = model.id,
                        bytesRead = downloaded,
                        totalBytes = contentLength.coerceAtLeast(downloaded),
                        bytesPerSecond = speed,
                      )
                    lastEmitTimeMs = nowMs
                    bytesSinceEmit = 0L
                  }
                }
                output.flush()

                if (downloaded < MIN_VALID_MODEL_BYTES) {
                  throw IOException("Unduhan tidak lengkap. Periksa koneksi internet Anda.")
                }
              }
            }
          }

          if (targetFile.exists()) {
            targetFile.delete()
          }
          if (!partFile.renameTo(targetFile)) {
            partFile.copyTo(targetFile, overwrite = true)
            partFile.delete()
          }

          refreshDownloadedModels(appContext)
          _downloadState.value = OfflineDownloadState.Idle
        } catch (e: CancellationException) {
          partFile.delete()
          _downloadState.value = OfflineDownloadState.Idle
        } catch (e: Exception) {
          partFile.delete()
          val friendlyMsg =
            when {
              call.isCanceled() -> {
                _downloadState.value = OfflineDownloadState.Idle
                return@launch
              }
              e.message?.contains("Unable to resolve host", ignoreCase = true) == true ||
                e is java.net.UnknownHostException ->
                "Tidak ada koneksi internet atau DNS diblokir saat mengunduh model."
              e is java.net.SocketTimeoutException ->
                "Koneksi timeout saat mengunduh model. Coba lagi di jaringan yang stabil."
              else -> e.message ?: "Gagal mengunduh model AI offline."
            }
          _downloadState.value = OfflineDownloadState.Error(modelId = model.id, message = friendlyMsg)
        } finally {
          activeCall = null
          activeJob = null
        }
      }
  }

  fun cancelDownload(context: Context) {
    val current = _downloadState.value as? OfflineDownloadState.Downloading
    activeCall?.cancel()
    activeJob?.cancel()
    if (current != null) {
      val model = OfflineModelCatalog.findById(current.modelId)
      OfflineModelCatalog.partialFile(context, model).delete()
    }
    _downloadState.value = OfflineDownloadState.Idle
  }

  fun clearDownloadError() {
    if (_downloadState.value is OfflineDownloadState.Error) {
      _downloadState.value = OfflineDownloadState.Idle
    }
  }

  suspend fun deleteModel(context: Context, model: OfflineModelSpec) {
    val appContext = context.applicationContext
    val current = _downloadState.value
    if (current is OfflineDownloadState.Downloading && current.modelId == model.id) {
      cancelDownload(appContext)
    }
    OfflineSolverEngine.unloadIfMatching(OfflineModelCatalog.modelFile(appContext, model).absolutePath)
    OfflineModelCatalog.modelFile(appContext, model).delete()
    OfflineModelCatalog.partialFile(appContext, model).delete()
    refreshDownloadedModels(appContext)
  }
}
