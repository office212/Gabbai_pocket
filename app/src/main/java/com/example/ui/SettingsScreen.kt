package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppLanguage
import com.example.data.AppThemeMode
import com.example.data.ScheduleKeys
import com.example.data.ShabbatContrastMode
import com.example.domain.AppStrings
import com.example.ui.theme.LocalSanctuaryColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    state: ShulUiState,
    strings: AppStrings,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetShabbatContrast: (ShabbatContrastMode) -> Unit,
    onSaveShulIdentity: (String, String) -> Unit,
    onSetOffsets: (Int, Int) -> Unit,
    onSetShabbatOptions: (Boolean, Boolean) -> Unit,
    onUpdateScheduleTime: (String, String) -> Unit,
    onResetSchedule: () -> Unit,
    onOpenShabbatMode: () -> Unit,
    onOpenTvDisplay: () -> Unit,
    onExportJson: suspend () -> String,
    onImportJson: (String) -> Unit,
    onRestoreDemo: () -> Unit,
    onClearAll: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var shulNameEn by remember(state.prefs.shulNameEn) { mutableStateOf(state.prefs.shulNameEn) }
    var shulNameHe by remember(state.prefs.shulNameHe) { mutableStateOf(state.prefs.shulNameHe) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = onExportJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(json.toByteArray(Charsets.UTF_8))
                        }
                    }
                    onShowMessage("Backup exported successfully")
                } catch (e: Exception) {
                    onShowMessage("Backup export failed")
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            stream.bufferedReader(Charsets.UTF_8).readText()
                        }
                    }
                    if (!json.isNullOrBlank()) {
                        onImportJson(json)
                    } else {
                        onShowMessage("Selected file is empty")
                    }
                } catch (e: Exception) {
                    onShowMessage("Could not read selected file")
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = strings.settingsTitle,
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Quick Display Launchers
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenShabbatMode,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                ) {
                    Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.enterShabbatMode, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenTvDisplay,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                ) {
                    Icon(Icons.Rounded.Tv, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.tvDisplayMode, maxLines = 1)
                }
            }
        }

        // Congregation Profile
        item {
            SettingsCard(title = strings.congregationSection) {
                OutlinedTextField(
                    value = shulNameEn,
                    onValueChange = { shulNameEn = it },
                    label = { Text(strings.shulNameEnLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = shulNameHe,
                    onValueChange = { shulNameHe = it },
                    label = { Text(strings.shulNameHeLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onSaveShulIdentity(shulNameEn, shulNameHe) },
                    modifier = Modifier
                        .align(Alignment.End)
                        .heightIn(min = 48.dp)
                ) {
                    Text(strings.save)
                }
            }
        }

        // Display, Language, Theme & Shabbat Mode Options
        item {
            SettingsCard(title = strings.displaySection) {
                Text(strings.languageLabel, style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.prefs.language == AppLanguage.EN,
                        onClick = { onSetLanguage(AppLanguage.EN) },
                        label = { Text("English") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = state.prefs.language == AppLanguage.HE,
                        onClick = { onSetLanguage(AppLanguage.HE) },
                        label = { Text("עברית (RTL)") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }

                Text(strings.themeModeLabel, style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf(
                        AppThemeMode.LIGHT to strings.themeLight,
                        AppThemeMode.DARK to strings.themeDark,
                        AppThemeMode.SYSTEM to strings.themeSystem
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = state.prefs.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = { Text(label) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Text(strings.shabbatContrastLabel, style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = state.prefs.shabbatContrastMode == ShabbatContrastMode.DARK_OLED,
                        onClick = { onSetShabbatContrast(ShabbatContrastMode.DARK_OLED) },
                        label = { Text(strings.darkContrast) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = state.prefs.shabbatContrastMode == ShabbatContrastMode.LIGHT_PAPER,
                        onClick = { onSetShabbatContrast(ShabbatContrastMode.LIGHT_PAPER) },
                        label = { Text(strings.lightContrast) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.lockOrientationLabel, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(
                        checked = state.prefs.lockOrientationInShabbat,
                        onCheckedChange = {
                            onSetShabbatOptions(it, state.prefs.keepScreenOnInShabbat)
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.keepScreenOnLabel, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(
                        checked = state.prefs.keepScreenOnInShabbat,
                        onCheckedChange = {
                            onSetShabbatOptions(state.prefs.lockOrientationInShabbat, it)
                        }
                    )
                }

                // Candle lighting & Shabbat ends offsets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.candleOffsetLabel, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(18, 20, 30).forEach { min ->
                            FilterChip(
                                selected = state.prefs.candleLightingOffsetMinutes == min,
                                onClick = { onSetOffsets(min, state.prefs.shabbatEndsOffsetMinutes) },
                                label = { Text("$min") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.shabbatEndsOffsetLabel, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(40, 42, 50).forEach { min ->
                            FilterChip(
                                selected = state.prefs.shabbatEndsOffsetMinutes == min,
                                onClick = { onSetOffsets(state.prefs.candleLightingOffsetMinutes, min) },
                                label = { Text("$min") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }
        }

        // Editable Minyan Schedule
        item {
            SettingsCard(title = strings.scheduleSection) {
                val editableKeys = listOf(
                    ScheduleKeys.FRIDAY_MINCHA to strings.minchaFriday,
                    ScheduleKeys.SHABBAT_SHACHARIT to strings.shabbatShacharit,
                    ScheduleKeys.SHABBAT_MINCHA to strings.shabbatMincha,
                    ScheduleKeys.SHABBAT_SEUDAH to strings.seudahShlishit,
                    ScheduleKeys.WEEKDAY_SHACHARIT to strings.weekdayShacharit,
                    ScheduleKeys.WEEKDAY_MINCHA to strings.weekdayMincha,
                    ScheduleKeys.WEEKDAY_ARVIT to strings.maarivArvit
                )
                editableKeys.forEach { (key, label) ->
                    EditableScheduleField(
                        label = label,
                        currentValue = state.scheduleTimes[key].orEmpty(),
                        saveLabel = strings.save,
                        onSave = { onUpdateScheduleTime(key, it) }
                    )
                }
                TextButton(
                    onClick = onResetSchedule,
                    modifier = Modifier
                        .align(Alignment.End)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.resetSchedule)
                }
            }
        }

        // Offline Backup & Data
        item {
            SettingsCard(title = strings.backupSection) {
                Text(
                    text = strings.localDataSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${state.congregants.size} congregants • ${state.pledges.size} entries • ${state.announcements.size} announcements",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = LocalSanctuaryColors.current.goldAccent
                )
                Button(
                    onClick = { exportLauncher.launch("pocket_shul_backup.json") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("export_backup_button")
                ) {
                    Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.exportBackup)
                }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("import_backup_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.importBackup)
                }
                OutlinedButton(
                    onClick = onRestoreDemo,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.restoreDemo)
                }
                TextButton(
                    onClick = { showClearConfirm = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.clearAllData)
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(strings.confirmClearTitle) },
            text = { Text(strings.confirmClearBody) },
            dismissButton = {
                OutlinedButton(onClick = { showClearConfirm = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(strings.cancel)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        onClearAll()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(strings.delete)
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalSanctuaryColors.current.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            OrnamentalGoldDivider()
            content()
        }
    }
}

@Composable
private fun EditableScheduleField(
    label: String,
    currentValue: String,
    saveLabel: String,
    onSave: (String) -> Unit
) {
    var value by remember(currentValue) { mutableStateOf(currentValue) }
    val changed = value.trim() != currentValue.trim() && value.isNotBlank()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = { value = it },
            label = { Text(label) },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        if (changed) {
            Button(
                onClick = { onSave(value) },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(saveLabel)
            }
        }
    }
}
