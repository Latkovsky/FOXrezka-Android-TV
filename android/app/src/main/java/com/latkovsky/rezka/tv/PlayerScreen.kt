@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.latkovsky.rezka.tv

import android.view.KeyEvent as AndroidKeyEvent
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.latkovsky.rezka.tv.core.Episode
import com.latkovsky.rezka.tv.core.Quality
import com.latkovsky.rezka.tv.core.Translator
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.io.File

private object PlayerStreamCache {
    @Volatile
    private var instance: Cache? = null

    fun get(context: android.content.Context): Cache = instance ?: synchronized(this) {
        instance ?: SimpleCache(
            File(context.cacheDir, "video-segments"),
            LeastRecentlyUsedCacheEvictor(256L * 1024L * 1024L),
            StandaloneDatabaseProvider(context.applicationContext),
        ).also { instance = it }
    }
}

private const val PLAYER_UA =
    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Chrome/126.0.0.0 Mobile Safari/537.36"

private val playbackSpeeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

private fun formatPlayerTime(milliseconds: Long): String {
    val totalSeconds = (milliseconds / 1_000).coerceAtLeast(0)
    val seconds = totalSeconds % 60
    val totalMinutes = totalSeconds / 60
    return if (totalMinutes >= 60) {
        "%d:%02d:%02d".format(totalMinutes / 60, totalMinutes % 60, seconds)
    } else {
        "%02d:%02d".format(totalMinutes, seconds)
    }
}

