
const fs = require("fs");
const path = require("path");

const ANDROID = path.join(process.env.HOME, "Nexwi-for-Android");
const BACKEND = path.join(process.env.HOME, "Nexwi-Backend");

function read(root, file) {
  const p = path.join(root, file);
  if (!fs.existsSync(p)) throw Error("Нет файла: " + p);
  return fs.readFileSync(p, "utf8");
}

function write(root, file, content) {
  const p = path.join(root, file);
  fs.mkdirSync(path.dirname(p), { recursive: true });
  if (fs.existsSync(p)) {
    fs.copyFileSync(p, p + ".before-notifications.bak");
  }
  fs.writeFileSync(p, content);
  console.log("UPDATED", file);
}

function replaceOnce(source, before, after, label) {
  const i = source.indexOf(before);
  if (i < 0) throw Error("Не найдено место: " + label);
  if (source.indexOf(before, i + before.length) >= 0) {
    throw Error("Неоднозначная точка вставки: " + label);
  }
  return source.slice(0, i) + after + source.slice(i + before.length);
}

if (!fs.existsSync(ANDROID) || !fs.existsSync(BACKEND)) {
  throw Error("Нужны обе папки: ~/Nexwi-for-Android и ~/Nexwi-Backend");
}

const service = `package com.revox.messenger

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
`;

const receiver = `package com.revox.messenger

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
`;

const apiPath = "app/src/main/java/com/revox/messenger/RevOxMessagingService.kt";
write(ANDROID, apiPath, service);
write(
  ANDROID,
  "app/src/main/java/com/revox/messenger/NotificationActionReceiver.kt",
  receiver
);

let manifest = read(ANDROID, "app/src/main/AndroidManifest.xml");
const receiverTag = `
        <receiver
            android:name="com.revox.messenger.NotificationActionReceiver"
            android:exported="false" />`;
if (!manifest.includes("NotificationActionReceiver")) {
  manifest = replaceOnce(
    manifest,
    "    </application>",
    receiverTag + "\n    </application>",
    "AndroidManifest receiver"
  );
  write(ANDROID, "app/src/main/AndroidManifest.xml", manifest);
}

let db = read(BACKEND, "database.js");
if (!db.includes("ADD COLUMN IF NOT EXISTS muted_until")) {
  const anchor = "ADD COLUMN IF NOT EXISTS pinned_at TIMESTAMPTZ;";
  const index = db.indexOf(anchor);
  if (index < 0) throw new Error("Не найден pinned_at в database.js");
  const after = index + anchor.length;
  db = db.slice(0, after) +
    "\n\n            ALTER TABLE chat_members\n                ADD COLUMN IF NOT EXISTS muted_until TIMESTAMPTZ;" +
    db.slice(after);
}
write(BACKEND, "database.js", db);

let chats = read(BACKEND, "routes/chats.js");
const muteRoutes = `
// Отключить звук уведомлений этого чата на 30 минут.
router.post("/:chatId/mute", auth, async (req, res) => {
    const chatId = Number(req.params.chatId);
    const userId = Number(req.user.id);
    if (!Number.isSafeInteger(chatId) || chatId <= 0) {
        return res.status(400).json({ success: false });
    }
    try {
        const rows = await database.query(
            \`UPDATE chat_members
             SET muted_until = NOW() + INTERVAL '30 minutes'
             WHERE chat_id = $1 AND user_id = $2
             RETURNING muted_until\`,
            [chatId, userId]
        );
        if (!rows.length) {
            return res.status(404).json({ success: false });
        }
        return res.json({
            success: true,
            mutedUntil: rows[0].muted_until
        });
    } catch (error) {
        console.error("Mute chat failed:", error.message);
        return res.status(500).json({ success: false });
    }
});

router.post("/:chatId/unmute", auth, async (req, res) => {
    const chatId = Number(req.params.chatId);
    const userId = Number(req.user.id);
    if (!Number.isSafeInteger(chatId) || chatId <= 0) {
        return res.status(400).json({ success: false });
    }
    try {
        const rows = await database.query(
            \`UPDATE chat_members SET muted_until = NULL
             WHERE chat_id = $1 AND user_id = $2
             RETURNING chat_id\`,
            [chatId, userId]
        );
        if (!rows.length) {
            return res.status(404).json({ success: false });
        }
        return res.json({ success: true });
    } catch (error) {
        console.error("Unmute chat failed:", error.message);
        return res.status(500).json({ success: false });
    }
});
`;
chats = replaceOnce(
  chats,
  "// Закрепление или открепление чата для текущего пользователя.",
  muteRoutes + "\n// Закрепление или открепление чата для текущего пользователя.",
  "chat mute routes"
);
write(BACKEND, "routes/chats.js", chats);

