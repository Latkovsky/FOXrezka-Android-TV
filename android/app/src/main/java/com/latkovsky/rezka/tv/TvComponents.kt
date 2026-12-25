package com.latkovsky.rezka.tv

import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.latkovsky.rezka.tv.core.Card

@Composable
internal fun FoxPosterImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    widthPx: Int = 360,
    heightPx: Int = 540,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val context = LocalContext.current
    val request = remember(url, widthPx, heightPx) {
        coil.request.ImageRequest.Builder(context)
            .data(url)
            .crossfade(false)
            .memoryCacheKey(url)
            .diskCacheKey(url)
            .size(widthPx, heightPx)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier.background(SurfaceHigher),
    )
}

@Composable
internal fun TvPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
    focusRequester: FocusRequester? = null,
    fillWidth: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, tween(110), label = "primaryScale")
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(12.dp)
    val innerShape = RoundedCornerShape(9.dp)

    var clickableModifier = Modifier.onFocusChanged { focused = it.isFocused }
    if (focusRequester != null) clickableModifier = clickableModifier.focusRequester(focusRequester)
    clickableModifier = clickableModifier.clickable(
        interactionSource = interaction,
        indication = null,
    ) {
        if (enabled) onClick()
    }

    Box(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .border(3.dp, if (focused) Accent.copy(alpha = if (enabled) 1f else 0.35f) else Color.Transparent, shape)
            .padding(3.dp),
    ) {
        Box(
            clickableModifier
                .heightIn(min = 46.dp)
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                .clip(innerShape)
                .background(if (enabled) Accent else SurfaceHigher)
                .padding(horizontal = 22.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(19.dp),
                    strokeWidth = 2.dp,
                    color = if (enabled) Color.Black else TextFaint,
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    icon?.let {
                        Icon(
                            it,
                            contentDescription = null,
                            tint = if (enabled) Color.Black else TextFaint,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text,
                        color = if (enabled) Color.Black else TextFaint,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun TvOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    tint: Color = TextPrimary,
    focusRequester: FocusRequester? = null,
    fillWidth: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, tween(110), label = "outlineScale")
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(12.dp)
    val innerShape = RoundedCornerShape(9.dp)

    var clickableModifier = Modifier.onFocusChanged { focused = it.isFocused }
    if (focusRequester != null) clickableModifier = clickableModifier.focusRequester(focusRequester)
    clickableModifier = clickableModifier.clickable(
        interactionSource = interaction,
        indication = null,
    ) {
        if (enabled) onClick()
    }

    Box(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .border(3.dp, if (focused) Accent.copy(alpha = if (enabled) 1f else 0.35f) else Color.Transparent, shape)
            .padding(3.dp),
    ) {
        Box(
            clickableModifier
                .heightIn(min = 46.dp)
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                .clip(innerShape)
                .background(if (focused && enabled) Accent else Color.Transparent)
                .border(1.dp, if (enabled) Outline else Color(0xFF171719), innerShape)
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                icon?.let {
                    Icon(
                        it,
                        contentDescription = null,
                        tint = when {
                            !enabled -> TextFaint
                            focused -> Color.Black
                            else -> tint
                        },
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text,
                    color = when {
                        !enabled -> TextFaint
                        focused -> Color.Black
                        else -> tint
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun TvChoiceButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    premium: Boolean = false,
    focusRequester: FocusRequester? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, tween(110), label = "choiceScale")
    val interaction = remember { MutableInteractionSource() }
    val background = when {
        selected && premium -> PremiumGold
        selected -> Accent
        focused -> SurfaceHigher
        else -> Color.Transparent
    }
    val foreground = when {
        selected -> Color.Black
        premium -> PremiumGold
        else -> TextPrimary
    }
    val borderColor = when {
        focused -> Accent
        selected && premium -> PremiumGold
        selected -> Accent
        premium -> PremiumGold.copy(alpha = 0.55f)
        else -> Outline
    }
    var m = modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .heightIn(min = 44.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(background)
        .border(if (focused) 3.dp else 1.dp, borderColor, RoundedCornerShape(8.dp))
        .onFocusChanged { focused = it.isFocused }
    if (focusRequester != null) m = m.focusRequester(focusRequester)
    m = m.clickable(interactionSource = interaction, indication = null, onClick = onClick)
        .padding(horizontal = 16.dp)

    Box(m, contentAlignment = Alignment.Center) {
        Text(
            text,
            color = foreground,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun TvNavItem(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.03f else 1f, tween(110), label = "navScale")
    val interaction = remember { MutableInteractionSource() }
    var m = modifier
        .height(46.dp)
        .fillMaxWidth()
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(RoundedCornerShape(9.dp))
        .background(
            when {
                focused -> Accent
                selected -> SurfaceHigher
                else -> Color.Transparent
            }
        )
        .border(
            width = if (focused) 2.dp else 1.dp,
            color = when {
                focused -> Accent
                selected -> Outline
                else -> Color.Transparent
            },
            shape = RoundedCornerShape(9.dp),
        )
        .onFocusChanged { focused = it.isFocused }
    if (focusRequester != null) m = m.focusRequester(focusRequester)
    m = m.clickable(interactionSource = interaction, indication = null, onClick = onClick)
        .padding(horizontal = 12.dp)

    Row(m, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            icon,
            contentDescription = null,
            tint = when {
                focused -> Color.Black
                selected -> Accent
                else -> TextDim
            },
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            title,
            color = when {
                focused -> Color.Black
                selected -> TextPrimary
                else -> TextDim
            },
            fontSize = 15.sp,
            fontWeight = if (focused || selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun TvFocusableRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    var m = modifier
        .clip(RoundedCornerShape(10.dp))
        .background(if (focused) SurfaceHigher else Color.Transparent)
        .border(
            width = if (focused) 2.dp else 1.dp,
            color = if (focused) Accent else Color.Transparent,
            shape = RoundedCornerShape(10.dp),
        )
        .onFocusChanged { focused = it.isFocused }
    if (focusRequester != null) m = m.focusRequester(focusRequester)
    m = m.clickable(interactionSource = interaction, indication = null, onClick = onClick)
        .padding(contentPadding)

    Row(m, verticalAlignment = Alignment.CenterVertically, content = content)
}

@Composable
internal fun TvPosterCard(
    card: Card,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, tween(120), label = "posterScale")
    val interaction = remember { MutableInteractionSource() }

    var cardModifier = modifier
        .zIndex(if (focused) 1f else 0f)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(RoundedCornerShape(10.dp))
        .background(if (focused) SurfaceHigher else Color.Transparent)
        .border(
            width = if (focused) 3.dp else 2.dp,
            color = if (focused) Accent else Color.Transparent,
            shape = RoundedCornerShape(10.dp),
        )
        .onFocusChanged { focused = it.isFocused }
    if (focusRequester != null) cardModifier = cardModifier.focusRequester(focusRequester)
    cardModifier = cardModifier
        .clickable(interactionSource = interaction, indication = null, onClick = onClick)
        .padding(7.dp)

    Column(cardModifier) {
        FoxPosterImage(
            url = card.poster,
            contentDescription = card.title,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(6.dp)),
        )
        Spacer(Modifier.height(7.dp))
        Text(
            card.title,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 18.sp),
            fontWeight = FontWeight.Medium,
            color = if (focused) Color.White else TextPrimary,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            card.info.ifBlank { " " },
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.1.sp, fontSize = 11.sp),
            color = TextDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun TvPosterGrid(
    cards: List<Card>,
    gridState: LazyGridState,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(start = 28.dp, end = 28.dp, top = 8.dp, bottom = 24.dp),
    firstCardFocusRequester: FocusRequester? = null,
    header: LazyGridScope.() -> Unit = {},
) {
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = 122.dp),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier,
    ) {
        header()
        itemsIndexed(cards, key = { _, card -> card.path }) { index, card ->
            TvPosterCard(
                card = card,
                onClick = { onOpen(card.path) },
                focusRequester = if (index == 0) firstCardFocusRequester else null,
            )
        }
    }
}

@Composable
internal fun ContinueWatchingSection(
    recent: List<WatchedItem>,
    prefs: SharedPreferences,
    onContinue: (WatchedItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = recent.filter { it.positionMs > 0 }.take(10)
    if (items.isEmpty()) return
    Column(modifier) {
        TvSectionLabel("Продолжить просмотр")
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items, key = { "continue:${it.path}" }) { watched ->
                ContinueCard(watched, prefs, onContinue)
            }
        }
    }
}

@Composable
private fun ContinueCard(
    watched: WatchedItem,
    prefs: SharedPreferences,
    onContinue: (WatchedItem) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, tween(110), label = "continueScale")
    val interaction = remember { MutableInteractionSource() }
    val duration = prefs.getLong(
        "duration:${watched.path}|${watched.translatorId}|${watched.seasonId}|${watched.episodeId}",
        0L,
    )
    val fraction = if (duration > 0) (watched.positionMs.toFloat() / duration).coerceIn(0f, 1f) else 0f

    Row(
        Modifier
            .zIndex(if (focused) 1f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .width(282.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) SurfaceHigher else SurfaceDark)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) Accent else Outline,
                shape = RoundedCornerShape(10.dp),
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = interaction, indication = null) { onContinue(watched) }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FoxPosterImage(
            url = watched.poster,
            contentDescription = watched.title,
            modifier = Modifier
                .size(52.dp, 74.dp)
                .clip(RoundedCornerShape(4.dp)),
            widthPx = 180,
            heightPx = 270,
        )
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(
                watched.title,
                color = TextPrimary,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 18.sp),
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                watched.subtitle.ifBlank { "Продолжить" },
                color = TextDim,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp, fontSize = 11.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (duration > 0) {
                Spacer(Modifier.height(9.dp))
                Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Outline)) {
                    Box(Modifier.fillMaxWidth(fraction).height(3.dp).background(Accent))
                }
            }
        }
    }
}

@Composable
internal fun TvSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text.uppercase(),
        color = TextDim,
        style = MaterialTheme.typography.labelSmall,
        modifier = modifier,
    )
}

