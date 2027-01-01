package com.revox.messenger

import com.revox.messenger.ui.theme.RevOxColors
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val SESSION_API = ServerConfig.BASE_URL

private data class DeviceSession(
    val id: String,
    val ip: String,
    val device: String,
    val appVersion: String,
    val osVersion: String,
    val createdAt: String,
    val lastUsedAt: String,
    val isCurrent: Boolean
)

private suspend fun sessionRequest(path: String, token: String, method: String = "GET"): JSONObject =
    withContext(Dispatchers.IO) {
        val connection = URL("$SESSION_API$path").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = JSONObject(body.ifBlank { "{}" })
            if (code !in 200..299 || !json.optBoolean("success", true)) {
                throw Exception(json.optString("message").ifBlank { "Ошибка сервера: $code" })
            }
            json
        } finally {
            connection.disconnect()
        }
    }

private fun sessionDate(value: String): String {
    if (value.isBlank() || value == "null") return "Нет данных"
    return try {
        val patterns = listOf("yyyy-MM-dd'T'HH:mm:ss.SSSX", "yyyy-MM-dd'T'HH:mm:ssX", "yyyy-MM-dd HH:mm:ss")
        val parsed = patterns.firstNotNullOfOrNull { pattern ->
            try { SimpleDateFormat(pattern, Locale.US).parse(value) } catch (_: Exception) { null }
        }
        if (parsed != null) SimpleDateFormat("dd.MM.yyyy · HH:mm", Locale.getDefault()).format(parsed)
        else value.replace('T', ' ').take(16)
    } catch (_: Exception) {
        value.replace('T', ' ').take(16)
    }
}

private fun parseSession(json: JSONObject): DeviceSession {
    val ua = json.optString("user_agent")
    val deviceRaw = json.optString("device_name")
    val match = Regex("""(?:NEXWI|RevOx)/([^s]+)s+((?:Android|Linux)[^;]*;s*([^)]+))""", RegexOption.IGNORE_CASE).find(ua)
    val os = Regex("""Androids+([0-9.]+)""", RegexOption.IGNORE_CASE).find(ua)
    return DeviceSession(
        id = json.optString("id"),
        ip = json.optString("ip_address").ifBlank { "Не определён" },
        device = match?.groupValues?.getOrNull(2)?.trim()?.takeIf { it.isNotBlank() }
            ?: deviceRaw.ifBlank { if (ua.contains("Android", true)) "Android-устройство" else "Неизвестное устройство" },
        appVersion = match?.groupValues?.getOrNull(1) ?: "—",
        osVersion = os?.groupValues?.getOrNull(1)?.let { "Android $it" } ?: "—",
        createdAt = sessionDate(json.optString("created_at")),
        lastUsedAt = sessionDate(json.optString("last_used_at")),
        isCurrent = json.optBoolean("is_current")
    )
}

