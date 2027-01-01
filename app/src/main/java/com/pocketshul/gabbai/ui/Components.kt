package com.pocketshul.gabbai.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pocketshul.gabbai.R
import com.pocketshul.gabbai.design.CardStyle

/** Plays a short vibration, unless switched off in settings. */
val LocalHaptic = staticCompositionLocalOf<() -> Unit> { {} }

@Composable
fun Glyph(@DrawableRes icon: Int, label: String? = null, modifier: Modifier = Modifier, tint: Color = LocalColors.current.accent, size: Int = 24) {
    Icon(painterResource(icon), label, modifier.size(size.dp), tint)
}

@Composable
fun IconAction(@DrawableRes icon: Int, label: String, modifier: Modifier = Modifier, tint: Color = LocalColors.current.accent, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(onClick, modifier.size(48.dp), enabled = enabled) { Glyph(icon, label, tint = if (enabled) tint else LocalColors.current.muted.copy(alpha = 0.4f)) }
}

// ---- Surfaces -----------------------------------------------------------------------------------------------------

@Composable
fun ShulCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, padded: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val colors = LocalColors.current
    val spec = LocalSpec.current
    val shape = MaterialTheme.shapes.large
    val radius = spec.cornerRadius
    val style = when (spec.cardStyle) {
        CardStyle.ORNATE -> Modifier
            .border(1.dp, colors.accent.copy(alpha = 0.55f), shape)
            .drawWithContent {
                drawContent()
                val inset = 4.dp.toPx()
                val r = (radius.dp.toPx() - inset).coerceAtLeast(0f)
                drawRoundRect(
                    colors.accent.copy(alpha = 0.22f), Offset(inset, inset), Size(size.width - inset * 2, size.height - inset * 2), CornerRadius(r, r), Stroke(1.dp.toPx()),
                )
            }
        CardStyle.OUTLINED -> Modifier.border(1.dp, colors.border, shape)
        CardStyle.FILLED -> Modifier
        CardStyle.ELEVATED -> if (colors.palette.isDark) Modifier.border(1.dp, colors.border, shape) else Modifier.shadow(3.dp, shape)
    }
    Column(
        modifier.fillMaxWidth().then(style).clip(shape)
            .background(if (spec.cardStyle == CardStyle.FILLED) colors.surfaceVariant else colors.surface)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .then(if (padded) Modifier.padding(horizontal = gap(18), vertical = gap(16)) else Modifier),
        content = content,
    )
}

/** The colored band with the title at the top of every page. */
@Composable
fun TopBand(title: String, onBack: (() -> Unit)?, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    val colors = LocalColors.current
    HeroBackground(Modifier.fillMaxWidth(), picture = false) {
        Row(
            Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) IconAction(R.drawable.ic_arrow_back, T.back(), tint = colors.onHero, onClick = onBack) else Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(title, Modifier.semantics { heading() }, color = colors.heroAccent, style = MaterialTheme.typography.headlineMedium)
                if (subtitle != null) Text(subtitle, color = colors.onHero, style = MaterialTheme.typography.bodySmall)
            }
            actions()
        }
    }
}

/** A scrolling page under a [TopBand]. Content stays at a comfortable width on tablets. */
@Composable
fun Page(
    title: String,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    top: @Composable ColumnScope.() -> Unit = {},
    action: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(LocalColors.current.background)) {
        TopBand(title, onBack, subtitle, actions)
        Column(
            Modifier.weight(1f).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = MAX_WIDTH).fillMaxWidth(), content = top)
            Box(Modifier.weight(1f).widthIn(max = MAX_WIDTH).fillMaxWidth()) {
                LazyColumn(
                    Modifier.fillMaxSize(), state,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = gap(16), bottom = if (action != null) 96.dp else 24.dp),
                    verticalArrangement = Arrangement.spacedBy(gap(12)), content = content,
                )
                if (action != null) Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) { action() }
            }
            if (footer != null) Box(Modifier.widthIn(max = MAX_WIDTH).fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) { footer() }
        }
    }
}

