package com.latkovsky.rezka.tv

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.latkovsky.rezka.tv.core.MovieDetail
import com.latkovsky.rezka.tv.core.Translator
import kotlinx.coroutines.delay

@Composable
internal fun DetailScreen(
    detail: MovieDetail,
    resumeItem: WatchedItem?,
    watchStatus: WatchStatus?,
    isFavorite: Boolean,
    busy: Boolean,
    premiumVoiceoversEnabled: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onWatchStatusChange: (WatchStatus?) -> Unit,
    onPlay: (String, String, String) -> Unit,
) {
    val availableTranslators = remember(detail.path, premiumVoiceoversEnabled) {
        detail.translators.filter { premiumVoiceoversEnabled || !it.premium }
    }
    var translator by remember(detail.path) {
        mutableStateOf(
            resumeItem?.translatorId?.takeIf { id -> availableTranslators.any { it.id == id } }
                ?: detail.defaultTranslator.takeIf { id -> availableTranslators.any { it.id == id } }
                ?: availableTranslators.firstOrNull()?.id.orEmpty(),
        )
    }
    LaunchedEffect(availableTranslators, translator) {
        if (availableTranslators.none { it.id == translator }) {
            translator = resumeItem?.translatorId?.takeIf { id -> availableTranslators.any { it.id == id } }
                ?: detail.defaultTranslator.takeIf { id -> availableTranslators.any { it.id == id } }
                ?: availableTranslators.firstOrNull()?.id.orEmpty()
        }
    }
    var season by remember(detail.path) {
        mutableStateOf(
            resumeItem?.seasonId?.takeIf { it.isNotBlank() }
                ?: detail.defaultSeason.ifBlank { detail.seasons.firstOrNull()?.id ?: "" },
        )
    }
    var episode by remember(detail.path) {
        mutableStateOf(
            resumeItem?.episodeId?.takeIf { it.isNotBlank() }
                ?: detail.defaultEpisode.ifBlank {
                    detail.seasons.firstOrNull()?.episodes?.firstOrNull()?.episodeId ?: ""
                },
        )
    }

    val playFocus = remember { FocusRequester() }
    LaunchedEffect(detail.path) {
        delay(40)
        runCatching { playFocus.requestFocus() }
    }

    BackHandler(onBack = onBack)

    Column(Modifier.fillMaxSize().background(Bg)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 28.dp, top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TvOutlineButton(
                text = "Назад",
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                onClick = onBack,
            )
            Spacer(Modifier.size(16.dp))
            Text(
                detail.title,
                color = TextDim,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = 28.dp, end = 28.dp, top = 4.dp, bottom = 16.dp),
        ) {
            Column(Modifier.width(222.dp).fillMaxHeight()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceHigher)
                        .border(1.dp, Outline, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    FoxPosterImage(
                        url = detail.poster,
                        contentDescription = detail.title,
                        modifier = Modifier.fillMaxSize(),
                        widthPx = 720,
                        heightPx = 1080,
                        contentScale = ContentScale.Fit,
                    )
                }
                if (detail.info.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        detail.info,
                        color = TextDim,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.width(24.dp))

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                item(key = "detail-title") {
                    Column {
                        Text(
                            detail.title,
                            color = TextPrimary,
                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp, lineHeight = 30.sp),
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (detail.originalTitle.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                detail.originalTitle,
                                color = TextDim,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val meta = listOfNotNull(
                            detail.releaseDate.takeIf { it.isNotBlank() },
                            detail.runtime.takeIf { it.isNotBlank() },
                            if (detail.isSeries && detail.episodeCount > 0u) "${detail.episodeCount} серий" else null,
                            detail.rating.takeIf { it.isNotBlank() }?.let { "★ $it" },
                        )
                        if (meta.isNotEmpty()) {
                            Spacer(Modifier.height(5.dp))
                            Text(
                                meta.joinToString("  ·  "),
                                color = TextDim,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (detail.genres.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                detail.genres,
                                color = TextDim,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TvPrimaryButton(
                                text = if (detail.isSeries) "Смотреть серию" else "Смотреть",
                                onClick = { onPlay(translator, season, episode) },
                                enabled = !busy,
                                icon = Icons.Default.PlayArrow,
                                focusRequester = playFocus,
                            )
                            TvOutlineButton(
                                text = if (isFavorite) "В избранном" else "В избранное",
                                onClick = onToggleFavorite,
                                icon = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                tint = if (isFavorite) Accent else TextPrimary,
                            )
                        }
                    }
                }

                item(key = "detail-status") {
                    Column {
                        Spacer(Modifier.height(14.dp))
                        TvDivider()
                        Spacer(Modifier.height(12.dp))
                        TvSectionLabel("Мой статус")
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WatchStatus.entries.forEach { status ->
                                TvChoiceButton(
                                    text = status.title,
                                    selected = watchStatus == status,
                                    onClick = {
                                        onWatchStatusChange(if (watchStatus == status) null else status)
                                    },
                                )
                            }
                        }
                    }
                }

                if (detail.description.isNotBlank()) {
                    item(key = "detail-description") {
                        Column {
                            Spacer(Modifier.height(14.dp))
                            TvDivider()
                            Spacer(Modifier.height(12.dp))
                            TvSectionLabel("О сюжете")
                            Spacer(Modifier.height(8.dp))
                            Text(
                                detail.description,
                                color = Color(0xFFC9C9CC),
                                style = MaterialTheme.typography.bodyMedium,
                                lineHeight = 21.sp,
                            )
                        }
                    }
                }

                if (availableTranslators.isNotEmpty()) {
                    item(key = "detail-translators") {
                        Column {
                            Spacer(Modifier.height(14.dp))
                            TvDivider()
                            Spacer(Modifier.height(12.dp))
                            TvSectionLabel("Озвучка")
                            Spacer(Modifier.height(8.dp))
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(end = 8.dp),
                            ) {
                                items(availableTranslators, key = { it.id }) { item ->
                                    TranslatorCard(
                                        translator = item,
                                        selected = translator == item.id,
                                        onClick = { translator = item.id },
                                    )
                                }
                            }
                        }
                    }
                }

                if (detail.seasons.isNotEmpty()) {
                    item(key = "detail-seasons") {
                        Column {
                            Spacer(Modifier.height(14.dp))
                            TvDivider()
                            Spacer(Modifier.height(12.dp))
                            TvSectionLabel("Сезон")
                            Spacer(Modifier.height(8.dp))
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(end = 8.dp),
                            ) {
                                items(detail.seasons, key = { it.id }) { s ->
                                    TvChoiceButton(
                                        text = s.title,
                                        selected = season == s.id,
                                        onClick = {
                                            season = s.id
                                            episode = s.episodes.firstOrNull()?.episodeId ?: ""
                                        },
                                    )
                                }
                            }
                            val current = detail.seasons.firstOrNull { it.id == season }
                            if (current != null && current.episodes.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                TvSectionLabel("Серия")
                                Spacer(Modifier.height(8.dp))
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(end = 8.dp),
                                ) {
                                    items(current.episodes, key = { it.episodeId }) { e ->
                                        TvChoiceButton(
                                            text = e.title,
                                            selected = episode == e.episodeId,
                                            onClick = { episode = e.episodeId },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TranslatorCard(
    translator: Translator,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val premium = translator.premium
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.04f else 1f, tween(110), label = "translatorScale")
    val interaction = remember { MutableInteractionSource() }
    val borderColor = when {
        focused -> Accent
        selected && premium -> PremiumGold
        selected -> Accent
        premium -> PremiumGold.copy(alpha = 0.55f)
        else -> Outline
    }
    val backgroundColor = when {
        selected && premium -> PremiumGold.copy(alpha = 0.10f)
        selected || focused -> SurfaceHigher
        else -> Color.Transparent
    }
    Column(
        Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .widthIn(min = 150.dp, max = 250.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .border(if (focused) 2.dp else 1.dp, borderColor, RoundedCornerShape(8.dp))
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Text(
            translator.name,
            color = if (premium) PremiumGold else TextPrimary,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            when {
                premium && selected -> "PREMIUM · ВЫБРАНО"
                premium -> "PREMIUM"
                selected -> "ВЫБРАНО"
                else -> "ОЗВУЧКА"
            },
            color = if (premium) PremiumGold else if (selected) TextPrimary else TextFaint,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (premium || selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}
