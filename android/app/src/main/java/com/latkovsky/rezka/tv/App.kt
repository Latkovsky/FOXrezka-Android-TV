package com.latkovsky.rezka.tv

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.latkovsky.rezka.tv.core.Card
import com.latkovsky.rezka.tv.core.Client
import com.latkovsky.rezka.tv.core.CoreException
import com.latkovsky.rezka.tv.core.MovieDetail
import com.latkovsky.rezka.tv.core.StreamSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object Core {
    val client: Client by lazy { Client() }
}

private const val PREFS = "rezka_tv"
private const val RECENT_KEY = "recently_watched"
private const val HOME_CACHE_KEY = "homepage_series"
private const val HOME_NEXT_PAGE_KEY = "homepage_next_page"
private const val HOME_HAS_MORE_KEY = "homepage_has_more"
private const val LAST_DESTINATION_KEY = "last_destination"
internal const val LAST_CATEGORY_KEY = "last_catalog_category"
internal const val HOME_SCROLL_KEY = "home_scroll"

private sealed interface Screen {
    data object Main : Screen
    data class Detail(val detail: MovieDetail, val resumeItem: WatchedItem? = null) : Screen
    data class Play(val args: PlayerArgs) : Screen
}

data class PlayerArgs(
    val detail: MovieDetail,
    val streams: StreamSet,
    val translatorId: String,
    val seasonId: String,
    val episodeId: String,
    val subtitle: String,
    val startMs: Long,
    val resumeKey: String,
)

internal data class WatchedItem(
    val path: String,
    val title: String,
    val poster: String,
    val subtitle: String,
    val watchedAt: Long,
    val translatorId: String,
    val seasonId: String,
    val episodeId: String,
    val positionMs: Long,
)

internal data class FavoriteItem(
    val path: String,
    val title: String,
    val poster: String,
    val info: String,
)

internal enum class WatchStatus(val title: String) {
    WATCHING("Смотрю"),
    PLANNED("В планах"),
    WATCHED("Просмотрено"),
    DROPPED("Заброшено"),
}

internal data class WatchListItem(
    val path: String,
    val title: String,
    val poster: String,
    val info: String,
    val status: WatchStatus,
)

internal data class CatalogSnapshot(
    val cards: List<Card>,
    val nextPage: Int,
    val hasMore: Boolean,
)

private const val FAVORITES_KEY = "favorites"
private const val WATCH_LIST_KEY = "watch_list"
private const val COMPLETED_SERIES_KEY = "completed_series_episodes"
private const val PREMIUM_VOICEOVERS_KEY = "premium_voiceovers_enabled"
private const val ENCRYPTED_COOKIES_KEY = "cookies_encrypted"
private const val SESSION_KEY_ALIAS = "foxrezka_session_key"

private fun loadWatchList(prefs: SharedPreferences): List<WatchListItem> =
    runCatching {
        val items = JSONArray(prefs.getString(WATCH_LIST_KEY, "[]"))
        buildList {
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                val path = item.optString("path")
                val status = WatchStatus.entries.firstOrNull {
                    it.name == item.optString("status")
                } ?: continue
                if (path.isNotBlank()) {
                    add(
                        WatchListItem(
                            path = path,
                            title = item.optString("title"),
                            poster = item.optString("poster"),
                            info = item.optString("info"),
                            status = status,
                        ),
                    )
                }
            }
        }
    }.getOrDefault(emptyList())

private fun saveWatchList(
    prefs: SharedPreferences,
    items: List<WatchListItem>,
) {
    val json = JSONArray()
    items.forEach { item ->
        json.put(
            JSONObject()
                .put("path", item.path)
                .put("title", item.title)
                .put("poster", item.poster)
                .put("info", item.info)
                .put("status", item.status.name),
        )
    }
    prefs.edit().putString(WATCH_LIST_KEY, json.toString()).apply()
}