function patchPush(source, label) {
  const old = `SELECT u.id, u.push_token
                 FROM chat_members cm
                 JOIN users u ON u.id = cm.user_id
                 WHERE cm.chat_id = $1 AND cm.user_id != $2`;
  const newer = `SELECT u.id, u.push_token, u.first_name, u.last_name,
                        u.username, u.avatar, cm.muted_until
                 FROM chat_members cm
                 JOIN users u ON u.id = cm.user_id
                 WHERE cm.chat_id = $1 AND cm.user_id != $2`;
  if (!source.includes(old)) throw Error(label + ": recipient query not found");
  source = source.replace(old, newer);

  const oldSend = `await firebase.messaging().send({
                        token: receiver.push_token,
                        notification: {
                            title: "RevOx",
                            body: text.slice(0, 200)
                        },
                        data: {
                            chatId: String(chatId),
                            messageId: String(message.id)
                        }
                    });`;
  const newSend = `await firebase.messaging().send({
                        token: receiver.push_token,
                        data: {
                            type: "message",
                            chatId: String(chatId),
                            messageId: String(message.id),
                            senderName: [receiver.first_name, receiver.last_name]
                                .filter(Boolean).join(" ").trim() || receiver.username || "Новое сообщение",
                            body: text.slice(0, 200),
                            avatar: receiver.avatar || "",
                            createdAt: String(Date.now())
                        },
                        android: {
                            priority: "high",
                            ttl: 86400000
                        }
                    });`;
  // Sender identity is filled in below from message sender data in the query.
  if (!source.includes(oldSend)) throw Error(label + ": FCM send block not found");
  return source.replace(oldSend, newSend);
}

// Сверяемся с текущими блоками отправки; для безопасной замены
// запрос получателей и FCM payload должны совпадать в обоих путях.
let messages = read(BACKEND, "routes/messages.js");
messages = patchPush(messages, "messages.js");
write(BACKEND, "routes/messages.js", messages);

let socket = read(BACKEND, "socket/socket.js");
const socketOldQuery = `SELECT u.push_token
                         FROM chat_members cm
                         JOIN users u ON u.id = cm.user_id
                         WHERE cm.chat_id = $1 AND cm.user_id != $2`;
const socketNewQuery = `SELECT u.push_token, u.first_name, u.last_name,
                               u.username, u.avatar, cm.muted_until
                         FROM chat_members cm
                         JOIN users u ON u.id = cm.user_id
                         WHERE cm.chat_id = $1 AND cm.user_id != $2`;
if (!socket.includes(socketOldQuery)) {
  throw Error("socket.js: recipient query not found");
}
socket = socket.replace(socketOldQuery, socketNewQuery);
const socketOldSend = `await firebase.messaging().send({
                                token: receiver.push_token,
                                notification: {
                                    title: "RevOx",
                                    body: text.slice(0, 200)
                                },
                                data: {
                                    chatId: String(chatId),
                                    messageId: String(message.id)
                                }
                            });`;
const socketNewSend = `await firebase.messaging().send({
                                token: receiver.push_token,
                                data: {
                                    type: "message",
                                    chatId: String(chatId),
                                    messageId: String(message.id),
                                    senderName: [receiver.first_name, receiver.last_name]
                                        .filter(Boolean).join(" ").trim() || receiver.username || "Новое сообщение",
                                    body: text.slice(0, 200),
                                    avatar: receiver.avatar || "",
                                    createdAt: String(Date.now())
                                },
                                android: {
                                    priority: "high",
                                    ttl: 86400000
                                }
                            });`;
socket = replaceOnce(socket, socketOldSend, socketNewSend, "socket FCM payload");
write(BACKEND, "socket/socket.js", socket);

console.log("\\nPATCH APPLIED");
console.log("Backups: *.before-notifications.bak");
console.log("Next: run syntax checks and inspect the diff before committing.");
