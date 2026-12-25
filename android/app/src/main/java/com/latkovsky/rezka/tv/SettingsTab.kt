package com.latkovsky.rezka.tv

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun SettingsTab(
    premiumVoiceoversEnabled: Boolean,
    onPremiumVoiceoversChange: (Boolean) -> Unit,
    onLogout: () -> Unit,
) {
    val context = LocalContext.current
    val modalHost = LocalTvModalHost.current

    fun showMessage(title: String, message: String) {
        modalHost.show(
            TvModalRequest(
                title = title,
                message = message,
                options = listOf("Ок"),
                initialIndex = 0,
                horizontal = true,
                onChoose = {},
            ),
        )
    }

    fun openRepository() {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Latkovsky/FOXrezka-Android-TV"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.onFailure {
            showMessage("Не удалось открыть ссылку", "На этом устройстве нет браузера. Адрес: github.com/Latkovsky/FOXrezka-Android-TV")
        }
    }

    fun confirmLogout() {
        modalHost.show(
            TvModalRequest(
                title = "Выйти из аккаунта?",
                message = "Сессия будет удалена с этого устройства.",
                options = listOf("Отмена", "Выйти"),
                initialIndex = 1,
                horizontal = true,
                onChoose = { index ->
                    if (index == 1) onLogout()
                },
            ),
        )
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 28.dp).padding(top = 18.dp, bottom = 4.dp)) {
            Text(
                "Настройки",
                color = TextPrimary,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
        }

        Column(Modifier.padding(horizontal = 28.dp)) {
            TvSectionLabel("Контент")
            Spacer(Modifier.height(4.dp))
            TvFocusableRow(
                onClick = { onPremiumVoiceoversChange(!premiumVoiceoversEnabled) },
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Премиум-озвучка",
                        color = TextPrimary,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        if (premiumVoiceoversEnabled) {
                            "Показывать премиум-переводы с золотой отметкой"
                        } else {
                            "Премиум-переводы скрыты"
                        },
                        color = TextDim,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Spacer(Modifier.size(14.dp))
                TvToggle(premiumVoiceoversEnabled)
            }
            TvDivider()
            Spacer(Modifier.height(12.dp))

            TvSectionLabel("Приложение")
            Spacer(Modifier.height(4.dp))
            TvFocusableRow(
                onClick = ::openRepository,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Репозиторий FOXrezka Android TV",
                        color = TextPrimary,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        "github.com/Latkovsky/FOXrezka-Android-TV",
                        color = TextDim,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = TextDim,
                    modifier = Modifier.size(18.dp),
                )
            }
            TvDivider()
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Версия приложения",
                        color = TextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        "FOXrezka TV ${BuildConfig.VERSION_NAME} · Android TV",
                        color = TextDim,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            TvDivider()
            Spacer(Modifier.height(12.dp))

            TvSectionLabel("Аккаунт")
            Spacer(Modifier.height(4.dp))
            TvFocusableRow(
                onClick = ::confirmLogout,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(
                    "Выйти из аккаунта",
                    color = TextPrimary,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
            }
            TvDivider()
        }

        Spacer(Modifier.weight(1f))
        Text(
            "FOXREZKA TV ${BuildConfig.VERSION_NAME}",
            color = TextFaint,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 14.dp),
        )
    }
}
