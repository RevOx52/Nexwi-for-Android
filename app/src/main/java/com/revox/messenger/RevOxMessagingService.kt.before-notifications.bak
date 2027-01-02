package com.revox.messenger

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RevOxMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        getSharedPreferences("revox_session", Context.MODE_PRIVATE)
            .edit().putString("fcm_token", token).apply()
        NativeApi.registerPushToken(this, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val d = message.data
        if (d["type"] == "incoming_call") {
            showCall(d)
            return
        }

        val chatId = d["chatId"]?.toIntOrNull() ?: return
        val messageId = d["messageId"]?.toIntOrNull() ?: return
        val prefs = getSharedPreferences("nexwi_notifications", MODE_PRIVATE)
        val muteUntil = prefs.getLong("mute_$chatId", 0L)
        val muted = muteUntil > System.currentTimeMillis()

        val title = d["senderName"]?.takeIf { it.isNotBlank() } ?: "Новое сообщение"
        val body = d["body"]?.takeIf { it.isNotBlank() } ?: "Вам пришло сообщение"
        val avatarUrl = d["avatar"].orEmpty()
        val timestamp = d["createdAt"]?.toLongOrNull() ?: System.currentTimeMillis()

        showMessage(chatId, messageId, title, body, avatarUrl, timestamp, muted)
    }

    private fun showMessage(
        chatId: Int,
        messageId: Int,
        title: String,
        body: String,
        avatarUrl: String,
        timestamp: Long,
        muted: Boolean
    ) {
        val manager = getSystemService(NotificationManager::class.java)
        val channelId = if (muted) "nexwi_silent" else "nexwi_messages"
        createMessageChannel(manager, channelId, muted)

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("chatId", chatId)
        }
        val openPending = PendingIntent.getActivity(
            this, chatId, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val replyIntent = Intent(this, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_REPLY
            putExtra("chatId", chatId)
            putExtra("notificationId", chatId)
        }
        val replyPending = PendingIntent.getBroadcast(
            this, chatId * 10 + 1, replyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )

        val readIntent = Intent(this, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_READ
            putExtra("chatId", chatId)
            putExtra("messageId", messageId)
            putExtra("notificationId", chatId)
        }
        val readPending = PendingIntent.getBroadcast(
            this, chatId * 10 + 2, readIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val muteIntent = Intent(this, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_MUTE
            putExtra("chatId", chatId)
            putExtra("notificationId", chatId)
        }
        val mutePending = PendingIntent.getBroadcast(
            this, chatId * 10 + 3, muteIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val remoteInput = androidx.core.app.RemoteInput.Builder(
            NotificationActionReceiver.KEY_REPLY
        ).setLabel("Сообщение").build()

        val replyAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_send,
            "Ответить",
            replyPending
        ).addRemoteInput(remoteInput).setAllowGeneratedReplies(true).build()

        val readAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_view,
            "Прочитано",
            readPending
        ).build()

        val muteAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_lock_silent_mode,
            "Без звука · 30 мин",
            mutePending
        ).build()

        val avatar = loadAvatar(avatarUrl)
        val time = SimpleDateFormat("HH:mm", Locale.getDefault())
            .format(Date(timestamp))

        val style = NotificationCompat.MessagingStyle(
            androidx.core.app.Person.Builder()
                .setName("Вы").build()
        ).setConversationTitle(title).addMessage(
            body, timestamp,
            androidx.core.app.Person.Builder()
                .setName(title)
                .setIcon(avatar?.let {
                    androidx.core.graphics.drawable.IconCompat.createWithBitmap(it)
                })
                .build()
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(applicationInfo.icon)
            .setContentTitle(title)
            .setContentText(body)
            .setSubText(time)
            .setLargeIcon(avatar)
            .setStyle(style)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setGroup("nexwi_chat_$chatId")
            .addAction(replyAction)
            .addAction(readAction)
            .addAction(muteAction)
            .build()

        try {
            NotificationManagerCompat.from(this).notify(chatId, notification)
        } catch (e: SecurityException) {
            android.util.Log.w("NEXWI", "Notification permission unavailable", e)
        }
    }

    private fun loadAvatar(url: String): Bitmap? {
        if (url.isBlank() || !url.startsWith("https://")) return null
        return try {
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = 4000
            connection.readTimeout = 4000
            connection.inputStream.use { BitmapFactory.decodeStream(it) }
        } catch (e: Exception) {
            null
        }
    }

    private fun createMessageChannel(
        manager: NotificationManager,
        id: String,
        silent: Boolean
    ) {
        if (Build.VERSION.SDK_INT < 26) return
        val channel = NotificationChannel(
            id,
            if (silent) "Тихие сообщения" else "Сообщения NEXWI",
            if (silent) NotificationManager.IMPORTANCE_LOW
            else NotificationManager.IMPORTANCE_HIGH
        )
        if (silent) {
            channel.setSound(null, null)
            channel.enableVibration(false)
        } else {
            channel.description = "Новые сообщения и быстрые действия"
        }
        manager.createNotificationChannel(channel)
    }

    private fun showCall(data: Map<String, String>) {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("callId", data["callId"])
            putExtra("chatId", data["chatId"])
            putExtra("fromUserId", data["fromUserId"])
            putExtra("fromUserName", data["fromUserName"])
            putExtra("video", data["video"])
        }
        val pending = PendingIntent.getActivity(
            this, 701, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val channel = "revox_calls"
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(
                    NotificationChannel(
                        channel, "Входящие звонки",
                        NotificationManager.IMPORTANCE_HIGH
                    )
                )
        }
        val title = data["fromUserName"] ?: "Входящий звонок"
        val body = if (data["video"] == "true")
            "Входящий видеозвонок" else "Входящий аудиозвонок"
        val notification = NotificationCompat.Builder(this, channel)
            .setSmallIcon(applicationInfo.icon)
            .setContentTitle(title)
            .setContentText(body)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setTimeoutAfter(45000L)
            .build()
        try {
            NotificationManagerCompat.from(this).notify(701, notification)
        } catch (e: SecurityException) {
            android.util.Log.w("NEXWI", "Call notification blocked", e)
        }
    }
}
