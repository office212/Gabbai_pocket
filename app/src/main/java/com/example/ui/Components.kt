package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AnnouncementCategory
import com.example.data.AnnouncementEntity
import com.example.data.AppLanguage
import com.example.data.CongregantEntity
import com.example.ui.theme.LocalSanctuaryColors
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatCurrencyCents(cents: Long): String {
    val fmt = NumberFormat.getCurrencyInstance(Locale.US)
    val value = cents / 100.0
    if (cents % 100L == 0L) {
        fmt.maximumFractionDigits = 0
    } else {
        fmt.maximumFractionDigits = 2
    }
    return fmt.format(value)
}

fun formatShortDate(millis: Long, language: AppLanguage): String {
    val locale = if (language == AppLanguage.HE) Locale.forLanguageTag("he-IL") else Locale.US
    return SimpleDateFormat("MMM d", locale).format(Date(millis))
}

fun AnnouncementEntity.displayTitle(language: AppLanguage): String =
    if (language == AppLanguage.HE && titleHe.isNotBlank()) titleHe else titleEn

fun AnnouncementEntity.displayBody(language: AppLanguage): String =
    if (language == AppLanguage.HE && bodyHe.isNotBlank()) bodyHe else bodyEn

fun CongregantEntity.displayName(language: AppLanguage): String =
    if (language == AppLanguage.HE && nameHe.isNotBlank()) nameHe else nameEn

fun parseCategory(raw: String): AnnouncementCategory =
    runCatching { AnnouncementCategory.valueOf(raw) }.getOrDefault(AnnouncementCategory.COMMUNITY)

@Composable
fun OrnamentalGoldDivider(
    color: Color = LocalSanctuaryColors.current.goldAccent,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
    ) {
        val cy = size.height / 2f
        val cx = size.width / 2f
        val gap = 14.dp.toPx()
        val diamond = 4.5.dp.toPx()

        drawLine(
            color = color.copy(alpha = 0.45f),
            start = Offset(0f, cy),
            end = Offset((cx - gap).coerceAtLeast(0f), cy),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = color.copy(alpha = 0.45f),
            start = Offset((cx + gap).coerceAtMost(size.width), cy),
            end = Offset(size.width, cy),
            strokeWidth = 1.dp.toPx()
        )
        val path = Path().apply {
            moveTo(cx, cy - diamond)
            lineTo(cx + diamond, cy)
            lineTo(cx, cy + diamond)
            lineTo(cx - diamond, cy)
            close()
        }
        drawPath(path = path, color = color)
    }
}

@Composable
fun LanguageTogglePill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalSanctuaryColors.current.cardBorder),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag("language_toggle_button")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun SanctuaryZmanTile(
    label: String,
    time: String,
    icon: ImageVector,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier
) {
    val extras = LocalSanctuaryColors.current
    val bg = if (highlighted) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surface
    }
    val fg = if (highlighted) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val accent = if (highlighted) {
        Color(0xFFE6C86A)
    } else {
        extras.goldAccent
    }
    val borderColor = if (highlighted) Color(0xFFD4AF37) else extras.cardBorder

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = if (highlighted) 3.dp else 0.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = fg.copy(alpha = if (highlighted) 0.9f else 0.78f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = time,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (highlighted) Color(0xFFFFE082) else fg,
                maxLines = 1
            )
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    isPaid: Boolean,
    modifier: Modifier = Modifier
) {
    val extras = LocalSanctuaryColors.current
    val bg = if (isPaid) extras.paidContainer else extras.openContainer
    val fg = if (isPaid) extras.paidText else extras.openText
    Surface(
        shape = RoundedCornerShape(50),
        color = bg,
        modifier = modifier
    ) {
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun CategoryBadge(
    text: String,
    modifier: Modifier = Modifier
) {
    val extras = LocalSanctuaryColors.current
    Surface(
        shape = RoundedCornerShape(50),
        color = extras.goldContainer,
        modifier = modifier
    ) {
        Text(
            text = text,
            color = extras.goldAccent,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun SanctuaryEmptyState(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_torah_emblem)
    } else null

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalSanctuaryColors.current.cardBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFAF6EE)),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = R.drawable.img_torah_emblem,
                    contentDescription = title,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(112.dp)
                        .clip(CircleShape)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun ScheduleLineRow(
    icon: ImageVector,
    label: String,
    time: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = LocalSanctuaryColors.current.goldAccent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = time,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.primary
        )
    }
}
