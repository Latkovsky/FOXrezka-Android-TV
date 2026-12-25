package com.latkovsky.rezka.tv

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
internal fun SplashScreen() {
    Box(
        Modifier.fillMaxSize().background(Bg),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(R.drawable.foxrezka_logo),
                contentDescription = null,
                modifier = Modifier.size(86.dp),
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "FOXREZKA",
                    color = TextPrimary,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 5.sp,
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier
                        .background(Accent, androidx.compose.foundation.shape.RoundedCornerShape(5.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        "TV",
                        color = androidx.compose.ui.graphics.Color.Black,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                    )
                }
            }
            Spacer(Modifier.height(26.dp))
            LinearProgressIndicator(
                modifier = Modifier.width(140.dp).height(3.dp),
                color = Accent,
                trackColor = Outline,
            )
        }
    }
}

@Composable
internal fun LoginScreen(
    loading: Boolean,
    errorText: String?,
    onSubmit: (String, String) -> Unit,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    val emailFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }

    fun submitIfReady() {
        val cleanEmail = email.trim()
        if (!loading && cleanEmail.isNotBlank() && password.isNotEmpty()) {
            onSubmit(cleanEmail, password)
        }
    }

    LaunchedEffect(Unit) {
        delay(180)
        runCatching { emailFocus.requestFocus() }
    }

    Box(
        Modifier.fillMaxSize().background(Bg),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.foxrezka_logo),
                    contentDescription = null,
                    modifier = Modifier.size(54.dp),
                )
                Spacer(Modifier.width(14.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "FOXREZKA",
                            color = TextPrimary,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 4.sp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            Modifier
                                .background(Accent, androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                "TV",
                                color = androidx.compose.ui.graphics.Color.Black,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                    Text(
                        "Вход в аккаунт Rezka",
                        color = TextDim,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Spacer(Modifier.height(26.dp))

            TvTextField(
                value = email,
                onValueChange = { email = it },
                label = "EMAIL",
                placeholder = "Введите email или логин",
                focusRequester = emailFocus,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                ),
                keyboardActions = KeyboardActions(
                    onNext = {
                        runCatching { passwordFocus.requestFocus() }
                    },
                ),
            )
            Spacer(Modifier.height(14.dp))
            TvTextField(
                value = password,
                onValueChange = { password = it },
                label = "ПАРОЛЬ",
                placeholder = "Введите пароль",
                focusRequester = passwordFocus,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = { submitIfReady() },
                ),
            )

            if (errorText != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    errorText,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(20.dp))
            TvPrimaryButton(
                text = "Войти",
                onClick = ::submitIfReady,
                enabled = !loading && email.isNotBlank() && password.isNotEmpty(),
                loading = loading,
                modifier = Modifier.fillMaxWidth(),
                fillWidth = true,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "Управление пультом: ◀ ▶ ▲ ▼ — переход, OK — выбор и ввод текста",
                color = TextFaint,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}
