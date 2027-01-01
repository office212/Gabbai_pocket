package com.example.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.StayCurrentPortrait
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.AnnouncementEntity
import com.example.data.AppLanguage
import com.example.data.ScheduleKeys
import com.example.data.ShabbatContrastMode
import com.example.domain.AppStrings
import com.example.ui.theme.ShabbatBlack
import com.example.ui.theme.ShabbatCardDark
import com.example.ui.theme.ShabbatGold
import com.example.ui.theme.ShabbatLightAmber
import com.example.ui.theme.ShabbatLightNavy
import com.example.ui.theme.ShabbatWhite

private data class ShabbatPalette(
    val bg: Color,
    val cardBg: Color,
    val textPrimary: Color,
    val textAccent: Color,
    val borderStrong: Color,
    val badgeBg: Color,
    val badgeText: Color
)

@Composable
fun ShabbatModeScreen(
    state: ShulUiState,
    strings: AppStrings,
    onToggleContrast: () -> Unit,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    var showExitConfirm by remember { mutableStateOf(false) }

    val lockOrientation = state.prefs.lockOrientationInShabbat
    val keepScreenOn = state.prefs.keepScreenOnInShabbat
    val isDarkContrast = state.prefs.shabbatContrastMode == ShabbatContrastMode.DARK_OLED

    // Lock screen orientation, keep screen awake, and enter calm immersive kiosk mode
    DisposableEffect(lockOrientation, keepScreenOn, view) {
        val activity = context as? Activity
        val window = activity?.window
        val previousOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

        if (activity != null && lockOrientation) {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        }
        if (window != null) {
            if (keepScreenOn) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }

        onDispose {
            if (activity != null && lockOrientation) {
                activity.requestedOrientation = previousOrientation
            }
            if (window != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val controller = WindowCompat.getInsetsController(window, view)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Intercept hardware/gesture back to prevent accidental exit during Shabbat
    BackHandler { showExitConfirm = true }

    val palette = if (isDarkContrast) {
        ShabbatPalette(
            bg = ShabbatBlack,
            cardBg = ShabbatCardDark,
            textPrimary = ShabbatWhite,
            textAccent = ShabbatGold,
            borderStrong = ShabbatGold,
            badgeBg = ShabbatGold,
            badgeText = ShabbatBlack
        )
    } else {
        ShabbatPalette(
            bg = ShabbatWhite,
            cardBg = Color(0xFFF6F6F2),
            textPrimary = Color(0xFF000000),
            textAccent = ShabbatLightNavy,
            borderStrong = ShabbatLightNavy,
            badgeBg = ShabbatLightNavy,
            badgeText = ShabbatWhite
        )
    }

    val lang = state.prefs.language
    val isHe = lang == AppLanguage.HE
    val shulName = if (isHe) state.prefs.shulNameHe else state.prefs.shulNameEn
    val hebrewDate = if (isHe) state.zmanim.hebrewDateHe else state.zmanim.hebrewDateEn
    val parasha = if (isHe) state.zmanim.parashaHe else state.zmanim.parashaEn
    val shabbatItems = state.shabbatAnnouncements

    // Completely static non-scrollable container — no verticalScroll, no LazyColumn, no gestures
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("shabbat_mode_root")
    ) {
        val isWide = maxWidth >= 700.dp
        val isCompactHeight = maxHeight < 700.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isWide) 22.dp else 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Static High-Contrast Status Bar & Discrete Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    StaticStatusBadge(Icons.Rounded.WifiOff, strings.offlineReady, palette)
                    if (lockOrientation) {
                        StaticStatusBadge(Icons.Rounded.Lock, strings.lockedOrientation, palette)
                    }
                    StaticStatusBadge(Icons.Rounded.StayCurrentPortrait, strings.noScrollStatic, palette)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleContrast,
                        modifier = Modifier.testTag("shabbat_contrast_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Contrast,
                            contentDescription = strings.toggleContrast,
                            tint = palette.textAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = { showExitConfirm = true },
                        modifier = Modifier.testTag("shabbat_exit_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                            contentDescription = strings.exitShabbatMode,
                            tint = palette.textAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // 2. Hero Header: Shul Name, Hebrew Date, Parasha (Static High-Contrast Frame)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.cardBg,
                border = BorderStroke(2.dp, palette.borderStrong),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = 16.dp,
                            vertical = if (isCompactHeight) 8.dp else 12.dp
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "$shulName  •  ${strings.shabbatShalom}",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = palette.textAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = hebrewDate,
                        style = (if (isCompactHeight) {
                            MaterialTheme.typography.headlineLarge
                        } else {
                            MaterialTheme.typography.displayMedium
                        }).copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "${strings.parashaPrefix} $parasha  •  ${if (isHe) state.zmanim.shabbatDateLabelHe else state.zmanim.shabbatDateLabelEn}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isDarkContrast) palette.textAccent else ShabbatLightAmber,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // 3. Responsive Static Body: Dual-Pane on Wide/TV, Single-Screen Stacked on Phone
            if (isWide) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ShabbatSchedulePanel(
                        state = state,
                        strings = strings,
                        palette = palette,
                        compact = false,
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight()
                    )
                    ShabbatAllAnnouncementsPanel(
                        announcements = shabbatItems,
                        language = lang,
                        strings = strings,
                        palette = palette,
                        forceTwoColumns = shabbatItems.size >= 5,
                        modifier = Modifier
                            .weight(1.25f)
                            .fillMaxHeight()
                    )
                }
            } else {
                ShabbatSchedulePanel(
                    state = state,
                    strings = strings,
                    palette = palette,
                    compact = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ShabbatAllAnnouncementsPanel(
                    announcements = shabbatItems,
                    language = lang,
                    strings = strings,
                    palette = palette,
                    forceTwoColumns = shabbatItems.size >= 5,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }
        }
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            containerColor = palette.bg,
            titleContentColor = palette.textAccent,
            textContentColor = palette.textPrimary,
            modifier = Modifier.border(2.dp, palette.borderStrong, RoundedCornerShape(24.dp)),
            title = {
                Text(
                    text = strings.exitShabbatMode,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    text = strings.exitShabbatConfirm,
                    style = MaterialTheme.typography.bodyLarge
                )
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showExitConfirm = false },
                    border = BorderStroke(1.5.dp, palette.borderStrong),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(strings.stayInShabbat, color = palette.textPrimary)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirm = false
                        onExit()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.badgeBg,
                        contentColor = palette.badgeText
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("shabbat_confirm_exit_button")
                ) {
                    Text(strings.exitNow, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun StaticStatusBadge(
    icon: ImageVector,
    label: String,
    palette: ShabbatPalette
) {
    Row(
        modifier = Modifier
            .border(1.2.dp, palette.borderStrong, RoundedCornerShape(6.dp))
            .background(palette.cardBg, RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = palette.textAccent, modifier = Modifier.size(13.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun ShabbatSchedulePanel(
    state: ShulUiState,
    strings: AppStrings,
    palette: ShabbatPalette,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val rows = listOf(
        strings.candleLighting to state.zmanim.candleLightingTime,
        strings.minchaFriday to state.scheduleTimes[ScheduleKeys.FRIDAY_MINCHA].orEmpty(),
        strings.shabbatShacharit to state.scheduleTimes[ScheduleKeys.SHABBAT_SHACHARIT].orEmpty(),
        strings.shabbatMincha to state.scheduleTimes[ScheduleKeys.SHABBAT_MINCHA].orEmpty(),
        strings.sunset to state.zmanim.shabbatSunsetTime,
        strings.shabbatEnds to state.zmanim.shabbatEndsTime
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.cardBg,
        border = BorderStroke(2.dp, palette.borderStrong),
        modifier = modifier
    ) {
        if (compact) {
            // Ultra-compact 3x2 high-contrast grid on phones so announcements get max static height
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rows.chunked(2).forEachIndexed { rowIdx, pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { (label, time) ->
                            val isKeyTime = rowIdx == 0 && label == strings.candleLighting ||
                                label == strings.shabbatEnds
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .border(
                                        width = if (isKeyTime) 1.5.dp else 1.dp,
                                        color = if (isKeyTime) palette.borderStrong else palette.borderStrong.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = time,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Full generous vertical table for tablet / TV landscape
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = strings.thisShabbat,
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.textAccent
                )
                HorizontalDivider(thickness = 2.dp, color = palette.borderStrong)

                rows.forEachIndexed { idx, (label, time) ->
                    val highlight = idx == 0 || idx == rows.lastIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (highlight) {
                                    Modifier
                                        .border(1.5.dp, palette.borderStrong, RoundedCornerShape(10.dp))
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                } else {
                                    Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                }
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            fontSize = if (highlight) 19.sp else 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (highlight) palette.textAccent else palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = time,
                            fontSize = if (highlight) 26.sp else 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.textPrimary
                        )
                    }
                    if (!highlight && idx < rows.lastIndex) {
                        HorizontalDivider(thickness = 0.8.dp, color = palette.borderStrong.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ShabbatAllAnnouncementsPanel(
    announcements: List<AnnouncementEntity>,
    language: AppLanguage,
    strings: AppStrings,
    palette: ShabbatPalette,
    forceTwoColumns: Boolean,
    modifier: Modifier = Modifier
) {
    // Auto-scaled font sizes so every single Shabbat announcement fits simultaneously without scrolling
    val count = announcements.size
    val titleSize: TextUnit = when {
        count <= 2 -> 18.sp
        count <= 4 -> 15.sp
        count <= 6 -> 13.5.sp
        else -> 12.sp
    }
    val bodySize: TextUnit = when {
        count <= 2 -> 15.5.sp
        count <= 4 -> 13.sp
        count <= 6 -> 11.5.sp
        else -> 10.5.sp
    }
    val maxBodyLines = when {
        count <= 2 -> 5
        count <= 4 -> 3
        count <= 6 -> 3
        else -> 2
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.cardBg,
        border = BorderStroke(2.dp, palette.borderStrong),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.shabbatAnnouncements,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.textAccent
                )
                Text(
                    text = "${announcements.size}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.badgeText,
                    modifier = Modifier
                        .background(palette.badgeBg, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
            HorizontalDivider(thickness = 1.5.dp, color = palette.borderStrong)

            if (announcements.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = strings.noAnnouncementsTitle,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center
                    )
                }
            } else if (forceTwoColumns) {
                val rows = announcements.chunked(2)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rows.forEach { pair ->
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { item ->
                                StaticAnnouncementBlock(
                                    item = item,
                                    language = language,
                                    palette = palette,
                                    titleSize = titleSize,
                                    bodySize = bodySize,
                                    maxBodyLines = maxBodyLines,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    announcements.forEach { item ->
                        StaticAnnouncementBlock(
                            item = item,
                            language = language,
                            palette = palette,
                            titleSize = titleSize,
                            bodySize = bodySize,
                            maxBodyLines = maxBodyLines,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StaticAnnouncementBlock(
    item: AnnouncementEntity,
    language: AppLanguage,
    palette: ShabbatPalette,
    titleSize: TextUnit,
    bodySize: TextUnit,
    maxBodyLines: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .border(
                width = if (item.isPinned) 2.dp else 1.2.dp,
                color = if (item.isPinned) palette.borderStrong else palette.borderStrong.copy(alpha = 0.65f),
                shape = RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (item.isPinned) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = null,
                    tint = palette.textAccent,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = item.displayTitle(language),
                fontSize = titleSize,
                lineHeight = titleSize * 1.15f,
                fontWeight = FontWeight.ExtraBold,
                color = palette.textAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = item.displayBody(language),
            fontSize = bodySize,
            lineHeight = bodySize * 1.22f,
            fontWeight = FontWeight.Medium,
            color = palette.textPrimary,
            maxLines = maxBodyLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}
