package com.revox.messenger

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import org.webrtc.EglBase
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack
import com.revox.messenger.ui.theme.RevOxColors
import org.json.JSONObject

private val IconColor = Color(0xFFE8E8EA)
private val CallRed = Color(0xFFE5484D)

@Composable
private fun RevOxIcon(
    name: String,
    modifier: Modifier = Modifier,
    tint: Color = IconColor
) {
    Canvas(modifier = modifier) {
        scale(size.width / 48f, size.height / 48f) {
            val stroke = Stroke(
                width = 2.4f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )

            fun line(x1: Float, y1: Float, x2: Float, y2: Float) {
                drawLine(tint, androidx.compose.ui.geometry.Offset(x1, y1),
                    androidx.compose.ui.geometry.Offset(x2, y2), stroke.width,
                    cap = StrokeCap.Round)
            }

            fun path(points: List<Pair<Float, Float>>, close: Boolean = false) {
                val p = Path().apply {
                    moveTo(points.first().first, points.first().second)
                    points.drop(1).forEach { lineTo(it.first, it.second) }
                    if (close) close()
                }
                drawPath(p, tint, style = stroke)
            }

            fun circle(x: Float, y: Float, r: Float) {
                drawCircle(
                    tint, r,
                    center = androidx.compose.ui.geometry.Offset(x, y),
                    style = stroke
                )
            }

            when (name) {
                "phone" -> {
                    path(listOf(14f to 7f, 9f to 10f, 10f to 17f, 16f to 27f,
                        25f to 36f, 34f to 39f, 40f to 34f, 35f to 27f,
                        30f to 31f, 25f to 29f, 19f to 23f, 17f to 18f,
                        21f to 13f, 14f to 7f), true)
                }
                "video" -> {
                    path(listOf(7f to 14f, 29f to 14f, 32f to 17f,
                        32f to 31f, 29f to 34f, 7f to 34f, 5f to 31f,
                        5f to 17f, 7f to 14f))
                    path(listOf(32f to 21f, 42f to 15f, 42f to 33f,
                        32f to 27f))
                }
                "mic" -> {
                    drawRoundRect(
                        tint,
                        topLeft = androidx.compose.ui.geometry.Offset(17f, 5f),
                        size = androidx.compose.ui.geometry.Size(14f, 25f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f),
                        style = stroke
                    )
                    drawArc(tint, 0f, 180f, false,
                        androidx.compose.ui.geometry.Offset(10f, 14f),
                        androidx.compose.ui.geometry.Size(28f, 25f), style = stroke)
                    line(24f, 39f, 24f, 44f)
                    line(17f, 44f, 31f, 44f)
                }
                "mic-off" -> {
                    line(7f, 7f, 41f, 41f)
                    drawRoundRect(tint,
                        androidx.compose.ui.geometry.Offset(17f, 5f),
                        androidx.compose.ui.geometry.Size(14f, 25f),
                        androidx.compose.ui.geometry.CornerRadius(8f),
                        style = stroke)
                    path(listOf(10f to 23f, 10f to 27f, 13f to 34f,
                        20f to 38f, 28f to 38f, 34f to 34f))
                    line(24f, 39f, 24f, 44f)
                }
                "video-off" -> {
                    line(6f, 6f, 42f, 42f)
                    path(listOf(7f to 14f, 25f to 14f))
                    path(listOf(32f to 21f, 42f to 15f, 42f to 33f, 32f to 27f))
                    path(listOf(7f to 14f, 5f to 17f, 5f to 31f,
                        7f to 34f, 25f to 34f))
                }
                "speaker" -> {
                    path(listOf(6f to 18f, 15f to 18f, 26f to 8f,
                        26f to 40f, 15f to 30f, 6f to 30f, 6f to 18f))
                    path(listOf(31f to 16f, 36f to 24f, 31f to 32f))
                    path(listOf(35f to 10f, 43f to 24f, 35f to 38f))
                }
                "switch" -> {
                    path(listOf(8f to 17f, 15f to 10f, 39f to 10f))
                    path(listOf(33f to 5f, 39f to 10f, 33f to 15f))
                    path(listOf(40f to 31f, 33f to 38f, 9f to 38f))
                    path(listOf(15f to 33f, 9f to 38f, 15f to 43f))
                }
                "end" -> {
                    path(listOf(6f to 28f, 12f to 22f, 19f to 19f,
                        29f to 19f, 36f to 22f, 42f to 28f,
                        36f to 35f, 30f to 30f, 24f to 29f,
                        18f to 30f, 12f to 35f, 6f to 28f))
                }
                "plus" -> {
                    line(24f, 9f, 24f, 39f)
                    line(9f, 24f, 39f, 24f)
                }
                "incoming" -> {
                    path(listOf(10f to 11f, 10f to 25f, 24f to 25f))
                    path(listOf(17f to 18f, 10f to 25f, 17f to 32f))
                    path(listOf(24f to 38f, 31f to 31f, 38f to 38f))
                }
                "outgoing" -> {
                    path(listOf(38f to 37f, 38f to 23f, 24f to 23f))
                    path(listOf(31f to 30f, 38f to 23f, 31f to 16f))
                    path(listOf(24f to 10f, 17f to 17f, 10f to 10f))
                }
                "missed" -> {
                    path(listOf(8f to 13f, 15f to 20f, 22f to 17f,
                        29f to 24f, 36f to 17f))
                    line(29f, 17f, 36f, 17f)
                    line(36f, 17f, 36f, 24f)
                }
            }
        }
    }
}

