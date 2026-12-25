package com.latkovsky.rezka.tv

import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.latkovsky.rezka.tv.core.Card
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class NavEntry(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val index: Int)

private val navEntries = listOf(
    NavEntry("Главная", Icons.Default.Home, 0),
    NavEntry("Каталог", Icons.Default.Movie, 1),
    NavEntry("Поиск", Icons.Default.Search, 2),
    NavEntry("Профиль", Icons.Default.Person, 3),
    NavEntry("Настройки", Icons.Default.Settings, 4),
)

@Composable
internal fun MainScreen(
    email: String,
    recent: List<WatchedItem>,
    favorites: List<FavoriteItem>,
    watchItems: List<WatchListItem>,
    premiumVoiceoversEnabled: Boolean,
    onPremiumVoiceoversChange: (Boolean) -> Unit,
    onWatchStatusChange: (String, WatchStatus?) -> Unit,
    cachedHome: List<Card>,
    onHomeCardsUpdated: (List<Card>) -> Unit,
    homeNextPage: Int,
    homeHasMore: Boolean,
    onHomePaginationUpdated: (Int, Boolean) -> Unit,
    catalogCache: Map<String, CatalogSnapshot>,
    onCatalogCacheUpdated: (String, CatalogSnapshot?) -> Unit,
    prefs: SharedPreferences,
    selectedDestination: Int,
    onDestinationSelected: (Int) -> Unit,
    selectedCategory: Int,
    onCategorySelected: (Int) -> Unit,
    selectedCatalogKind: String?,
    onCatalogKindChange: (String?) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onContinue: (WatchedItem) -> Unit,
    onLogout: () -> Unit,
    onOpen: (String) -> Unit,
) {
    var showRecentHistory by remember {
        mutableStateOf(prefs.getBoolean("show_recent_history", false))
    }
    var selectedWatchStatusName by remember {
        mutableStateOf(prefs.getString("selected_watch_status", WatchStatus.WATCHING.name) ?: WatchStatus.WATCHING.name)
    }

    fun updateRecentHistory(value: Boolean) {
        showRecentHistory = value
        prefs.edit().putBoolean("show_recent_history", value).apply()
    }

    LaunchedEffect(selectedDestination) {
        if (selectedDestination != 3 && showRecentHistory) {
            updateRecentHistory(false)
        }
    }

    val catalogSectionOpen = selectedDestination == 1 && selectedCatalogKind != null
    val recentHistoryOpen = selectedDestination == 3 && showRecentHistory
    BackHandler(enabled = recentHistoryOpen) {
        updateRecentHistory(false)
    }
    BackHandler(enabled = catalogSectionOpen) {
        onCatalogKindChange(null)
    }
    BackHandler(enabled = selectedDestination != 0 && !catalogSectionOpen && !recentHistoryOpen) {
        onDestinationSelected(0)
    }

    val navFocusRequesters = remember { List(navEntries.size) { FocusRequester() } }
    val scope = rememberCoroutineScope()
    var rootHasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(60)
        runCatching {
            navFocusRequesters[selectedDestination.coerceIn(0, navEntries.lastIndex)].requestFocus()
        }
    }

    Row(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .onFocusChanged { state ->
                rootHasFocus = state.hasFocus
                if (!state.hasFocus) {
                    // Safety net: if a focused button disappears (loading/refresh), return focus to navigation.
                    scope.launch {
                        delay(180)
                        if (!rootHasFocus) {
                            runCatching {
                                navFocusRequesters[selectedDestination.coerceIn(0, navEntries.lastIndex)].requestFocus()
                            }
                        }
                    }
                }
            },
    ) {
        Column(
            Modifier
                .width(178.dp)
                .fillMaxHeight()
                .background(SurfaceDark)
                .padding(vertical = 16.dp),
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(R.drawable.foxrezka_logo),
                    contentDescription = null,
                    modifier = Modifier.size(34.dp),
                )
                Spacer(Modifier.width(9.dp))
                Column {
                    Text(
                        "FOXREZKA",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.6.sp,
                    )
                    Text(
                        "TV · ANDROID",
                        color = TextFaint,
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                    )
                }
            }
            Spacer(Modifier.height(22.dp))

            Column(
                Modifier.padding(horizontal = 10.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
            ) {
                navEntries.forEach { entry ->
                    TvNavItem(
                        title = entry.title,
                        icon = entry.icon,
                        selected = selectedDestination == entry.index,
                        onClick = { onDestinationSelected(entry.index) },
                        focusRequester = navFocusRequesters[entry.index],
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Row(
                Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(34.dp).border(1.dp, Outline, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        email.take(1).uppercase().ifBlank { "•" },
                        color = TextPrimary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Column(Modifier.padding(start = 9.dp).weight(1f)) {
                    Text(
                        email.ifBlank { "Аккаунт" },
                        color = TextPrimary,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "Rezka",
                        color = TextFaint,
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.4.sp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "FOXrezka TV ${BuildConfig.VERSION_NAME}",
                color = TextFaint,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.4.sp),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        Box(Modifier.width(1.dp).fillMaxHeight().background(Outline))

        Box(Modifier.weight(1f).fillMaxHeight()) {
            when (selectedDestination) {
                0 -> HomeTab(
                    recent = recent,
                    cachedHome = cachedHome,
                    onHomeCardsUpdated = onHomeCardsUpdated,
                    homeNextPage = homeNextPage,
                    homeHasMore = homeHasMore,
                    onHomePaginationUpdated = onHomePaginationUpdated,
                    prefs = prefs,
                    onContinue = onContinue,
                    onOpen = onOpen,
                    onSelectCategory = onCategorySelected,
                )

                1 -> CatalogTab(
                    selectedCategory = selectedCategory,
                    selectedCatalogKind = selectedCatalogKind,
                    catalogCache = catalogCache,
                    onCatalogCacheUpdated = onCatalogCacheUpdated,
                    onSelectCategory = onCategorySelected,
                    onCatalogKindChange = onCatalogKindChange,
                    prefs = prefs,
                    onOpen = onOpen,
                )

                2 -> SearchTab(
                    prefs = prefs,
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    onOpen = onOpen,
                )

                3 -> ProfileTab(
                    email = email,
                    recent = recent,
                    favorites = favorites,
                    watchItems = watchItems,
                    selectedWatchStatusName = selectedWatchStatusName,
                    onSelectWatchStatus = { status ->
                        selectedWatchStatusName = status.name
                        prefs.edit().putString("selected_watch_status", status.name).apply()
                    },
                    showRecentHistory = showRecentHistory,
                    onOpenRecentHistory = { updateRecentHistory(true) },
                    onCloseRecentHistory = { updateRecentHistory(false) },
                    prefs = prefs,
                    onWatchStatusChange = onWatchStatusChange,
                    onContinue = onContinue,
                    onOpen = onOpen,
                )

                else -> SettingsTab(
                    premiumVoiceoversEnabled = premiumVoiceoversEnabled,
                    onPremiumVoiceoversChange = onPremiumVoiceoversChange,
                    onLogout = onLogout,
                )
            }
        }
    }
}