val MAX_WIDTH = 760.dp

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(top = gap(6)), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f).semantics { heading() }, color = LocalColors.current.text, style = MaterialTheme.typography.headlineSmall)
        action()
    }
}

@Composable
fun Note(text: String, modifier: Modifier = Modifier, color: Color = LocalColors.current.muted) {
    Text(text, modifier, color = color, style = MaterialTheme.typography.bodyMedium)
}

@Composable
fun Divider(modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().padding(vertical = gap(6)).background(LocalColors.current.border).sizeIn(minHeight = 1.dp, maxHeight = 1.dp))

@Composable
fun Tag(text: String, container: Color = LocalColors.current.accentContainer, content: Color = LocalColors.current.onAccentContainer, modifier: Modifier = Modifier) {
    Text(text, modifier.clip(RoundedCornerShape(50)).background(container).padding(horizontal = 10.dp, vertical = 3.dp), color = content, style = MaterialTheme.typography.labelSmall)
}

// ---- Buttons ------------------------------------------------------------------------------------------------------

@Composable
fun MainButton(text: String, modifier: Modifier = Modifier, icon: Int? = null, enabled: Boolean = true, danger: Boolean = false, onHero: Boolean = false, onClick: () -> Unit) {
    val colors = LocalColors.current
    val haptic = LocalHaptic.current
    Button(
        { haptic(); onClick() }, modifier.heightIn(min = 50.dp), enabled, MaterialTheme.shapes.medium,
        ButtonDefaults.buttonColors(
            containerColor = if (danger) colors.error else if (onHero) colors.heroAccent else colors.primary,
            contentColor = if (danger) colors.onError else if (onHero) colors.hero else colors.onPrimary,
            disabledContainerColor = colors.surfaceVariant, disabledContentColor = colors.muted,
        ),
    ) { ButtonContent(text, icon) }
}

@Composable
fun SideButton(text: String, modifier: Modifier = Modifier, icon: Int? = null, enabled: Boolean = true, color: Color = LocalColors.current.text, onClick: () -> Unit) {
    OutlinedButton(
        onClick, modifier.heightIn(min = 50.dp), enabled, MaterialTheme.shapes.medium, ButtonDefaults.outlinedButtonColors(contentColor = color),
        border = BorderStroke(1.dp, if (enabled) LocalColors.current.accent.copy(alpha = 0.7f) else LocalColors.current.border),
    ) { ButtonContent(text, icon) }
}

@Composable
private fun ButtonContent(text: String, icon: Int?) {
    if (icon != null) {
        Icon(painterResource(icon), null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
    }
    Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
}

@Composable
fun LinkButton(text: String, modifier: Modifier = Modifier, color: Color = LocalColors.current.accent, onClick: () -> Unit) {
    TextButton(onClick, modifier.heightIn(min = 48.dp)) { Text(text, color = color, style = MaterialTheme.typography.labelLarge) }
}

@Composable
fun FloatingAction(text: String, icon: Int = R.drawable.ic_add, onClick: () -> Unit) {
    MainButton(text, Modifier.shadow(6.dp, MaterialTheme.shapes.medium).heightIn(min = 56.dp), icon, onClick = onClick)
}

// ---- Rows ---------------------------------------------------------------------------------------------------------

@Composable
fun ItemRow(
    title: String, modifier: Modifier = Modifier, subtitle: String? = null, icon: Int? = null, onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = { if (onClick != null) Glyph(R.drawable.ic_chevron_right, tint = LocalColors.current.muted) },
) {
    Row(
        modifier.fillMaxWidth().then(if (onClick != null) Modifier.clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = 52.dp).padding(vertical = gap(6)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            IconBadge(icon)
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = LocalColors.current.text, style = MaterialTheme.typography.titleMedium)
            if (!subtitle.isNullOrBlank()) Note(subtitle)
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

@Composable
fun IconBadge(icon: Int, modifier: Modifier = Modifier, size: Int = 40) {
    Box(modifier.size(size.dp).clip(CircleShape).background(LocalColors.current.accentContainer), Alignment.Center) {
        Glyph(icon, tint = LocalColors.current.onAccentContainer, size = size * 11 / 20)
    }
}

@Composable
fun SwitchRow(title: String, checked: Boolean, modifier: Modifier = Modifier, subtitle: String? = null, icon: Int? = null, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val colors = LocalColors.current
    val haptic = LocalHaptic.current
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).toggleable(checked, enabled, Role.Switch) { haptic(); onChange(it) }.heightIn(min = 52.dp).padding(vertical = gap(6)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            IconBadge(icon)
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.text, style = MaterialTheme.typography.titleMedium)
            if (!subtitle.isNullOrBlank()) Note(subtitle)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked, null, enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onPrimary, checkedTrackColor = colors.primary, uncheckedThumbColor = colors.muted, uncheckedTrackColor = colors.surfaceVariant, uncheckedBorderColor = colors.muted,
            ),
        )
    }
}