@Composable
internal fun TvDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Outline))
}

@Composable
internal fun TvEmptyState(
    text: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    actionFocusRequester: FocusRequester? = null,
) {
    Column(
        modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text, color = TextDim, style = MaterialTheme.typography.bodyMedium)
        if (actionText != null && onAction != null) {
            Spacer(Modifier.height(14.dp))
            TvOutlineButton(
                text = actionText,
                onClick = onAction,
                focusRequester = actionFocusRequester,
            )
        }
    }
}

@Composable
internal fun TvLoading(modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            color = Accent,
            strokeWidth = 3.dp,
            modifier = Modifier.size(32.dp),
        )
    }
}

@Composable
internal fun TvToggle(checked: Boolean) {
    Box(
        Modifier
            .size(width = 48.dp, height = 26.dp)
            .background(
                if (checked) Accent else SurfaceHigher,
                RoundedCornerShape(13.dp),
            )
            .border(1.dp, if (checked) Accent else Outline, RoundedCornerShape(13.dp))
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .size(20.dp)
                .background(if (checked) Color.Black else TextDim, CircleShape),
        )
    }
}

@Composable
internal fun TvTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    focusRequester: FocusRequester? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    leadingIcon: ImageVector? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val focusManager = LocalFocusManager.current
    Column(modifier) {
        if (label != null) {
            Text(
                label,
                color = if (focused) TextPrimary else TextDim,
                style = MaterialTheme.typography.labelMedium,
            )
            Spacer(Modifier.height(6.dp))
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (focused) SurfaceHigher else SurfaceDark)
                .border(
                    width = if (focused) 2.dp else 1.dp,
                    color = if (focused) Accent else Outline,
                    shape = RoundedCornerShape(9.dp),
                )
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown) {
                        when (event.key) {
                            Key.DirectionUp -> focusManager.moveFocus(FocusDirection.Up)
                            Key.DirectionDown -> focusManager.moveFocus(FocusDirection.Down)
                            else -> false
                        }
                    } else {
                        false
                    }
                }
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                leadingIcon?.let {
                    Icon(
                        it,
                        contentDescription = null,
                        tint = if (focused) TextPrimary else TextDim,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(
                            placeholder,
                            color = TextFaint,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    var fieldModifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused }
                    if (focusRequester != null) fieldModifier = fieldModifier.focusRequester(focusRequester)
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
                        cursorBrush = SolidColor(Accent),
                        keyboardOptions = keyboardOptions,
                        keyboardActions = keyboardActions,
                        visualTransformation = visualTransformation,
                        interactionSource = interaction,
                        modifier = fieldModifier,
                    )
                }
            }
        }
    }
}

