package com.dayblock.app.ui.theme

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object NbColors {
    val Canvas = Color(0xFFF2EAE0)
    val Surface = Color(0xFFFFFDF5)
    val SurfaceAlt = Color(0xFFFAF4EB)
    val RailMintTop = Color(0xFFB5F0A5)
    val RailMintBot = Color(0xFFEEFA9E)

    val Green = Color(0xFFA8F078)
    val Yellow = Color(0xFFFFD95A)
    val Pink = Color(0xFFFFA6A6)
    val Lavender = Color(0xFFC7B5F5)
    val Blue = Color(0xFF91C9F7)
    val Mint = Color(0xFF83E5C1)
    val Peach = Color(0xFFFFC394)

    val Ink = Color(0xFF171717)
    val InkMuted = Color(0xFF52504A)
    val InkSubtle = Color(0xFF78746B)

    fun pastel(key: String?): Color = when (key) {
        "yellow" -> Yellow
        "green" -> Green
        "pink" -> Pink
        "lavender" -> Lavender
        "blue" -> Blue
        "mint" -> Mint
        "peach" -> Peach
        else -> Surface
    }
}

@Composable
fun DayblockTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            background = NbColors.Canvas,
            surface = NbColors.Surface,
            primary = NbColors.Green,
            secondary = NbColors.Yellow,
            onBackground = NbColors.Ink,
            onSurface = NbColors.Ink
        ),
        content = content
    )
}

/**
 * Fast, zero-blur offset shadow Neo-Brutalist card rendered via drawBehind + drawWithCache.
 */
@Composable
fun NbCard(
    modifier: Modifier = Modifier,
    containerColor: Color = NbColors.Surface,
    shadowOffset: Dp = 4.dp,
    cornerRadius: Dp = 12.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    stripes: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val shiftDp = if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        val pressed by interactionSource.collectIsPressedAsState()
        val animated by animateDpAsState(
            targetValue = if (pressed) 2.dp else 0.dp,
            animationSpec = tween(65),
            label = "nbCardPress"
        )
        animated to interactionSource
    } else {
        0.dp to null
    }
    val shift = shiftDp.first
    val interactionSource = shiftDp.second

    val stripeModifier = if (stripes) {
        Modifier.drawWithCache {
            val step = 14.dp.toPx()
            val strokePx = 5.dp.toPx()
            val path = Path().apply {
                var x = -size.height
                while (x < size.width + size.height) {
                    moveTo(x, size.height)
                    lineTo(x + size.height, 0f)
                    x += step
                }
            }
            onDrawBehind {
                drawPath(path, color = Color(0x0C171717), style = Stroke(width = strokePx))
            }
        }
    } else Modifier

    Column(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val off = shadowOffset.toPx()
                val rad = cornerRadius.toPx()
                drawRoundRect(
                    color = NbColors.Ink,
                    topLeft = Offset(off, off),
                    size = size,
                    cornerRadius = CornerRadius(rad, rad)
                )
            }
            .offset(x = shift, y = shift)
            .clip(shape)
            .background(containerColor)
            .then(stripeModifier)
            .border(2.dp, NbColors.Ink, shape)
            .then(
                if (onClick != null && interactionSource != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else Modifier
            )
            .padding(contentPadding),
        content = content
    )
}

/**
 * Tactile Neo-Brutalist physical button rendered via drawBehind (zero extra layout passes).
 */
@Composable
fun NbButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = NbColors.Surface,
    compact: Boolean = false,
    enabled: Boolean = true,
    fillWidth: Boolean = false,
    icon: NbIconType? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shift by animateDpAsState(
        targetValue = if (pressed && enabled) 2.dp else 0.dp,
        animationSpec = tween(60),
        label = "nbBtnPress"
    )
    val shadowOffset = if (compact) 2.dp else 3.dp
    val shape = RoundedCornerShape(8.dp)
    val widthMod = if (fillWidth) Modifier.fillMaxWidth() else Modifier

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(widthMod)
            .drawBehind {
                val off = shadowOffset.toPx()
                val rad = 8.dp.toPx()
                drawRoundRect(
                    color = NbColors.Ink,
                    topLeft = Offset(off, off),
                    size = size,
                    cornerRadius = CornerRadius(rad, rad)
                )
            }
            .offset(x = shift, y = shift)
            .clip(shape)
            .background(if (enabled) containerColor else NbColors.SurfaceAlt)
            .border(2.dp, NbColors.Ink, shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(
                horizontal = if (compact) 10.dp else 14.dp,
                vertical = if (compact) 7.dp else 9.dp
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                NbVectorIcon(type = icon, size = if (compact) 13.dp else 14.dp)
            }
            Text(
                text = text.uppercase(),
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.ExtraBold,
                fontSize = if (compact) 11.sp else 12.5.sp,
                letterSpacing = 0.5.sp,
                color = NbColors.Ink,
                maxLines = 1
            )
        }
    }
}

