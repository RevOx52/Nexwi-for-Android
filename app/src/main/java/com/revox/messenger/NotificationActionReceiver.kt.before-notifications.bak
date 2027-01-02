package com.revox.messenger

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import androidx.core.app.NotificationManagerCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class NotificationActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_REPLY = "com.revox.messenger.NOTIFICATION_REPLY"
        const val ACTION_READ = "com.revox.messenger.NOTIFICATION_READ"
        const val ACTION_MUTE = "com.revox.messenger.NOTIFICATION_MUTE"
        const val KEY_REPLY = "nexwi_reply_text"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val chatId = intent.getIntExtra("chatId", 0)
        val notificationId = intent.getIntExtra("notificationId", chatId)
        if (chatId <= 0) return

        val pending = goAsync()
        Thread {
            try {
                when (intent.action) {
                    ACTION_REPLY -> {
                        val text = RemoteInput.getResultsFromIntent(intent)
                            ?.getCharSequence(KEY_REPLY)?.toString()?.trim()
                        if (!text.isNullOrBlank()) {
                            request(
                                context,
                                "/api/messages/send",
                                JSONObject().put("chatId", chatId).put("text", text)
                            )
                            NotificationManagerCompat.from(context)
                                .cancel(notificationId)
                        }
                    }

                    ACTION_READ -> {
                        val messageId = intent.getIntExtra("messageId", 0)
                        if (messageId > 0) {
                            request(
                                context,
                                "/api/messages/$chatId/read",
                                JSONObject().put("upToMessageId", messageId)
                            )
                            NotificationManagerCompat.from(context)
                                .cancel(notificationId)
                        }
                    }

                    ACTION_MUTE -> {
                        request(context, "/api/chats/$chatId/mute", JSONObject())
                        context.getSharedPreferences(
                            "nexwi_notifications", Context.MODE_PRIVATE
                        ).edit()
                            .putLong("mute_$chatId",
                                System.currentTimeMillis() + 30 * 60 * 1000L)
                            .apply()
                        NotificationManagerCompat.from(context)
                            .cancel(notificationId)
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("NEXWI", "Notification action failed", e)
            } finally {
                pending.finish()
            }
        }.start()
    }

    private fun request(
        context: Context,
        path: String,
        body: JSONObject
    ) {
        val prefs = context.getSharedPreferences("revox_session", Context.MODE_PRIVATE)
        val token = prefs.getString("token", "").orEmpty()
        if (token.isBlank()) throw IllegalStateException("Нет активной сессии")

        val base = ServerConfig.BASE_URL
        val connection = URL(base + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 12000
            connection.readTimeout = 12000
            connection.doOutput = true
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use {
                it.write(body.toString().toByteArray(Charsets.UTF_8))
            }
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("HTTP " + connection.responseCode)
            }
        } finally {
            connection.disconnect()
        }
    }
}
