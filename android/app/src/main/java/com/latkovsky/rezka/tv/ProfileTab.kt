package com.latkovsky.rezka.tv

import android.content.SharedPreferences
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import java.text.DateFormat
import java.util.Date

@OptIn(FlowPreview::class)
@Composable
internal fun ProfileTab(
    email: String,
    recent: List<WatchedItem>,
    favorites: List<FavoriteItem>,
    watchItems: List<WatchListItem>,
    selectedWatchStatusName: String,
    onSelectWatchStatus: (WatchStatus) -> Unit,
    showRecentHistory: Boolean,
    onOpenRecentHistory: () -> Unit,
    onCloseRecentHistory: () -> Unit,
    prefs: SharedPreferences,
    onWatchStatusChange: (String, WatchStatus?) -> Unit,
    onContinue: (WatchedItem) -> Unit,
    onOpen: (String) -> Unit,
) {
    val modalHost = LocalTvModalHost.current
    val recentLinkFocus = remember { FocusRequester() }
    val statusTabFocus = remember { List(WatchStatus.entries.size) { FocusRequester() } }
    var historyWasShown by remember { mutableStateOf(false) }

    LaunchedEffect(showRecentHistory) {
        if (showRecentHistory) {
            historyWasShown = true
        } else if (historyWasShown) {
            delay(30)
            runCatching { recentLinkFocus.requestFocus() }
            historyWasShown = false
        }
    }

    if (showRecentHistory) {
        RecentHistoryTab(
            recent = recent,
            prefs = prefs,
            onBack = onCloseRecentHistory,
            onOpen = onOpen,
        )
        return
    }

    val selectedWatchStatus = WatchStatus.entries.firstOrNull { it.name == selectedWatchStatusName }
        ?: WatchStatus.WATCHING
    val statusItems = watchItems.filter { it.status == selectedWatchStatus }

    fun showStatusPicker(item: WatchListItem) {
        val statuses = WatchStatus.entries
        val currentIndex = statuses.indexOf(item.status).coerceAtLeast(0)
        modalHost.show(
            TvModalRequest(
                title = item.title,
                message = "Мой статус",
                options = statuses.map { it.title } + "Убрать из списка",
                initialIndex = currentIndex,
                checkedIndex = currentIndex,
                horizontal = false,
                onChoose = { index ->
                    if (index < statuses.size) {
                        val newStatus = statuses[index]
                        onWatchStatusChange(item.path, newStatus)
                        onSelectWatchStatus(newStatus)
                        runCatching { statusTabFocus[index].requestFocus() }
                    } else {
                        onWatchStatusChange(item.path, null)
                        runCatching { statusTabFocus[currentIndex].requestFocus() }
                    }
                },
            ),
        )
    }

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = prefs.getInt("profile_scroll_index", 0),
        initialFirstVisibleItemScrollOffset = prefs.getInt("profile_scroll_offset", 0),
    )
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .distinctUntilChanged().debounce(250).collect { (index, offset) ->
                prefs.edit().putInt("profile_scroll_index", index).putInt("profile_scroll_offset", offset).apply()
            }
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 28.dp).padding(top = 18.dp)) {
            Text(
                "Профиль",
                color = TextPrimary,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(42.dp).border(1.dp, Outline, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        email.take(1).uppercase().ifBlank { "•" },
                        color = TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(
                        email.ifBlank { "Аккаунт FOXrezka" },
                        color = TextPrimary,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "Аккаунт FOXrezka",
                        color = TextDim,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WatchStatus.entries.forEachIndexed { index, status ->
                    val active = status == selectedWatchStatus
                    StatusTab(
                        count = watchItems.count { it.status == status },
                        title = status.title,
                        active = active,
                        onClick = { onSelectWatchStatus(status) },
                        focusRequester = statusTabFocus[index],
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        TvDivider()

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 28.dp, end = 28.dp, top = 12.dp, bottom = 24.dp),
        ) {
            if (recent.any { it.positionMs > 0 }) {
                item(key = "profile-continue") {
                    ContinueWatchingSection(
                        recent = recent,
                        prefs = prefs,
                        onContinue = onContinue,
                    )
                    Spacer(Modifier.height(14.dp))
                }
            }
            item(key = "profile-recent-link") {
                Column {
                    TvFocusableRow(
                        onClick = onOpenRecentHistory,
                        modifier = Modifier.fillMaxWidth(),
                        focusRequester = recentLinkFocus,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Смотрели недавно",
                                color = TextPrimary,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                "${recent.size} фильмов и сериалов",
                                color = TextDim,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = TextDim,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    TvDivider()
                }
            }
            item(key = "watch-list-title") {
                TvSectionLabel(
                    "Мои списки",
                    modifier = Modifier.padding(top = 16.dp, bottom = 6.dp),
                )
            }
            if (statusItems.isEmpty()) {
                item(key = "watch-list-empty") {
                    Text(
                        "Здесь появятся выбранные фильмы и сериалы. Нажмите OK, чтобы открыть элемент, или выберите статус справа.",
                        color = TextDim,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
            } else {
                items(statusItems, key = { "watch:${it.path}" }) { item ->
                    WatchListRow(
                        item = item,
                        onOpen = { onOpen(item.path) },
                        onChangeStatus = { showStatusPicker(item) },
                    )
                }
            }
            item(key = "favorites-title") {
                TvSectionLabel(
                    "Избранное",
                    modifier = Modifier.padding(top = 16.dp, bottom = 6.dp),
                )
            }
            if (favorites.isEmpty()) {
                item(key = "favorites-empty") {
                    Text(
                        "Добавляйте фильмы и сериалы в избранное со страницы описания.",
                        color = TextDim,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
            } else {
                items(favorites, key = { "favorite:${it.path}" }) { favorite ->
                    Column {
                        TvFocusableRow(
                            onClick = { onOpen(favorite.path) },
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            FoxPosterImage(
                                url = favorite.poster,
                                contentDescription = null,
                                modifier = Modifier.size(46.dp, 64.dp).clip(RoundedCornerShape(4.dp)),
                                widthPx = 180,
                                heightPx = 270,
                            )
                            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                                Text(
                                    favorite.title,
                                    color = TextPrimary,
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 19.sp),
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (favorite.info.isNotBlank()) {
                                    Text(
                                        favorite.info,
                                        color = TextDim,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Icon(
                                Icons.Default.Favorite,
                                contentDescription = "В избранном",
                                tint = Accent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        TvDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusTab(
    count: Int,
    title: String,
    active: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (focused) SurfaceHigher else Color.Transparent)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Accent else Color.Transparent,
                shape = RoundedCornerShape(9.dp),
            )
            .onFocusChanged { focused = it.isFocused }
            .focusRequester(focusRequester)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(
            count.toString(),
            color = if (active || focused) TextPrimary else TextDim,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            title,
            color = if (active || focused) TextPrimary else TextDim,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
            maxLines = 1,
        )
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(if (active) Accent else Color.Transparent),
        )
    }
}

@Composable
private fun WatchListRow(
    item: WatchListItem,
    onOpen: () -> Unit,
    onChangeStatus: () -> Unit,
) {
    Column {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TvFocusableRow(
                onClick = onOpen,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                FoxPosterImage(
                    url = item.poster,
                    contentDescription = null,
                    modifier = Modifier.size(44.dp, 62.dp).clip(RoundedCornerShape(4.dp)),
                    widthPx = 180,
                    heightPx = 270,
                )
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(
                        item.title,
                        color = TextPrimary,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 19.sp),
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.info.isNotBlank()) {
                        Text(
                            item.info,
                            color = TextDim,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            TvChoiceButton(
                text = item.status.title,
                selected = false,
                onClick = onChangeStatus,
                modifier = Modifier.widthIn(min = 116.dp),
            )
        }
        TvDivider()
    }
}

@OptIn(FlowPreview::class)
@Composable
private fun RecentHistoryTab(
    recent: List<WatchedItem>,
    prefs: SharedPreferences,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val backFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(30)
        runCatching { backFocus.requestFocus() }
    }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = prefs.getInt("recent_scroll_index", 0),
        initialFirstVisibleItemScrollOffset = prefs.getInt("recent_scroll_offset", 0),
    )
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .distinctUntilChanged().debounce(250).collect { (index, offset) ->
                prefs.edit().putInt("recent_scroll_index", index).putInt("recent_scroll_offset", offset).apply()
            }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 28.dp, top = 14.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TvOutlineButton(
                text = "Назад",
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                onClick = onBack,
                focusRequester = backFocus,
            )
            Spacer(Modifier.size(14.dp))
            Text(
                "История просмотра",
                color = TextPrimary,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        if (recent.isEmpty()) {
            TvEmptyState(
                text = "Здесь появятся фильмы и серии, которые вы запустите.",
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 28.dp, end = 28.dp, top = 8.dp, bottom = 24.dp),
            ) {
                items(recent, key = { it.path }) { watched ->
                    Column {
                        TvFocusableRow(
                            onClick = { onOpen(watched.path) },
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            FoxPosterImage(
                                url = watched.poster,
                                contentDescription = null,
                                modifier = Modifier.size(46.dp, 64.dp).clip(RoundedCornerShape(4.dp)),
                                widthPx = 180,
                                heightPx = 270,
                            )
                            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                                Text(
                                    watched.title,
                                    color = TextPrimary,
                                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 19.sp),
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (watched.subtitle.isNotBlank()) {
                                    Text(
                                        watched.subtitle,
                                        color = TextDim,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                                        .format(Date(watched.watchedAt)),
                                    color = TextFaint,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = "Открыть",
                                tint = TextDim,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        TvDivider()
                    }
                }
            }
        }
    }
}