internal data class TvModalRequest(
    val title: String,
    val message: String? = null,
    val options: List<String>,
    val initialIndex: Int = 0,
    val checkedIndex: Int = -1,
    val horizontal: Boolean = false,
    val onChoose: (Int) -> Unit,
    val onDismiss: () -> Unit = {},
)

@Stable
internal class TvModalHostState {
    var request by mutableStateOf<TvModalRequest?>(null)
        private set
    var focusedIndex by mutableIntStateOf(0)
        private set
    val isOpen: Boolean get() = request != null

    fun show(request: TvModalRequest) {
        this.request = request
        focusedIndex = request.initialIndex.coerceIn(0, (request.options.size - 1).coerceAtLeast(0))
    }

    fun choose(index: Int) {
        val current = request ?: return
        request = null
        if (index in current.options.indices) current.onChoose(index)
    }

    fun dismiss() {
        val current = request ?: return
        request = null
        current.onDismiss()
    }

    fun moveFocus(delta: Int) {
        val size = request?.options?.size ?: 0
        if (size > 0) focusedIndex = wrapIndex(focusedIndex, delta, size)
    }

    /** Handles every key while a modal is visible so focus stays on the element that opened it. */
    fun handleKey(event: KeyEvent): Boolean {
        val current = request ?: return false
        if (event.type != KeyEventType.KeyDown) return true
        when (event.key) {
            Key.DirectionUp -> {
                if (!current.horizontal) moveFocus(-1)
                return true
            }
            Key.DirectionDown -> {
                if (!current.horizontal) moveFocus(1)
                return true
            }
            Key.DirectionLeft -> {
                if (current.horizontal) moveFocus(-1)
                return true
            }
            Key.DirectionRight -> {
                if (current.horizontal) moveFocus(1)
                return true
            }
            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                if (event.nativeKeyEvent.repeatCount == 0) choose(focusedIndex)
                return true
            }
            Key.Back -> {
                if (event.nativeKeyEvent.repeatCount == 0) dismiss()
                return true
            }
            else -> return true
        }
    }
}

