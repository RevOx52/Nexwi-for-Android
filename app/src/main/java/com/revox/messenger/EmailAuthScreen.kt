package com.revox.messenger

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.revox.messenger.ui.theme.RevOxColors

enum class AuthStage {
    EMAIL,
    CODE,
    LOGIN,
    SET_PASSWORD,
    PROFILE
}

@Composable
fun EmailAuthScreen(
    stage: AuthStage,
    email: String,
    code: String,
    firstName: String,
    lastName: String,
    password: String,
    confirmPassword: String,
    avatarSelected: Boolean,
    message: String,
    loading: Boolean,
    onEmail: (String) -> Unit,
    onCode: (String) -> Unit,
    onFirstName: (String) -> Unit,
    onLastName: (String) -> Unit,
    onPassword: (String) -> Unit,
    onConfirmPassword: (String) -> Unit,
    onPickAvatar: () -> Unit,
    onSubmit: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onBack: () -> Unit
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
            Text(
                "N",
                color = RevOxColors.Accent,
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(30.dp))

        Text(
            when (stage) {
                AuthStage.EMAIL -> "Вход в NEXWI"
                AuthStage.CODE -> "Проверь почту"
                AuthStage.LOGIN -> "С возвращением"
                AuthStage.SET_PASSWORD -> "Создать пароль"
                AuthStage.PROFILE -> "Создать профиль"
            },
            color = RevOxColors.Primary,
            fontSize = 29.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(Modifier.height(8.dp))

        Text(
            when (stage) {
                AuthStage.EMAIL -> "Войди или создай аккаунт по электронной почте."
                AuthStage.CODE -> "Мы отправили шестизначный код на $email"
                AuthStage.LOGIN -> "Введи пароль своего аккаунта."
                AuthStage.SET_PASSWORD -> "Придумай пароль для своего аккаунта."
                AuthStage.PROFILE -> "Почта подтверждена. Заполни данные профиля."
            },
            color = RevOxColors.Secondary,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )

        Spacer(Modifier.height(30.dp))

        when (stage) {
            AuthStage.EMAIL -> AuthField(
                label = "Электронная почта",
                value = email,
                placeholder = "name@example.com",
                keyboardType = KeyboardType.Email,
                onValueChange = onEmail
            )

            AuthStage.CODE -> AuthField(
                label = "Код подтверждения",
                value = code,
                placeholder = "000000",
                keyboardType = KeyboardType.Number,
                onValueChange = {
                    onCode(it.filter(Char::isDigit).take(6))
                }
            )

            AuthStage.LOGIN -> AuthField(
                label = "Пароль",
                value = password,
                placeholder = "Твой пароль",
                password = true,
                onValueChange = onPassword
            )

            AuthStage.SET_PASSWORD -> {
                AuthField(
                    label = "Новый пароль",
                    value = password,
                    placeholder = "Минимум 8 символов",
                    password = true,
                    onValueChange = onPassword
                )

                Spacer(Modifier.height(15.dp))

                AuthField(
                    label = "Повтор пароля",
                    value = confirmPassword,
                    placeholder = "Повтори пароль",
                    password = true,
                    onValueChange = onConfirmPassword
                )
            }

            AuthStage.PROFILE -> {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .background(RevOxColors.SurfaceElevated)
                                .clickable(onClick = onPickAvatar),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Person,
                                contentDescription = "Выбрать фотографию",
                                tint = RevOxColors.Accent,
                                modifier = Modifier.size(42.dp)
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        TextButton(onClick = onPickAvatar) {
                            Text(
                                if (avatarSelected) "Фото выбрано" else "Добавить фотографию",
                                color = RevOxColors.Accent
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                AuthField(
                    label = "Имя",
                    value = firstName,
                    placeholder = "Твоё имя",
                    onValueChange = onFirstName
                )

                Spacer(Modifier.height(15.dp))

                AuthField(
                    label = "Фамилия (необязательно)",
                    value = lastName,
                    placeholder = "Фамилия",
                    onValueChange = onLastName
                )
            }
        }

        if (message.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            Text(
                message,
                color = RevOxColors.Accent,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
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
                when {
                    loading -> "Подождите..."
                    stage == AuthStage.EMAIL -> "Получить код"
                    stage == AuthStage.CODE -> "Подтвердить"
                    stage == AuthStage.LOGIN -> "Войти"
                    stage == AuthStage.SET_PASSWORD -> "Продолжить"
                    else -> "Создать аккаунт"
                },
                fontWeight = FontWeight.SemiBold
            )
        }

        if (stage == AuthStage.EMAIL) {
            Spacer(Modifier.height(12.dp))

            Text(
                "или",
                modifier = Modifier.fillMaxWidth(),
                color = RevOxColors.Muted,
                fontSize = 12.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Spacer(Modifier.height(12.dp))

            OutlinedButton(
                onClick = onGoogleSignIn,
                enabled = !loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    "Продолжить с Google",
                    color = RevOxColors.Primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (stage != AuthStage.EMAIL) {
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Назад", color = RevOxColors.Secondary)
            }
        }

        Spacer(Modifier.height(24.dp))

        Text(
            "NEXWI Messenger",
            color = RevOxColors.Muted,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun AuthField(
    label: String,
    value: String,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    onValueChange: (String) -> Unit
) {
    Text(
        label,
        color = RevOxColors.Secondary,
        fontSize = 12.sp
    )

    Spacer(Modifier.height(8.dp))

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(placeholder) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        visualTransformation = if (password) {
            PasswordVisualTransformation()
        } else {
            androidx.compose.ui.text.input.VisualTransformation.None
        },
        keyboardOptions = KeyboardOptions(keyboardType = if (password) {
            KeyboardType.Password
        } else {
            keyboardType
        }),
        colors = OutlinedTextFieldDefaults.colors(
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
    )
}
