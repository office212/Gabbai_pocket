package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brightness3
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AppLanguage
import com.example.data.ScheduleKeys
import com.example.domain.AppStrings
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.LocalSanctuaryColors
import com.example.ui.theme.SanctuaryNavyDeep

@Composable
fun HomeScreen(
    state: ShulUiState,
    strings: AppStrings,
    onToggleLanguage: () -> Unit,
    onEnterShabbatMode: () -> Unit,
    onOpenTvDisplay: () -> Unit,
    onOpenAnnouncements: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = state.prefs.language
    val isHe = lang == AppLanguage.HE
    val shulName = if (isHe) state.prefs.shulNameHe else state.prefs.shulNameEn
    val locationLabel = if (isHe) state.prefs.locationLabelHe else state.prefs.locationLabelEn
    val hebrewDate = if (isHe) state.zmanim.hebrewDateHe else state.zmanim.hebrewDateEn
    val gregDate = if (isHe) state.zmanim.gregorianDateHe else state.zmanim.gregorianDateEn
    val parasha = if (isHe) state.zmanim.parashaHe else state.zmanim.parashaEn

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Automatically offer TV layout on wide screens (tablets/TVs in landscape)
        if (maxWidth >= 840.dp) {
            TvDashboardScreen(
                state = state,
                strings = strings,
                onToggleLanguage = onToggleLanguage,
                onEnterShabbatMode = onEnterShabbatMode,
                onExitTv = null
            )
            return@BoxWithConstraints
        }

        val heroPreview = if (LocalInspectionMode.current) {
            painterResource(R.drawable.img_shul_arch_hero)
        } else null

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = shulName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = LocalSanctuaryColors.current.goldAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "$locationLabel • $gregDate",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = onOpenTvDisplay,
                            modifier = Modifier.testTag("home_tv_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tv,
                                contentDescription = strings.tvDisplayMode,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        LanguageTogglePill(
                            label = strings.langTogglePill,
                            onClick = onToggleLanguage
                        )
                    }
                }
            }

            // Hero Sanctuary Arch Card
            item {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(spring()) + slideInVertically(spring()) { it / 6 }
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.2.dp, AntiqueGold.copy(alpha = 0.7f)),
                        tonalElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(206.dp)
                        ) {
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
                                        Brush.verticalGradient(
                                            listOf(
                                                Color(0xA607111F),
                                                Color(0xD907111F)
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = AntiqueGold.copy(alpha = 0.2f),
                                        border = BorderStroke(1.dp, AntiqueGold)
                                    ) {
                                        Text(
                                            text = strings.shabbatShalom,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = Color(0xFFFFE59A),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                        )
                                    }
                                    Text(
                                        text = if (isHe) state.zmanim.shabbatDateLabelHe else state.zmanim.shabbatDateLabelEn,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFFE7EDF5)
                                    )
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = hebrewDate,
                                        style = MaterialTheme.typography.displayLarge.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MenuBook,
                                            contentDescription = null,
                                            tint = Color(0xFFFFD54F),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "${strings.parashaPrefix} $parasha",
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = Color(0xFFFFE082)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Prominent Enter Shabbat Mode Banner
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SanctuaryNavyDeep,
                    border = BorderStroke(1.5.dp, Color(0xFFFFD54F)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onEnterShabbatMode)
                        .testTag("enter_shabbat_mode_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF28200D)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = Color(0xFFFFD54F),
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = strings.enterShabbatMode,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color(0xFFFFE59A)
                                )
                                Text(
                                    text = strings.shabbatModeSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCDD8E8)
                                )
                            }
                        }
                    }
                }
            }

            // This Shabbat Full Schedule Grid (Large & Readable)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.thisShabbat,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SanctuaryZmanTile(
                            label = strings.candleLighting,
                            time = state.zmanim.candleLightingTime,
                            icon = Icons.Rounded.LocalFireDepartment,
                            highlighted = true,
                            modifier = Modifier.weight(1f)
                        )
                        SanctuaryZmanTile(
                            label = strings.shabbatEnds,
                            time = state.zmanim.shabbatEndsTime,
                            icon = Icons.Rounded.AutoAwesome,
                            highlighted = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SanctuaryZmanTile(
                            label = strings.minchaFriday,
                            time = state.scheduleTimes[ScheduleKeys.FRIDAY_MINCHA].orEmpty(),
                            icon = Icons.Rounded.WbTwilight,
                            modifier = Modifier.weight(1f)
                        )
                        SanctuaryZmanTile(
                            label = strings.shabbatShacharit,
                            time = state.scheduleTimes[ScheduleKeys.SHABBAT_SHACHARIT].orEmpty(),
                            icon = Icons.Rounded.WbSunny,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SanctuaryZmanTile(
                            label = strings.shabbatMincha,
                            time = state.scheduleTimes[ScheduleKeys.SHABBAT_MINCHA].orEmpty(),
                            icon = Icons.Rounded.Schedule,
                            modifier = Modifier.weight(1f)
                        )
                        SanctuaryZmanTile(
                            label = strings.sunset,
                            time = state.zmanim.shabbatSunsetTime,
                            icon = Icons.Rounded.Brightness3,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Today's Prayer Times & Zmanim Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, LocalSanctuaryColors.current.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = strings.todayZmanim,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OrnamentalGoldDivider()
                        ScheduleLineRow(Icons.Rounded.WbSunny, strings.sunrise, state.zmanim.sunriseTime)
                        ScheduleLineRow(
                            Icons.Rounded.MenuBook,
                            strings.weekdayShacharit,
                            state.scheduleTimes[ScheduleKeys.WEEKDAY_SHACHARIT].orEmpty()
                        )
                        ScheduleLineRow(
                            Icons.Rounded.Schedule,
                            strings.weekdayMincha,
                            state.scheduleTimes[ScheduleKeys.WEEKDAY_MINCHA].orEmpty()
                        )
                        ScheduleLineRow(Icons.Rounded.WbTwilight, strings.sunset, state.zmanim.sunsetTime)
                        ScheduleLineRow(
                            Icons.Rounded.NightsStay,
                            strings.maarivArvit,
                            state.scheduleTimes[ScheduleKeys.WEEKDAY_ARVIT].orEmpty()
                        )
                        ScheduleLineRow(
                            Icons.Rounded.Restaurant,
                            strings.seudahShlishit,
                            state.scheduleTimes[ScheduleKeys.SHABBAT_SEUDAH].orEmpty()
                        )
                    }
                }
            }

            // Featured Announcements Preview
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.announcementsTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        TextButton(
                            onClick = onOpenAnnouncements,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(strings.seeAll, color = LocalSanctuaryColors.current.goldAccent)
                        }
                    }

                    val previewItems = state.announcements.take(3)
                    if (previewItems.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, LocalSanctuaryColors.current.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Campaign,
                                    contentDescription = null,
                                    tint = LocalSanctuaryColors.current.goldAccent
                                )
                                Text(
                                    text = strings.noAnnouncementsTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        previewItems.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (item.isPinned) 1.5.dp else 1.dp,
                                    color = if (item.isPinned) AntiqueGold else LocalSanctuaryColors.current.cardBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable(onClick = onOpenAnnouncements)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CategoryBadge(strings.categoryLabelFn(parseCategory(item.category)))
                                        if (item.isPinned) {
                                            Icon(
                                                imageVector = Icons.Rounded.PushPin,
                                                contentDescription = strings.pinnedBadge,
                                                tint = LocalSanctuaryColors.current.goldAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        if (item.showOnShabbat) {
                                            Text(
                                                text = "• ${strings.shownOnShabbatBadge}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = LocalSanctuaryColors.current.goldAccent
                                            )
                                        }
                                    }
                                    Text(
                                        text = item.displayTitle(lang),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = item.displayBody(lang),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
