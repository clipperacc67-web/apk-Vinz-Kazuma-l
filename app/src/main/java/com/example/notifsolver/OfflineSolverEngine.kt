package com.example.notifsolver

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

object OfflineSolverEngine {
  private const val MAX_CONTEXT_TOKENS = 1024
  private const val INFERENCE_TIMEOUT_MS = 90_000L
  private const val MAX_OUTPUT_CHARS = 450

  private const val SYSTEM_PROMPT =
    "Kamu adalah asisten penjawab soal pilihan ganda yang sangat singkat dan akurat. " +
      "Jawab WAJIB dalam 2 baris saja tanpa teks pembuka atau penutup:\n" +
      "Baris 1: huruf opsi jawaban yang benar saja (A, B, C, D, atau E).\n" +
      "Baris 2: penjelasan 1 kalimat yang padat dan jelas dalam bahasa yang sama dengan soal."

  private val engineMutex = Mutex()
  @Volatile private var cachedEngine: Engine? = null
  @Volatile private var cachedModelPath: String? = null

  suspend fun solveQuestion(
    context: Context,
    model: OfflineModelSpec,
    questionText: String,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      if (!OfflineModelCatalog.isSupportedAbi()) {
        return@withContext Result.failure(
          IllegalStateException("Perangkat tidak mendukung CPU ARM64/x86_64 untuk model AI lokal.")
        )
      }

      val appContext = context.applicationContext
      val modelFile = OfflineModelCatalog.modelFile(appContext, model)
      if (!OfflineModelManager.isModelDownloaded(appContext, model)) {
        return@withContext Result.failure(
          IllegalStateException(
            "Model AI Offline belum diunduh. Buka Acode-terminal lalu tekan Download Model terlebih dahulu."
          )
        )
      }

      engineMutex.withLock {
        try {
          val engine = getOrInitializeEngineLocked(appContext, modelFile)
          val conversationConfig =
            ConversationConfig(
              systemInstruction = Contents.of(SYSTEM_PROMPT),
              samplerConfig = SamplerConfig(topK = 20, topP = 0.9, temperature = 0.1, seed = 42),
              thinkingConfig = ThinkingConfig(enableThinking = false),
            )

          val rawAnswer =
            engine.createConversation(conversationConfig).use { conversation ->
              val prompt = buildPrompt(questionText)
              val buffer = StringBuilder()

              val completed =
                withTimeoutOrNull(INFERENCE_TIMEOUT_MS) {
                  conversation.sendMessageAsync(prompt).collect { message ->
                    val chunk =
                      message.contents.contents
                        .filterIsInstance<Content.Text>()
                        .joinToString("") { it.text }
                    if (chunk.isNotEmpty()) {
                      buffer.append(chunk)
                    }
                  }
                  true
                } ?: false

              val output = buffer.toString().trim()
              if (!completed && output.isEmpty()) {
                return@withLock Result.failure(
                  IllegalStateException("Waktu pemrosesan AI Offline habis. Coba soal yang lebih ringkas.")
                )
              }
              output
            }

          val cleaned = formatTwoLineAnswer(rawAnswer)
          if (cleaned.isBlank()) {
            Result.failure(IllegalStateException("AI Offline tidak menghasilkan jawaban. Coba kirim ulang soal."))
          } else {
            Result.success(cleaned)
          }
        } catch (oom: OutOfMemoryError) {
          unloadLocked()
          System.gc()
          Result.failure(
            IllegalStateException(
              "RAM tidak cukup saat menjalankan model. Tutup aplikasi lain atau gunakan model Qwen3 0.6B.",
              oom,
            )
          )
        } catch (t: Throwable) {
          Result.failure(
            IllegalStateException(
              t.message?.takeIf { it.isNotBlank() } ?: "Gagal menjalankan AI Offline.",
              t,
            )
          )
        }
      }
    }

  suspend fun unload() {
    engineMutex.withLock { unloadLocked() }
  }

  suspend fun unloadIfMatching(modelPath: String) {
    engineMutex.withLock {
      if (cachedModelPath == modelPath) {
        unloadLocked()
      }
    }
  }

  private fun getOrInitializeEngineLocked(context: Context, modelFile: File): Engine {
    val existing = cachedEngine
    if (existing != null && cachedModelPath == modelFile.absolutePath && existing.isInitialized()) {
      return existing
    }

    unloadLocked()

    val cacheDir = File(context.cacheDir, "litertlm_cache").apply { mkdirs() }
    val cpuThreads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
    val config =
      EngineConfig(
        modelPath = modelFile.absolutePath,
        backend = Backend.CPU(cpuThreads),
        maxNumTokens = MAX_CONTEXT_TOKENS,
        cacheDir = cacheDir.absolutePath,
      )
    val engine = Engine(config)
    engine.initialize()
    cachedEngine = engine
    cachedModelPath = modelFile.absolutePath
    return engine
  }

  private fun unloadLocked() {
    try {
      cachedEngine?.close()
    } catch (_: Throwable) {
    } finally {
      cachedEngine = null
      cachedModelPath = null
    }
  }

  private fun buildPrompt(questionText: String): String {
    val trimmed = questionText.trim().take(1800)
    return "/no_think\nJawab soal berikut dalam tepat 2 baris (Baris 1: huruf opsi saja, Baris 2: 1 kalimat penjelasan singkat):\n$trimmed"
  }

  internal fun formatTwoLineAnswer(raw: String): String {
    val withoutThink =
      raw
        .replace(Regex("(?s)<think>.*?</think>"), "")
        .replace("<think>", "")
        .replace("</think>", "")
        .trim()
        .take(MAX_OUTPUT_CHARS)

    val lines =
      withoutThink
        .lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    if (lines.isEmpty()) return ""
    if (lines.size == 1) return lines.first()

    val firstLine = lines.first()
    val optionMatch =
      Regex("^(?:jawaban\\s*[:\\-]?\\s*)?([A-Ea-e])(?:[.):\\s].*)?$").find(firstLine)
    val normalizedFirst =
      if (optionMatch != null && firstLine.length <= 20) {
        optionMatch.groupValues[1].uppercase()
      } else {
        firstLine
      }
    val secondLine = lines.drop(1).joinToString(" ").take(240).trim()
    return if (secondLine.isEmpty()) normalizedFirst else "$normalizedFirst\n$secondLine"
  }
}
