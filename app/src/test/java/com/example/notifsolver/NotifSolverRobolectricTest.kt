package com.example.notifsolver

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.app.RemoteInput
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotifSolverRobolectricTest {

  @Test
  fun `ensureChannel creates high importance notification channel`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    SolverNotification.ensureChannel(context)

    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val channel = manager.getNotificationChannel(SolverNotification.CHANNEL_ID)
    assertNotNull(channel)
    assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
  }

  @Test
  fun `showReady posts persistent notification with inline reply RemoteInput`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val app = shadowOf(context.applicationContext as android.app.Application)
    app.grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

    SolverNotification.showReady(context)

    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val shadowManager = shadowOf(manager)
    val notification = shadowManager.getNotification(SolverNotification.NOTIFICATION_ID)
    assertNotNull(notification)

    val replyAction = notification.actions?.firstOrNull()
    assertNotNull(replyAction)
    val remoteInputs = replyAction?.remoteInputs
    assertNotNull(remoteInputs)
    assertTrue(remoteInputs!!.any { it.resultKey == SolverNotification.KEY_TEXT_REPLY })
  }

  @Test
  fun `empty remote input shows error on same notification`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val app = shadowOf(context.applicationContext as android.app.Application)
    app.grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

    val intent = Intent(context, ReplyReceiver::class.java).apply {
      action = SolverNotification.ACTION_SOLVE_REPLY
    }
    val bundle = Bundle().apply {
      putCharSequence(SolverNotification.KEY_TEXT_REPLY, "   ")
    }
    RemoteInput.addResultsToIntent(
      arrayOf(RemoteInput.Builder(SolverNotification.KEY_TEXT_REPLY).build()),
      intent,
      bundle,
    )

    ReplyReceiver().onReceive(context, intent)

    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val notification = shadowOf(manager).getNotification(SolverNotification.NOTIFICATION_ID)
    assertNotNull(notification)
    val title = notification.extras.getString(android.app.Notification.EXTRA_TITLE)
    assertEquals("Gagal Memproses Soal", title)
  }
}
