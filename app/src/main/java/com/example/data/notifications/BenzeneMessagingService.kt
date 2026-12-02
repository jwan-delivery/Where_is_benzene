package com.example.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import java.security.MessageDigest

object NotificationChannels {
  const val FUEL_ALERTS_CHANNEL_ID = "fuel_alerts"

  fun ensureCreated(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      val existing = manager.getNotificationChannel(FUEL_ALERTS_CHANNEL_ID)
      if (existing == null) {
        val channel =
          NotificationChannel(
            FUEL_ALERTS_CHANNEL_ID,
            "تنبيهات توفر البنزين",
            NotificationManager.IMPORTANCE_HIGH,
          ).apply {
            description = "إشعارات فورية عند توفر البنزين في الطرمبات التي تتابعها"
          }
        manager.createNotificationChannel(channel)
      }
    }
  }

  fun hashToken(token: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray())
    return digest.joinToString("") { "%02x".format(it) }.take(32)
  }
}

class BenzeneMessagingService : FirebaseMessagingService() {

  override fun onNewToken(token: String) {
    super.onNewToken(token)
    val uid = Firebase.auth.currentUser?.uid ?: return
    val dbId = applicationContext.getString(R.string.firestore_database_id)
    val db = FirebaseFirestore.getInstance(dbId)
    val tokenDocId = NotificationChannels.hashToken(token)
    db.collection("users")
      .document(uid)
      .collection("fcm_tokens")
      .document(tokenDocId)
      .set(
        mapOf(
          "token" to token,
          "platform" to "android",
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      )
      .addOnFailureListener { e -> Log.w(TAG, "Failed saving refreshed FCM token", e) }
  }

  override fun onMessageReceived(message: RemoteMessage) {
    super.onMessageReceived(message)
    NotificationChannels.ensureCreated(applicationContext)

    val title =
      message.notification?.title
        ?: message.data["title"]
        ?: "تنبيه توفر بنزين جديد"
    val body =
      message.notification?.body
        ?: message.data["body"]
        ?: "تم نشر تقرير جديد لإحدى الطرمبات التي تتابعها."

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted =
        ContextCompat.checkSelfPermission(
          applicationContext,
          Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
      if (!granted) return
    }

    val intent =
      Intent(applicationContext, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        message.data["stationId"]?.let { putExtra("stationId", it) }
      }
    val pendingIntent =
      PendingIntent.getActivity(
        applicationContext,
        (message.messageId ?: System.currentTimeMillis().toString()).hashCode(),
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val notification =
      NotificationCompat.Builder(applicationContext, NotificationChannels.FUEL_ALERTS_CHANNEL_ID)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)
        .build()

    NotificationManagerCompat.from(applicationContext)
      .notify((System.currentTimeMillis() and 0x7FFFFFFF).toInt(), notification)
  }

  private companion object {
    const val TAG = "BenzeneMessaging"
  }
}
