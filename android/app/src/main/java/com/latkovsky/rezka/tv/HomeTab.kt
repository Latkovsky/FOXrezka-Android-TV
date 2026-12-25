package com.latkovsky.rezka.tv

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.latkovsky.rezka.tv.core.Card
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

@OptIn(FlowPreview::class)
@Composable
internal fun HomeTab(
    recent: List<WatchedItem>,
    cachedHome: List<Card>,
    onHomeCardsUpdated: (List<Card>) -> Unit,
    homeNextPage: Int,
    homeHasMore: Boolean,
    onHomePaginationUpdated: (Int, Boolean) -> Unit,
    prefs: SharedPreferences,
    onContinue: (WatchedItem) -> Unit,
    onOpen: (String) -> Unit,
    onSelectCategory: (Int) -> Unit,
) {
    val categoryTitles = FoxCatalogSections.map { it.title }
    var homeCards by remember { mutableStateOf(cachedHome) }
    val additionalHomeCards = remember(homeCards) { homeCards }
    var homeLoading by remember { mutableStateOf(cachedHome.isEmpty()) }
    var homeLoadingMore by remember { mutableStateOf(false) }
    var canLoadHomeMore by remember { mutableStateOf(homeHasMore) }
    var homeMoreError by remember { mutableStateOf(false) }
    var homePage by remember { mutableIntStateOf(homeNextPage) }
    var homeRetry by remember { mutableIntStateOf(0) }
    var homeError by remember { mutableStateOf<String?>(null) }
    var homeRefresh by remember { mutableIntStateOf(0) }

    val homeGridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = prefs.getInt("${HOME_SCROLL_KEY}_index", 0),
        initialFirstVisibleItemScrollOffset = prefs.getInt("${HOME_SCROLL_KEY}_offset", 0),
    )

    LaunchedEffect(homeGridState) {
        snapshotFlow {
            homeGridState.firstVisibleItemIndex to homeGridState.firstVisibleItemScrollOffset
        }.distinctUntilChanged().debounce(250).collect { (index, offset) ->
            prefs.edit()
                .putInt("${HOME_SCROLL_KEY}_index", index)
                .putInt("${HOME_SCROLL_KEY}_offset", offset)
                .apply()
        }
    }

    LaunchedEffect(homeRefresh) {
        if (homeRefresh == 0 && homeCards.isNotEmpty()) return@LaunchedEffect
        homeLoading = homeCards.isEmpty()
        homeError = null
        val result = withContext(Dispatchers.IO) {
            runCatching { Core.client.homepageCatalogPage(1u) }
        }
        result
            .onSuccess { page ->
                homeCards = page.cards
                homePage = 2
                canLoadHomeMore = page.hasMore
                onHomePaginationUpdated(homePage, canLoadHomeMore)
                homeMoreError = false
                onHomeCardsUpdated(homeCards)
                saveCachedHomepage(prefs, homeCards)
            }
            .onFailure {
                homeError = it.userMessage()
            }
        homeLoading = false
    }

    LaunchedEffect(
        homeCards.size,
        canLoadHomeMore,
        homeLoading,
        homeMoreError,
        homePage,
        homeRetry,
    ) {
        if (!canLoadHomeMore || homeLoading || homeLoadingMore || homeMoreError) {
            return@LaunchedEffect
        }
        snapshotFlow { homeGridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .distinctUntilChanged()
            .collectLatest { lastVisible ->
                val itemCount = homeGridState.layoutInfo.totalItemsCount
                if (homeCards.isNotEmpty() && itemCount > 0 && lastVisible >= itemCount - 5) {
                    homeLoadingMore = true
                    val page = homePage
                    val result = withContext(Dispatchers.IO) {
                        runCatching { Core.client.homepageCatalogPage(page.toUInt()) }
                    }
                    result
                        .onSuccess { nextPageResult ->
                            val merge = mergeCatalogPage(
                                homeCards,
                                nextPageResult.cards,
                                nextPageResult.hasMore,
                            )
                            canLoadHomeMore = merge.hasMore
                            if (merge.addedCount > 0) {
                                homeCards = merge.cards
                                homePage = page + 1
                                onHomeCardsUpdated(merge.cards)
                                saveCachedHomepage(prefs, merge.cards)
                            }
                            onHomePaginationUpdated(homePage, canLoadHomeMore)
                        }
                        .onFailure { homeMoreError = true }
                    homeLoadingMore = false
                }
            }
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 28.dp).padding(top = 18.dp, bottom = 8.dp)) {
            Text(
                "Главная",
                color = TextPrimary,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "Подборки Rezka и продолжение просмотра",
                color = TextDim,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                homeLoading && homeCards.isEmpty() -> HomeSkeleton(
                    Modifier.fillMaxWidth().padding(horizontal = 28.dp).padding(top = 10.dp),
                )

                homeError != null && homeCards.isEmpty() -> TvEmptyState(
                    text = homeError ?: "Не удалось загрузить главную",
                    modifier = Modifier.fillMaxSize(),
                    actionText = "Повторить",
                    onAction = { homeRefresh++ },
                )

                homeCards.isEmpty() -> TvEmptyState(
                    text = "На главной Rezka пока нет подборки для показа",
                    modifier = Modifier.fillMaxSize(),
                )

                else -> TvPosterGrid(
                    cards = additionalHomeCards,
                    gridState = homeGridState,
                    onOpen = onOpen,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (recent.any { it.positionMs > 0 }) {
                        item(key = "home-continue", span = { GridItemSpan(maxLineSpan) }) {
                            ContinueWatchingSection(
                                recent = recent,
                                prefs = prefs,
                                onContinue = onContinue,
                            )
                        }
                    }
                    item(key = "home-categories", span = { GridItemSpan(maxLineSpan) }) {
                        Column {
                            TvSectionLabel("Разделы")
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                categoryTitles.forEachIndexed { index, title ->
                                    TvChoiceButton(
                                        text = "${index + 1}. $title",
                                        selected = false,
                                        onClick = { onSelectCategory(index) },
                                    )
                                }
                            }
                        }
                    }
                    item(key = "home-catalog-title", span = { GridItemSpan(maxLineSpan) }) {
                        TvSectionLabel("Подборка Rezka")
                    }
                }
            }

            if (homeLoadingMore) {
                TvLoading(Modifier.align(Alignment.BottomCenter).padding(8.dp))
            } else if (homeMoreError) {
                TvOutlineButton(
                    text = "Не удалось загрузить. Повторить",
                    onClick = {
                        homeMoreError = false
                        homeRetry++
                    },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp),
                )
            }
        }
    }
}

@Composable
private fun HomeSkeleton(modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Box(Modifier.fillMaxWidth(0.22f).height(12.dp).background(SurfaceDark))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(5) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(SurfaceDark),
                    )
                    Box(Modifier.fillMaxWidth(0.85f).height(12.dp).background(SurfaceDark))
                    Box(Modifier.fillMaxWidth(0.55f).height(10.dp).background(SurfaceDark))
                }
            }
        }
    }
}
