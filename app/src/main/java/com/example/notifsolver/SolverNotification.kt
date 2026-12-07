package com.example.notifsolver

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.provider.Telephony
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.R
import java.util.concurrent.atomic.AtomicLong

object SolverNotification {
  const val CHANNEL_ID = "notifsolver_channel_high"
  const val NOTIFICATION_ID = 1001
  const val KEY_TEXT_REPLY = "key_text_reply"
  const val ACTION_SOLVE_REPLY = "com.example.notifsolver.ACTION_SOLVE_REPLY"
  const val ACTION_DISMISS = "com.example.notifsolver.ACTION_DISMISS"
  private const val CHAT_ACCENT_COLOR = 0xFF2196F3.toInt()
  private val activeSequence = AtomicLong(0L)

  fun bumpSequence(): Long = activeSequence.incrementAndGet()

  fun currentSequence(): Long = activeSequence.get()

  fun hasPostNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
  }

  fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      val existing = manager.getNotificationChannel(CHANNEL_ID)
      if (existing == null) {
        val channel =
          NotificationChannel(
              CHANNEL_ID,
              context.getString(R.string.notification_channel_name),
              NotificationManager.IMPORTANCE_HIGH,
            )
            .apply {
              description = context.getString(R.string.notification_channel_description)
              setShowBadge(true)
            }
        manager.createNotificationChannel(channel)
      }
    }
  }

  private fun createChatLogoIcon(context: Context): IconCompat? {
    val drawable = ContextCompat.getDrawable(context, R.drawable.ic_chat_logo_user) ?: return null
    val size = 128
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return IconCompat.createWithBitmap(bitmap)
  }

  private fun buildMessagingStyle(
    context: Context,
    senderName: String,
    messageText: String,
  ): NotificationCompat.MessagingStyle {
    val icon = createChatLogoIcon(context)
    val localUser = Person.Builder().setName("Saya").build()
    val sender =
      Person.Builder()
        .setName(senderName)
        .apply { if (icon != null) setIcon(icon) }
        .build()

    return NotificationCompat.MessagingStyle(localUser)
      .setGroupConversation(false)
      .addMessage(messageText, System.currentTimeMillis(), sender)
  }

  private fun buildOpenAppPendingIntent(context: Context): PendingIntent {
    val pm = context.packageManager
    val defaultSmsPkg = Telephony.Sms.getDefaultSmsPackage(context)
    val defaultSmsIntent = defaultSmsPkg?.let { pm.getLaunchIntentForPackage(it) }

    val messagingCategoryIntent =
      Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING).takeIf {
        it.resolveActivity(pm) != null
      }

    val smsUriIntent =
      Intent(Intent.ACTION_VIEW, Uri.parse("sms:")).takeIf { it.resolveActivity(pm) != null }

    val targetIntent =
      (defaultSmsIntent ?: messagingCategoryIntent ?: smsUriIntent)?.apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
      }
        ?: Intent(context, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

    val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    return PendingIntent.getActivity(context, 10, targetIntent, flags)
  }

  private fun buildReplyPendingIntent(context: Context): PendingIntent {
    val replyIntent =
      Intent(context, ReplyReceiver::class.java).apply {
        action = ACTION_SOLVE_REPLY
        setPackage(context.packageName)
      }
    val flags =
      PendingIntent.FLAG_UPDATE_CURRENT or
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
    return PendingIntent.getBroadcast(context, 100, replyIntent, flags)
  }

  private fun buildDismissPendingIntent(context: Context): PendingIntent {
    val dismissIntent =
      Intent(context, ReplyReceiver::class.java).apply {
        action = ACTION_DISMISS
        setPackage(context.packageName)
      }
    val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    return PendingIntent.getBroadcast(context, 101, dismissIntent, flags)
  }

  private fun buildReplyAction(context: Context): NotificationCompat.Action {
    val remoteInput =
      RemoteInput.Builder(KEY_TEXT_REPLY)
        .setLabel(context.getString(R.string.notification_reply_hint))
        .build()

    return NotificationCompat.Action.Builder(
        R.drawable.ic_notif_solver,
        context.getString(R.string.notification_action_reply),
        buildReplyPendingIntent(context),
      )
      .addRemoteInput(remoteInput)
      .setAllowGeneratedReplies(false)
      .build()
  }

  private fun buildDismissAction(context: Context): NotificationCompat.Action {
    return NotificationCompat.Action.Builder(
        0,
        context.getString(R.string.notification_action_clear),
        buildDismissPendingIntent(context),
      )
      .build()
  }

  @SuppressLint("MissingPermission")
  private fun post(context: Context, notification: Notification) {
    if (!hasPostNotificationPermission(context)) return
    ensureChannel(context)
    NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    SolverHistoryStore.setNotificationActive(true)
  }

  fun buildReadyNotification(context: Context): Notification {
    val title = context.getString(R.string.notification_title_ready)
    val body = context.getString(R.string.notification_text_ready)

    return NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_notif_solver)
      .setColor(CHAT_ACCENT_COLOR)
      .setContentTitle(title)
      .setContentText(body)
      .setStyle(buildMessagingStyle(context, title, body))
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setCategory(NotificationCompat.CATEGORY_MESSAGE)
      .setOngoing(true)
      .setAutoCancel(false)
      .setOnlyAlertOnce(true)
      .setContentIntent(buildOpenAppPendingIntent(context))
      .addAction(buildReplyAction(context))
      .addAction(buildDismissAction(context))
      .build()
  }

  fun showReady(context: Context) {
    post(context, buildReadyNotification(context))
  }

  fun buildProcessingNotification(context: Context, questionPreview: String): Notification {
    val title = context.getString(R.string.notification_title_processing)
    val preview =
      questionPreview.trim().let { if (it.length > 90) "${it.take(87)}..." else it }
    val detail =
      "${context.getString(R.string.notification_text_processing)}\n\nSoal: $preview"

    return NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_notif_solver)
      .setColor(CHAT_ACCENT_COLOR)
      .setContentTitle(title)
      .setContentText(context.getString(R.string.notification_text_processing))
      .setStyle(buildMessagingStyle(context, title, detail))
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setCategory(NotificationCompat.CATEGORY_PROGRESS)
      .setProgress(0, 0, true)
      .setOngoing(true)
      .setAutoCancel(false)
      .setOnlyAlertOnce(true)
      .setContentIntent(buildOpenAppPendingIntent(context))
      .build()
  }

  fun showProcessing(context: Context, questionPreview: String) {
    post(context, buildProcessingNotification(context, questionPreview))
  }

  fun showAnswer(context: Context, question: String, answer: String) {
    val lines = answer.trim().lines().filter { it.isNotBlank() }
    val headline =
      if (lines.isNotEmpty()) {
        "${context.getString(R.string.notification_title_result)}: ${lines.first()}"
      } else {
        context.getString(R.string.notification_title_result)
      }
    val compactText = lines.joinToString(" — ").ifBlank { answer.trim() }
    val questionSnippet = question.trim().let { if (it.length > 80) "${it.take(77)}..." else it }
    val expandedText = "${answer.trim()}\n\nSoal: $questionSnippet"

    val notification =
      NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notif_solver)
        .setColor(CHAT_ACCENT_COLOR)
        .setContentTitle(headline)
        .setContentText(compactText)
        .setStyle(buildMessagingStyle(context, headline, expandedText))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setCategory(NotificationCompat.CATEGORY_MESSAGE)
        .setProgress(0, 0, false)
        .setOngoing(true)
        .setAutoCancel(false)
        .setOnlyAlertOnce(true)
        .setContentIntent(buildOpenAppPendingIntent(context))
        .addAction(buildReplyAction(context))
        .addAction(buildDismissAction(context))
        .build()

    post(context, notification)
  }

  fun showError(context: Context, errorMessage: String) {
    val title = context.getString(R.string.notification_title_error)

    val notification =
      NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notif_solver)
        .setColor(CHAT_ACCENT_COLOR)
        .setContentTitle(title)
        .setContentText(errorMessage)
        .setStyle(buildMessagingStyle(context, title, errorMessage))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setCategory(NotificationCompat.CATEGORY_ERROR)
        .setProgress(0, 0, false)
        .setOngoing(true)
        .setAutoCancel(false)
        .setOnlyAlertOnce(true)
        .setContentIntent(buildOpenAppPendingIntent(context))
        .addAction(buildReplyAction(context))
        .addAction(buildDismissAction(context))
        .build()

    post(context, notification)
  }

  fun dismiss(context: Context) {
    bumpSequence()
    context.stopService(Intent(context, SolverService::class.java))
    NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    SolverHistoryStore.setNotificationActive(false)
  }
}