@Composable
fun NbIconBadge(
    containerColor: Color = NbColors.Surface,
    size: Dp = 38.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .drawBehind {
                val off = 2.dp.toPx()
                val rad = 8.dp.toPx()
                drawRoundRect(
                    color = NbColors.Ink,
                    topLeft = Offset(off, off),
                    size = this.size,
                    cornerRadius = CornerRadius(rad, rad)
                )
            }
            .clip(shape)
            .background(containerColor)
            .border(2.dp, NbColors.Ink, shape),
        content = content
    )
}

@Composable
fun NbTag(
    text: String,
    containerColor: Color = NbColors.SurfaceAlt,
    modifier: Modifier = Modifier,
    icon: NbIconType? = null,
    onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .border(1.5.dp, NbColors.Ink, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                NbVectorIcon(type = icon, size = 11.5.dp)
            }
            Text(
                text = text.uppercase(),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 10.5.sp,
                color = NbColors.Ink,
                maxLines = 1
            )
        }
    }
}

@Composable
fun NbHighlightMark(text: String) {
    Box(modifier = Modifier.padding(end = 2.dp)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 2.dp, y = 2.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(NbColors.Ink)
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(NbColors.Yellow)
                .border(2.dp, NbColors.Ink, RoundedCornerShape(6.dp))
                .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Text(
                text = text,
                fontWeight = FontWeight.Black,
                fontSize = 14.sp,
                color = NbColors.Ink
            )
        }
    }
}

@Composable
fun NbCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    size: Dp = 22.dp
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .drawBehind {
                val off = 2.dp.toPx()
                val rad = 6.dp.toPx()
                drawRoundRect(
                    color = NbColors.Ink,
                    topLeft = Offset(off, off),
                    size = this.size,
                    cornerRadius = CornerRadius(rad, rad)
                )
            }
            .clip(shape)
            .background(if (checked) NbColors.Green else NbColors.Surface)
            .border(2.dp, NbColors.Ink, shape)
            .clickable { onCheckedChange(!checked) }
    ) {
        if (checked) {
            Text(
                text = "✓",
                fontWeight = FontWeight.Black,
                fontSize = 14.sp,
                color = NbColors.Ink
            )
        }
    }
}

@Composable
fun NbTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1
) {
    val shape = RoundedCornerShape(8.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        minLines = minLines,
        textStyle = TextStyle(
            color = NbColors.Ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        ),
        cursorBrush = SolidColor(NbColors.Ink),
        decorationBox = { inner ->
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(NbColors.Surface)
                    .border(2.dp, NbColors.Ink, shape)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = NbColors.InkSubtle,
                        fontSize = 14.sp
                    )
                }
                inner()
            }
        }
    )
}

@Composable
fun NbProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(12.dp)
            .clip(CircleShape)
            .background(NbColors.SurfaceAlt)
            .border(2.dp, NbColors.Ink, CircleShape)
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(clamped)
                    .background(NbColors.Green)
                    .border(1.dp, NbColors.Ink)
            )
        }
    }
}

@Composable
fun NbSegmentedTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(NbColors.SurfaceAlt)
            .border(2.dp, NbColors.Ink, shape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selected) NbColors.Yellow else Color.Transparent)
                    .then(
                        if (selected) Modifier.border(2.dp, NbColors.Ink, RoundedCornerShape(6.dp))
                        else Modifier
                    )
                    .clickable { onSelect(idx) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = label.uppercase(),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.5.sp,
                    color = NbColors.Ink
                )
            }
        }
    }
}
