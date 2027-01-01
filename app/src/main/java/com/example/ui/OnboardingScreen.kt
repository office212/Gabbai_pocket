package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MobileOff
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.AppStrings
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.SanctuaryNavyDeep

@Composable
fun OnboardingScreen(
    strings: AppStrings,
    initialNameEn: String,
    initialNameHe: String,
    onToggleLanguage: () -> Unit,
    onComplete: (String, String) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var shulNameEn by remember(initialNameEn) { mutableStateOf(initialNameEn) }
    var shulNameHe by remember(initialNameHe) { mutableStateOf(initialNameHe) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(SanctuaryNavyDeep, Color(0xFF102440), SanctuaryNavyDeep)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar with language toggle & skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LanguageTogglePill(
                    label = strings.langTogglePill,
                    onClick = onToggleLanguage
                )
                if (step < 2) {
                    TextButton(
                        onClick = { onComplete(shulNameEn, shulNameHe) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(strings.skip, color = Color(0xFFE6C86A))
                    }
                } else {
                    Spacer(Modifier.width(48.dp))
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 3 } + fadeOut())
                    },
                    label = "onboarding_step"
                ) { currentStep ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        when (currentStep) {
                            0 -> {
                                val candlesPreview = if (LocalInspectionMode.current) {
                                    painterResource(R.drawable.img_shabbat_candles)
                                } else null
                                Surface(
                                    shape = RoundedCornerShape(28.dp),
                                    border = BorderStroke(1.5.dp, AntiqueGold.copy(alpha = 0.6f)),
                                    color = SanctuaryNavyDeep,
                                    modifier = Modifier
                                        .fillMaxWidth(0.76f)
                                        .height(270.dp)
                                ) {
                                    AsyncImage(
                                        model = R.drawable.img_shabbat_candles,
                                        contentDescription = strings.appTitle,
                                        placeholder = candlesPreview,
                                        error = candlesPreview,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Text(
                                    text = strings.onboardTitle1,
                                    style = MaterialTheme.typography.displayMedium,
                                    color = Color(0xFFFFE59A),
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = strings.onboardBody1,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color(0xFFE7EDF5),
                                    textAlign = TextAlign.Center
                                )
                            }

                            1 -> {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = Color.Black,
                                    border = BorderStroke(2.dp, Color(0xFFFFD54F)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "${strings.shabbatShalom} • ${strings.parashaPrefix}",
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = Color(0xFFFFD54F),
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OrnamentalGoldDivider(color = Color(0xFFFFD54F))
                                        FeatureBullet(Icons.Rounded.Contrast, strings.darkContrast)
                                        FeatureBullet(Icons.Rounded.Lock, strings.lockOrientationLabel)
                                        FeatureBullet(Icons.Rounded.MobileOff, strings.noScrollStatic)
                                        FeatureBullet(Icons.Rounded.WifiOff, strings.offlineReady)
                                    }
                                }
                                Text(
                                    text = strings.onboardTitle2,
                                    style = MaterialTheme.typography.displayMedium,
                                    color = Color(0xFFFFE59A),
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = strings.onboardBody2,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color(0xFFE7EDF5),
                                    textAlign = TextAlign.Center
                                )
                            }

                            else -> {
                                val heroPreview = if (LocalInspectionMode.current) {
                                    painterResource(R.drawable.img_shul_arch_hero)
                                } else null
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    border = BorderStroke(1.5.dp, AntiqueGold.copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(170.dp)
                                ) {
                                    AsyncImage(
                                        model = R.drawable.img_shul_arch_hero,
                                        contentDescription = strings.appTitle,
                                        placeholder = heroPreview,
                                        error = heroPreview,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Text(
                                    text = strings.onboardTitle3,
                                    style = MaterialTheme.typography.displayMedium,
                                    color = Color(0xFFFFE59A),
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = strings.onboardBody3,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFE7EDF5),
                                    textAlign = TextAlign.Center
                                )
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = shulNameEn,
                                            onValueChange = { shulNameEn = it },
                                            label = { Text(strings.shulNameEnLabel) },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("onboarding_shul_name_en")
                                        )
                                        OutlinedTextField(
                                            value = shulNameHe,
                                            onValueChange = { shulNameHe = it },
                                            label = { Text(strings.shulNameHeLabel) },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("onboarding_shul_name_he")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Progress dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 16.dp)
            ) {
                repeat(3) { idx ->
                    val active = idx == step
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(if (active) 28.dp else 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) AntiqueGold else Color.White.copy(alpha = 0.28f)
                            )
                    )
                }
            }

            Button(
                onClick = {
                    if (step < 2) {
                        step += 1
                    } else {
                        onComplete(shulNameEn, shulNameHe)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = AntiqueGold,
                    contentColor = SanctuaryNavyDeep
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .testTag("onboarding_continue_button")
            ) {
                Text(
                    text = if (step < 2) strings.next else strings.getStarted,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun FeatureBullet(icon: ImageVector, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFFFFD54F),
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White
        )
    }
}
