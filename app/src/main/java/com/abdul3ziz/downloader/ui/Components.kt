package com.abdul3ziz.downloader.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** White rounded card with a soft shadow. */
@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Surface(modifier = modifier, shape = shape, color = color, shadowElevation = 5.dp) {
        Column(
            Modifier.clip(shape).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
            content = content
        )
    }
}

@Composable
fun SectionCard(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    SoftCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            content()
        }
    }
}

@Composable
fun PillOption(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showCheck: Boolean = true,
    outlined: Boolean = true
) {
    val shape = RoundedCornerShape(50)
    val cs = MaterialTheme.colorScheme
    val bg: Brush = when {
        selected -> TealGradient
        outlined -> SolidColor(cs.surfaceContainerLowest)
        else -> SolidColor(Color.Transparent)
    }
    Box(
        modifier
            .height(44.dp)
            .clip(shape)
            .background(bg, shape)
            .then(if (!selected && outlined) Modifier.border(1.dp, cs.outlineVariant, shape) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (selected && showCheck) {
                Icon(Icons.Filled.CheckCircle, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text, maxLines = 1, textAlign = TextAlign.Center,
                color = if (selected) Color.White else cs.onSurface,
                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium
            )
        }
    }
}

/** Equal-width pill group inside a tinted rounded container. */
@Composable
fun <T> SegmentRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceContainer).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (value, label) ->
            PillOption(
                label, value == selected, { onSelect(value) }, Modifier.weight(1f),
                showCheck = options.size <= 3, outlined = false
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChipFlow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (value, label) -> PillOption(label, value == selected, { onSelect(value) }) }
    }
}

@Composable
fun GradientButton(
    text: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 58.dp
) {
    val shape = RoundedCornerShape(50)
    val disabled = MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier
            .height(height)
            .shadow(if (enabled) 8.dp else 0.dp, shape, spotColor = Color(0xFF0E5E70))
            .clip(shape)
            .background(if (enabled) TealGradient else SolidColor(disabled), shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            if (icon != null) {
                Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
            }
            Text(text, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun OutlineButton(text: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier.height(48.dp).clip(shape).border(BorderStroke(1.2.dp, primary), shape)
            .clickable(onClick = onClick).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(icon, null, tint = primary, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
            }
            Text(text, color = primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Tinted rounded status/notice box (success, warning, danger, info). */
@Composable
fun NoticeBox(
    icon: ImageVector,
    tint: Color,
    title: String?,
    body: String?,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier.fillMaxWidth().clip(shape).background(tint.copy(alpha = 0.09f), shape)
            .border(1.dp, tint.copy(alpha = 0.25f), shape).padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (title != null) Text(title, color = tint, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (body != null) Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (action != null) { Spacer(Modifier.height(4.dp)); action() }
        }
    }
}

/** App mark drawn in code: video window with a play triangle and a download badge. */
@Composable
fun AppLogo(modifier: Modifier = Modifier) {
    val dark = Color(0xFF0E5C6E)
    val light = Color(0xFF3CC4CC)
    Canvas(modifier) {
        val s = size.minDimension
        drawRoundRect(
            brush = Brush.linearGradient(listOf(light, dark)),
            size = Size(s * 0.92f, s * 0.92f), cornerRadius = CornerRadius(s * 0.24f)
        )
        drawRoundRect(
            Color.White, topLeft = Offset(s * 0.14f, s * 0.2f),
            size = Size(s * 0.64f, s * 0.46f), cornerRadius = CornerRadius(s * 0.07f)
        )
        val play = Path().apply {
            moveTo(s * 0.40f, s * 0.30f); lineTo(s * 0.40f, s * 0.56f); lineTo(s * 0.60f, s * 0.43f); close()
        }
        drawPath(play, dark)
        drawCircle(Color.White, radius = s * 0.21f, center = Offset(s * 0.78f, s * 0.78f))
        drawCircle(dark, radius = s * 0.17f, center = Offset(s * 0.78f, s * 0.78f))
        val st = s * 0.035f
        drawLine(Color.White, Offset(s * 0.78f, s * 0.70f), Offset(s * 0.78f, s * 0.84f), st, StrokeCap.Round)
        drawLine(Color.White, Offset(s * 0.72f, s * 0.79f), Offset(s * 0.78f, s * 0.85f), st, StrokeCap.Round)
        drawLine(Color.White, Offset(s * 0.84f, s * 0.79f), Offset(s * 0.78f, s * 0.85f), st, StrokeCap.Round)
    }
}
