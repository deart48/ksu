package com.example.myvoronesh.core.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.example.myvoronesh.core.ui.theme.MyVoroneshTheme

enum class AppNavTab {
    PROFILE,
    ALBUM,
    MAP,
    QUESTS,
    GOALS
}

data class NavTabItem(
    val tab: AppNavTab,
    val label: String,
    val icon: ImageVector
)

@Composable
fun defaultNavTabItems(
    profileLabel: String,
    albumLabel: String,
    mapLabel: String,
    questsLabel: String,
    goalsLabel: String
): List<NavTabItem> = listOf(
    NavTabItem(AppNavTab.PROFILE, profileLabel, Icons.Rounded.Person),
    NavTabItem(AppNavTab.ALBUM, albumLabel, Icons.Rounded.Collections),
    NavTabItem(AppNavTab.MAP, mapLabel, Icons.Rounded.Map),
    NavTabItem(AppNavTab.QUESTS, questsLabel, Icons.Rounded.Explore),
    NavTabItem(AppNavTab.GOALS, goalsLabel, Icons.Rounded.Flag)
)

/**
 * Renders text where substrings wrapped in [[highlight]] are styled with the
 * DESIGN.md yellow pill highlight background (#FFEA5C) and dark ink (#1C1B1F).
 */
@Composable
fun HighlightPillText(
    markupText: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = MyVoroneshTheme.colors.text
) {
    val tokens = MyVoroneshTheme.colors
    val annotated = remember(markupText, tokens.yellow, tokens.onYellow, color) {
        buildAnnotatedString {
            var index = 0
            while (index < markupText.length) {
                val start = markupText.indexOf("[[", index)
                if (start == -1) {
                    append(markupText.substring(index))
                    break
                }
                if (start > index) {
                    append(markupText.substring(index, start))
                }
                val end = markupText.indexOf("]]", start + 2)
                if (end == -1) {
                    append(markupText.substring(start))
                    break
                }
                val highlighted = markupText.substring(start + 2, end)
                pushStyle(
                    SpanStyle(
                        background = tokens.yellow,
                        color = tokens.onYellow
                    )
                )
                append(" $highlighted ")
                pop()
                index = end + 2
            }
        }
    }

    Text(
        text = annotated,
        style = style.copy(color = color),
        modifier = modifier
    )
}

@Composable
fun AmbientGlowBackground(
    modifier: Modifier = Modifier,
    showStars: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = MyVoroneshTheme.colors
    val transition = rememberInfiniteTransition(label = "spark_twinkle")
    val twinkle by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "twinkle_alpha"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(tokens.bg)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val glowCenter = Offset(x = size.width * 0.5f, y = size.height * 0.16f)
            val glowRadius = size.width * 0.85f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tokens.glow, Color.Transparent),
                    center = glowCenter,
                    radius = glowRadius
                ),
                center = glowCenter,
                radius = glowRadius
            )

            if (showStars) {
                val starColor = if (tokens.isDark) tokens.yellow else Color(0xFFC8881E)
                val stars = listOf(
                    Triple(0.14f, 0.14f, 12f),
                    Triple(0.84f, 0.11f, 16f),
                    Triple(0.76f, 0.25f, 10f),
                    Triple(0.22f, 0.31f, 8f)
                )
                stars.forEachIndexed { idx, (fx, fy, radius) ->
                    val alpha = if (idx % 2 == 0) twinkle else 1.25f - twinkle
                    drawFourPointStar(
                        center = Offset(size.width * fx, size.height * fy),
                        outerRadius = radius,
                        color = starColor.copy(alpha = (alpha * 0.55f).coerceIn(0.15f, 0.7f))
                    )
                }

                val dots = listOf(
                    Offset(size.width * 0.30f, size.height * 0.10f),
                    Offset(size.width * 0.68f, size.height * 0.16f),
                    Offset(size.width * 0.88f, size.height * 0.33f)
                )
                dots.forEach { pt ->
                    drawCircle(
                        color = starColor.copy(alpha = 0.32f),
                        radius = 3f,
                        center = pt
                    )
                }
            }
        }
        content()
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFourPointStar(
    center: Offset,
    outerRadius: Float,
    color: Color
) {
    val inner = outerRadius * 0.28f
    val path = Path().apply {
        moveTo(center.x, center.y - outerRadius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + outerRadius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + outerRadius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - outerRadius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path = path, color = color)
}

@Composable
fun PrimaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    height: Dp = 54.dp
) {
    val tokens = MyVoroneshTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = tokens.yellow,
            contentColor = tokens.onYellow,
            disabledContainerColor = tokens.yellow.copy(alpha = 0.45f),
            disabledContentColor = tokens.onYellow.copy(alpha = 0.6f)
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
        contentPadding = PaddingValues(horizontal = 24.dp),
        modifier = modifier.height(height)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = tokens.onYellow,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp)
            )
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun DarkPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 54.dp
) {
    val tokens = MyVoroneshTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = tokens.card2,
            contentColor = tokens.text,
            disabledContainerColor = tokens.card2.copy(alpha = 0.5f),
            disabledContentColor = tokens.faint
        ),
        border = BorderStroke(1.dp, tokens.lineStrong),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
        contentPadding = PaddingValues(horizontal = 24.dp),
        modifier = modifier.height(height)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun GhostPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 48.dp
) {
    val tokens = MyVoroneshTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = tokens.card,
            contentColor = tokens.text
        ),
        border = BorderStroke(1.dp, tokens.lineStrong),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
        contentPadding = PaddingValues(horizontal = 20.dp),
        modifier = modifier.height(height)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun DesignInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    isError: Boolean = false,
    errorText: String? = null,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: @Composable (() -> Unit)? = null
) {
    val tokens = MyVoroneshTheme.colors
    var isFocused by remember { mutableStateOf(false) }

    val borderColor = when {
        isError -> tokens.danger
        isFocused -> tokens.yellow
        else -> tokens.line
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.muted,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(tokens.input)
                .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = tokens.faint
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    enabled = enabled,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = tokens.text),
                    cursorBrush = SolidColor(tokens.yellow),
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    visualTransformation = visualTransformation,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isFocused = it.isFocused }
                )
            }
            if (trailingIcon != null) {
                Spacer(modifier = Modifier.width(8.dp))
                trailingIcon()
            }
        }

        if (isError && !errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.labelMedium,
                color = tokens.danger,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp)
            )
        }
    }
}

