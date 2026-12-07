package com.example.notifsolver

import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

object NotifSolverApi {
  const val ENDPOINT_URL = "https://ptero.pro/wp-json/mlp/v1/chat/completions"
  const val MODEL_NAME = "gpt-6.1-terra:voyage"

  private const val SYSTEM_PROMPT =
    "Kamu adalah asisten penjawab soal pilihan ganda yang sangat singkat dan akurat. " +
      "Jawab WAJIB dalam 2 baris saja tanpa teks pembuka atau penutup:\n" +
      "Baris 1: huruf opsi jawaban yang benar saja (A, B, C, D, atau E).\n" +
      "Baris 2: penjelasan 1 kalimat yang padat dan jelas dalam bahasa yang sama dengan soal."

  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

  private val client: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(45, TimeUnit.SECONDS)
      .writeTimeout(20, TimeUnit.SECONDS)
      .build()
  }

  fun solveQuestion(questionText: String, apiKey: String): Result<String> {
    val cleanKey = apiKey.trim()
    if (cleanKey.isEmpty()) {
      return Result.failure(
        IllegalStateException("Token API belum diisi. Masukkan token di aplikasi NotifSolver.")
      )
    }

    val payload =
      JSONObject().apply {
        put("model", MODEL_NAME)
        put("temperature", 0.1)
        put(
          "messages",
          JSONArray().apply {
            put(
              JSONObject().apply {
                put("role", "system")
                put("content", SYSTEM_PROMPT)
              }
            )
            put(
              JSONObject().apply {
                put("role", "user")
                put("content", questionText.trim())
              }
            )
          },
        )
      }

    val request =
      Request.Builder()
        .url(ENDPOINT_URL)
        .addHeader("Authorization", "Bearer $cleanKey")
        .addHeader("Content-Type", "application/json")
        .post(payload.toString().toRequestBody(jsonMediaType))
        .build()

    return try {
      client.newCall(request).execute().use { response ->
        val rawBody = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
          val errorDetail = extractErrorMessage(rawBody) ?: "HTTP ${response.code}"
          return Result.failure(IOException("Gagal memanggil AI ($errorDetail)"))
        }

        val answer = extractAnswerContent(rawBody)
        if (answer.isNullOrBlank()) {
          Result.failure(IOException("Respons AI kosong atau format tidak dikenali."))
        } else {
          Result.success(answer.trim())
        }
      }
    } catch (e: Exception) {
      Result.failure(IOException(e.message ?: "Koneksi gagal saat menghubungi server AI.", e))
    }
  }

  private fun extractAnswerContent(rawBody: String): String? {
    return try {
      val root = JSONObject(rawBody)
      val choices = root.optJSONArray("choices") ?: return null
      if (choices.length() == 0) return null
      val firstChoice = choices.getJSONObject(0)
      val message = firstChoice.optJSONObject("message")
      val content = message?.optString("content")?.takeIf { it.isNotBlank() }
      content ?: firstChoice.optString("text").takeIf { it.isNotBlank() }
    } catch (_: Exception) {
      null
    }
  }

  private fun extractErrorMessage(rawBody: String): String? {
    if (rawBody.isBlank()) return null
    return try {
      val root = JSONObject(rawBody)
      val errorObj = root.optJSONObject("error")
      errorObj?.optString("message")?.takeIf { it.isNotBlank() }
        ?: root.optString("message").takeIf { it.isNotBlank() }
    } catch (_: Exception) {
      rawBody.take(120)
    }
  }
}
