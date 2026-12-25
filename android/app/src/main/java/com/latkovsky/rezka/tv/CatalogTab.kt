package com.latkovsky.rezka.tv

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

@Composable
internal fun CatalogTab(
    selectedCategory: Int,
    selectedCatalogKind: String?,
    catalogCache: Map<String, CatalogSnapshot>,
    onCatalogCacheUpdated: (String, CatalogSnapshot?) -> Unit,
    onSelectCategory: (Int) -> Unit,
    onCatalogKindChange: (String?) -> Unit,
    prefs: SharedPreferences,
    onOpen: (String) -> Unit,
) {
    val categoryIndex = selectedCategory.coerceIn(0, FoxCatalogSections.lastIndex)
    var sectionsReturnTick by remember { mutableIntStateOf(0) }
    if (selectedCatalogKind == null) {
        CatalogSectionsView(
            selectedCategory = categoryIndex,
            onSelectCategory = onSelectCategory,
            restoreFocusTick = sectionsReturnTick,
        )
        return
    }
    val activeCatalogKind = selectedCatalogKind
    key(activeCatalogKind) {
        CatalogSectionView(
            activeCatalogKind = activeCatalogKind,
            cachedCatalog = catalogCache["category:$activeCatalogKind"],
            onCatalogCacheUpdated = onCatalogCacheUpdated,
            onBackToSections = {
                sectionsReturnTick++
                onCatalogKindChange(null)
            },
            prefs = prefs,
            onOpen = onOpen,
        )
    }
}

