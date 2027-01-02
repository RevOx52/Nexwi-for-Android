package com.revox.messenger

import android.content.Context
import android.app.Activity

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.PeopleAlt
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.revox.messenger.ui.theme.RevOxColors
import com.revox.messenger.ui.theme.RevOxTheme
import org.json.JSONObject
import org.webrtc.EglBase
import org.webrtc.VideoTrack
import io.socket.emitter.Emitter
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.alpha

private enum class Page {
    AUTH, CHATS, CONTACTS, CHAT, CALLS, PROFILE, SETTINGS, SESSIONS
}

class MainActivity : ComponentActivity() {

    companion object {
        var pendingCallPayload by mutableStateOf<JSONObject?>(null)
            private set

        @Volatile
        var startupComplete: Boolean = false

        @Volatile
        var isForeground: Boolean = false

        fun clearPendingCall() {
            pendingCallPayload = null
        }
    }

    override fun onStart() {
        super.onStart()
        isForeground = true
    }

    override fun onStop() {
        isForeground = false
        super.onStop()
    }

    fun setIncomingCallWindowMode(enabled: Boolean) {
        if (android.os.Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(enabled)
            setTurnScreenOn(enabled)
        } else {
            val flags =
                android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON

            if (enabled) {
                window.addFlags(flags)
            } else {
                window.clearFlags(flags)
            }
        }
    }

    private fun readIncomingCall(intent: android.content.Intent?) {
        val callId = intent?.getStringExtra("callId").orEmpty()
        if (callId.isBlank()) return

        pendingCallPayload = JSONObject()
            .put("callId", callId)
            .put("chatId", intent?.getStringExtra("chatId")?.toIntOrNull() ?: 0)
            .put("fromUserId", intent?.getStringExtra("fromUserId")?.toIntOrNull() ?: 0)
            .put("fromUserName", intent?.getStringExtra("fromUserName").orEmpty())
            .put("video", intent?.getStringExtra("video") == "true")

        intent?.removeExtra("callId")
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIncomingCall(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        startupComplete = false
        installSplashScreen().setKeepOnScreenCondition { !startupComplete }
        super.onCreate(savedInstanceState)
        readIncomingCall(intent)

        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                501
            )
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).show(
            WindowInsetsCompat.Type.systemBars()
        )

        setContent {
            val uiPreferences = remember {
                getSharedPreferences("revox_ui", MODE_PRIVATE)
            }
            var themeMode by remember {
                mutableStateOf(
                    uiPreferences.getString("theme_mode", "system") ?: "system"
                )
            }

            RevOxTheme(themeMode = themeMode) {
                RevOxApp(
                    themeMode = themeMode,
                    onThemeModeChange = { mode ->
                        themeMode = mode
                        uiPreferences.edit()
                            .putString("theme_mode", mode)
                            .apply()
                    }
                )
            }
        }
    }
}