private fun sessionKey(): SecretKey {
    val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    (keyStore.getKey(SESSION_KEY_ALIAS, null) as? SecretKey)?.let { return it }

    val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
    generator.init(
        KeyGenParameterSpec.Builder(
            SESSION_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build(),
    )
    return generator.generateKey()
}

private fun encryptSession(value: String): String {
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, sessionKey())
    val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
    return Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
}

private fun decryptSession(value: String): String {
    val payload = Base64.decode(value, Base64.NO_WRAP)
    require(payload.size > 12) { "Повреждённые данные сессии" }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(
        Cipher.DECRYPT_MODE,
        sessionKey(),
        GCMParameterSpec(128, payload.copyOfRange(0, 12)),
    )
    return cipher.doFinal(payload.copyOfRange(12, payload.size)).toString(Charsets.UTF_8)
}

private fun loadSessionCookies(prefs: SharedPreferences): String? {
    prefs.getString(ENCRYPTED_COOKIES_KEY, null)?.let { return decryptSession(it) }
    val legacy = prefs.getString("cookies", null)?.takeIf { it.isNotBlank() } ?: return null
    val encrypted = encryptSession(legacy)
    prefs.edit()
        .putString(ENCRYPTED_COOKIES_KEY, encrypted)
        .remove("cookies")
        .apply()
    return legacy
}

private fun loadFavorites(prefs: SharedPreferences): List<FavoriteItem> =
    runCatching {
        val items = JSONArray(prefs.getString(FAVORITES_KEY, "[]"))
        buildList {
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                val path = item.optString("path")
                if (path.isNotBlank()) {
                    add(
                        FavoriteItem(
                            path = path,
                            title = item.optString("title"),
                            poster = item.optString("poster"),
                            info = item.optString("info"),
                        ),
                    )
                }
            }
        }
    }.getOrDefault(emptyList())

private fun saveFavorites(
    prefs: SharedPreferences,
    favorites: List<FavoriteItem>,
) {
    val json = JSONArray()
    favorites.forEach { favorite ->
        json.put(
            JSONObject()
                .put("path", favorite.path)
                .put("title", favorite.title)
                .put("poster", favorite.poster)
                .put("info", favorite.info),
        )
    }
    prefs.edit().putString(FAVORITES_KEY, json.toString()).apply()
}

private fun loadRecent(prefs: SharedPreferences): List<WatchedItem> =
    runCatching {
        val items = JSONArray(prefs.getString(RECENT_KEY, "[]"))
        buildList {
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                val path = item.optString("path")
                if (path.isNotBlank()) {
                    add(
                        WatchedItem(
                            path = path,
                            title = item.optString("title"),
                            poster = item.optString("poster"),
                            subtitle = item.optString("subtitle"),
                            watchedAt = item.optLong("watchedAt"),
                            translatorId = item.optString("translatorId"),
                            seasonId = item.optString("seasonId"),
                            episodeId = item.optString("episodeId"),
                            positionMs = item.optLong("positionMs"),
                        ),
                    )
                }
            }
        }
    }.getOrDefault(emptyList())

private fun saveRecent(prefs: SharedPreferences, items: List<WatchedItem>) {
    val json = JSONArray()
    items.forEach { item ->
        json.put(
            JSONObject()
                .put("path", item.path)
                .put("title", item.title)
                .put("poster", item.poster)
                .put("subtitle", item.subtitle)
                .put("watchedAt", item.watchedAt)
                .put("translatorId", item.translatorId)
                .put("seasonId", item.seasonId)
                .put("episodeId", item.episodeId)
                .put("positionMs", item.positionMs),
        )
    }
    prefs.edit().putString(RECENT_KEY, json.toString()).apply()
}

private fun loadCachedHomepage(prefs: SharedPreferences): List<Card> =
    runCatching {
        val items = JSONArray(prefs.getString(HOME_CACHE_KEY, "[]"))
        buildList {
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                val path = item.optString("path")
                if (path.isNotBlank()) {
                    add(
                        Card(
                            id = item.optString("id"),
                            title = item.optString("title"),
                            path = path,
                            poster = item.optString("poster"),
                            info = item.optString("info"),
                            kind = item.optString("kind", "series"),
                        ),
                    )
                }
            }
        }
    }.getOrDefault(emptyList())