@Composable
fun CallsScreen(token: String, onNewCall: () -> Unit) {
    var selectedFilter by remember { mutableStateOf("Все") }
    var calls by remember { mutableStateOf(emptyList<JSONObject>()) }
    var loading by remember { mutableStateOf(true) }
    var historyError by remember { mutableStateOf("") }

    LaunchedEffect(token) {
        try {
            val result = NativeApi.loadCallHistory(token)
            calls = (0 until result.length()).mapNotNull { result.optJSONObject(it) }
        } catch (e: Exception) {
            historyError = e.message ?: "Не удалось загрузить историю"
        } finally {
            loading = false
        }
    }

    val visibleCalls = calls.filter {
        selectedFilter == "Все" ||
            (selectedFilter == "Пропущенные" && it.optString("status") == "missed")
    }

    Column(
        modifier = Modifier.fillMaxSize().background(RevOxColors.Background)
            .statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(top = 18.dp, bottom = 112.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Звонки", color = RevOxColors.Primary,
                    fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text("Аудио и видео", color = RevOxColors.Secondary, fontSize = 13.sp)
            }
            Surface(onClick = onNewCall, shape = CircleShape,
                color = RevOxColors.SurfaceElevated) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    RevOxIcon("plus", Modifier.size(23.dp), RevOxColors.Accent)
                }
            }
        }

        Spacer(Modifier.height(26.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("Все", "Пропущенные").forEach { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text(filter, fontSize = 13.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = RevOxColors.SurfaceElevated,
                        selectedLabelColor = RevOxColors.Primary,
                        labelColor = RevOxColors.Secondary
                    )
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        when {
            loading -> Box(Modifier.fillMaxWidth().padding(28.dp),
                contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = RevOxColors.Accent)
            }
            historyError.isNotBlank() -> Text(historyError,
                color = RevOxColors.Error, fontSize = 12.sp)
            visibleCalls.isEmpty() -> Surface(
                modifier = Modifier.fillMaxWidth(),
                color = RevOxColors.Surface,
                shape = RoundedCornerShape(22.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, RevOxColors.Border)
            ) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(66.dp).clip(RoundedCornerShape(22.dp))
                        .background(RevOxColors.SurfaceElevated),
                        contentAlignment = Alignment.Center) {
                        RevOxIcon("phone", Modifier.size(28.dp), RevOxColors.Accent)
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(if (selectedFilter == "Все") "История пока пуста"
                        else "Нет пропущенных звонков",
                        color = RevOxColors.Primary, fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(7.dp))
                    Text("Здесь будут отображаться реальные входящие и исходящие вызовы.",
                        color = RevOxColors.Secondary, fontSize = 12.sp,
                        textAlign = TextAlign.Center)
                }
            }
            else -> visibleCalls.forEach { call ->
                val peer = listOf(call.optString("peer_first_name"),
                    call.optString("peer_last_name")).filter { it.isNotBlank() }
                    .joinToString(" ").ifBlank { call.optString("peer_username", "Пользователь") }
                val status = when (call.optString("status")) {
                    "missed" -> "Пропущенный"
                    "rejected" -> "Отклонён"
                    "accepted", "ended" -> "Завершён"
                    else -> "Не отвечен"
                }
                val direction = if (call.optString("direction") == "outgoing")
                    "Исходящий" else "Входящий"
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp),
                    color = RevOxColors.Surface, shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, RevOxColors.Border)
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(42.dp).clip(CircleShape)
                            .background(RevOxColors.SurfaceElevated),
                            contentAlignment = Alignment.Center) {
                            RevOxIcon(if (call.optBoolean("is_video")) "video" else "phone",
                                Modifier.size(21.dp), RevOxColors.Accent)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(peer, color = RevOxColors.Primary, fontSize = 14.sp,
                                fontWeight = FontWeight.Medium)
                            Text("$direction · $status",
                                color = if (call.optString("status") == "missed")
                                    CallRed else RevOxColors.Secondary, fontSize = 11.sp)
                            Text(call.optString("started_at").replace("T", " ").take(16),
                                color = RevOxColors.Muted, fontSize = 10.sp)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Text("БЫСТРЫЙ ДОСТУП", color = RevOxColors.Muted,
            fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.4.sp)
        Spacer(Modifier.height(12.dp))
        CallActionCard("phone", "Новый аудиозвонок",
            "Голосовой вызов без видео", onNewCall)
        Spacer(Modifier.height(10.dp))
        CallActionCard("video", "Новый видеозвонок",
            "Звонок с камерой", onNewCall)
    }
}

