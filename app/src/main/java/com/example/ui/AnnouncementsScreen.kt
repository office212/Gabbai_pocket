package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AnnouncementCategory
import com.example.data.AnnouncementEntity
import com.example.domain.AppStrings
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.LocalSanctuaryColors

private enum class AnnouncementFilter { ALL, SHABBAT, PINNED }

@Composable
fun AnnouncementsScreen(
    state: ShulUiState,
    strings: AppStrings,
    onSaveAnnouncement: (
        AnnouncementEntity?, String, String, String, String, AnnouncementCategory, Boolean, Boolean
    ) -> Unit,
    onTogglePin: (AnnouncementEntity) -> Unit,
    onToggleShabbat: (AnnouncementEntity) -> Unit,
    onDelete: (AnnouncementEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = state.prefs.language
    var filter by remember { mutableStateOf(AnnouncementFilter.ALL) }
    var editing by remember { mutableStateOf<AnnouncementEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val filtered = remember(state.announcements, filter) {
        state.announcements.filter {
            when (filter) {
                AnnouncementFilter.ALL -> true
                AnnouncementFilter.SHABBAT -> it.showOnShabbat
                AnnouncementFilter.PINNED -> it.isPinned
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = strings.announcementsTitle,
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${state.shabbatAnnouncements.size} ${strings.shownOnShabbatBadge}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalSanctuaryColors.current.goldAccent
                    )
                }
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf(
                        AnnouncementFilter.ALL to strings.filterAll,
                        AnnouncementFilter.SHABBAT to strings.filterShabbat,
                        AnnouncementFilter.PINNED to strings.filterPinned
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = filter == key,
                            onClick = { filter = key },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    SanctuaryEmptyState(
                        title = strings.noAnnouncementsTitle,
                        body = strings.noAnnouncementsBody,
                        actionLabel = strings.addAnnouncement,
                        onAction = {
                            editing = null
                            showEditor = true
                        }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { ann ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (ann.isPinned) 1.5.dp else 1.dp,
                            color = if (ann.isPinned) AntiqueGold else LocalSanctuaryColors.current.cardBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CategoryBadge(strings.categoryLabelFn(parseCategory(ann.category)))
                                    if (ann.isPinned) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = strings.pinnedBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                                Row {
                                    IconButton(
                                        onClick = { onTogglePin(ann) },
                                        modifier = Modifier.testTag("pin_announcement_${ann.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PushPin,
                                            contentDescription = strings.pinAnnouncement,
                                            tint = if (ann.isPinned) AntiqueGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            editing = ann
                                            showEditor = true
                                        }
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = strings.edit,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(onClick = { onDelete(ann) }) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = strings.delete,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = ann.displayTitle(lang),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = ann.displayBody(lang),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = if (ann.showOnShabbat) {
                                            LocalSanctuaryColors.current.goldAccent
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (ann.showOnShabbat) {
                                            strings.shownOnShabbatBadge
                                        } else {
                                            strings.hiddenOnShabbatBadge
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Switch(
                                    checked = ann.showOnShabbat,
                                    onCheckedChange = { onToggleShabbat(ann) },
                                    modifier = Modifier.testTag("shabbat_switch_${ann.id}")
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }

        FloatingActionButton(
            onClick = {
                editing = null
                showEditor = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = Color(0xFFFFE59A),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_announcement_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = strings.addAnnouncement)
        }
    }

    if (showEditor) {
        AnnouncementEditorDialog(
            existing = editing,
            strings = strings,
            onDismiss = { showEditor = false },
            onSave = { titleEn, bodyEn, titleHe, bodyHe, category, isPinned, showOnShabbat ->
                onSaveAnnouncement(
                    editing, titleEn, bodyEn, titleHe, bodyHe, category, isPinned, showOnShabbat
                )
                showEditor = false
            }
        )
    }
}

@Composable
private fun AnnouncementEditorDialog(
    existing: AnnouncementEntity?,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, AnnouncementCategory, Boolean, Boolean) -> Unit
) {
    var titleEn by remember(existing) { mutableStateOf(existing?.titleEn.orEmpty()) }
    var bodyEn by remember(existing) { mutableStateOf(existing?.bodyEn.orEmpty()) }
    var titleHe by remember(existing) { mutableStateOf(existing?.titleHe.orEmpty()) }
    var bodyHe by remember(existing) { mutableStateOf(existing?.bodyHe.orEmpty()) }
    var category by remember(existing) {
        mutableStateOf(parseCategory(existing?.category ?: AnnouncementCategory.COMMUNITY.name))
    }
    var isPinned by remember(existing) { mutableStateOf(existing?.isPinned ?: false) }
    var showOnShabbat by remember(existing) { mutableStateOf(existing?.showOnShabbat ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (existing == null) strings.addAnnouncement else strings.editAnnouncement)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(strings.categoryLabel, style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    AnnouncementCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(strings.categoryLabelFn(cat)) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = titleEn,
                    onValueChange = { titleEn = it },
                    label = { Text(strings.titleEnLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bodyEn,
                    onValueChange = { bodyEn = it },
                    label = { Text(strings.bodyEnLabel) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = titleHe,
                    onValueChange = { titleHe = it },
                    label = { Text(strings.titleHeLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bodyHe,
                    onValueChange = { bodyHe = it },
                    label = { Text(strings.bodyHeLabel) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.pinAnnouncement, style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isPinned, onCheckedChange = { isPinned = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.showOnShabbatLabel, style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = showOnShabbat, onCheckedChange = { showOnShabbat = it })
                }
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(strings.cancel)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(titleEn, bodyEn, titleHe, bodyHe, category, isPinned, showOnShabbat) },
                enabled = titleEn.isNotBlank() || titleHe.isNotBlank(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("save_announcement_button")
            ) {
                Text(strings.save)
            }
        }
    )
}
