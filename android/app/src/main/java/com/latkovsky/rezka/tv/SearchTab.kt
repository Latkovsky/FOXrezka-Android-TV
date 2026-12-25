package com.latkovsky.rezka.tv

import android.content.SharedPreferences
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.latkovsky.rezka.tv.core.Card
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import org.json.JSONArray

internal const val SEARCH_HISTORY_KEY = "search_history"
private const val MAX_SEARCH_HISTORY = 12

internal fun loadSearchHistory(prefs: SharedPreferences): List<String> = runCatching {
    val array = JSONArray(prefs.getString(SEARCH_HISTORY_KEY, "[]"))
    buildList {
        for (index in 0 until array.length()) {
            val value = array.optString(index).trim()
            if (value.isNotEmpty()) add(value)
        }
    }
}.getOrDefault(emptyList())

private fun saveSearchHistory(prefs: SharedPreferences, items: List<String>) {
    val array = JSONArray()
    items.forEach { array.put(it) }
    prefs.edit().putString(SEARCH_HISTORY_KEY, array.toString()).apply()
}

internal fun updateSearchHistory(current: List<String>, query: String): List<String> {
    val clean = query.trim()
    if (clean.isEmpty()) return current
    return (listOf(clean) + current.filterNot { it.equals(clean, ignoreCase = true) })
        .take(MAX_SEARCH_HISTORY)
}

private fun rememberSearchQuery(prefs: SharedPreferences, query: String): List<String> {
    val updated = updateSearchHistory(loadSearchHistory(prefs), query)
    saveSearchHistory(prefs, updated)
    return updated
}

private enum class SearchContentState {
    HISTORY,
    LOADING,
    RESULTS,
    EMPTY,
    ERROR,
}