@Composable
private fun CallActionCard(
    icon: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        color = RevOxColors.Surface,
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, RevOxColors.Border)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(RevOxColors.SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                RevOxIcon(icon, Modifier.size(22.dp), RevOxColors.Accent)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = RevOxColors.Primary,
                    fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(4.dp))
                Text(subtitle, color = RevOxColors.Secondary, fontSize = 11.sp)
            }
            Text("›", color = RevOxColors.Secondary, fontSize = 25.sp)
        }
    }
}

@Composable
private fun CallVideoSurface(
    track: VideoTrack,
    eglContext: EglBase.Context,
    modifier: Modifier = Modifier,
    mirror: Boolean = false
) {
    val context = LocalContext.current
    val renderer = remember(track, eglContext) {
        SurfaceViewRenderer(context).apply {
            init(eglContext, null)
            setEnableHardwareScaler(true)
            setMirror(mirror)
            setZOrderMediaOverlay(mirror)
            track.addSink(this)
        }
    }

    DisposableEffect(renderer, track) {
        onDispose {
            try {
                track.removeSink(renderer)
                renderer.release()
            } catch (_: Exception) {
            }
        }
    }

    AndroidView(
        factory = { renderer },
        modifier = modifier
    )
}

@Composable
internal fun rememberCallDuration(call: NativeCallState): String {
    var now by remember(call.callId) { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(call.callId, call.status, call.connectedAt) {
        while (call.status == "active") {
            now = System.currentTimeMillis()
            kotlinx.coroutines.delay(1000)
        }
    }
    val seconds = if (call.connectedAt > 0L) {
        ((now - call.connectedAt).coerceAtLeast(0L) / 1000L).toInt()
    } else 0
    return "%02d:%02d".format(seconds / 60, seconds % 60)
}

@Composable
fun ActiveCallScreen(
    name: String,
    status: String,
    duration: String,
    isVideo: Boolean,
    microphoneEnabled: Boolean,
    cameraEnabled: Boolean,
    speakerphoneEnabled: Boolean = false,
    localVideoTrack: VideoTrack? = null,
    remoteVideoTrack: VideoTrack? = null,
    eglContext: EglBase.Context? = null,
    onSpeakerToggle: () -> Unit = {},
    onMicrophoneToggle: () -> Unit,
    onCameraToggle: () -> Unit,
    onSwitchCamera: () -> Unit,
    onEndCall: () -> Unit
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF08090B))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (isVideo) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(8.dp))

                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color(0xFF17191D))
                        .border(
                            1.dp,
                            Color(0x22FFFFFF),
                            RoundedCornerShape(28.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (remoteVideoTrack != null && eglContext != null) {
                        CallVideoSurface(
                            track = remoteVideoTrack,
                            eglContext = eglContext,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CallAvatar(name, 92)
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "Видео собеседника",
                            color = Color.White,
                            fontSize = 14.sp
                        )
                        Text(
                            status,
                            color = Color(0xFFAAAAAA),
                            fontSize = 12.sp
                        )
                    }

                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .size(width = 104.dp, height = 148.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF292C32))
                            .border(
                                1.dp,
                                Color(0x44FFFFFF),
                                RoundedCornerShape(18.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (localVideoTrack != null && eglContext != null) {
                            CallVideoSurface(
                                track = localVideoTrack,
                                eglContext = eglContext,
                                modifier = Modifier.fillMaxSize(),
                                mirror = true
                            )
                        } else {
                            Text("Вы", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    name,
                    color = Color.White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "$status · $duration",
                    color = Color(0xFFAAAAAA),
                    fontSize = 12.sp
                )
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CallAvatar(name, 112)
                Spacer(Modifier.height(25.dp))
                Text(
                    name,
                    color = Color.White,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                Text(status, color = Color(0xFFAAAAAA), fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Text(duration, color = Color(0xFFAAAAAA), fontSize = 12.sp)
            }
        }

        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CallControl(
                if (microphoneEnabled) "mic" else "mic-off",
                "Микрофон",
                microphoneEnabled,
                onMicrophoneToggle
            )
            CallControl(
                "speaker",
                "Динамик",
                speakerphoneEnabled,
                onSpeakerToggle
            )

            if (isVideo) {
                CallControl(
                    if (cameraEnabled) "video" else "video-off",
                    "Камера",
                    cameraEnabled,
                    onCameraToggle
                )
                CallControl(
                    "switch",
                    "Сменить",
                    true,
                    onSwitchCamera
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    onClick = onEndCall,
                    modifier = Modifier.size(62.dp),
                    shape = CircleShape,
                    color = CallRed
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        RevOxIcon(
                            "end",
                            Modifier.size(28.dp),
                            Color.White
                        )
                    }
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    "Завершить",
                    color = Color.White,
                    fontSize = 10.sp
                )
            }
        }
    }
}
@Composable
private fun CallAvatar(name: String, size: Int) {
    Box(
        Modifier.size(size.dp).clip(CircleShape)
            .background(Color(0xFF292C32))
            .border(1.dp, Color(0x33FFFFFF), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.trim().take(1).uppercase().ifBlank { "N" },
            color = Color.White,
            fontSize = (size / 2.5).sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun CallControl(
    icon: String,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            modifier = Modifier.size(58.dp),
            shape = CircleShape,
            color = if (active) Color(0xFF292C32) else Color(0xFF55585E)
        ) {
            Box(contentAlignment = Alignment.Center) {
                RevOxIcon(icon, Modifier.size(25.dp), Color.White)
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(label, color = Color.White, fontSize = 10.sp)
    }
}