/** A labelled set of choices shown as chips, so every option is visible at once. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Options(title: String?, options: List<T>, selected: T?, label: @Composable (T) -> String, modifier: Modifier = Modifier, subtitle: String? = null, onSelect: (T) -> Unit) {
    Column(modifier.fillMaxWidth().padding(vertical = gap(4))) {
        if (title != null) Text(title, color = LocalColors.current.text, style = MaterialTheme.typography.titleMedium)
        if (subtitle != null) Note(subtitle)
        if (title != null) Spacer(Modifier.size(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { option -> Choice(label(option), option == selected, Role.RadioButton) { onSelect(option) } }
        }
    }
}

@Composable
fun Choice(text: String, selected: Boolean, role: Role = Role.Checkbox, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LocalColors.current
    val haptic = LocalHaptic.current
    // The chip is drawn 40 dp tall inside a 48 dp touch area.
    Box(
        modifier.heightIn(min = 48.dp).then(
            if (role == Role.Checkbox) Modifier.toggleable(selected, role = role) { haptic(); onClick() } else Modifier.selectable(selected, role = role) { haptic(); onClick() },
        ),
        Alignment.Center,
    ) {
        Row(
            Modifier.padding(vertical = 3.dp).heightIn(min = 40.dp).clip(MaterialTheme.shapes.medium).background(if (selected) colors.primary else colors.surface)
                .border(1.dp, if (selected) colors.primary else colors.border, MaterialTheme.shapes.medium).padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selected && role == Role.Checkbox) {
                Glyph(R.drawable.ic_check, tint = colors.onPrimary, size = 18)
                Spacer(Modifier.width(6.dp))
            }
            Text(text, color = if (selected) colors.onPrimary else colors.text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun Stepper(title: String, value: Int, text: String, range: IntRange, modifier: Modifier = Modifier, step: Int = 1, subtitle: String? = null, onChange: (Int) -> Unit) {
    val haptic = LocalHaptic.current
    Row(modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = gap(4)), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = LocalColors.current.text, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) Note(subtitle)
        }
        IconAction(R.drawable.ic_remove, "${T.decrease()}: $title", enabled = value > range.first) { haptic(); onChange((value - step).coerceIn(range)) }
        Text(text, Modifier.widthIn(min = 64.dp), color = LocalColors.current.text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        IconAction(R.drawable.ic_add, "${T.increase()}: $title", enabled = value < range.last) { haptic(); onChange((value + step).coerceIn(range)) }
    }
}

/** Equal-width tabs inside a page. */
@Composable
fun <T> Segments(options: List<T>, selected: T, label: @Composable (T) -> String, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    val colors = LocalColors.current
    Row(modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(colors.surfaceVariant).padding(4.dp)) {
        options.forEach { option ->
            val on = option == selected
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(MaterialTheme.shapes.small).background(if (on) colors.primary else Color.Transparent)
                    .selectable(on, role = Role.Tab) { onSelect(option) }.padding(horizontal = 4.dp, vertical = 6.dp),
                Alignment.Center,
            ) {
                Text(label(option), color = if (on) colors.onPrimary else colors.text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

// ---- Input --------------------------------------------------------------------------------------------------------

@Composable
fun Field(
    value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, error: String? = null, hint: String? = null, lines: Int = 1,
    keyboard: KeyboardType = KeyboardType.Text, icon: Int? = null, limit: Int = 200, ltr: Boolean = keyboard != KeyboardType.Text, trailing: (@Composable () -> Unit)? = null,
) {
    OutlinedTextField(
        value, { if (it.length <= limit) onChange(it) }, modifier.fillMaxWidth(), label = { Text(label) }, isError = error != null,
        supportingText = (error ?: hint)?.let { { Text(it) } }, singleLine = lines == 1, minLines = lines, shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard), textStyle = MaterialTheme.typography.bodyLarge.let { if (ltr) it.copy(textDirection = TextDirection.Ltr, textAlign = if (LocalFormat.current.hebrew) TextAlign.Right else TextAlign.Left) else it },
        leadingIcon = icon?.let { { Glyph(it) } }, trailingIcon = trailing,
    )
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier) {
    Field(value, onChange, label, modifier, icon = R.drawable.ic_search, trailing = if (value.isEmpty()) null else { { IconAction(R.drawable.ic_close, T.clear()) { onChange("") } } })
}

// ---- Dialogs ------------------------------------------------------------------------------------------------------

/** A dialog window starts with the device's text size, so the app's own is handed over explicitly. */
@Composable
fun ShulDialog(onDismiss: () -> Unit, title: String?, buttons: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    val density = LocalDensity.current
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        CompositionLocalProvider(LocalDensity provides density) {
            Surface(Modifier.padding(20.dp).widthIn(max = 480.dp).fillMaxWidth(), MaterialTheme.shapes.extraLarge, LocalColors.current.surface, LocalColors.current.text) {
                Column(Modifier.padding(22.dp)) {
                    if (title != null) {
                        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.size(10.dp))
                    }
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).animateContentSize(), content = content)
                    Spacer(Modifier.size(14.dp))
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.End), Alignment.CenterVertically, buttons)
                }
            }
        }
    }
}