@OptIn(FlowPreview::class)
@Composable
internal fun SearchTab(
    prefs: SharedPreferences,
    query: String,
    onQueryChange: (String) -> Unit,
    onOpen: (String) -> Unit,
) {
    var history by remember { mutableStateOf(loadSearchHistory(prefs)) }
    var results by remember { mutableStateOf<List<Card>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(false) }
    var page by remember { mutableIntStateOf(2) }
    var error by remember { mutableStateOf<String?>(null) }
    var moreError by remember { mutableStateOf(false) }
    var searchTick by remember { mutableIntStateOf(0) }
    var moreRetry by remember { mutableIntStateOf(0) }

    val keyboard = LocalSoftwareKeyboardController.current
    val fieldFocus = remember { FocusRequester() }
    val gridState = rememberLazyGridState()
    val trimmed = query.trim()

    LaunchedEffect(Unit) {
        delay(160)
        runCatching { fieldFocus.requestFocus() }
    }

    LaunchedEffect(trimmed, searchTick) {
        error = null
        moreError = false
        results = emptyList()
        hasMore = false
        page = 2
        if (trimmed.isEmpty()) {
            loading = false
            return@LaunchedEffect
        }
        delay(420)
        loading = true
        val response = withContext(Dispatchers.IO) {
            runCatching { Core.client.searchCatalogPage(trimmed, 1u) }
        }
        response.onSuccess { pageResult ->
            results = pageResult.cards
            hasMore = pageResult.hasMore && pageResult.cards.isNotEmpty()
            page = 2
            loading = false
            history = rememberSearchQuery(prefs, trimmed)
        }.onFailure { failure ->
            error = failure.userMessage()
            loading = false
        }
    }

    LaunchedEffect(gridState, trimmed, results.size, hasMore, loading, loadingMore, moreError, page, moreRetry) {
        if (trimmed.isEmpty() || results.isEmpty() || !hasMore || loading || loadingMore || moreError) {
            return@LaunchedEffect
        }
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .distinctUntilChanged()
            .collectLatest { lastVisible ->
                val total = gridState.layoutInfo.totalItemsCount
                if (total > 0 && lastVisible >= total - 6) {
                    loadingMore = true
                    val targetPage = page
                    val response = withContext(Dispatchers.IO) {
                        runCatching { Core.client.searchCatalogPage(trimmed, targetPage.toUInt()) }
                    }
                    response.onSuccess { next ->
                        val merge = mergeCatalogPage(results, next.cards, next.hasMore)
                        results = merge.cards
                        hasMore = merge.hasMore
                        if (merge.addedCount > 0) page = targetPage + 1
                    }.onFailure {
                        moreError = true
                    }
                    loadingMore = false
                }
            }
    }

    fun submitSearch() {
        val clean = query.trim()
        if (clean.isEmpty()) return
        if (clean != query) onQueryChange(clean)
        history = rememberSearchQuery(prefs, clean)
        searchTick++
        keyboard?.hide()
    }

    val contentState = when {
        trimmed.isEmpty() -> SearchContentState.HISTORY
        loading && results.isEmpty() -> SearchContentState.LOADING
        error != null && results.isEmpty() -> SearchContentState.ERROR
        results.isEmpty() -> SearchContentState.EMPTY
        else -> SearchContentState.RESULTS
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 28.dp).padding(top = 18.dp, bottom = 10.dp)) {
            Text(
                "Поиск",
                color = TextPrimary,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TvTextField(
                    value = query,
                    onValueChange = {
                        onQueryChange(it)
                        searchTick++
                    },
                    modifier = Modifier.weight(1f),
                    placeholder = "Фильмы, сериалы, аниме…",
                    focusRequester = fieldFocus,
                    leadingIcon = Icons.Default.Search,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { submitSearch() },
                        onDone = { submitSearch() },
                    ),
                )
                TvPrimaryButton(
                    text = "Найти",
                    onClick = ::submitSearch,
                    enabled = trimmed.isNotEmpty(),
                )
            }
        }
        TvDivider()

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (contentState) {
                SearchContentState.HISTORY -> {
                    Column(Modifier.fillMaxSize().padding(horizontal = 28.dp)) {
                        Spacer(Modifier.height(14.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TvSectionLabel("История поиска")
                            if (history.isNotEmpty()) {
                                TvOutlineButton(
                                    text = "Очистить",
                                    onClick = {
                                        history = emptyList()
                                        saveSearchHistory(prefs, emptyList())
                                        runCatching { fieldFocus.requestFocus() }
                                    },
                                )
                            }
                        }
                        if (history.isEmpty()) {
                            TvEmptyState(
                                text = "Введите название фильма или сериала\nи нажмите OK для ввода текста",
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Spacer(Modifier.height(6.dp))
                            LazyColumn(Modifier.fillMaxSize()) {
                                items(history, key = { it }) { item ->
                                    Column {
                                        TvFocusableRow(
                                            onClick = {
                                                onQueryChange(item)
                                                history = rememberSearchQuery(prefs, item)
                                                searchTick++
                                                keyboard?.hide()
                                                runCatching { fieldFocus.requestFocus() }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        ) {
                                            Icon(
                                                Icons.Default.History,
                                                contentDescription = null,
                                                tint = TextDim,
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Spacer(Modifier.size(12.dp))
                                            Text(
                                                item,
                                                color = TextPrimary,
                                                style = MaterialTheme.typography.bodyLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        TvDivider()
                                    }
                                }
                            }
                        }
                    }
                }

                SearchContentState.LOADING -> TvLoading(Modifier.fillMaxSize())

                SearchContentState.ERROR -> TvEmptyState(
                    text = error ?: "Не удалось выполнить поиск",
                    modifier = Modifier.fillMaxSize(),
                    actionText = "Повторить",
                    onAction = {
                        runCatching { fieldFocus.requestFocus() }
                        searchTick++
                    },
                )

                SearchContentState.EMPTY -> TvEmptyState(
                    text = "Ничего не найдено по запросу «$trimmed»",
                    modifier = Modifier.fillMaxSize(),
                )

                SearchContentState.RESULTS -> {
                    Box(Modifier.fillMaxSize()) {
                        TvPosterGrid(
                            cards = results,
                            gridState = gridState,
                            onOpen = onOpen,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 28.dp, end = 28.dp, top = 14.dp, bottom = 24.dp),
                        )
                        if (loadingMore) {
                            TvLoading(Modifier.align(Alignment.BottomCenter).padding(8.dp))
                        } else if (moreError) {
                            TvOutlineButton(
                                text = "Не удалось загрузить. Повторить",
                                onClick = {
                                    moreError = false
                                    moreRetry++
                                },
                                modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