internal fun saveCachedHomepage(
    prefs: SharedPreferences,
    cards: List<Card>,
) {
    val json = JSONArray()
    cards.forEach { card ->
        json.put(
            JSONObject()
                .put("id", card.id)
                .put("title", card.title)
                .put("path", card.path)
                .put("poster", card.poster)
                .put("info", card.info)
                .put("kind", card.kind),
        )
    }
    prefs.edit().putString(HOME_CACHE_KEY, json.toString()).apply()
}

private fun resumeKey(path: String, translator: String, season: String, episode: String) =
    "pos:$path|$translator|$season|$episode"

internal fun Throwable.userMessage(): String = when (this) {
    is CoreException.Auth -> msg
    is CoreException.Network -> msg
    is CoreException.Parse -> msg
    else -> message ?: "Неизвестная ошибка"
}

@Composable
fun App() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val modalHost = remember { TvModalHostState() }

    var booting by remember { mutableStateOf(true) }
    var loggedIn by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var loginError by remember { mutableStateOf<String?>(null) }
    var recent by remember { mutableStateOf(loadRecent(prefs)) }
    var favorites by remember { mutableStateOf(loadFavorites(prefs)) }
    var watchItems by remember { mutableStateOf(loadWatchList(prefs)) }
    var cachedHome by remember { mutableStateOf(loadCachedHomepage(prefs)) }
    var cachedHomeNextPage by remember {
        mutableIntStateOf(prefs.getInt(HOME_NEXT_PAGE_KEY, 2).coerceAtLeast(2))
    }
    var cachedHomeHasMore by remember { mutableStateOf(prefs.getBoolean(HOME_HAS_MORE_KEY, true)) }
    var catalogCache by remember { mutableStateOf<Map<String, CatalogSnapshot>>(emptyMap()) }
    var completedSeriesEpisodes by remember {
        mutableStateOf(prefs.getStringSet(COMPLETED_SERIES_KEY, emptySet()).orEmpty().toSet())
    }
    var premiumVoiceoversEnabled by remember {
        mutableStateOf(prefs.getBoolean(PREMIUM_VOICEOVERS_KEY, true))
    }
    var selectedDestination by rememberSaveable {
        mutableIntStateOf(prefs.getInt(LAST_DESTINATION_KEY, 0).coerceIn(0, 4))
    }
    var selectedCategory by remember {
        mutableIntStateOf(prefs.getInt(LAST_CATEGORY_KEY, 0).coerceIn(0, FoxCatalogSections.lastIndex))
    }
    var selectedCatalogKind by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var screen by remember { mutableStateOf<Screen>(Screen.Main) }
    var busy by remember { mutableStateOf(false) }

    fun showError(message: String, retry: (() -> Unit)? = null) {
        if (retry == null) {
            modalHost.show(
                TvModalRequest(
                    title = "Ошибка",
                    message = message,
                    options = listOf("Ок"),
                    initialIndex = 0,
                    horizontal = true,
                    onChoose = {},
                ),
            )
        } else {
            modalHost.show(
                TvModalRequest(
                    title = "Ошибка",
                    message = message,
                    options = listOf("Закрыть", "Повторить"),
                    initialIndex = 1,
                    horizontal = true,
                    onChoose = { index ->
                        if (index == 1) retry()
                    },
                ),
            )
        }
    }

    LaunchedEffect(Unit) {
        val savedCookies = withContext(Dispatchers.IO) {
            runCatching { loadSessionCookies(prefs) }
        }
        if (savedCookies.isFailure) {
            withContext(Dispatchers.IO) { Core.client.logout() }
            prefs.edit().remove("cookies").remove(ENCRYPTED_COOKIES_KEY).apply()
            loginError = "Не удалось расшифровать сохранённую сессию. Войдите снова."
        } else if (savedCookies.getOrNull() != null) {
            val profile = withContext(Dispatchers.IO) {
                runCatching {
                    Core.client.importCookies(savedCookies.getOrNull().orEmpty())
                    Core.client.profile()
                }
            }
            profile.onSuccess { restoredProfile ->
                if (restoredProfile.loggedIn) {
                    loggedIn = true
                    email = restoredProfile.email
                } else {
                    withContext(Dispatchers.IO) { Core.client.logout() }
                    prefs.edit().remove("cookies").remove(ENCRYPTED_COOKIES_KEY).apply()
                }
            }.onFailure {
                withContext(Dispatchers.IO) { Core.client.logout() }
                loginError = "Не удалось проверить сохранённую сессию. Проверьте соединение и попробуйте войти снова."
            }
        }
        booting = false
    }

    fun persistSession(profileEmail: String) {
        email = profileEmail
        loggedIn = true
        loginError = null
        scope.launch(Dispatchers.IO) {
            val result = runCatching {
                val cookies = Core.client.exportCookies()
                require(cookies.isNotBlank()) { "Пустая сессия" }
                prefs.edit().putString(ENCRYPTED_COOKIES_KEY, encryptSession(cookies)).apply()
                prefs.edit().remove("cookies").apply()
            }
            if (result.isFailure) {
                withContext(Dispatchers.Main) {
                    showError("Не удалось безопасно сохранить сессию.")
                }
            }
        }
    }

    fun submitLogin(loginEmail: String, password: String) {
        if (busy) return
        busy = true
        loginError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { Core.client.login(loginEmail, password) }
            }
            busy = false
            result.onSuccess { profile ->
                if (profile.loggedIn) {
                    persistSession(profile.email.ifBlank { loginEmail })
                } else {
                    loginError = "Не удалось войти"
                }
            }.onFailure { loginError = it.userMessage() }
        }
    }

    fun selectDestination(index: Int) {
        if (index != 2 && searchQuery.isNotEmpty()) {
            searchQuery = ""
        }
        selectedDestination = index
        prefs.edit().putInt(LAST_DESTINATION_KEY, index).apply()
    }

    fun openDetail(path: String, resumeItem: WatchedItem? = null) {
        if (busy) return
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { Core.client.open(path) }
            }
            busy = false
            result
                .onSuccess { screen = Screen.Detail(it, resumeItem) }
                .onFailure {
                    showError(it.userMessage()) { openDetail(path, resumeItem) }
                }
        }
    }

    fun setWatchStatus(detail: MovieDetail, status: WatchStatus?) {
        if (status == null) {
            watchItems = watchItems.filterNot { it.path == detail.path }
            saveWatchList(prefs, watchItems)
            return
        }
        val item = WatchListItem(
            path = detail.path,
            title = detail.title,
            poster = detail.poster,
            info = detail.info,
            status = status,
        )
        watchItems = listOf(item) + watchItems.filterNot { it.path == detail.path }
        saveWatchList(prefs, watchItems)
    }

    fun startPlayback(
        detail: MovieDetail,
        translatorId: String,
        seasonId: String,
        episodeId: String,
        startAtMs: Long? = null,
    ) {
        if (busy) return
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    Core.client.streams(detail, translatorId, seasonId, episodeId)
                }
            }
            busy = false
            result
                .onSuccess { streams ->
                    if (watchItems.none { it.path == detail.path }) {
                        setWatchStatus(detail, WatchStatus.WATCHING)
                    }
                    val best = streams.qualities.firstOrNull()
                    if (best == null) {
                        showError("Не удалось найти видео")
                        return@onSuccess
                    }
                    val key = resumeKey(detail.path, translatorId, seasonId, episodeId)
                    val subtitle = buildSubtitle(detail, translatorId, seasonId, episodeId)
                    recent = (
                        listOf(
                            WatchedItem(
                                path = detail.path,
                                title = detail.title,
                                poster = detail.poster,
                                subtitle = subtitle,
                                watchedAt = System.currentTimeMillis(),
                                translatorId = translatorId,
                                seasonId = seasonId,
                                episodeId = episodeId,
                                positionMs = startAtMs ?: prefs.getLong(key, 0L),
                            ),
                        ) + recent.filterNot { it.path == detail.path }
                    ).take(30)
                    saveRecent(prefs, recent)
                    screen = Screen.Play(
                        PlayerArgs(
                            detail = detail,
                            streams = streams,
                            translatorId = translatorId,
                            seasonId = seasonId,
                            episodeId = episodeId,
                            subtitle = subtitle,
                            startMs = startAtMs ?: prefs.getLong(key, 0L),
                            resumeKey = key,
                        )
                    )
                }
                .onFailure {
                    showError(it.userMessage()) {
                        startPlayback(detail, translatorId, seasonId, episodeId, startAtMs)
                    }
                }
        }
    }

    CompositionLocalProvider(LocalTvModalHost provides modalHost) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Bg)
                    .onPreviewKeyEvent { event -> modalHost.handleKey(event) },
            ) {
                when {
                    booting -> SplashScreen()

                    !loggedIn -> LoginScreen(
                        loading = busy,
                        errorText = loginError,
                        onSubmit = ::submitLogin,
                    )

                    else -> when (val current = screen) {
                        is Screen.Main -> MainScreen(
                            email = email,
                            recent = recent,
                            favorites = favorites,
                            watchItems = watchItems,
                            premiumVoiceoversEnabled = premiumVoiceoversEnabled,
                            onPremiumVoiceoversChange = { enabled ->
                                premiumVoiceoversEnabled = enabled
                                prefs.edit().putBoolean(PREMIUM_VOICEOVERS_KEY, enabled).apply()
                            },
                            onWatchStatusChange = { path, status ->
                                if (status == null) {
                                    watchItems = watchItems.filterNot { it.path == path }
                                } else {
                                    watchItems = watchItems.map {
                                        if (it.path == path) it.copy(status = status) else it
                                    }
                                }
                                saveWatchList(prefs, watchItems)
                            },
                            cachedHome = cachedHome,
                            onHomeCardsUpdated = { cachedHome = it },
                            homeNextPage = cachedHomeNextPage,
                            homeHasMore = cachedHomeHasMore,
                            onHomePaginationUpdated = { nextPage, hasMore ->
                                cachedHomeNextPage = nextPage
                                cachedHomeHasMore = hasMore
                                prefs.edit()
                                    .putInt(HOME_NEXT_PAGE_KEY, nextPage)
                                    .putBoolean(HOME_HAS_MORE_KEY, hasMore)
                                    .apply()
                            },
                            catalogCache = catalogCache,
                            onCatalogCacheUpdated = { key, snapshot ->
                                catalogCache = if (snapshot == null) {
                                    catalogCache - key
                                } else {
                                    (catalogCache.filterKeys { it != key } + (key to snapshot)).entries
                                        .toList()
                                        .takeLast(3)
                                        .associate { entry -> entry.key to entry.value }
                                }
                            },
                            prefs = prefs,
                            selectedDestination = selectedDestination,
                            onDestinationSelected = ::selectDestination,
                            selectedCategory = selectedCategory,
                            onCategorySelected = { index ->
                                selectedCategory = index
                                selectedCatalogKind = FoxCatalogSections[index].key
                                prefs.edit().putInt(LAST_CATEGORY_KEY, index).apply()
                            },
                            selectedCatalogKind = selectedCatalogKind,
                            onCatalogKindChange = { selectedCatalogKind = it },
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it },
                            onContinue = { watched -> openDetail(watched.path, watched) },
                            onLogout = {
                                scope.launch(Dispatchers.IO) { Core.client.logout() }
                                prefs.edit().remove("cookies").remove(ENCRYPTED_COOKIES_KEY).apply()
                                loggedIn = false
                                loginError = null
                                screen = Screen.Main
                                selectedCatalogKind = null
                                searchQuery = ""
                                selectDestination(0)
                            },
                            onOpen = ::openDetail,
                        )

                        is Screen.Detail -> DetailScreen(
                            detail = current.detail,
                            resumeItem = current.resumeItem,
                            watchStatus = watchItems.firstOrNull { it.path == current.detail.path }?.status,
                            isFavorite = favorites.any { it.path == current.detail.path },
                            busy = busy,
                            premiumVoiceoversEnabled = premiumVoiceoversEnabled,
                            onBack = { screen = Screen.Main },
                            onToggleFavorite = {
                                val detail = current.detail
                                val existing = favorites.firstOrNull { it.path == detail.path }
                                favorites = if (existing == null) {
                                    listOf(
                                        FavoriteItem(
                                            path = detail.path,
                                            title = detail.title,
                                            poster = detail.poster,
                                            info = detail.info,
                                        ),
                                    ) + favorites
                                } else {
                                    favorites.filterNot { it.path == detail.path }
                                }
                                saveFavorites(prefs, favorites)
                            },
                            onWatchStatusChange = { status -> setWatchStatus(current.detail, status) },
                            onPlay = { translatorId, seasonId, episodeId ->
                                startPlayback(current.detail, translatorId, seasonId, episodeId)
                            },
                        )

                        is Screen.Play -> {
                            val args = current.args
                            key(args.resumeKey, args.startMs, args.streams.qualities.firstOrNull()?.url) {
                                PlayerScreen(
                                    qualities = args.streams.qualities,
                                    translators = args.detail.translators.filter {
                                        premiumVoiceoversEnabled || !it.premium
                                    },
                                    selectedTranslatorId = args.translatorId,
                                    episodes = args.detail.seasons
                                        .firstOrNull { it.id == args.seasonId }
                                        ?.episodes
                                        .orEmpty(),
                                    selectedEpisodeId = args.episodeId,
                                    title = args.detail.title,
                                    subtitle = args.subtitle,
                                    startPositionMs = args.startMs,
                                    onBack = { screen = Screen.Detail(args.detail) },
                                    onSelectTranslator = { translatorId, position ->
                                        startPlayback(
                                            args.detail,
                                            translatorId,
                                            args.seasonId,
                                            args.episodeId,
                                            position,
                                        )
                                    },
                                    onSelectEpisode = { episodeId ->
                                        startPlayback(
                                            args.detail,
                                            args.translatorId,
                                            args.seasonId,
                                            episodeId,
                                        )
                                    },
                                    onEpisodeCompleted = {
                                        if (args.detail.isSeries) {
                                            val key = "${args.detail.path}|${args.seasonId}|${args.episodeId}"
                                            completedSeriesEpisodes = completedSeriesEpisodes + key
                                            prefs.edit()
                                                .putStringSet(COMPLETED_SERIES_KEY, completedSeriesEpisodes)
                                                .apply()
                                        }
                                    },
                                    onSavePosition = { ms, durationMs ->
                                        prefs.edit().putLong(args.resumeKey, ms).apply()
                                        prefs.edit()
                                            .putLong("duration:${args.resumeKey.removePrefix("pos:")}", durationMs)
                                            .apply()
                                        recent = recent.map { item ->
                                            if (item.path == args.detail.path &&
                                                item.translatorId == args.translatorId &&
                                                item.seasonId == args.seasonId &&
                                                item.episodeId == args.episodeId
                                            ) {
                                                item.copy(positionMs = ms, watchedAt = System.currentTimeMillis())
                                            } else {
                                                item
                                            }
                                        }
                                        saveRecent(prefs, recent)
                                    },
                                )
                            }
                        }
                    }
                }

                if (busy) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = Accent)
                    }
                }

                TvModalHost(modalHost)
            }
        }
    }
}

private fun buildSubtitle(
    detail: MovieDetail,
    translatorId: String,
    seasonId: String,
    episodeId: String,
): String {
    val parts = mutableListOf<String>()
    if (detail.isSeries) {
        detail.seasons.firstOrNull { it.id == seasonId }?.let { season ->
            parts += season.title
            season.episodes.firstOrNull { it.episodeId == episodeId }?.let {
                parts += it.title
            }
        }
    }
    detail.translators.firstOrNull { it.id == translatorId }?.let {
        parts += it.name
    }
    return parts.joinToString(" • ")
}