internal val LocalTvModalHost = staticCompositionLocalOf<TvModalHostState> {
    error("TvModalHostState is not provided")
}

@Composable
internal fun TvModalHost(state: TvModalHostState) {
    val request = state.request ?: return
    BackHandler { state.dismiss() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.74f))
            .pointerInput(Unit) {
                detectTapGestures { }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(min = 360.dp, max = 560.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceDark)
                .border(1.dp, Outline, RoundedCornerShape(14.dp))
                .padding(24.dp),
        ) {
            Text(
                request.title,
                color = TextPrimary,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!request.message.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    request.message,
                    color = TextDim,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(18.dp))
            if (request.horizontal) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    request.options.forEachIndexed { index, label ->
                        TvModalActionButton(
                            label = label,
                            focused = index == state.focusedIndex,
                            primary = index == request.initialIndex,
                            onClick = { state.choose(index) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "◀ ▶ — выбор   OK — подтвердить",
                    color = TextFaint,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.align(Alignment.End),
                )
            } else {
                val listState = rememberLazyListState()
                LaunchedEffect(state.focusedIndex, request) {
                    if (request.options.isNotEmpty()) {
                        runCatching {
                            listState.animateScrollToItem(state.focusedIndex.coerceIn(0, request.options.lastIndex))
                        }
                    }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(request.options) { index, label ->
                        val focused = index == state.focusedIndex
                        val checked = index == request.checkedIndex
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (focused) Accent else Color.Transparent)
                                .border(1.dp, if (focused) Accent else Outline, RoundedCornerShape(8.dp))
                                .pointerInput(label, index) {
                                    detectTapGestures { state.choose(index) }
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                label,
                                color = if (focused) Color.Black else TextPrimary,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (checked) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = "Выбрано",
                                    tint = if (focused) Color.Black else Accent,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "▲ ▼ — выбор   OK — подтвердить   Назад — закрыть",
                    color = TextFaint,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.align(Alignment.End),
                )
            }
        }
    }
}

@Composable
private fun TvModalActionButton(
    label: String,
    focused: Boolean,
    primary: Boolean,
    onClick: () -> Unit,
) {
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, tween(100), label = "modalButtonScale")
    val shape = RoundedCornerShape(12.dp)
    val innerShape = RoundedCornerShape(9.dp)
    Box(
        Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .border(3.dp, if (focused) Accent else Color.Transparent, shape)
            .padding(3.dp)
            .heightIn(min = 44.dp)
            .clip(innerShape)
            .background(if (focused || primary) Accent else Color.Transparent)
            .border(if (focused || primary) 0.dp else 1.dp, Outline, innerShape)
            .pointerInput(label) { detectTapGestures { onClick() } }
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (focused || primary) Color.Black else TextPrimary,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
