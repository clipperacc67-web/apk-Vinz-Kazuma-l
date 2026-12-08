package com.example.notifsolver

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.StatFs
import java.io.File

data class OfflineModelSpec(
  val id: String,
  val displayName: String,
  val badge: String,
  val fileName: String,
  val downloadUrl: String,
  val approxBytes: Long,
  val approxSizeLabel: String,
  val ramRequirementLabel: String,
  val description: String,
)

data class DeviceResourceInfo(
  val totalRamBytes: Long,
  val availableRamBytes: Long,
  val availableStorageBytes: Long,
  val isAbiSupported: Boolean,
)

object OfflineModelCatalog {
  const val DEFAULT_MODEL_ID = "qwen3_0_6b_int4"

  val models: List<OfflineModelSpec> =
    listOf(
      OfflineModelSpec(
        id = DEFAULT_MODEL_ID,
        displayName = "Qwen3 0.6B (INT4 Ringan)",
        badge = "Rekomendasi RAM 6 GB",
        fileName = "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
        downloadUrl =
          "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
        approxBytes = 344_671_744L,
        approxSizeLabel = "~345 MB",
        ramRequirementLabel = "Butuh ~1 GB RAM bebas",
        description = "Paling hemat kuota dan aman untuk HP RAM 6 GB, respon cepat tanpa internet.",
      ),
      OfflineModelSpec(
        id = "qwen2_5_1_5b_q8",
        displayName = "Qwen2.5 1.5B Instruct (Q8)",
        badge = "Lebih Cerdas",
        fileName = "Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.litertlm",
        downloadUrl =
          "https://huggingface.co/litert-community/Qwen2.5-1.5B-Instruct/resolve/main/Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.litertlm",
        approxBytes = 1_598_603_264L,
        approxSizeLabel = "~1.6 GB",
        ramRequirementLabel = "Butuh ~2.4 GB RAM bebas",
        description = "Penalaran soal lebih teliti untuk bahasa Indonesia & hitungan, ukuran unduhan lebih besar.",
      ),
    )

  fun findById(id: String?): OfflineModelSpec {
    return models.firstOrNull { it.id == id } ?: models.first()
  }

  fun modelsDir(context: Context): File {
    return File(context.applicationContext.filesDir, "offline_models")
  }

  fun modelFile(context: Context, model: OfflineModelSpec): File {
    return File(modelsDir(context), model.fileName)
  }

  fun partialFile(context: Context, model: OfflineModelSpec): File {
    return File(modelsDir(context), "${model.fileName}.part")
  }

  fun isSupportedAbi(): Boolean {
    return Build.SUPPORTED_ABIS.any { abi -> abi == "arm64-v8a" || abi == "x86_64" }
  }

  fun inspectDevice(context: Context): DeviceResourceInfo {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    am?.getMemoryInfo(memInfo)

    val statFs = StatFs(context.applicationContext.filesDir.absolutePath)
    return DeviceResourceInfo(
      totalRamBytes = memInfo.totalMem,
      availableRamBytes = memInfo.availMem,
      availableStorageBytes = statFs.availableBytes,
      isAbiSupported = isSupportedAbi(),
    )
  }
}
