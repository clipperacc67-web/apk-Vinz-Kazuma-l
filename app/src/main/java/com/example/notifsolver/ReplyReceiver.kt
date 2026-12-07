package com.example.notifsolver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.example.R

class ReplyReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    when (intent.action) {
      SolverNotification.ACTION_DISMISS -> {
        SolverNotification.bumpSequence()
        context.stopService(Intent(context, SolverService::class.java))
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
    val serviceIntent =
      Intent(appContext, SolverService::class.java).apply {
        putExtra(SolverService.EXTRA_QUESTION_TEXT, questionText)
      }
    ContextCompat.startForegroundService(appContext, serviceIntent)
  }
}
