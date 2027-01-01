package com.pocketshul.gabbai.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pocketshul.gabbai.R
import com.pocketshul.gabbai.core.Anchor
import com.pocketshul.gabbai.core.Tr
import com.pocketshul.gabbai.data.BackupCodec
import com.pocketshul.gabbai.data.ThemeFile
import com.pocketshul.gabbai.design.BuiltInThemes
import com.pocketshul.gabbai.design.CardStyle
import com.pocketshul.gabbai.design.FontChoice
import com.pocketshul.gabbai.design.HeaderArt
import com.pocketshul.gabbai.design.Spacing
import com.pocketshul.gabbai.design.Surface
import com.pocketshul.gabbai.design.ThemeMode
import com.pocketshul.gabbai.design.ThemeSpec
import com.pocketshul.gabbai.design.Tone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/** A working miniature of the home screen in the given design. */
@Composable
fun ThemePreview(spec: ThemeSpec, dark: Boolean, modifier: Modifier = Modifier, highContrast: Boolean = false, width: Int = 300, height: Int = 410) {
    val format = LocalFormat.current
    val calendar = LocalBoard.current.calendar
    val now = currentTime()
    BoxWithConstraints(modifier.aspectRatio(width.toFloat() / height).clip(MaterialTheme.shapes.medium)) {
        Miniature(maxWidth.value / width) {
            ShulTheme(spec, dark, highContrast, format) {
                val colors = LocalColors.current
                Column(Modifier.requiredSize(width.dp, height.dp).background(colors.background)) {
                    HeroBackground(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Logo(32.dp, Modifier.padding(end = 8.dp))
                                Text(T.appName(), color = colors.onHero, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            }
                            Gap(18)
                            Text(calendar?.hebrewDate(now)?.let { format.hebrewDate(it, false) } ?: T.shabbatShalom(), color = colors.heroAccent, style = MaterialTheme.typography.displaySmall, maxLines = 1)
                            Text(calendar?.reading(now)?.let { "${T.parashat()} ${it.second.name(format.hebrew)}" } ?: T.sample(), color = colors.onHero, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                        }
                    }
                    Column(Modifier.padding(gap(14)), Arrangement.spacedBy(gap(10))) {
                        ShulCard {
                            CardTitle(T.candles(), R.drawable.ic_local_fire_department)
                            val lighting = calendar?.nextLighting(now)
                            TimeRow(lighting?.forDate?.let { format.weekday(it.minusDays(1)) } ?: format.weekday(java.time.LocalDate.of(2027, 1, 1)), lighting?.let { format.zman(Anchor.CANDLES, it.time, calendar.place.zone) } ?: format.minuteOfDay(1100), strong = true)
                        }
                        ShulCard { Text(T.sample(), color = colors.text, style = MaterialTheme.typography.titleMedium, maxLines = 1) }
                        Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(colors.primary).padding(12.dp), Alignment.Center) { Text(T.enterShabbatMode(), color = colors.onPrimary, style = MaterialTheme.typography.labelLarge, maxLines = 1) }
                    }
                }
            }
        }
    }
}