@Composable
private fun CatalogSectionsView(
    selectedCategory: Int,
    onSelectCategory: (Int) -> Unit,
    restoreFocusTick: Int,
) {
    val sectionRequesters = remember { List(FoxCatalogSections.size) { FocusRequester() } }
    LaunchedEffect(restoreFocusTick) {
        if (restoreFocusTick > 0) {
            delay(30)
            runCatching {
                sectionRequesters[selectedCategory.coerceIn(0, FoxCatalogSections.lastIndex)].requestFocus()
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 28.dp).padding(top = 18.dp, bottom = 8.dp)) {
            Text(
                "Каталог",
                color = TextPrimary,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "Выберите раздел",
                color = TextDim,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 28.dp, end = 28.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(FoxCatalogSections, key = { _, section -> section.key }) { index, section ->
                TvFocusableRow(
                    onClick = {
                        onSelectCategory(index)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    focusRequester = sectionRequesters[index],
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
                ) {
                    Text(
                        "0${index + 1}",
                        color = TextFaint,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.width(38.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            section.title,
                            color = TextPrimary,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            section.description,
                            color = TextDim,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = TextFaint,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@OptIn(FlowPreview::class)
@Composable
private fun CatalogSectionView(
    activeCatalogKind: String,
    cachedCatalog: CatalogSnapshot?,
    onCatalogCacheUpdated: (String, CatalogSnapshot?) -> Unit,
    onBackToSections: () -> Unit,
    prefs: SharedPreferences,
    onOpen: (String) -> Unit,
) {
    val catalogCacheKey = "category:$activeCatalogKind"
    val activeTitle = FoxCatalogSections.firstOrNull { it.key == activeCatalogKind }?.title.orEmpty()

    var catalogCards by remember { mutableStateOf(cachedCatalog?.cards.orEmpty()) }
    var catalogLoading by remember { mutableStateOf(cachedCatalog == null) }
    var catalogLoadingMore by remember { mutableStateOf(false) }
    var catalogHasMore by remember { mutableStateOf(cachedCatalog?.hasMore ?: false) }
    var catalogMoreError by remember { mutableStateOf(false) }
    var catalogPage by remember { mutableIntStateOf(cachedCatalog?.nextPage ?: 2) }
    var catalogRetry by remember { mutableIntStateOf(0) }
    var catalogError by remember { mutableStateOf<String?>(null) }
    var catalogRefresh by remember { mutableIntStateOf(0) }

    val backFocus = remember { FocusRequester() }
    val firstCardFocus = remember { FocusRequester() }
    val retryFocus = remember { FocusRequester() }
    var firstFocusDone by remember { mutableStateOf(false) }

    LaunchedEffect(catalogLoading, catalogCards.size, catalogError) {
        if (firstFocusDone) return@LaunchedEffect
        when {
            catalogCards.isNotEmpty() -> {
                firstFocusDone = true
                delay(40)
                runCatching { firstCardFocus.requestFocus() }
            }
            !catalogLoading && catalogError != null -> {
                firstFocusDone = true
                delay(40)
                runCatching { retryFocus.requestFocus() }
            }
            !catalogLoading -> {
                firstFocusDone = true
                delay(40)
                runCatching { backFocus.requestFocus() }
            }
        }
    }

    fun retryLoad() {
        firstFocusDone = false
        onCatalogCacheUpdated(catalogCacheKey, null)
        catalogRefresh++
    }

    val catalogScrollKey = "catalog_scroll_$activeCatalogKind"
    val catalogGridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = prefs.getInt("${catalogScrollKey}_index", 0),
        initialFirstVisibleItemScrollOffset = prefs.getInt("${catalogScrollKey}_offset", 0),
    )

    LaunchedEffect(catalogGridState, catalogScrollKey) {
        snapshotFlow {
            catalogGridState.firstVisibleItemIndex to catalogGridState.firstVisibleItemScrollOffset
        }.distinctUntilChanged().debounce(250).collect { (index, offset) ->
            prefs.edit()
                .putInt("${catalogScrollKey}_index", index)
                .putInt("${catalogScrollKey}_offset", offset)
                .apply()
        }
    }

    LaunchedEffect(catalogCacheKey, catalogRefresh) {
        if (catalogRefresh == 0 && catalogCards.isNotEmpty()) {
            catalogLoading = false
            catalogError = null
            return@LaunchedEffect
        }
        catalogLoading = true
        catalogMoreError = false
        catalogError = null
        val result = withContext(Dispatchers.IO) {
            runCatching { Core.client.categoryCatalogPage(activeCatalogKind, 1u) }
        }
        result
            .onSuccess { page ->
                catalogCards = page.cards
                catalogHasMore = page.hasMore
                catalogPage = 2
                onCatalogCacheUpdated(
                    catalogCacheKey,
                    CatalogSnapshot(catalogCards, catalogPage, catalogHasMore),
                )
            }
            .onFailure {
                catalogError = it.userMessage()
            }
        catalogLoading = false
    }

    LaunchedEffect(
        activeCatalogKind,
        catalogCacheKey,
        catalogCards.size,
        catalogHasMore,
        catalogLoading,
        catalogLoadingMore,
        catalogMoreError,
        catalogPage,
        catalogRetry,
    ) {
        if (catalogLoading || catalogLoadingMore || !catalogHasMore || catalogMoreError) {
            return@LaunchedEffect
        }
        snapshotFlow { catalogGridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .distinctUntilChanged()
            .collectLatest { lastVisible ->
                if (catalogCards.isEmpty() || lastVisible >= catalogGridState.layoutInfo.totalItemsCount - 5) {
                    catalogLoadingMore = true
                    val page = catalogPage
                    val result = withContext(Dispatchers.IO) {
                        runCatching { Core.client.categoryCatalogPage(activeCatalogKind, page.toUInt()) }
                    }
                    result
                        .onSuccess { rawNext ->
                            val merge = mergeCatalogPage(catalogCards, rawNext.cards, rawNext.hasMore)
                            catalogHasMore = merge.hasMore
                            if (merge.addedCount > 0) {
                                catalogCards = merge.cards
                            }
                            if (merge.hasMore || merge.addedCount > 0) catalogPage = page + 1
                            catalogRetry++
                            onCatalogCacheUpdated(
                                catalogCacheKey,
                                CatalogSnapshot(catalogCards, catalogPage, catalogHasMore),
                            )
                        }
                        .onFailure { catalogMoreError = true }
                    catalogLoadingMore = false
                }
            }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 28.dp, top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TvOutlineButton(
                text = "К разделам",
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                onClick = onBackToSections,
                focusRequester = backFocus,
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    activeTitle,
                    color = TextPrimary,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Раздел каталога",
                    color = TextDim,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                catalogLoading && catalogCards.isEmpty() -> TvLoading(Modifier.fillMaxSize())

                catalogError != null && catalogCards.isEmpty() -> TvEmptyState(
                    text = catalogError ?: "Не удалось загрузить раздел",
                    modifier = Modifier.fillMaxSize(),
                    actionText = "Повторить",
                    onAction = ::retryLoad,
                    actionFocusRequester = retryFocus,
                )

                catalogCards.isEmpty() -> TvEmptyState(
                    text = "В этом разделе пока ничего нет",
                    modifier = Modifier.fillMaxSize(),
                )

                else -> TvPosterGrid(
                    cards = catalogCards,
                    gridState = catalogGridState,
                    onOpen = onOpen,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 28.dp, end = 28.dp, top = 8.dp, bottom = 24.dp),
                    firstCardFocusRequester = firstCardFocus,
                ) {
                    if (catalogError != null) {
                        item(key = "catalog-refresh-error", span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "Не удалось обновить каталог. Показаны сохранённые данные.",
                                    color = TextDim,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(12.dp))
                                TvOutlineButton(
                                    text = "Повторить",
                                    onClick = ::retryLoad,
                                )
                            }
                        }
                    }
                }
            }

            if (catalogLoadingMore) {
                TvLoading(Modifier.align(Alignment.BottomCenter).padding(8.dp))
            } else if (catalogMoreError) {
                TvOutlineButton(
                    text = "Не удалось загрузить. Повторить",
                    onClick = {
                        catalogMoreError = false
                        catalogRetry++
                    },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp),
                )
            }
        }
    }
}