@Composable
fun Confirm(title: String, body: String, action: String, onDismiss: () -> Unit, danger: Boolean = true, onConfirm: () -> Unit) {
    ShulDialog(onDismiss, title, buttons = {
        LinkButton(T.cancel(), color = LocalColors.current.text, onClick = onDismiss)
        MainButton(action, danger = danger) { onDismiss(); onConfirm() }
    }) { Note(body) }
}

/** Back for forms: asks before throwing away unsaved changes. */
@Composable
fun rememberGuardedBack(dirty: Boolean): () -> Unit {
    val nav = LocalNav.current
    var asking by rememberSaveable { mutableStateOf(false) }
    BackHandler(dirty) { asking = true }
    if (asking) {
        ShulDialog({ asking = false }, T.discardTitle(), buttons = {
            LinkButton(T.discard(), color = LocalColors.current.error) { asking = false; nav.back() }
            MainButton(T.keepEditing()) { asking = false }
        }) { Note(T.discardBody()) }
    }
    return { if (dirty) asking = true else nav.back() }
}

// ---- States -------------------------------------------------------------------------------------------------------

@Composable
fun EmptyState(icon: Int, title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 12.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
        IconBadge(icon, size = 72)
        Text(title, Modifier.semantics { heading() }, color = LocalColors.current.text, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(body, Modifier.widthIn(max = 420.dp), color = LocalColors.current.muted, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        if (action != null) action()
    }
}

@Composable
fun Loading(modifier: Modifier = Modifier) {
    val label = T.loading()
    Box(modifier.fillMaxWidth().padding(40.dp), Alignment.Center) {
        CircularProgressIndicator(Modifier.semantics { contentDescription = label }, color = LocalColors.current.accent)
    }
}