@Composable
fun SessionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val token = remember { context.getSharedPreferences("revox_session", 0).getString("token", "").orEmpty() }
    val scope = rememberCoroutineScope()
    var sessions by remember { mutableStateOf<List<DeviceSession>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var busyId by remember { mutableStateOf("") }
    var revokeOthersDialog by remember { mutableStateOf(false) }
    var revokingOthers by remember { mutableStateOf(false) }

    fun loadSessions() {
        scope.launch {
            loading = true
            error = ""
            try {
                if (token.isBlank()) throw Exception("Сначала войдите в аккаунт.")
                val array = sessionRequest("/api/sessions", token).optJSONArray("sessions")
                sessions = (0 until (array?.length() ?: 0)).mapNotNull { array?.optJSONObject(it)?.let(::parseSession) }
                    .sortedByDescending { it.isCurrent }
            } catch (e: Exception) {
                error = e.message ?: "Не удалось загрузить устройства"
            } finally { loading = false }
        }
    }

    LaunchedEffect(Unit) { loadSessions() }

    Column(
        Modifier.fillMaxSize().background(RevOxColors.Background)
            .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)
            .padding(top = 18.dp, bottom = 36.dp)
    ) {
        TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 0.dp)) {
            Text("‹  Настройки", color = RevOxColors.Accent)
        }
        Text("Устройства", color = RevOxColors.Primary, fontSize = 27.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(5.dp))
        Text("Активные сеансы аккаунта NEXWI", color = RevOxColors.Secondary, fontSize = 13.sp)
        Spacer(Modifier.height(22.dp))

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()) {
            Text("ТЕКУЩИЙ СЕАНС", color = RevOxColors.Secondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
            TextButton(onClick = { loadSessions() }, enabled = !loading) { Text("Обновить", color = RevOxColors.Accent) }
        }

        if (loading) {
            Box(Modifier.fillMaxWidth().padding(vertical = 34.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = RevOxColors.Accent)
            }
        }
        if (error.isNotBlank()) {
            Surface(Modifier.fillMaxWidth(), color = RevOxColors.Surface, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text(error, color = RevOxColors.Error, fontSize = 13.sp)
                    TextButton(onClick = { loadSessions() }) { Text("Повторить", color = RevOxColors.Accent) }
                }
            }
        }

        sessions.filter { it.isCurrent }.forEach { session ->
            SessionCard(session, current = true, busy = false, onRevoke = {})
        }

        if (sessions.any { !it.isCurrent }) {
            Spacer(Modifier.height(24.dp))
            Text("ДРУГИЕ УСТРОЙСТВА", color = RevOxColors.Secondary, fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(10.dp))
            sessions.filterNot { it.isCurrent }.forEach { session ->
                SessionCard(session, current = false, busy = busyId == session.id) {
                    scope.launch {
                        busyId = session.id
                        try {
                            sessionRequest("/api/sessions/${session.id}", token, "DELETE")
                            sessions = sessions.filterNot { it.id == session.id }
                        } catch (e: Exception) { error = e.message ?: "Не удалось завершить сеанс" }
                        finally { busyId = "" }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { revokeOthersDialog = true },
                enabled = !revokingOthers,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(15.dp),
                border = BorderStroke(1.dp, RevOxColors.Error.copy(alpha = 0.65f))
            ) { Text("Завершить все другие сеансы", color = RevOxColors.Error) }
        } else if (!loading && error.isBlank() && sessions.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            Text("Других активных устройств нет.", color = RevOxColors.Secondary, fontSize = 13.sp)
        } else if (!loading && error.isBlank() && sessions.isEmpty()) {
            Text("Активные сеансы не найдены.", color = RevOxColors.Secondary, fontSize = 13.sp)
        }

        Spacer(Modifier.height(22.dp))
        Surface(Modifier.fillMaxWidth(), color = RevOxColors.Surface, shape = RoundedCornerShape(16.dp)) {
            Text(
                "Если завершить сеанс на другом устройстве, для повторного доступа там потребуется войти в аккаунт заново.",
                Modifier.padding(15.dp), color = RevOxColors.Secondary, fontSize = 12.sp, lineHeight = 18.sp
            )
        }
    }

    if (revokeOthersDialog) {
        AlertDialog(
            onDismissRequest = { if (!revokingOthers) revokeOthersDialog = false },
            title = { Text("Завершить другие сеансы?") },
            text = { Text("На остальных устройствах потребуется войти снова. Текущий телефон останется подключён.") },
            confirmButton = {
                TextButton(enabled = !revokingOthers, onClick = {
                    scope.launch {
                        revokingOthers = true
                        try {
                            sessionRequest("/api/sessions/others", token, "DELETE")
                            sessions = sessions.filter { it.isCurrent }
                            revokeOthersDialog = false
                        } catch (e: Exception) { error = e.message ?: "Не удалось завершить сеансы"; revokeOthersDialog = false }
                        finally { revokingOthers = false }
                    }
                }) { Text(if (revokingOthers) "Завершаем..." else "Завершить", color = RevOxColors.Error) }
            },
            dismissButton = { TextButton(enabled = !revokingOthers, onClick = { revokeOthersDialog = false }) { Text("Отмена") } }
        )
    }
}

@Composable
private fun SessionCard(session: DeviceSession, current: Boolean, busy: Boolean, onRevoke: () -> Unit) {
    Surface(
        Modifier.fillMaxWidth().padding(bottom = 10.dp),
        color = RevOxColors.Surface,
        shape = RoundedCornerShape(19.dp),
        border = BorderStroke(1.dp, if (current) RevOxColors.Accent.copy(alpha = 0.35f) else RevOxColors.Border)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(Modifier.size(42.dp), shape = RoundedCornerShape(13.dp),
                    color = RevOxColors.Accent.copy(alpha = 0.12f)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(if (session.osVersion.contains("Android")) "A" else "D",
                            color = RevOxColors.Accent, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(session.device, color = RevOxColors.Primary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(session.osVersion, color = RevOxColors.Secondary, fontSize = 12.sp)
                }
                if (current) {
                    Surface(color = RevOxColors.Accent.copy(alpha = 0.13f), shape = RoundedCornerShape(9.dp)) {
                        Text("Текущее", Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            color = RevOxColors.Accent, fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(15.dp))
            SessionRow("IP-адрес", session.ip)
            SessionRow("Версия NEXWI", session.appVersion)
            SessionRow("Первый вход", session.createdAt)
            SessionRow("Последняя активность", session.lastUsedAt)
            if (!current) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onRevoke, enabled = !busy,
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, RevOxColors.Error.copy(alpha = 0.55f))
                ) { Text(if (busy) "Завершаем..." else "Завершить сеанс", color = RevOxColors.Error, fontSize = 13.sp) }
            }
        }
    }
}

@Composable
private fun SessionRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        Text(label, Modifier.weight(1f), color = RevOxColors.Secondary, fontSize = 11.sp)
        Spacer(Modifier.width(10.dp))
        Text(value, color = RevOxColors.Primary, fontSize = 11.sp)
    }
}
