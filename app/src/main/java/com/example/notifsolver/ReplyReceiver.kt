package com.example.notifsolver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.app.RemoteInput
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class ReplyReceiver : BroadcastReceiver() {

  companion object {
    private const val ANSWER_DISPLAY_DURATION_MS = 3_000L
    private const val SAFE_GO_ASYNC_ELAPSED_MS = 6_000L
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  }

  override fun onReceive(context: Context, intent: Intent) {
    when (intent.action) {
      SolverNotification.ACTION_DISMISS -> {
        SolverNotification.dismiss(context)
        return
      }
      SolverNotification.ACTION_SOLVE_REPLY -> handleInlineReply(context, intent)
    }
  }

  private fun handleInlineReply(context: Context, intent: Intent) {
    val remoteInput = RemoteInput.getResultsFromIntent(intent)
    val questionText =
      remoteInput?.getCharSequence(SolverNotification.KEY_TEXT_REPLY)?.toString()?.trim()

    if (questionText.isNullOrBlank()) {
      SolverNotification.showError(
        context,
        context.getString(R.string.notification_error_empty_input),
      )
      return
    }

    val appContext = context.applicationContext
    val mySequence = SolverNotification.bumpSequence()
    val startElapsedMs = SystemClock.elapsedRealtime()
    val pendingResult = goAsync()

    SolverHistoryStore.setProcessing(true)
    SolverNotification.showProcessing(appContext, questionText)

    backgroundScope.launch {
      var pendingFinished = false
      try {
        val token = TokenStorage.getEffectiveToken(appContext)
        if (token.isBlank()) {
          val msg = appContext.getString(R.string.notification_error_missing_key)
          SolverHistoryStore.addEntry(questionText, msg, isError = true)
          SolverNotification.showError(appContext, msg)
          return@launch
        }

        val result = NotifSolverApi.solveQuestion(questionText, token)
        result
          .onSuccess { answer ->
            SolverHistoryStore.addEntry(questionText, answer, isError = false)
            SolverNotification.showAnswer(appContext, questionText, answer)

            val elapsedMs = SystemClock.elapsedRealtime() - startElapsedMs
            if (elapsedMs >= SAFE_GO_ASYNC_ELAPSED_MS) {
              pendingResult.finish()
              pendingFinished = true
            }

            delay(ANSWER_DISPLAY_DURATION_MS)
            if (SolverNotification.currentSequence() == mySequence) {
              SolverNotification.showReady(appContext)
            }
          }
          .onFailure { error ->
            val errMsg = error.message ?: "Terjadi kesalahan saat memanggil AI."
            SolverHistoryStore.addEntry(questionText, errMsg, isError = true)
            SolverNotification.showError(appContext, errMsg)
          }
      } finally {
        if (!pendingFinished) {
          pendingResult.finish()
        }
      }
    }
  }
}
