package com.example.notifsolver

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SolverService : Service() {

  companion object {
    const val EXTRA_QUESTION_TEXT = "extra_question_text"
    private const val ANSWER_DISPLAY_DURATION_MS = 3_000L
  }

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var activeJob: Job? = null

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    val questionText = intent?.getStringExtra(EXTRA_QUESTION_TEXT)?.trim().orEmpty()
    if (questionText.isEmpty()) {
      stopSelf(startId)
      return START_NOT_STICKY
    }

    SolverNotification.ensureChannel(this)
    val processingNotification =
      SolverNotification.buildProcessingNotification(this, questionText)

    val fgsType =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE
      } else {
        0
      }

    ServiceCompat.startForeground(
      this,
      SolverNotification.NOTIFICATION_ID,
      processingNotification,
      fgsType,
    )

    val mySequence = SolverNotification.bumpSequence()
    SolverHistoryStore.setNotificationActive(true)
    SolverHistoryStore.setProcessing(true)

    activeJob?.cancel()
    activeJob =
      serviceScope.launch {
        val appContext = applicationContext
        val aiMode = TokenStorage.aiModeFlow(appContext).first()

        val result =
          if (aiMode == AiMode.OFFLINE) {
            val selectedModelId = TokenStorage.selectedOfflineModelIdFlow(appContext).first()
            val model = OfflineModelCatalog.findById(selectedModelId)
            if (!OfflineModelManager.isModelDownloaded(appContext, model)) {
              Result.failure(
                IllegalStateException(appContext.getString(R.string.notification_error_offline_missing))
              )
            } else {
              OfflineSolverEngine.solveQuestion(appContext, model, questionText)
            }
          } else {
            val token = TokenStorage.getEffectiveToken(appContext)
            if (token.isBlank()) {
              Result.failure(
                IllegalStateException(appContext.getString(R.string.notification_error_missing_key))
              )
            } else {
              NotifSolverApi.solveQuestion(questionText, token)
            }
          }

        result
          .onSuccess { answer ->
            SolverHistoryStore.addEntry(questionText, answer, isError = false)
            if (SolverNotification.currentSequence() == mySequence) {
              SolverNotification.showAnswer(appContext, questionText, answer)
              delay(ANSWER_DISPLAY_DURATION_MS)
              if (SolverNotification.currentSequence() == mySequence) {
                ServiceCompat.stopForeground(
                  this@SolverService,
                  ServiceCompat.STOP_FOREGROUND_DETACH,
                )
                SolverNotification.showReady(appContext)
                stopSelf(startId)
              }
            }
          }
          .onFailure { error ->
            val errMsg = error.message ?: "Terjadi kesalahan saat memanggil AI."
            SolverHistoryStore.addEntry(questionText, errMsg, isError = true)
            if (SolverNotification.currentSequence() == mySequence) {
              ServiceCompat.stopForeground(this@SolverService, ServiceCompat.STOP_FOREGROUND_DETACH)
              SolverNotification.showError(appContext, errMsg)
              stopSelf(startId)
            }
          }
      }

    return START_NOT_STICKY
  }

  override fun onTimeout(startId: Int, fgsType: Int) {
    activeJob?.cancel()
    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
    stopSelf(startId)
  }

  override fun onDestroy() {
    activeJob?.cancel()
    serviceScope.cancel()
    super.onDestroy()
  }
}