@Composable
private fun RevOxApp(
    themeMode: String,
    onThemeModeChange: (String) -> Unit
) {
    var page by remember { mutableStateOf(Page.AUTH) }
    val backStack = remember { mutableStateListOf<Page>() }
    var showNexwiSplash by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (!MainActivity.startupComplete) kotlinx.coroutines.delay(40)
        kotlinx.coroutines.delay(1450)
        showNexwiSplash = false
    }

    fun navigateTo(destination: Page) {
        if (page != destination) {
            backStack.add(page)
            page = destination
        }
    }

    fun selectTab(destination: Page) {
        backStack.clear()
        page = destination
    }

    fun goBack() {
        page = if (backStack.isNotEmpty()) {
            backStack.removeAt(backStack.lastIndex)
        } else {
            Page.CHATS
        }
    }
    var authMode by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var authStage by remember { mutableStateOf(AuthStage.EMAIL) }
    var verificationCode by remember { mutableStateOf("") }
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPassword by remember { mutableStateOf("") }
    var selectedAvatarUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var authMessage by remember { mutableStateOf("") }
    var search by remember { mutableStateOf("") }
    val context = LocalContext.current
    val avatarPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        selectedAvatarUri = uri
    }
    val uiPreferences = remember(context) {
        context.getSharedPreferences("revox_ui", Context.MODE_PRIVATE)
    }
    var notifications by remember {
        mutableStateOf(uiPreferences.getBoolean("notifications", true))
    }
    var sounds by remember {
        mutableStateOf(uiPreferences.getBoolean("sounds", true))
    }
    var animations by remember {
        mutableStateOf(uiPreferences.getBoolean("animations", true))
    }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    fun saveSettingsToServer(
        notificationsValue: Boolean = notifications,
        soundsValue: Boolean = sounds,
        animationsValue: Boolean = animations,
        themeValue: String = themeMode
    ) {
        uiPreferences.edit()
            .putBoolean("notifications", notificationsValue)
            .putBoolean("sounds", soundsValue)
            .putBoolean("animations", animationsValue)
            .putString("theme_mode", themeValue)
            .apply()

        val token = NativeApi.token(context)
        if (token.isBlank()) return

        val payload = JSONObject()
            .put("notifications", notificationsValue)
            .put("sounds", soundsValue)
            .put("animations", animationsValue)
            .put("theme", themeValue)

        scope.launch {
            try {
                NativeApi.saveSettings(token, payload)
            } catch (error: Exception) {
                snackbarHostState.showSnackbar(
                    error.message ?: "Не удалось синхронизировать настройки"
                )
            }
        }
    }

    var isAuthenticating by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            val savedToken = NativeApi.token(context)

            if (savedToken.isBlank()) {
                page = Page.AUTH
            } else {
                page = Page.CHATS
                NativeSocket.connect(savedToken)

                try {
                    val user = kotlinx.coroutines.withTimeoutOrNull(1800L) {
                        NativeApi.loadMe(savedToken)
                    }

                    if (user != null) {
                        NativeApi.saveSession(context, savedToken, user)
                    }
                } catch (e: NativeApiException) {
                    if (e.statusCode == 401) {
                        NativeApi.clearSession(context)
                        NativeSocket.disconnect()
                        page = Page.AUTH
                        authMessage = "Сессия завершена. Войди снова."
                    }
                } catch (_: Exception) {
                    // При временной сетевой ошибке сохраняем локальную сессию.
                }
            }
        } finally {
            MainActivity.startupComplete = true
        }
    }

    var activeChatId by remember { mutableIntStateOf(0) }
    var activeChatTitle by remember { mutableStateOf("") }
    var activeChatUserId by remember { mutableIntStateOf(0) }
    var incomingCall by remember {
        mutableStateOf(MainActivity.pendingCallPayload?.let {
            JSONObject(it.toString())
        })
    }
    LaunchedEffect(MainActivity.pendingCallPayload) {
        MainActivity.pendingCallPayload?.let {
            incomingCall = JSONObject(it.toString())
            MainActivity.clearPendingCall()
        }
    }

    LaunchedEffect(incomingCall) {
        val activity = context as? MainActivity
        activity?.setIncomingCallWindowMode(incomingCall != null)

        if (incomingCall != null) {
            androidx.core.app.NotificationManagerCompat
                .from(context)
                .cancel(701)
        }
    }
    var pendingIncomingCall by remember { mutableStateOf<JSONObject?>(null) }
    var pendingOutgoingCall by remember { mutableStateOf<JSONObject?>(null) }
    var activeCall by remember { mutableStateOf(NativeCallManager.currentCall()) }
    var localVideoTrack by remember { mutableStateOf<VideoTrack?>(null) }
    var remoteVideoTrack by remember { mutableStateOf<VideoTrack?>(null) }
    var callEglContext by remember { mutableStateOf<EglBase.Context?>(null) }
    val incomingPermissionScope = rememberCoroutineScope()

    DisposableEffect(Unit) {
        NativeCallManager.onStateChanged = { state ->
            activeCall = state
        }
        NativeCallManager.onVideoTracksChanged = { local, remote, egl ->
            localVideoTrack = local
            remoteVideoTrack = remote
            callEglContext = egl
        }
        NativeCallManager.onError = { message ->
            incomingPermissionScope.launch {
                snackbarHostState.showSnackbar(message)
            }
        }
        onDispose {
            NativeCallManager.onStateChanged = null
            NativeCallManager.onError = null
            NativeCallManager.onVideoTracksChanged = null
        }
    }

    val incomingPermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            pendingIncomingCall?.let { pending ->
                pendingIncomingCall = null

                val chatId = pending.optInt("chatId")
                val callerId = pending.optInt("fromUserId")
                val callerName = pending.optString("fromUserName")
                    .ifBlank { "Неизвестный пользователь" }
                val callId = pending.optString("callId")
                val video = pending.optBoolean("video")

                val audioGranted =
                    permissions[Manifest.permission.RECORD_AUDIO] == true
                val cameraGranted =
                    !video || permissions[Manifest.permission.CAMERA] == true

                if (audioGranted && cameraGranted) {
                    NativeCallManager.acceptIncoming(
                        context = context,
                        token = NativeApi.token(context),
                        chatId = chatId,
                        peerUserId = callerId,
                        peerName = callerName,
                        callId = callId,
                        video = video
                    )
                } else {
                    NativeSocket.emit(
                        "call:reject",
                        JSONObject()
                            .put("chatId", chatId)
                            .put("targetUserId", callerId)
                            .put("callId", callId)
                    )
                    incomingPermissionScope.launch {
                        snackbarHostState.showSnackbar(
                            "Для звонка необходимо разрешить доступ к микрофону и камере"
                        )
                    }
                }
            }
        }

    val outgoingPermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            pendingOutgoingCall?.let { pending ->
                pendingOutgoingCall = null

                val video = pending.optBoolean("video")
                val audioGranted =
                    permissions[Manifest.permission.RECORD_AUDIO] == true
                val cameraGranted =
                    !video || permissions[Manifest.permission.CAMERA] == true

                if (audioGranted && cameraGranted) {
                    NativeCallManager.startOutgoing(
                        context = context,
                        token = NativeApi.token(context),
                        chatId = pending.optInt("chatId"),
                        peerUserId = pending.optInt("peerUserId"),
                        peerName = pending.optString("peerName"),
                        video = video
                    )
                } else {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            "Для звонка необходимо разрешить доступ к микрофону и камере"
                        )
                    }
                }
            }
        }

    fun requestOutgoingCall(video: Boolean) {
        if (activeChatUserId <= 0) {
            scope.launch {
                snackbarHostState.showSnackbar(
                    "Не удалось определить собеседника"
                )
            }
            return
        }

        pendingOutgoingCall = JSONObject()
            .put("chatId", activeChatId)
            .put("peerUserId", activeChatUserId)
            .put("peerName", activeChatTitle)
            .put("video", video)

        val requiredPermissions = if (video) {
            arrayOf(
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.CAMERA
            )
        } else {
            arrayOf(Manifest.permission.RECORD_AUDIO)
        }

        outgoingPermissionLauncher.launch(requiredPermissions)
    }

    DisposableEffect(Unit) {
        val incomingListener = Emitter.Listener { args ->
            val data = args.firstOrNull() as? JSONObject ?: return@Listener
            incomingCall = JSONObject(data.toString())
        }
        val endedListener = Emitter.Listener { args ->
            val data = args.firstOrNull() as? JSONObject ?: return@Listener
            if (incomingCall?.optString("callId") == data.optString("callId")) {
                incomingCall = null
            }
        }
        val rejectedListener = Emitter.Listener { args ->
            val data = args.firstOrNull() as? JSONObject ?: return@Listener
            if (incomingCall?.optString("callId") == data.optString("callId")) {
                incomingCall = null
            }
        }

        NativeSocket.on("call:incoming", incomingListener)
        NativeSocket.on("call:ended", endedListener)
        NativeSocket.on("call:rejected", rejectedListener)

        onDispose {
            NativeSocket.off("call:incoming", incomingListener)
            NativeSocket.off("call:ended", endedListener)
            NativeSocket.off("call:rejected", rejectedListener)
        }
    }

    val isMain = page != Page.AUTH

    LaunchedEffect(page) {
        if (page == Page.SETTINGS) {
            val token = NativeApi.token(context)
            if (token.isNotBlank()) {
                try {
                    val remote = NativeApi.loadSettings(token)

                    notifications = remote.optBoolean("notifications", notifications)
                    sounds = remote.optBoolean("sounds", sounds)
                    animations = remote.optBoolean("animations", animations)

                    val remoteTheme = remote.optString("theme", themeMode)
                    if (remoteTheme in listOf("system", "light", "dark")) {
                        onThemeModeChange(remoteTheme)
                    }

                    uiPreferences.edit()
                        .putBoolean("notifications", notifications)
                        .putBoolean("sounds", sounds)
                        .putBoolean("animations", animations)
                        .putString("theme_mode", remoteTheme)
                        .apply()
                } catch (error: Exception) {
                    snackbarHostState.showSnackbar(
                        error.message ?: "Не удалось загрузить настройки"
                    )
                }
            }
        }
    }


    LaunchedEffect(authMessage, isMain) {
        if (isMain && authMessage.isNotBlank()) {
            snackbarHostState.showSnackbar(
                message = authMessage,
                duration = SnackbarDuration.Short
            )
            authMessage = ""
        }
    }

    BackHandler(enabled = isMain) {
        goBack()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RevOxColors.Background)
    ) {
        AnimatedContent(
            targetState = page,
            label = "page_transition"
        ) { target ->
            when (target) {
                Page.AUTH -> EmailAuthScreen(
                    stage = authStage,
                    email = email,
                    code = verificationCode,
                    firstName = firstName,
                    lastName = lastName,
                    password = password,
                    confirmPassword = confirmPassword,
                    avatarSelected = selectedAvatarUri != null,
                    message = authMessage,
                    loading = isAuthenticating,
                    onEmail = { email = it },
                    onCode = { verificationCode = it },
                    onFirstName = { firstName = it },
                    onLastName = { lastName = it },
                    onPassword = { password = it },
                    onConfirmPassword = { confirmPassword = it },
                    onPickAvatar = { avatarPicker.launch("image/*") },
                    onGoogleSignIn = {
                        if (!isAuthenticating) {
                            isAuthenticating = true
                            authMessage = ""
                            scope.launch {
                                try {
                                    val google = GoogleSignInManager.signIn(context)
                                    val result = NativeApi.googleSignIn(
                                        idToken = google.idToken,
                                        nonce = google.nonce
                                    )
                                    val token = result.optString("token")
                                    val user = result.optJSONObject("user")
                                        ?: throw Exception("Сервер не вернул профиль")

                                    if (token.isBlank()) {
                                        throw Exception("Сервер не вернул токен")
                                    }

                                    NativeApi.saveSession(context, token, user)
                                    NativeSocket.connect(token)
                                    authMessage = ""
                                    page = Page.CHATS
                                } catch (e: Exception) {
                                    authMessage = e.message
                                        ?: "Не удалось войти через Google"
                                } finally {
                                    isAuthenticating = false
                                }
                            }
                        }
                    },
                    onBack = {
                        authStage = AuthStage.EMAIL
                        verificationCode = ""
                        password = ""
                        confirmPassword = ""
                        authMessage = ""
                    },
                    onSubmit = {
                        if (!isAuthenticating) {
                            when (authStage) {
                                AuthStage.EMAIL -> {
                                    if (!email.trim().matches(
                                            Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
                                        )
                                    ) {
                                        authMessage = "Проверь адрес электронной почты"
                                    } else {
                                        isAuthenticating = true
                                        authMessage = ""
                                        scope.launch {
                                            try {
                                                NativeApi.sendVerificationCode(email)
                                                authStage = AuthStage.CODE
                                                authMessage = "Код отправлен. Проверь входящие письма и папку «Спам»."
                                            } catch (e: Exception) {
                                                authMessage = e.message ?: "Не удалось отправить код"
                                            } finally {
                                                isAuthenticating = false
                                            }
                                        }
                                    }
                                }

                                AuthStage.CODE -> {
                                    if (verificationCode.length != 6) {
                                        authMessage = "Введи шестизначный код"
                                    } else {
                                        isAuthenticating = true
                                        authMessage = ""
                                        scope.launch {
                                            try {
                                                val result = NativeApi.verifyCode(
                                                    email,
                                                    verificationCode
                                                )

                                                authStage = if (result.optBoolean("hasPassword")) {
                                                    AuthStage.LOGIN
                                                } else {
                                                    AuthStage.SET_PASSWORD
                                                }

                                                password = ""
                                                confirmPassword = ""
                                                authMessage = if (result.optBoolean("hasPassword")) {
                                                    "Почта подтверждена"
                                                } else {
                                                    "Почта подтверждена. Создай пароль."
                                                }
                                            } catch (e: Exception) {
                                                authMessage = e.message ?: "Не удалось проверить код"
                                            } finally {
                                                isAuthenticating = false
                                            }
                                        }
                                    }
                                }

                                AuthStage.LOGIN -> {
                                    if (password.isBlank()) {
                                        authMessage = "Введи пароль"
                                    } else {
                                        isAuthenticating = true
                                        authMessage = ""
                                        scope.launch {
                                            try {
                                                val result = NativeApi.login(email, password)
                                                val token = result.optString("token")
                                                val user = result.optJSONObject("user")
                                                    ?: throw Exception("Сервер не вернул профиль")

                                                if (token.isBlank()) {
                                                    throw Exception("Сервер не вернул токен")
                                                }

                                                NativeApi.saveSession(context, token, user)
                                                NativeSocket.connect(token)
                                                password = ""
                                                page = Page.CHATS
                                            } catch (e: Exception) {
                                                authMessage = e.message ?: "Не удалось войти"
                                            } finally {
                                                isAuthenticating = false
                                            }
                                        }
                                    }
                                }

                                AuthStage.SET_PASSWORD -> {
                                    when {
                                        password.length < 8 ->
                                            authMessage = "Пароль должен содержать минимум 8 символов"

                                        password.length > 200 ->
                                            authMessage = "Пароль слишком длинный"

                                        password != confirmPassword ->
                                            authMessage = "Пароли не совпадают"

                                        else -> {
                                            isAuthenticating = true
                                            authMessage = ""
                                            scope.launch {
                                                try {
                                                    val result = NativeApi.setPassword(
                                                        email,
                                                        password
                                                    )

                                                    val token = result.optString("token")
                                                    val user = result.optJSONObject("user")

                                                    if (token.isNotBlank() && user != null) {
                                                        NativeApi.saveSession(context, token, user)
                                                        NativeSocket.connect(token)
                                                        password = ""
                                                        confirmPassword = ""
                                                        page = Page.CHATS
                                                    } else if (result.optBoolean("needsProfile")) {
                                                        authStage = AuthStage.PROFILE
                                                        authMessage = "Пароль сохранён. Заполни профиль."
                                                    } else {
                                                        throw Exception("Неожиданный ответ сервера")
                                                    }
                                                } catch (e: Exception) {
                                                    authMessage = e.message ?: "Не удалось сохранить пароль"
                                                } finally {
                                                    isAuthenticating = false
                                                }
                                            }
                                        }
                                    }
                                }

                                AuthStage.PROFILE -> {
                                    if (firstName.isBlank()) {
                                        authMessage = "Укажи имя"
                                    } else {
                                        isAuthenticating = true
                                        authMessage = ""
                                        scope.launch {
                                            try {
                                                val result = NativeApi.completeRegistration(
                                                    email = email,
                                                    firstName = firstName,
                                                    lastName = lastName
                                                )

                                                val token = result.optString("token")
                                                val user = result.optJSONObject("user")
                                                    ?: throw Exception("Сервер не вернул профиль")

                                                if (token.isBlank()) {
                                                    throw Exception("Сервер не вернул токен")
                                                }

                                                if (selectedAvatarUri != null) {
                                                    val avatar = NativeApi.uploadAvatar(
                                                        context,
                                                        token,
                                                        selectedAvatarUri!!
                                                    )
                                                    user.put("avatar", avatar)
                                                }

                                                NativeApi.saveSession(context, token, user)
                                                NativeSocket.connect(token)

                                                password = ""
                                                confirmPassword = ""
                                                page = Page.CHATS
                                            } catch (e: Exception) {
                                                authMessage = e.message
                                                    ?: "Не удалось создать аккаунт"
                                            } finally {
                                                isAuthenticating = false
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                )
                Page.CHATS -> ChatListScreen(
                    token = NativeApi.token(context),
                    onOpenChat = { id, title, userId ->
                        activeChatId = id
                        activeChatTitle = title
                        activeChatUserId = userId
                        navigateTo(Page.CHAT)
                    },
                    onNewChat = { navigateTo(Page.CONTACTS) }
                )

                Page.CONTACTS -> ContactsSearchScreen(
                    token = NativeApi.token(context),
                    onBack = { goBack() },
                    onOpenChat = { id, title, userId ->
                        activeChatId = id
                        activeChatTitle = title
                        activeChatUserId = userId
                        navigateTo(Page.CHAT)
                    }
                )

                Page.CHAT -> ConversationScreen(
                    token = NativeApi.token(context),
                    chatId = activeChatId,
                    title = activeChatTitle,
                    currentUserId = NativeApi.userId(context),
                    peerUserId = activeChatUserId,
                    onBack = { goBack() },
                    onAudioCall = { requestOutgoingCall(false) },
                    onVideoCall = { requestOutgoingCall(true) }
                )

                Page.CALLS -> CallsScreen(
                    token = NativeApi.token(context),
                    onNewCall = { navigateTo(Page.CONTACTS) }
                )

                Page.PROFILE -> ProfileScreen(
                    token = NativeApi.token(context),
                    context = context,
                    onSettings = { navigateTo(Page.SETTINGS) },
                    onSessions = { navigateTo(Page.SESSIONS) }
                )

                Page.SESSIONS -> SessionsScreen(
                    onBack = { goBack() }
                )

                Page.SETTINGS -> SettingsScreen(
                    notifications = notifications,
                    onNotifications = {
                        notifications = it
                        uiPreferences.edit().putBoolean("notifications", it).apply()
                        saveSettingsToServer(notificationsValue = it)
                    },
                    sounds = sounds,
                    onSounds = {
                        sounds = it
                        uiPreferences.edit().putBoolean("sounds", it).apply()
                        saveSettingsToServer(soundsValue = it)
                    },
                    animations = animations,
                    onAnimations = {
                        animations = it
                        uiPreferences.edit().putBoolean("animations", it).apply()
                        saveSettingsToServer(animationsValue = it)
                    },
                    themeMode = themeMode,
                    onThemeMode = {
                        onThemeModeChange(it)
                        uiPreferences.edit().putString("theme_mode", it).apply()
                        saveSettingsToServer(themeValue = it)
                    },
                    onBack = { goBack() },
                    onSessions = { navigateTo(Page.SESSIONS) },
                    onPrivacy = {
                        authMessage = "Раздел конфиденциальности будет добавлен отдельно"
                    }
                )
            }
        }

        activeCall?.let { call ->
            val callStatus = when (call.status) {
                "calling" -> "Вызов..."
                "connecting" -> "Подключение..."
                "active" -> "На связи"
                else -> call.status
            }
            ActiveCallScreen(
                name = call.peerName,
                status = callStatus,
                duration = rememberCallDuration(call),
                isVideo = call.video,
                microphoneEnabled = call.microphoneEnabled,
                cameraEnabled = call.cameraEnabled,
                speakerphoneEnabled = call.speakerphoneEnabled,
                localVideoTrack = localVideoTrack,
                remoteVideoTrack = remoteVideoTrack,
                eglContext = callEglContext,
                onSpeakerToggle = { NativeCallManager.toggleSpeakerphone() },
                onMicrophoneToggle = { NativeCallManager.toggleMicrophone() },
                onCameraToggle = { NativeCallManager.toggleCamera() },
                onSwitchCamera = { NativeCallManager.switchCamera() },
                onEndCall = { NativeCallManager.endCall() }
            )
        }

        if (activeCall == null && isMain && page != Page.SETTINGS && page != Page.SESSIONS && page != Page.CHAT) {
            BottomNavigation(
                selected = page,
                onSelect = { selectTab(it) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp)
            )
        }

        incomingCall?.let { call ->
            val callerName = call.optString("fromUserName").ifBlank { "Неизвестный пользователь" }
            val chatId = call.optInt("chatId")
            val callerId = call.optInt("fromUserId")
            val callId = call.optString("callId")
            val isVideo = call.optBoolean("video")

            androidx.compose.ui.window.Dialog(
                onDismissRequest = {
                    NativeSocket.emit("call:reject", JSONObject()
                        .put("chatId", chatId).put("targetUserId", callerId).put("callId", callId))
                    incomingCall = null
                },
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF090B0F)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 42.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Spacer(Modifier.height(38.dp))
                            Text("NEXWI", color = Color(0xFF9BA8B8), fontSize = 12.sp, letterSpacing = 4.sp)
                            Spacer(Modifier.height(54.dp))
                            Surface(
                                modifier = Modifier.size(118.dp),
                                shape = androidx.compose.foundation.shape.CircleShape,
                                color = Color(0xFF202833),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x334D9BE6))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(callerName.trim().take(1).uppercase().ifBlank { "N" },
                                        color = Color.White, fontSize = 48.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                                }
                            }
                            Spacer(Modifier.height(28.dp))
                            Text(callerName, color = Color.White, fontSize = 25.sp,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                            Spacer(Modifier.height(10.dp))
                            Text(if (isVideo) "Входящий видеозвонок" else "Входящий аудиозвонок",
                                color = Color(0xFF9BA3AE), fontSize = 14.sp)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 26.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Surface(
                                    onClick = {
                                        NativeSocket.emit("call:reject", JSONObject()
                                            .put("chatId", chatId).put("targetUserId", callerId).put("callId", callId))
                                        incomingCall = null
                                    },
                                    modifier = Modifier.size(68.dp),
                                    shape = androidx.compose.foundation.shape.CircleShape,
                                    color = Color(0xFFE5484D)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("Отклонить", color = Color.White, fontSize = 10.sp)
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Surface(
                                    onClick = {
                                        pendingIncomingCall = JSONObject(call.toString())
                                        incomingCall = null
                                        val requiredPermissions = if (isVideo) {
                                            arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
                                        } else arrayOf(Manifest.permission.RECORD_AUDIO)
                                        incomingPermissionLauncher.launch(requiredPermissions)
                                    },
                                    modifier = Modifier.size(68.dp),
                                    shape = androidx.compose.foundation.shape.CircleShape,
                                    color = Color(0xFF24A66A)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("Ответить", color = Color.White, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    bottom = if (
                        page == Page.CHAT ||
                        page == Page.SETTINGS ||
                        page == Page.SESSIONS
                    ) 24.dp else 100.dp
                )
                .padding(horizontal = 20.dp)
        )

        if (showNexwiSplash) {
            NexwiAnimatedSplash(Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun NexwiAnimatedSplash(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "nexwi_splash")
    val pulse by transition.animateFloat(
        initialValue = 0.88f, targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(850), repeatMode = RepeatMode.Reverse
        ), label = "nexwi_splash_pulse"
    )
    val glow by transition.animateFloat(
        initialValue = 0.18f, targetValue = 0.48f,
        animationSpec = infiniteRepeatable(
            animation = tween(850), repeatMode = RepeatMode.Reverse
        ), label = "nexwi_splash_glow"
    )
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    Box(
        modifier = modifier.background(Color(0xFF080A0D)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(104.dp).scale(pulse)
                    .clip(RoundedCornerShape(32.dp))
                    .background(Color(0xFF171D25))
                    .border(1.dp, Color(0xFF6D9BCB).copy(alpha = glow), RoundedCornerShape(32.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("N", color = Color(0xFFEAF2FA), fontSize = 58.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(24.dp))
            Text("NEXWI", color = Color(0xFFF2F5F8), fontSize = 25.sp,
                fontWeight = FontWeight.SemiBold, letterSpacing = 5.sp,
                modifier = Modifier.alpha(if (visible) 1f else 0f))
            Spacer(Modifier.height(9.dp))
            Text("MESSENGER", color = Color(0xFF8794A3), fontSize = 10.sp,
                letterSpacing = 3.sp, modifier = Modifier.alpha(if (visible) 1f else 0f))
        }
    }
}

@Composable
private fun AuthScreen(
    email: String,
    onEmail: (String) -> Unit,
    password: String,
    onPassword: (String) -> Unit,
    passwordVisible: Boolean,
    onPasswordVisible: () -> Unit,
    register: Boolean,
    onRegister: () -> Unit,
    message: String,
    onSubmit: () -> Unit,
    loading: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 26.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(66.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(RevOxColors.SurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            Text("R", color = RevOxColors.Accent, fontSize = 36.sp)
        }

        Spacer(Modifier.height(32.dp))

        Text(
            if (register) "Создать аккаунт" else "С возвращением",
            color = RevOxColors.Primary,
            fontSize = 30.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "Общение без лишнего.",
            color = RevOxColors.Secondary,
            fontSize = 14.sp
        )

        Spacer(Modifier.height(34.dp))

        Text("Электронная почта", color = RevOxColors.Secondary, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = email,
            onValueChange = onEmail,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("name@example.com") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            colors = fieldColors()
        )

        Spacer(Modifier.height(18.dp))

        Text("Пароль", color = RevOxColors.Secondary, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = password,
            onValueChange = onPassword,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Минимум 8 символов") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            visualTransformation = if (passwordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                TextButton(onClick = onPasswordVisible) {
                    Text(
                        if (passwordVisible) "Скрыть" else "Показать",
                        color = RevOxColors.Accent,
                        fontSize = 11.sp
                    )
                }
            },
            colors = fieldColors()
        )

        if (message.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(message, color = RevOxColors.Accent, fontSize = 12.sp)
        }

        Spacer(Modifier.height(24.dp))

        Button(
            onClick = onSubmit,
            enabled = !loading,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = RevOxColors.Accent,
                contentColor = RevOxColors.Background
            )
        ) {
            Text(
                if (loading) "Входим..." else if (register) "Продолжить регистрацию" else "Войти",
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(Modifier.height(8.dp))

        TextButton(
            onClick = onRegister,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (register) "Уже есть аккаунт? Войти"
                else "Создать новый аккаунт",
                color = RevOxColors.Secondary
            )
        }

        Spacer(Modifier.height(12.dp))

        Spacer(Modifier.height(24.dp))

        Text(
            "RevOx · A new minimalist color palette.",
            color = RevOxColors.Muted,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun MainContent(
    title: String,
    subtitle: String,
    search: String,
    onSearch: (String) -> Unit,
    action: String,
    onAction: () -> Unit,
    emptyTitle: String,
    emptyText: String,
    extra: (@Composable ColumnScope.() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 18.dp, bottom = 112.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = RevOxColors.Primary, fontSize = 27.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(subtitle, color = RevOxColors.Secondary, fontSize = 12.sp)
            }
            Surface(
                onClick = onAction,
                shape = CircleShape,
                color = RevOxColors.SurfaceElevated
            ) {
                Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                    Text(action, color = RevOxColors.Accent, fontSize = 25.sp)
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        if (search.isNotEmpty() || title != "Звонки") {
            OutlinedTextField(
                value = search,
                onValueChange = onSearch,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Поиск") },
                leadingIcon = {
                    Text("⌕", color = RevOxColors.Secondary, fontSize = 22.sp)
                },
                singleLine = true,
                shape = RoundedCornerShape(17.dp),
                colors = fieldColors()
            )
        }

        Spacer(Modifier.height(22.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(RevOxColors.Surface),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        when (title) {
                            "Сообщения" -> "✉"
                            "Контакты" -> "♙"
                            else -> "☎"
                        },
                        color = RevOxColors.Accent,
                        fontSize = 30.sp
                    )
                }
                Spacer(Modifier.height(20.dp))
                Text(emptyTitle, color = RevOxColors.Primary, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                Text(
                    emptyText,
                    color = RevOxColors.Secondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
                if (extra != null) {
                    Spacer(Modifier.height(24.dp))
                    extra()
                }
            }
        }
    }
}

@Composable
private fun RevOxIconTile(
    icon: ImageVector,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
    rotation: Float = 0f
) {
    Box(
        modifier = modifier
            .size(42.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier
                .size(21.dp)
                .rotate(rotation)
        )
    }
}

@Composable
private fun ActionRow(
    title: String,
    symbol: String,
    onClick: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(
        targetValue = if (pressed) 90f else 0f,
        animationSpec = tween(350),
        label = "settings_rotation"
    )
    Surface(
        onClick = {
            pressed = !pressed
            onClick()
        },
        color = RevOxColors.Surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, RevOxColors.Border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val icon = when (symbol) {
                "settings" -> Icons.Filled.Settings
                "privacy" -> Icons.Filled.Security
                "devices" -> Icons.Filled.Devices
                "edit" -> Icons.Filled.Edit
                "security" -> Icons.Filled.Lock
                else -> Icons.Filled.Tune
            }
            val tileColor = when (symbol) {
                "settings" -> Color(0xFF6875D9)
                "privacy" -> Color(0xFF31A879)
                "devices" -> Color(0xFF3989D8)
                "edit", "security" -> Color(0xFF8A65C7)
                else -> Color(0xFF6875D9)
            }
            RevOxIconTile(
                icon = icon,
                backgroundColor = tileColor,
                rotation = if (symbol == "settings") rotation else 0f
            )
            Spacer(Modifier.width(13.dp))
            Text(title, color = RevOxColors.Primary, fontSize = 14.sp)
            Spacer(Modifier.weight(1f))
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = RevOxColors.Secondary
            )
        }
    }
}

@Composable
private fun ProfileScreen(
    token: String,
    context: android.content.Context,
    onSettings: () -> Unit,
    onSessions: () -> Unit
) {
    var profile by remember { mutableStateOf(JSONObject()) }
    var editing by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(token) {
        try {
            profile = NativeApi.loadMe(token)
            username = profile.optString("username")
            firstName = profile.optString("first_name")
            lastName = profile.optString("last_name")
            NativeApi.saveSession(context, token, profile)
        } catch (e: Exception) {
            val cached = context.getSharedPreferences("revox_session", 0)
                .getString("user", null)
            if (!cached.isNullOrBlank()) {
                runCatching { profile = JSONObject(cached) }
                username = profile.optString("username")
                firstName = profile.optString("first_name")
                lastName = profile.optString("last_name")
            }
            message = e.message ?: "Не удалось обновить профиль"
        } finally {
            loading = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(top = 24.dp, bottom = 120.dp)
    ) {
        Text("Профиль", color = RevOxColors.Primary, fontSize = 27.sp,
            fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(28.dp))
        Box(
            Modifier.size(88.dp).clip(CircleShape)
                .background(RevOxColors.SurfaceElevated),
            contentAlignment = Alignment.Center
        ) {
            val initials = listOf(firstName, lastName).filter { it.isNotBlank() }
                .map { it.take(1) }.joinToString("").ifBlank { username.take(1) }
            Text(initials.uppercase().ifBlank { "?" }, color = RevOxColors.Accent,
                fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(16.dp))
        Text(
            listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")
                .ifBlank { "Профиль" },
            color = RevOxColors.Primary, fontSize = 21.sp,
            fontWeight = FontWeight.Medium
        )
        Text("@$username", color = RevOxColors.Secondary, fontSize = 13.sp)
        if (loading) {
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(),
                color = RevOxColors.Accent)
        }
        if (message.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(message, color = RevOxColors.Secondary, fontSize = 12.sp)
        }
        Spacer(Modifier.height(26.dp))
        ActionRow("Редактировать профиль", "edit", { editing = true })
        Spacer(Modifier.height(10.dp))
        ActionRow("Настройки", "settings", onSettings)
        Spacer(Modifier.height(10.dp))
        ActionRow("Конфиденциальность", "privacy", onSettings)
        Spacer(Modifier.height(10.dp))
        ActionRow("Устройства и сессии", "devices", onSessions)
    }

    if (editing) {
        AlertDialog(
            onDismissRequest = { if (!saving) editing = false },
            title = { Text("Редактировать профиль", color = RevOxColors.Primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = firstName, onValueChange = { firstName = it },
                        label = { Text("Имя") }, singleLine = true)
                    OutlinedTextField(value = lastName, onValueChange = { lastName = it },
                        label = { Text("Фамилия") }, singleLine = true)
                    OutlinedTextField(value = username, onValueChange = {
                        username = it.removePrefix("@").filter { ch ->
                            ch.isLetterOrDigit() || ch == '_'
                        }
                    }, label = { Text("Имя пользователя") }, singleLine = true,
                        prefix = { Text("@") })
                }
            },
            confirmButton = {
                TextButton(enabled = !saving && firstName.isNotBlank() && username.isNotBlank(),
                    onClick = {
                        saving = true
                        message = ""
                        scope.launch {
                            try {
                                NativeApi.updateProfile(token, username, firstName, lastName)
                                profile = NativeApi.loadMe(token)
                                NativeApi.saveSession(context, token, profile)
                                editing = false
                            } catch (e: Exception) {
                                message = e.message ?: "Не удалось сохранить профиль"
                            } finally {
                                saving = false
                            }
                        }
                    }) { Text(if (saving) "Сохранение…" else "Сохранить") }
            },
            dismissButton = {
                TextButton(enabled = !saving, onClick = { editing = false }) {
                    Text("Отмена")
                }
            },
            containerColor = RevOxColors.Surface
        )
    }
}

@Composable
private fun SettingsScreen(
    notifications: Boolean,
    onNotifications: (Boolean) -> Unit,
    sounds: Boolean,
    onSounds: (Boolean) -> Unit,
    animations: Boolean,
    onAnimations: (Boolean) -> Unit,
    themeMode: String,
    onThemeMode: (String) -> Unit,
    onBack: () -> Unit,
    onSessions: () -> Unit,
    onPrivacy: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 16.dp, bottom = 36.dp)
    ) {
        TextButton(onClick = onBack) {
            Text("‹  Назад", color = RevOxColors.Accent)
        }

        Text(
            "Настройки",
            color = RevOxColors.Primary,
            fontSize = 29.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            "Управление приложением RevOx",
            color = RevOxColors.Secondary,
            fontSize = 13.sp
        )

        Spacer(Modifier.height(28.dp))

        Text("ОФОРМЛЕНИЕ", color = RevOxColors.Muted, fontSize = 11.sp)
        Spacer(Modifier.height(10.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = RevOxColors.Surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, RevOxColors.Border)
        ) {
            Column(Modifier.padding(15.dp)) {
                Text(
                    "Тема приложения",
                    color = RevOxColors.Primary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Можно использовать оформление устройства или выбрать вручную.",
                    color = RevOxColors.Secondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(10.dp))

                listOf(
                    "system" to "Как в системе",
                    "light" to "Светлая",
                    "dark" to "Тёмная"
                ).forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onThemeMode(value) }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = themeMode == value,
                            onClick = { onThemeMode(value) }
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            label,
                            color = RevOxColors.Primary,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        Text("УВЕДОМЛЕНИЯ", color = RevOxColors.Muted, fontSize = 11.sp)
        Spacer(Modifier.height(10.dp))
        SettingSwitch("Уведомления", notifications, onNotifications)
        SettingSwitch("Звуки", sounds, onSounds)

        Spacer(Modifier.height(24.dp))

        Text("ПОВЕДЕНИЕ ПРИЛОЖЕНИЯ", color = RevOxColors.Muted, fontSize = 11.sp)
        Spacer(Modifier.height(10.dp))
        SettingSwitch("Плавные анимации", animations, onAnimations)

        Spacer(Modifier.height(24.dp))

        Text("АККАУНТ И БЕЗОПАСНОСТЬ", color = RevOxColors.Muted, fontSize = 11.sp)
        Spacer(Modifier.height(10.dp))
        ActionRow("Устройства и сеансы", "devices", onSessions)
        Spacer(Modifier.height(8.dp))
        ActionRow("Конфиденциальность", "privacy", onPrivacy)
        Spacer(Modifier.height(8.dp))
        ActionRow("Безопасность", "security", onPrivacy)

        Spacer(Modifier.height(24.dp))

        Text("О ПРИЛОЖЕНИИ", color = RevOxColors.Muted, fontSize = 11.sp)
        Spacer(Modifier.height(10.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = RevOxColors.Surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, RevOxColors.Border)
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    "RevOx Native",
                    color = RevOxColors.Primary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Версия 1.0.21",
                    color = RevOxColors.Secondary,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Независимый мессенджер RevOx",
                    color = RevOxColors.Muted,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit
) {
    val icon = when (title) {
        "Уведомления" -> Icons.Filled.Notifications
        "Звуки" -> Icons.Filled.VolumeUp
        "Плавные анимации" -> Icons.Filled.Animation
        else -> Icons.Filled.Tune
    }
    val tileColor = when (title) {
        "Уведомления" -> Color(0xFFE34D59)
        "Звуки" -> Color(0xFF3989D8)
        "Плавные анимации" -> Color(0xFF8A65C7)
        else -> Color(0xFF6875D9)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RevOxIconTile(icon, tileColor)
        Spacer(Modifier.width(13.dp))
        Text(
            title,
            color = RevOxColors.Primary,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(
                checkedThumbColor = RevOxColors.Background,
                checkedTrackColor = RevOxColors.Accent
            )
        )
    }
}

@Composable
private fun BottomNavigation(
    selected: Page,
    onSelect: (Page) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = listOf(
        Triple(Page.CHATS, "Чаты", Icons.Outlined.ChatBubbleOutline),
        Triple(Page.CONTACTS, "Контакты", Icons.Outlined.People),
        Triple(Page.CALLS, "Звонки", Icons.Outlined.Call),
        Triple(Page.PROFILE, "Профиль", Icons.Outlined.PersonOutline)
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(68.dp),
        shape = RoundedCornerShape(23.dp),
        color = RevOxColors.Surface.copy(alpha = 0.97f),
        border = BorderStroke(1.dp, RevOxColors.Border.copy(alpha = 0.72f)),
        shadowElevation = 9.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 7.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (page, label, icon) ->
                val active = selected == page
                val tint = if (active) RevOxColors.Accent else RevOxColors.Secondary
                val scale by animateFloatAsState(
                    targetValue = if (active) 1.08f else 1f,
                    animationSpec = tween(170),
                    label = "nexwi_navigation_scale"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(17.dp))
                        .background(
                            if (active) RevOxColors.Accent.copy(alpha = 0.10f)
                            else Color.Transparent
                        )
                        .clickable { onSelect(page) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier
                            .size(23.dp)
                            .scale(scale)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = label,
                        color = tint,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun RevOxNavigationGlyph(page: Page, tint: Color, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
            width = 1.75.dp.toPx(),
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round
        )
        val w = size.width
        val h = size.height
        val path = androidx.compose.ui.graphics.Path()
        when (page) {
            Page.CHATS -> {
                path.moveTo(w*.18f,h*.20f)
                path.quadraticTo(w*.18f,h*.14f,w*.26f,h*.14f)
                path.lineTo(w*.76f,h*.14f)
                path.quadraticTo(w*.84f,h*.14f,w*.84f,h*.22f)
                path.lineTo(w*.84f,h*.68f)
                path.quadraticTo(w*.84f,h*.76f,w*.76f,h*.76f)
                path.lineTo(w*.40f,h*.76f)
                path.lineTo(w*.24f,h*.90f)
                path.lineTo(w*.27f,h*.76f)
                path.quadraticTo(w*.18f,h*.75f,w*.18f,h*.66f)
                path.close()
                drawPath(path,tint,style=stroke)
                drawLine(tint,androidx.compose.ui.geometry.Offset(w*.33f,h*.36f),androidx.compose.ui.geometry.Offset(w*.69f,h*.36f),1.45.dp.toPx(),cap=androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(tint,androidx.compose.ui.geometry.Offset(w*.33f,h*.53f),androidx.compose.ui.geometry.Offset(w*.61f,h*.53f),1.45.dp.toPx(),cap=androidx.compose.ui.graphics.StrokeCap.Round)
            }
            Page.CONTACTS -> {
                drawCircle(tint,w*.14f,androidx.compose.ui.geometry.Offset(w*.39f,h*.34f),style=stroke)
                drawCircle(tint,w*.115f,androidx.compose.ui.geometry.Offset(w*.70f,h*.40f),style=stroke)
                path.moveTo(w*.12f,h*.83f)
                path.cubicTo(w*.14f,h*.62f,w*.28f,h*.56f,w*.42f,h*.56f)
                path.cubicTo(w*.58f,h*.56f,w*.68f,h*.66f,w*.69f,h*.83f)
                path.moveTo(w*.64f,h*.60f)
                path.cubicTo(w*.80f,h*.58f,w*.91f,h*.68f,w*.92f,h*.82f)
                drawPath(path,tint,style=stroke)
            }
            Page.CALLS -> {
                path.moveTo(w*.28f,h*.16f)
                path.lineTo(w*.18f,h*.23f)
                path.cubicTo(w*.17f,h*.47f,w*.52f,h*.83f,w*.76f,h*.82f)
                path.lineTo(w*.84f,h*.70f)
                path.lineTo(w*.63f,h*.56f)
                path.lineTo(w*.51f,h*.67f)
                path.cubicTo(w*.39f,h*.60f,w*.34f,h*.51f,w*.30f,h*.39f)
                path.lineTo(w*.41f,h*.28f)
                path.close()
                drawPath(path,tint,style=stroke)
            }
            else -> {
                drawCircle(tint,w*.18f,androidx.compose.ui.geometry.Offset(w*.5f,h*.31f),style=stroke)
                path.moveTo(w*.16f,h*.88f)
                path.cubicTo(w*.17f,h*.65f,w*.31f,h*.56f,w*.5f,h*.56f)
                path.cubicTo(w*.69f,h*.56f,w*.83f,h*.65f,w*.84f,h*.88f)
                drawPath(path,tint,style=stroke)
            }
        }
    }
}
@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = RevOxColors.Accent,
    unfocusedBorderColor = RevOxColors.Border,
    focusedTextColor = RevOxColors.Primary,
    unfocusedTextColor = RevOxColors.Primary,
    cursorColor = RevOxColors.Accent,
    focusedPlaceholderColor = RevOxColors.Muted,
    unfocusedPlaceholderColor = RevOxColors.Muted,
    focusedContainerColor = RevOxColors.Surface,
    unfocusedContainerColor = RevOxColors.Surface
)