@Composable
fun ThemeTile(spec: ThemeSpec, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LocalColors.current
    val design = currentSettings.design
    val title = spec.title(LocalFormat.current.hebrew)
    Column(
        modifier.clip(MaterialTheme.shapes.large).clickable(role = Role.Button, onClick = onClick).clearAndSetSemantics { contentDescription = title; selected = active }.padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ThemePreview(spec, design.isDark(spec), Modifier.fillMaxWidth().border(BorderStroke(if (active) 3.dp else 1.dp, if (active) colors.accent else colors.border), MaterialTheme.shapes.medium), design.highContrast)
        Row(Modifier.heightIn(min = 44.dp).padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (active) Glyph(R.drawable.ic_check, size = 18)
            Text(title, Modifier.padding(horizontal = 4.dp), color = colors.text, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

fun LazyListScope.themeGrid(themes: List<ThemeSpec>, columns: Int, active: String, key: String, onOpen: (ThemeSpec) -> Unit) {
    items(themes.chunked(columns), key = { row -> key + row.first().id }) { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { spec -> ThemeTile(spec, spec.id == active, Modifier.weight(1f)) { onOpen(spec) } }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

private fun newId() = "my_" + UUID.randomUUID().toString().take(8)

/** A personal copy of [spec] under a new name. */
private fun copyOf(spec: ThemeSpec): ThemeSpec = spec.copy(id = newId(), name = "${T.copyOf.en} ${spec.name}".take(ThemeSpec.MAX_NAME), nameHe = "${spec.nameHe.ifBlank { spec.name }} ${T.copyOf.he.removeSuffix(":")}".take(ThemeSpec.MAX_NAME))

@Composable
fun DesignScreen() {
    val nav = LocalNav.current
    val model = LocalModel.current
    val format = LocalFormat.current
    val design = currentSettings.design
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) model.run(T.themeSaved) {
            val file = withContext(Dispatchers.Default) { BackupCodec.decodeTheme(model.read(uri, BackupCodec.MAX_BYTES).decodeToString()) }
            withContext(Dispatchers.IO) { model.repository.images.restore(file.images) }
            val theme = file.theme.copy(id = newId())
            model.repository.update { it.copy(design = it.design.withSaved(theme)) }
            nav.open(Screen.Theme(theme.id))
        }
    }
    val columns = if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600) 3 else 2
    val active = design.theme(Surface.APP).id
    Page(T.design(), nav::back) {
        item {
            ShulCard {
                Options(T.lightOrDark(), ThemeMode.entries, design.mode, { it.title() }) { mode -> model.design { it.copy(mode = mode) } }
                Text("${T.textSize()} · ${(design.textScale * 100).toInt()}%", color = LocalColors.current.text, style = MaterialTheme.typography.titleMedium)
                var scale by remember(design.textScale) { mutableFloatStateOf(design.textScale) }
                androidx.compose.material3.Slider(
                    scale, { scale = it }, Modifier.semantics { contentDescription = T.textSize[format.hebrew] }, valueRange = 0.85f..1.5f, steps = 12,
                    onValueChangeFinished = { model.design { it.copy(textScale = Math.round(scale * 20) / 20f) } },
                )
                SwitchRow(T.highContrast(), design.highContrast, subtitle = T.highContrastBody()) { on -> model.design { it.copy(highContrast = on) } }
            }
        }
        item {
            ShulCard {
                Text(PER_SCREEN(), color = LocalColors.current.text, style = MaterialTheme.typography.titleMedium)
                Surface.entries.forEach { surface ->
                    val own = design.themes[surface] != null
                    ItemRow(
                        surface.title(), subtitle = if (own) design.theme(surface).title(format.hebrew) else "${T.sameAsApp()} · ${design.theme(surface).title(format.hebrew)}", icon = surfaceIcon(surface),
                        onClick = { nav.open(Screen.Theme(design.theme(surface).id)) },
                    )
                }
            }
        }
        item { SectionTitle(T.myThemes()) }
        if (design.custom.isNotEmpty()) themeGrid(design.custom, columns, active, "my") { nav.open(Screen.Theme(it.id)) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MainButton(T.newTheme(), Modifier.weight(1f), R.drawable.ic_palette) {
                    val spec = copyOf(design.theme(Surface.APP))
                    model.run { model.repository.update { it.copy(design = it.design.withSaved(spec)) }; nav.open(Screen.EditTheme(spec.id)) }
                }
                SideButton(T.importTheme(), Modifier.weight(1f), R.drawable.ic_download) { runCatching { import.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }.onFailure { model.say(T.failed) } }
            }
        }
        item { SectionTitle(T.themes()) }
        themeGrid(BuiltInThemes.all, columns, active, "built") { nav.open(Screen.Theme(it.id)) }
    }
}

private val PER_SCREEN = Tr("A theme for every screen", "עיצוב לכל מסך")

private fun surfaceIcon(surface: Surface) = when (surface) {
    Surface.APP -> R.drawable.ic_palette
    Surface.HOME -> R.drawable.ic_home
    Surface.SHABBAT -> R.drawable.ic_nights_stay
    Surface.TV -> R.drawable.ic_tv
}

/** One theme: a large live preview, and where to use it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeScreen(id: String) {
    val nav = LocalNav.current
    val model = LocalModel.current
    val format = LocalFormat.current
    val design = currentSettings.design
    val spec = design.allThemes.firstOrNull { it.id == id }
    if (spec == null) { Page(T.design(), nav::back) { item { Loading() } }; return }
    var dark by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) model.run(T.exported) {
            val text = withContext(Dispatchers.IO) { BackupCodec.encodeTheme(ThemeFile(theme = spec, images = model.repository.images.export(spec.images))) }
            model.write(uri, text.encodeToByteArray())
        }
    }
    Page(spec.title(format.hebrew), nav::back, actions = {
        if (!spec.isBuiltIn) IconAction(R.drawable.ic_delete, T.delete(), tint = LocalColors.current.onHero) { deleting = true }
    }, footer = {
        MainButton(T.applyTheme(), Modifier.fillMaxWidth(), R.drawable.ic_check, enabled = design.theme(Surface.APP).id != id) { model.design { it.withTheme(Surface.APP, id) }; model.say(T.themeSaved) }
    }) {
        item {
            val shown = dark ?: design.isDark(spec)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ThemePreview(spec, shown, Modifier.widthIn(max = 380.dp).fillMaxWidth(0.86f).border(1.dp, LocalColors.current.border, MaterialTheme.shapes.medium), design.highContrast)
                Segments(listOf(false, true), shown, { if (it) ThemeMode.DARK.title() else ThemeMode.LIGHT.title() }) { dark = it }
            }
        }
        item {
            ShulCard {
                Text(T.useFor(), color = LocalColors.current.text, style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface.entries.forEach { surface ->
                        val used = design.themes[surface] == id
                        Choice(surface.title(), used) { if (!used) model.design { it.withTheme(surface, id) } else if (surface != Surface.APP) model.design { it.withTheme(surface, null) } }
                    }
                }
            }
        }
        item {
            ShulCard {
                if (!spec.isBuiltIn) ItemRow(T.edit(), icon = R.drawable.ic_edit, onClick = { nav.open(Screen.EditTheme(id)) })
                ItemRow(T.duplicate(), icon = R.drawable.ic_content_copy, onClick = {
                    val copy = copyOf(spec)
                    model.run { model.repository.update { it.copy(design = it.design.withSaved(copy)) }; nav.open(Screen.EditTheme(copy.id)) }
                })
                ItemRow(T.exportTheme(), icon = R.drawable.ic_upload, onClick = { runCatching { export.launch("${spec.name.filter { it.isLetterOrDigit() || it == ' ' }.trim().replace(' ', '-').ifBlank { "theme" }}.json") }.onFailure { model.say(T.failed) } })
            }
        }
    }
    if (deleting) Confirm(T.deleteTheme(), T.deleteThemeBody(), T.delete(), { deleting = false }) { nav.back(); model.design { it.without(id) } }
}

// ---- Builder ------------------------------------------------------------------------------------------------------

@Composable
fun EditThemeScreen(id: String) {
    val nav = LocalNav.current
    val model = LocalModel.current
    val design = currentSettings.design
    val stored = design.custom.firstOrNull { it.id == id }
    if (stored == null) { Page(T.newTheme(), nav::back) { item { Loading() } }; return }
    var spec by rememberDraft(id) { stored }
    val back = rememberGuardedBack(spec != stored)
    var coloring by rememberSaveable { mutableStateOf<Int?>(null) }
    val dark = design.isDark(spec)
    Page(
        spec.title(LocalFormat.current.hebrew), back,
        top = {
            // The preview stays in view while everything below it is being changed.
            Box(Modifier.fillMaxWidth().padding(top = 12.dp), Alignment.Center) {
                Row(Modifier.padding(horizontal = 16.dp).widthIn(max = 460.dp), Arrangement.spacedBy(10.dp)) {
                    listOf(false, true).forEach { ThemePreview(spec, it, Modifier.weight(1f).border(if (it == dark) 2.dp else 1.dp, if (it == dark) LocalColors.current.accent else LocalColors.current.border, MaterialTheme.shapes.medium), height = 330) }
                }
            }
        },
        footer = { MainButton(T.save(), Modifier.fillMaxWidth(), enabled = spec.name.isNotBlank() || spec.nameHe.isNotBlank()) { val clean = spec.copy(name = spec.name.ifBlank { spec.nameHe }).sanitized(); model.design { it.withSaved(clean) }; model.say(T.themeSaved); nav.back() } },
    ) {
        item {
            ShulCard {
                listOf(T.primaryColor to spec.primary, T.accentColor to spec.accent, T.backgroundColor to spec.background).forEachIndexed { i, (name, color) ->
                    ItemRow(name(), onClick = { coloring = i }) { Box(Modifier.size(44.dp).clip(MaterialTheme.shapes.small).background(color.color()).border(1.dp, LocalColors.current.border, MaterialTheme.shapes.small)) }
                }
                Note(T.readableNote())
                Options(T.designedFor(), Tone.entries, spec.tone, { it.title() }) { spec = spec.copy(tone = it) }
            }
        }
        item {
            ShulCard {
                Options(T.font(), FontChoice.entries, spec.font, { it.title() }) { spec = spec.copy(font = it) }
                Stepper(T.textSize(), (spec.textScale * 100).toInt(), "${Math.round(spec.textScale * 100)}%", 85..150, step = 5) { spec = spec.copy(textScale = it / 100f) }
                Options(T.spacing(), Spacing.entries, spec.spacing, { it.title() }) { spec = spec.copy(spacing = it) }
            }
        }
        item {
            ShulCard {
                Options(T.cardStyle(), CardStyle.entries, spec.cardStyle, { it.title() }) { spec = spec.copy(cardStyle = it) }
                Stepper(T.corners(), spec.cornerRadius, "${spec.cornerRadius}", ThemeSpec.RADIUS, step = 2) { spec = spec.copy(cornerRadius = it) }
            }
        }
        item {
            ShulCard {
                Options(T.headerPicture(), HeaderArt.entries, spec.header.takeIf { spec.headerImage == null }, { it.title() }) { spec = spec.copy(header = it, headerImage = null) }
                PictureRow(T.ownPicture(), spec.headerImage) { spec = spec.copy(headerImage = it) }
                PictureRow(T.logo(), spec.logoImage) { spec = spec.copy(logoImage = it) }
            }
        }
        item {
            ShulCard {
                Field(spec.name, { spec = spec.copy(name = it) }, T.themeName(), limit = ThemeSpec.MAX_NAME)
                Field(spec.nameHe, { spec = spec.copy(nameHe = it) }, T.themeNameHe(), limit = ThemeSpec.MAX_NAME)
            }
        }
    }
    coloring?.let { which ->
        val (name, color) = listOf(T.primaryColor to spec.primary, T.accentColor to spec.accent, T.backgroundColor to spec.background)[which]
        ColorDialog(name(), color, { coloring = null }) { spec = when (which) { 0 -> spec.copy(primary = it); 1 -> spec.copy(accent = it); else -> spec.copy(background = it) } }
    }
}

@Composable
private fun PictureRow(title: String, name: String?, onChange: (String?) -> Unit) {
    val model = LocalModel.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) model.run {
            val stored = withContext(Dispatchers.IO) { runCatching { model.repository.images.import(uri) }.getOrNull() }
            if (stored == null) model.say(T.pictureFailed) else onChange(stored)
        }
    }
    val image = storedImage(name)
    ItemRow(title, icon = if (image == null) R.drawable.ic_image else null, onClick = { runCatching { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }.onFailure { model.say(T.failed) } }) {
        if (image != null) {
            Image(image, null, Modifier.size(56.dp).clip(MaterialTheme.shapes.small), contentScale = ContentScale.Crop)
            Spacer(Modifier.width(4.dp))
            IconAction(R.drawable.ic_close, "${T.removePicture()}: $title") { onChange(null) }
        } else Glyph(R.drawable.ic_add, T.add())
    }
}