@Composable
fun PasswordInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    showPassword: Boolean,
    onToggleShowPassword: () -> Unit,
    showPasswordDesc: String,
    hidePasswordDesc: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    isError: Boolean = false,
    errorText: String? = null,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    val tokens = MyVoroneshTheme.colors
    DesignInputField(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        label = label,
        isError = isError,
        errorText = errorText,
        modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        keyboardActions = keyboardActions,
        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(
                onClick = onToggleShowPassword,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (showPassword) hidePasswordDesc else showPasswordDesc,
                    tint = tokens.muted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    )
}

@Composable
fun FloatingBottomNav(
    items: List<NavTabItem>,
    selectedTab: AppNavTab,
    onSelectTab: (AppNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = MyVoroneshTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = tokens.nav,
            border = BorderStroke(1.dp, tokens.lineStrong),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                items.forEach { item ->
                    val isSelected = item.tab == selectedTab
                    if (item.tab == AppNavTab.MAP) {
                        Spacer(modifier = Modifier.width(68.dp))
                    } else {
                        val contentColor = if (isSelected) tokens.text else tokens.muted
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onSelectTab(item.tab) }
                                )
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = if (isSelected) tokens.yellow else contentColor,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = item.label,
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        val mapItem = items.firstOrNull { it.tab == AppNavTab.MAP }
        if (mapItem != null) {
            val mapActive = selectedTab == AppNavTab.MAP
            Surface(
                onClick = { onSelectTab(AppNavTab.MAP) },
                shape = CircleShape,
                color = if (mapActive) tokens.yellow else tokens.card2,
                contentColor = if (mapActive) tokens.onYellow else tokens.text,
                border = BorderStroke(
                    width = 3.dp,
                    color = tokens.bg
                ),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .offset(y = (-16).dp)
                    .size(62.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = mapItem.icon,
                        contentDescription = mapItem.label,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

/**
 * Applies the DESIGN.md monochrome + contrast toning filter (.tone) to editorial
 * hero and quest cover imagery so all photography shares one cohesive editorial look.
 */
fun editorialToneColorFilter(isDark: Boolean): ColorFilter {
    val saturation = 0.35f
    val contrast = if (isDark) 1.05f else 1.02f
    val brightness = if (isDark) -12f else 6f

    val lumR = 0.213f
    val lumG = 0.715f
    val lumB = 0.072f
    val invSat = 1f - saturation

    val r = lumR * invSat
    val g = lumG * invSat
    val b = lumB * invSat

    val translate = (0.5f * (1f - contrast)) * 255f + brightness

    val matrix = ColorMatrix(
        floatArrayOf(
            (r + saturation) * contrast, g * contrast, b * contrast, 0f, translate,
            r * contrast, (g + saturation) * contrast, b * contrast, 0f, translate,
            r * contrast, g * contrast, (b + saturation) * contrast, 0f, translate,
            0f, 0f, 0f, 1f, 0f
        )
    )
    return ColorFilter.colorMatrix(matrix)
}

@Composable
fun TonedImage(
    painter: Painter,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    applyTone: Boolean = true
) {
    val isDark = MyVoroneshTheme.colors.isDark
    Image(
        painter = painter,
        contentDescription = contentDescription,
        contentScale = contentScale,
        colorFilter = if (applyTone) editorialToneColorFilter(isDark) else null,
        modifier = modifier
    )
}

@Composable
fun TonedRemoteImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    applyTone: Boolean = true
) {
    val isDark = MyVoroneshTheme.colors.isDark
    AsyncImage(
        model = model,
        contentDescription = contentDescription,
        contentScale = contentScale,
        colorFilter = if (applyTone) editorialToneColorFilter(isDark) else null,
        modifier = modifier
    )
}

@Composable
fun BackIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val tokens = MyVoroneshTheme.colors
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = tokens.card,
        border = BorderStroke(1.dp, tokens.lineStrong),
        modifier = modifier.size(44.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = contentDescription,
                tint = tokens.text,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun QuestMarkDot(
    accentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    val tokens = MyVoroneshTheme.colors
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = accentColor.copy(alpha = 0.22f),
                radius = this.size.minDimension * 0.5f
            )
            drawCircle(
                color = accentColor,
                radius = this.size.minDimension * 0.34f
            )
            drawFourPointStar(
                center = center,
                outerRadius = this.size.minDimension * 0.20f,
                color = if (tokens.isDark) Color(0xFF0E0F12) else Color.White
            )
        }
    }
}
