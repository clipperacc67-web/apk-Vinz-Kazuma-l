package com.example.notifsolver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReplyReceiver : BroadcastReceiver() {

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
    val pendingResult = goAsync()

    SolverHistoryStore.setProcessing(true)
    SolverNotification.showProcessing(appContext, questionText)

    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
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
          }
          .onFailure { error ->
            val errMsg = error.message ?: "Terjadi kesalahan saat memanggil AI."
            SolverHistoryStore.addEntry(questionText, errMsg, isError = true)
            SolverNotification.showError(appContext, errMsg)
          }
      } finally {
        pendingResult.finish()
      }
    }
  }
}