@Composable
internal fun PlayerScreen(
    qualities: List<Quality>,
    translators: List<Translator>,
    selectedTranslatorId: String,
    episodes: List<Episode>,
    selectedEpisodeId: String,
    title: String,
    subtitle: String,
    startPositionMs: Long,
    onBack: () -> Unit,
    onSelectTranslator: (String, Long) -> Unit,
    onSelectEpisode: (String) -> Unit,
    onEpisodeCompleted: () -> Unit,
    onSavePosition: (positionMs: Long, durationMs: Long) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val modalHost = LocalTvModalHost.current
    val white = Color.White

    var selectedQuality by remember { mutableIntStateOf(0) }
    var selectedSpeed by remember { mutableFloatStateOf(1f) }
    var showControls by remember { mutableStateOf(true) }
    var currentPosition by remember { mutableLongStateOf(startPositionMs) }
    var seekFeedback by remember { mutableStateOf<String?>(null) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var playerError by remember { mutableStateOf<String?>(null) }

    val currentEpisodeIndex = episodes.indexOfFirst { it.episodeId == selectedEpisodeId }
    val currentTranslator = translators.firstOrNull { it.id == selectedTranslatorId }
    val qualityLabel = qualities.getOrNull(selectedQuality)?.label.orEmpty()
    val episodeLabel = if (episodes.isNotEmpty()) {
        "Серия ${currentEpisodeIndex.coerceAtLeast(0) + 1}"
    } else {
        "Фильм"
    }

    val player = remember {
        val dataSource = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(
                mapOf(
                    "Referer" to "https://rezka.fi/",
                    "User-Agent" to PLAYER_UA,
                )
            )
            .setConnectTimeoutMs(20_000)
            .setReadTimeoutMs(20_000)
        val cacheDataSource = CacheDataSource.Factory()
            .setCache(PlayerStreamCache.get(context))
            .setUpstreamDataSourceFactory(DefaultDataSource.Factory(context, dataSource))
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        val mediaSourceFactory = DefaultMediaSourceFactory(cacheDataSource)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(qualities.first().url))
                playWhenReady = true
                prepare()
            }
    }
    var isPlaying by remember { mutableStateOf(player.isPlaying) }

    var restored by remember { mutableStateOf(false) }
    DisposableEffect(player) {
        var completionReported = false
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isPlaying = player.isPlaying
                if (playbackState == Player.STATE_READY && !restored) {
                    if (startPositionMs > 0 && startPositionMs < player.duration) {
                        player.seekTo(startPositionMs)
                    }
                    restored = true
                } else if (playbackState == Player.STATE_ENDED && !completionReported) {
                    completionReported = true
                    onEpisodeCompleted()
                    nextEpisodeId(episodes, selectedEpisodeId)?.let(onSelectEpisode)
                }
            }

            override fun onPlayerError(playbackError: PlaybackException) {
                playerError = playbackError.errorCodeName + ": " +
                    (playbackError.cause?.message ?: playbackError.message)
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        player.addListener(listener)
        onDispose {
            onSavePosition(player.currentPosition, player.duration.coerceAtLeast(0L))
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(player) {
        var lastPositionSave = 0L
        while (isActive) {
            delay(1_000)
            currentPosition = player.currentPosition
            if (player.isPlaying && player.playbackState == Player.STATE_READY) {
                lastPositionSave += 1_000L
            }
            if (lastPositionSave >= 5_000L) {
                onSavePosition(player.currentPosition, player.duration.coerceAtLeast(0L))
                lastPositionSave = 0L
            }
        }
    }

    LaunchedEffect(seekFeedback) {
        if (seekFeedback != null) {
            delay(900)
            seekFeedback = null
        }
    }

    LaunchedEffect(showControls, isPlaying, interactionTick, modalHost.isOpen, playerError) {
        if (showControls && isPlaying && !modalHost.isOpen && playerError == null) {
            delay(4_000)
            showControls = false
        }
    }

    val rootFocus = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }
    LaunchedEffect(showControls) {
        delay(20)
        if (showControls) {
            runCatching { playFocus.requestFocus() }
        } else {
            runCatching { rootFocus.requestFocus() }
        }
    }

    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    fun seekBy(deltaMs: Long) {
        val target = clampSeekTarget(player.currentPosition, deltaMs, player.duration)
        player.seekTo(target)
        currentPosition = target
        seekFeedback = seekFeedbackText(deltaMs)
    }

    fun togglePlayPause() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun selectEpisodeByDelta(delta: Int) {
        val target = currentEpisodeIndex + delta
        if (target in episodes.indices) {
            player.pause()
            onSelectEpisode(episodes[target].episodeId)
        }
    }

    fun retryPlayback() {
        playerError = null
        player.seekTo(currentPosition.coerceAtLeast(0L))
        player.prepare()
        player.play()
    }

    fun openQualityMenu() {
        modalHost.show(
            TvModalRequest(
                title = "Качество",
                options = qualities.mapIndexed { index, quality ->
                    quality.label.ifBlank { "HD ${index + 1}" }
                },
                initialIndex = selectedQuality,
                checkedIndex = selectedQuality,
                horizontal = false,
                onChoose = { index ->
                    if (index in qualities.indices) {
                        selectedQuality = index
                        val position = player.currentPosition
                        player.setMediaItem(MediaItem.fromUri(qualities[index].url), position)
                        player.prepare()
                        player.play()
                        showControls = true
                    }
                },
            ),
        )
    }

    fun openSpeedMenu() {
        val currentIndex = playbackSpeeds.indexOfFirst { it == selectedSpeed }.coerceAtLeast(0)
        modalHost.show(
            TvModalRequest(
                title = "Скорость",
                options = playbackSpeeds.map { "$it×" },
                initialIndex = currentIndex,
                checkedIndex = currentIndex,
                horizontal = false,
                onChoose = { index ->
                    val speed = playbackSpeeds.getOrNull(index)
                    if (speed != null) {
                        selectedSpeed = speed
                        player.setPlaybackSpeed(speed)
                    }
                },
            ),
        )
    }

    fun openAudioMenu() {
        if (translators.isEmpty()) return
        val currentIndex = translators.indexOfFirst { it.id == selectedTranslatorId }.coerceAtLeast(0)
        modalHost.show(
            TvModalRequest(
                title = "Озвучка",
                options = translators.map { translator ->
                    translator.name + if (translator.premium) "  ·  PREMIUM" else ""
                },
                initialIndex = currentIndex,
                checkedIndex = currentIndex,
                horizontal = false,
                onChoose = { index ->
                    val translator = translators.getOrNull(index)
                    if (translator != null && translator.id != selectedTranslatorId) {
                        player.pause()
                        onSelectTranslator(translator.id, player.currentPosition)
                    }
                },
            ),
        )
    }

    fun openEpisodeMenu() {
        if (episodes.isEmpty()) return
        val currentIndex = currentEpisodeIndex.coerceAtLeast(0)
        modalHost.show(
            TvModalRequest(
                title = "Серия",
                options = episodes.map { it.title },
                initialIndex = currentIndex,
                checkedIndex = currentEpisodeIndex,
                horizontal = false,
                onChoose = { index ->
                    val episode = episodes.getOrNull(index)
                    if (episode != null && episode.episodeId != selectedEpisodeId) {
                        player.pause()
                        onSelectEpisode(episode.episodeId)
                    }
                },
            ),
        )
    }

    LaunchedEffect(playerError) {
        val error = playerError ?: return@LaunchedEffect
        modalHost.show(
            TvModalRequest(
                title = "Не удалось воспроизвести видео",
                message = "$error\nПроверьте интернет-соединение или попробуйте другое качество.",
                options = listOf("Повторить", "Качество", "Назад"),
                initialIndex = 0,
                horizontal = true,
                onChoose = { index ->
                    when (index) {
                        0 -> retryPlayback()
                        1 -> {
                            playerError = null
                            showControls = true
                            openQualityMenu()
                        }
                        else -> onBack()
                    }
                },
                onDismiss = { onBack() },
            ),
        )
    }

    fun handlePlayerKey(event: KeyEvent): Boolean {
        if (modalHost.handleKey(event)) return true
        if (event.type != KeyEventType.KeyDown) return false
        val code = event.nativeKeyEvent.keyCode
        val repeat = event.nativeKeyEvent.repeatCount > 0

        when (code) {
            AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                if (!repeat) {
                    togglePlayPause()
                    showControls = true
                }
                return true
            }
            AndroidKeyEvent.KEYCODE_MEDIA_PLAY -> {
                player.play()
                return true
            }
            AndroidKeyEvent.KEYCODE_MEDIA_PAUSE -> {
                player.pause()
                return true
            }
            AndroidKeyEvent.KEYCODE_MEDIA_REWIND -> {
                seekBy(-SEEK_STEP_MS)
                return true
            }
            AndroidKeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                seekBy(SEEK_STEP_MS)
                return true
            }
            AndroidKeyEvent.KEYCODE_MEDIA_NEXT -> {
                selectEpisodeByDelta(1)
                return true
            }
            AndroidKeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                selectEpisodeByDelta(-1)
                return true
            }
        }

        if (!showControls) {
            when (code) {
                AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                AndroidKeyEvent.KEYCODE_ENTER,
                AndroidKeyEvent.KEYCODE_NUMPAD_ENTER -> {
                    if (!repeat) {
                        togglePlayPause()
                        showControls = true
                    }
                    return true
                }
                AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                    seekBy(-SEEK_STEP_MS)
                    return true
                }
                AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                    seekBy(SEEK_STEP_MS)
                    return true
                }
                AndroidKeyEvent.KEYCODE_DPAD_UP,
                AndroidKeyEvent.KEYCODE_DPAD_DOWN,
                AndroidKeyEvent.KEYCODE_MENU -> {
                    showControls = true
                    return true
                }
            }
        } else {
            interactionTick++
            when (code) {
                AndroidKeyEvent.KEYCODE_MENU -> {
                    showControls = false
                    return true
                }
            }
        }
        return false
    }

    BackHandler(onBack = onBack)

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { event -> handlePlayerKey(event) }
            .focusRequester(rootFocus)
            .focusable(),
    ) {
        AndroidView(
            factory = { ctx ->
                val playerView = PlayerView(ctx)
                playerView.player = player
                playerView.useController = false
                playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
                playerView.isFocusable = false
                playerView.isFocusableInTouchMode = false
                playerView.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                playerView.importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
                playerView
            },
            update = { it.player = player },
            modifier = Modifier.fillMaxSize(),
        )

        seekFeedback?.let { feedback ->
            Text(
                feedback,
                color = white,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .align(if (feedback.startsWith("−")) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 46.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            )
        }

        if (showControls) {
            Column(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.80f), Color.Transparent),
                        ),
                    )
                    .padding(horizontal = 22.dp, vertical = 10.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TvPlayerIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Назад",
                        size = 42.dp,
                        iconSize = 22.dp,
                        onClick = onBack,
                    )
                    Spacer(Modifier.width(12.dp))
                    SurfaceChip(episodeLabel)
                    Spacer(Modifier.width(16.dp))
                    Column(
                        Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            title,
                            color = white,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (subtitle.isNotBlank()) {
                            Text(
                                subtitle,
                                color = white.copy(alpha = 0.68f),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    TvPlayerTextButton(
                        text = qualityLabel.ifBlank { "HD" },
                        onClick = ::openQualityMenu,
                    )
                }
            }

            Row(
                Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                if (episodes.isNotEmpty()) {
                    TvPlayerIconButton(
                        icon = Icons.Default.SkipPrevious,
                        contentDescription = "Предыдущая серия",
                        enabled = currentEpisodeIndex > 0,
                        size = 50.dp,
                        iconSize = 26.dp,
                        onClick = { selectEpisodeByDelta(-1) },
                    )
                }
                TvPlayerIconButton(
                    icon = Icons.Default.Replay10,
                    contentDescription = "Назад на 10 секунд",
                    size = 60.dp,
                    iconSize = 36.dp,
                    onClick = { seekBy(-SEEK_STEP_MS) },
                )
                TvPlayerIconButton(
                    icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Пауза" else "Продолжить",
                    size = 86.dp,
                    iconSize = 62.dp,
                    focusRequester = playFocus,
                    onClick = ::togglePlayPause,
                )
                TvPlayerIconButton(
                    icon = Icons.Default.Forward10,
                    contentDescription = "Вперёд на 10 секунд",
                    size = 60.dp,
                    iconSize = 36.dp,
                    onClick = { seekBy(SEEK_STEP_MS) },
                )
                if (episodes.isNotEmpty()) {
                    TvPlayerIconButton(
                        icon = Icons.Default.SkipNext,
                        contentDescription = "Следующая серия",
                        enabled = currentEpisodeIndex in 0 until episodes.lastIndex,
                        size = 50.dp,
                        iconSize = 26.dp,
                        onClick = { selectEpisodeByDelta(1) },
                    )
                }
            }

            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f)),
                        ),
                    )
                    .padding(horizontal = 24.dp, vertical = 10.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        formatPlayerTime(currentPosition),
                        color = white,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.width(56.dp),
                    )
                    TvSeekBar(
                        positionMs = currentPosition,
                        durationMs = player.duration.coerceAtLeast(0L),
                        onSeek = { delta -> seekBy(delta) },
                        onCenter = ::togglePlayPause,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    )
                    Text(
                        formatPlayerTime(player.duration.coerceAtLeast(0L)),
                        color = white,
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(56.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TvPlayerMenuButton(
                        label = "Скорость",
                        value = "${selectedSpeed}×",
                        onClick = ::openSpeedMenu,
                    )
                    if (translators.isNotEmpty()) {
                        TvPlayerMenuButton(
                            label = "Озвучка",
                            value = currentTranslator?.name.orEmpty(),
                            valueColor = if (currentTranslator?.premium == true) PremiumGold else white,
                            onClick = ::openAudioMenu,
                        )
                    }
                    if (episodes.isNotEmpty()) {
                        TvPlayerMenuButton(
                            label = "Серия",
                            value = episodes.getOrNull(currentEpisodeIndex)?.title.orEmpty(),
                            onClick = ::openEpisodeMenu,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        "OK — пауза · ◀ ▶ — 10 сек",
                        color = white.copy(alpha = 0.42f),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.4.sp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TvPlayerIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    iconSize: Dp = 34.dp,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.12f else 1f, tween(110), label = "playerIconScale")
    val interaction = remember { MutableInteractionSource() }
    var m = modifier
        .size(size)
        .zIndex(if (focused) 1f else 0f)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(CircleShape)
        .background(
            when {
                focused && enabled -> Color.White
                enabled -> Color.Black.copy(alpha = 0.42f)
                else -> Color.Black.copy(alpha = 0.2f)
            },
        )
        .border(
            width = if (focused) 2.dp else 1.dp,
            color = if (focused && enabled) Color.White else Color.White.copy(alpha = if (enabled) 0.22f else 0.08f),
            shape = CircleShape,
        )
        .onFocusChanged { focused = it.isFocused }
    if (focusRequester != null && enabled) m = m.focusRequester(focusRequester)
    m = m.clickable(interactionSource = interaction, indication = null) {
        if (enabled) onClick()
    }
    Box(m, contentAlignment = Alignment.Center) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = when {
                focused && enabled -> Color.Black
                enabled -> Color.White
                else -> Color.White.copy(alpha = 0.3f)
            },
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun TvPlayerTextButton(
    text: String,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, tween(110), label = "playerTextScale")
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(8.dp))
            .background(if (focused) Color.White else Color.Transparent)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else Color.White.copy(alpha = 0.72f),
                shape = RoundedCornerShape(8.dp),
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (focused) Color.Black else Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun TvPlayerMenuButton(
    label: String,
    value: String,
    onClick: () -> Unit,
    valueColor: Color = Color.White,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, tween(110), label = "playerMenuScale")
    val interaction = remember { MutableInteractionSource() }
    Column(
        Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .widthIn(min = 112.dp, max = 210.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (focused) Color.White else Color.Black.copy(alpha = 0.38f))
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else Color.White.copy(alpha = 0.16f),
                shape = RoundedCornerShape(8.dp),
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            label,
            color = if (focused) Color.Black.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.55f),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.3.sp),
            maxLines = 1,
        )
        Text(
            value,
            color = if (focused) Color.Black else valueColor,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TvSeekBar(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    onCenter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val fraction = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
    } else {
        0f
    }
    Box(
        modifier
            .height(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (focused) Color.Black.copy(alpha = 0.45f) else Color.Transparent)
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) Color.White else Color.Transparent,
                shape = RoundedCornerShape(8.dp),
            )
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { event ->
                val code = event.nativeKeyEvent.keyCode
                val isSeekKey = code == AndroidKeyEvent.KEYCODE_DPAD_LEFT ||
                    code == AndroidKeyEvent.KEYCODE_DPAD_RIGHT ||
                    code == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
                    code == AndroidKeyEvent.KEYCODE_ENTER ||
                    code == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER
                if (isSeekKey) {
                    if (event.type == KeyEventType.KeyDown) {
                        when (code) {
                            AndroidKeyEvent.KEYCODE_DPAD_LEFT -> onSeek(-SEEK_STEP_MS)
                            AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> onSeek(SEEK_STEP_MS)
                            else -> if (event.nativeKeyEvent.repeatCount == 0) onCenter()
                        }
                    }
                    true
                } else {
                    false
                }
            }
            .focusable()
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().height(20.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            val trackHeight = if (focused) 7.dp else 5.dp
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(alpha = 0.28f)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .height(trackHeight)
                        .background(Color.White),
                )
            }
            val thumbSize = if (focused) 16.dp else 12.dp
            val travel = maxWidth - thumbSize
            Box(
                Modifier
                    .offset(x = travel * fraction)
                    .size(thumbSize)
                    .clip(CircleShape)
                    .background(Color.White),
            )
        }
    }
}

@Composable
private fun SurfaceChip(text: String) {
    Box(
        Modifier
            .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.4.sp),
            maxLines = 1,
        )
    }
}
