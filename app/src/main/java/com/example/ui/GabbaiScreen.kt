package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppLanguage
import com.example.data.CongregantEntity
import com.example.data.EntryType
import com.example.data.PledgeEntity
import com.example.domain.AppStrings
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.LocalSanctuaryColors

private enum class GabbaiFilter { ALL, OPEN, PAID }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GabbaiScreen(
    state: ShulUiState,
    strings: AppStrings,
    onSaveCongregant: (CongregantEntity?, String, String, String, String, String) -> Unit,
    onDeleteCongregant: (CongregantEntity) -> Unit,
    onSavePledge: (PledgeEntity?, Long, EntryType, String, String, String, Boolean) -> Unit,
    onTogglePledgePaid: (PledgeEntity) -> Unit,
    onDeletePledge: (PledgeEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = state.prefs.language
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(GabbaiFilter.ALL) }

    var editingCongregant by remember { mutableStateOf<CongregantEntity?>(null) }
    var showCongregantDialog by remember { mutableStateOf(false) }

    var selectedCongregantId by remember { mutableStateOf<Long?>(null) }
    var pledgeDialogTarget by remember { mutableStateOf<CongregantEntity?>(null) }
    var editingPledge by remember { mutableStateOf<PledgeEntity?>(null) }

    val filtered = remember(state.congregantSummaries, query, filter, lang) {
        state.congregantSummaries.filter { summary ->
            val matchesFilter = when (filter) {
                GabbaiFilter.ALL -> true
                GabbaiFilter.OPEN -> summary.totalOpenCents > 0L
                GabbaiFilter.PAID -> summary.entryCount > 0 && summary.totalOpenCents == 0L
            }
            val q = query.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                summary.congregant.nameEn.lowercase().contains(q) ||
                summary.congregant.nameHe.lowercase().contains(q) ||
                summary.congregant.hebrewTitle.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    val selectedSummary = state.congregantSummaries.firstOrNull {
        it.congregant.id == selectedCongregantId
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            item {
                Text(
                    text = strings.gabbaiBoard,
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Summary Totals Card
            item {
                val extras = LocalSanctuaryColors.current
                val paidRatio = if (state.totalPledgedCents > 0L) {
                    (state.totalPaidCents.toFloat() / state.totalPledgedCents.toFloat()).coerceIn(0f, 1f)
                } else 0f

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primary,
                    border = BorderStroke(1.2.dp, AntiqueGold.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TotalStatColumn(
                                label = strings.totalPledged,
                                value = formatCurrencyCents(state.totalPledgedCents),
                                valueColor = Color(0xFFFFE59A)
                            )
                            TotalStatColumn(
                                label = strings.totalPaid,
                                value = formatCurrencyCents(state.totalPaidCents),
                                valueColor = Color(0xFF7BE0AE)
                            )
                            TotalStatColumn(
                                label = strings.totalOpen,
                                value = formatCurrencyCents(state.totalOpenCents),
                                valueColor = Color(0xFFFFAAAA)
                            )
                        }
                        LinearProgressIndicator(
                            progress = { paidRatio },
                            color = AntiqueGold,
                            trackColor = Color.White.copy(alpha = 0.2f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }
            }

            // Search + Filter Chips
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(strings.searchCongregants) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = strings.cancel)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gabbai_search_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf(
                        GabbaiFilter.ALL to strings.filterAll,
                        GabbaiFilter.OPEN to strings.filterOpen,
                        GabbaiFilter.PAID to strings.filterPaid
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
                        title = strings.noCongregantsTitle,
                        body = strings.noCongregantsBody,
                        actionLabel = strings.addCongregant,
                        onAction = {
                            editingCongregant = null
                            showCongregantDialog = true
                        }
                    )
                }
            } else {
                items(filtered, key = { it.congregant.id }) { summary ->
                    CongregantSummaryCard(
                        summary = summary,
                        language = lang,
                        strings = strings,
                        onTap = { selectedCongregantId = summary.congregant.id },
                        onQuickAdd = {
                            editingPledge = null
                            pledgeDialogTarget = summary.congregant
                        }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingCongregant = null
                showCongregantDialog = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = Color(0xFFFFE59A),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_congregant_fab")
        ) {
            Icon(Icons.Rounded.PersonAdd, contentDescription = strings.addCongregant)
        }
    }

    // Congregant Detail & History Modal Bottom Sheet
    if (selectedSummary != null) {
        ModalBottomSheet(
            onDismissRequest = { selectedCongregantId = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            CongregantDetailSheet(
                summary = selectedSummary,
                language = lang,
                strings = strings,
                onAddEntry = {
                    editingPledge = null
                    pledgeDialogTarget = selectedSummary.congregant
                },
                onEditCongregant = {
                    editingCongregant = selectedSummary.congregant
                    showCongregantDialog = true
                },
                onDeleteCongregant = {
                    onDeleteCongregant(selectedSummary.congregant)
                    selectedCongregantId = null
                },
                onEditPledge = { p ->
                    editingPledge = p
                    pledgeDialogTarget = selectedSummary.congregant
                },
                onTogglePaid = onTogglePledgePaid,
                onDeletePledge = onDeletePledge
            )
        }
    }

    // Add / Edit Congregant Dialog
    if (showCongregantDialog) {
        CongregantEditorDialog(
            existing = editingCongregant,
            strings = strings,
            onDismiss = { showCongregantDialog = false },
            onSave = { nameEn, nameHe, hebTitle, phone, notes ->
                onSaveCongregant(editingCongregant, nameEn, nameHe, hebTitle, phone, notes)
                showCongregantDialog = false
            }
        )
    }

    // Add / Edit Aliyah / Pledge Dialog
    val target = pledgeDialogTarget
    if (target != null) {
        PledgeEditorDialog(
            congregantName = target.displayName(lang),
            existing = editingPledge,
            strings = strings,
            onDismiss = { pledgeDialogTarget = null },
            onSave = { type, honor, amountText, dedication, isPaid ->
                onSavePledge(
                    editingPledge,
                    target.id,
                    type,
                    honor,
                    amountText,
                    dedication,
                    isPaid
                )
                pledgeDialogTarget = null
            }
        )
    }
}

@Composable
private fun TotalStatColumn(
    label: String,
    value: String,
    valueColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFFD5DFEC)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor
        )
    }
}

@Composable
private fun CongregantSummaryCard(
    summary: CongregantSummary,
    language: AppLanguage,
    strings: AppStrings,
    onTap: () -> Unit,
    onQuickAdd: () -> Unit
) {
    val extras = LocalSanctuaryColors.current
    val name = summary.congregant.displayName(language)
    val initial = name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val hasOpen = summary.totalOpenCents > 0L

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extras.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onTap)
            .testTag("congregant_card_${summary.congregant.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (summary.congregant.hebrewTitle.isNotBlank()) {
                    Text(
                        text = summary.congregant.hebrewTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${summary.entryCount} ${strings.aliyotCountSuffix}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (summary.totalPledgedCents > 0L) {
                        StatusPill(
                            text = if (hasOpen) {
                                "${strings.statusOpen}: ${formatCurrencyCents(summary.totalOpenCents)}"
                            } else {
                                "${strings.statusPaid}: ${formatCurrencyCents(summary.totalPaidCents)}"
                            },
                            isPaid = !hasOpen
                        )
                    }
                }
            }

            IconButton(
                onClick = onQuickAdd,
                modifier = Modifier.testTag("quick_add_pledge_${summary.congregant.id}")
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(extras.goldContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = strings.addAliyahPledge,
                        tint = extras.goldAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CongregantDetailSheet(
    summary: CongregantSummary,
    language: AppLanguage,
    strings: AppStrings,
    onAddEntry: () -> Unit,
    onEditCongregant: () -> Unit,
    onDeleteCongregant: () -> Unit,
    onEditPledge: (PledgeEntity) -> Unit,
    onTogglePaid: (PledgeEntity) -> Unit,
    onDeletePledge: (PledgeEntity) -> Unit
) {
    val extras = LocalSanctuaryColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.congregant.displayName(language),
                    style = MaterialTheme.typography.headlineLarge
                )
                if (summary.congregant.hebrewTitle.isNotBlank()) {
                    Text(
                        text = summary.congregant.hebrewTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row {
                IconButton(onClick = onEditCongregant) {
                    Icon(Icons.Rounded.Edit, contentDescription = strings.edit)
                }
                IconButton(onClick = onDeleteCongregant) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = strings.delete,
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        // Mini Totals Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MiniTotalBox(strings.totalPledged, formatCurrencyCents(summary.totalPledgedCents), Modifier.weight(1f))
            MiniTotalBox(strings.totalPaid, formatCurrencyCents(summary.totalPaidCents), Modifier.weight(1f), extras.paidText)
            MiniTotalBox(strings.totalOpen, formatCurrencyCents(summary.totalOpenCents), Modifier.weight(1f), extras.openText)
        }

        Button(
            onClick = onAddEntry,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("sheet_add_aliyah_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.addAliyahPledge)
        }

        HorizontalDivider()
        Text(strings.historyTitle, style = MaterialTheme.typography.titleMedium)

        if (summary.pledges.isEmpty()) {
            Text(
                text = strings.noPledgesYet,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else {
            summary.pledges.forEach { pledge ->
                val typeEnum = runCatching { EntryType.valueOf(pledge.type) }.getOrDefault(EntryType.ALIYAH)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, extras.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pledge.aliyahLabel.ifBlank { strings.entryTypeLabelFn(typeEnum) },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${strings.entryTypeLabelFn(typeEnum)} • ${pledge.parasha.ifBlank { "" }} • ${formatShortDate(pledge.createdAt, language)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = formatCurrencyCents(pledge.amountCents),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (pledge.dedication.isNotBlank()) {
                            Text(
                                text = pledge.dedication,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StatusPill(
                                text = if (pledge.isPaid) strings.statusPaid else strings.statusOpen,
                                isPaid = pledge.isPaid
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = { onTogglePaid(pledge) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (pledge.isPaid) strings.markOpen else strings.markPaid)
                                }
                                IconButton(onClick = { onEditPledge(pledge) }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = strings.edit, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeletePledge(pledge) }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = strings.delete,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun MiniTotalBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = valueColor
            )
        }
    }
}

@Composable
private fun CongregantEditorDialog(
    existing: CongregantEntity?,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    var nameEn by remember(existing) { mutableStateOf(existing?.nameEn.orEmpty()) }
    var nameHe by remember(existing) { mutableStateOf(existing?.nameHe.orEmpty()) }
    var hebTitle by remember(existing) { mutableStateOf(existing?.hebrewTitle.orEmpty()) }
    var phone by remember(existing) { mutableStateOf(existing?.phone.orEmpty()) }
    var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (existing == null) strings.addCongregant else strings.editCongregant)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = nameEn,
                    onValueChange = { nameEn = it },
                    label = { Text(strings.nameEnLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nameHe,
                    onValueChange = { nameHe = it },
                    label = { Text(strings.nameHeLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hebTitle,
                    onValueChange = { hebTitle = it },
                    label = { Text(strings.hebrewTitleLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(strings.phoneLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(strings.notesLabel) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(strings.cancel)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(nameEn, nameHe, hebTitle, phone, notes) },
                enabled = nameEn.isNotBlank() || nameHe.isNotBlank(),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(strings.save)
            }
        }
    )
}

@Composable
private fun PledgeEditorDialog(
    congregantName: String,
    existing: PledgeEntity?,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (EntryType, String, String, String, Boolean) -> Unit
) {
    var type by remember(existing) {
        mutableStateOf(
            runCatching { EntryType.valueOf(existing?.type ?: EntryType.ALIYAH.name) }
                .getOrDefault(EntryType.ALIYAH)
        )
    }
    var honor by remember(existing) { mutableStateOf(existing?.aliyahLabel.orEmpty()) }
    var amountText by remember(existing) {
        mutableStateOf(
            if (existing != null && existing.amountCents > 0) {
                if (existing.amountCents % 100L == 0L) (existing.amountCents / 100L).toString()
                else String.format("%.2f", existing.amountCents / 100.0)
            } else "52"
        )
    }
    var dedication by remember(existing) { mutableStateOf(existing?.dedication.orEmpty()) }
    var isPaid by remember(existing) { mutableStateOf(existing?.isPaid ?: false) }

    val presetAmounts = listOf("18", "36", "52", "72", "108", "180", "260")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(strings.addAliyahPledge)
                Text(
                    text = congregantName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(strings.entryTypeLabel, style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    EntryType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(strings.entryTypeLabelFn(t)) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = honor,
                    onValueChange = { honor = it },
                    label = { Text(strings.aliyahHonorLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    strings.aliyahOptions.take(8).forEach { opt ->
                        FilterChip(
                            selected = honor == opt,
                            onClick = { honor = opt },
                            label = { Text(opt) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(strings.amountLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    presetAmounts.forEach { amt ->
                        FilterChip(
                            selected = amountText == amt,
                            onClick = { amountText = amt },
                            label = { Text("$$amt") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = dedication,
                    onValueChange = { dedication = it },
                    label = { Text(strings.dedicationLabel) },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isPaid) strings.statusPaid else strings.statusOpen,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Switch(checked = isPaid, onCheckedChange = { isPaid = it })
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
                onClick = { onSave(type, honor, amountText, dedication, isPaid) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("save_pledge_button")
            ) {
                Text(strings.save)
            }
        }
    )
}
