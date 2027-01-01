package com.example.ui

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AppLanguage
import com.example.data.ScheduleKeys
import com.example.domain.AppStrings
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.SanctuaryNavyDeep
import com.example.ui.theme.SanctuaryNavyElevated

@Composable
fun TvDashboardScreen(
    state: ShulUiState,
    strings: AppStrings,
    onToggleLanguage: () -> Unit,
    onEnterShabbatMode: () -> Unit,
    onExitTv: (() -> Unit)?
) {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    if (onExitTv != null) {
        BackHandler(onBack = onExitTv)
    }

    val lang = state.prefs.language
    val isHe = lang == AppLanguage.HE
    val shulName = if (isHe) state.prefs.shulNameHe else state.prefs.shulNameEn
    val hebrewDate = if (isHe) state.zmanim.hebrewDateHe else state.zmanim.hebrewDateEn
    val gregDate = if (isHe) state.zmanim.gregorianDateHe else state.zmanim.gregorianDateEn
    val parasha = if (isHe) state.zmanim.parashaHe else state.zmanim.parashaEn
    val locationLabel = if (isHe) state.prefs.locationLabelHe else state.prefs.locationLabelEn
    val heroPreview = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_shul_arch_hero)
    } else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(SanctuaryNavyDeep, Color(0xFF0E213C), SanctuaryNavyDeep)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top TV Banner
            Surface(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.5.dp, AntiqueGold.copy(alpha = 0.8f)),
                color = SanctuaryNavyElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = R.drawable.img_shul_arch_hero,
                        contentDescription = shulName,
                        placeholder = heroPreview,
                        error = heroPreview,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xEE07111F), Color(0xBB0B1A30), Color(0xEE07111F))
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (onExitTv != null) {
                                IconButton(
                                    onClick = onExitTv,
                                    modifier = Modifier.testTag("tv_exit_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = strings.backToHome,
                                        tint = Color(0xFFFFE082)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = shulName,
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color(0xFFFFE59A),
                                    maxLines = 1
                                )
                                Text(
                                    text = "$locationLabel • $gregDate",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFFDDE6F2)
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = hebrewDate,
                                style = MaterialTheme.typography.displayMedium,
                                color = Color.White
                            )
                            Text(
                                text = "${strings.parashaPrefix} $parasha",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color(0xFFFFD54F)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LanguageTogglePill(
                                label = strings.langTogglePill,
                                onClick = onToggleLanguage
                            )
                            Button(
                                onClick = onEnterShabbatMode,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFFFD54F),
                                    contentColor = Color.Black
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("tv_shabbat_mode_button")
                            ) {
                                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text(strings.enterShabbatMode)
                            }
                        }
                    }
                }
            }

            // Dual-Pane Content
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Left Pane: Full Prayer Times Board
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = SanctuaryNavyElevated,
                    border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .weight(1.15f)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strings.thisShabbat,
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color(0xFFFFE59A)
                        )
                        OrnamentalGoldDivider(color = AntiqueGold)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            TvTimeCard(
                                label = strings.candleLighting,
                                time = state.zmanim.candleLightingTime,
                                icon = Icons.Rounded.LocalFireDepartment,
                                highlighted = true,
                                modifier = Modifier.weight(1f)
                            )
                            TvTimeCard(
                                label = strings.shabbatEnds,
                                time = state.zmanim.shabbatEndsTime,
                                icon = Icons.Rounded.AutoAwesome,
                                highlighted = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        TvScheduleRow(strings.minchaFriday, state.scheduleTimes[ScheduleKeys.FRIDAY_MINCHA].orEmpty())
                        TvScheduleRow(strings.shabbatShacharit, state.scheduleTimes[ScheduleKeys.SHABBAT_SHACHARIT].orEmpty())
                        TvScheduleRow(strings.shabbatMincha, state.scheduleTimes[ScheduleKeys.SHABBAT_MINCHA].orEmpty())
                        TvScheduleRow(strings.seudahShlishit, state.scheduleTimes[ScheduleKeys.SHABBAT_SEUDAH].orEmpty())
                        TvScheduleRow(strings.sunset, state.zmanim.shabbatSunsetTime)
                        TvScheduleRow(strings.sunrise, state.zmanim.sunriseTime)
                        TvScheduleRow(strings.weekdayShacharit, state.scheduleTimes[ScheduleKeys.WEEKDAY_SHACHARIT].orEmpty())
                        TvScheduleRow(strings.maarivArvit, state.scheduleTimes[ScheduleKeys.WEEKDAY_ARVIT].orEmpty())
                    }
                }

                // Right Pane: Sanctuary Announcements Board
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = SanctuaryNavyElevated,
                    border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Campaign,
                                contentDescription = null,
                                tint = Color(0xFFFFD54F),
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = strings.shabbatAnnouncements,
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color(0xFFFFE59A)
                            )
                        }
                        OrnamentalGoldDivider(color = AntiqueGold)

                        val items = state.shabbatAnnouncements.ifEmpty { state.announcements }
                        if (items.isEmpty()) {
                            Box(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = strings.noAnnouncementsTitle,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color(0xFFB8C7DB)
                                )
                            }
                        } else {
                            items.forEach { ann ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color(0xFF0A192E),
                                    border = BorderStroke(
                                        width = if (ann.isPinned) 1.5.dp else 1.dp,
                                        color = if (ann.isPinned) Color(0xFFFFD54F) else Color(0xFF2B4366)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (ann.isPinned) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PushPin,
                                                    contentDescription = null,
                                                    tint = Color(0xFFFFD54F),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Text(
                                                text = ann.displayTitle(lang),
                                                style = MaterialTheme.typography.titleLarge,
                                                color = Color(0xFFFFE59A),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = ann.displayBody(lang),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = Color.White,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvTimeCard(
    label: String,
    time: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (highlighted) Color(0xFF2A210D) else Color(0xFF0A192E),
        border = BorderStroke(1.5.dp, if (highlighted) Color(0xFFFFD54F) else Color(0xFF2B4366)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(icon, contentDescription = null, tint = Color(0xFFFFD54F), modifier = Modifier.size(18.dp))
                Text(label, style = MaterialTheme.typography.labelLarge, color = Color(0xFFE7EDF5))
            }
            Text(
                text = time,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFFE59A)
            )
        }
    }
}

@Composable
private fun TvScheduleRow(label: String, time: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = AntiqueGold,
                modifier = Modifier.size(18.dp)
            )
            Text(label, style = MaterialTheme.typography.titleMedium, color = Color(0xFFE7EDF5))
        }
        Text(
            text = time,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = Color.White
        )
    }
}
