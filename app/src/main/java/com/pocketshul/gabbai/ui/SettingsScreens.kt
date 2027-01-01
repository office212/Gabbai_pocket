package com.pocketshul.gabbai.ui

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketshul.gabbai.BuildConfig
import com.pocketshul.gabbai.R
import com.pocketshul.gabbai.core.AdarCustom
import com.pocketshul.gabbai.core.Anchor
import com.pocketshul.gabbai.core.AnchorRule
import com.pocketshul.gabbai.core.DayLength
import com.pocketshul.gabbai.core.Minhag
import com.pocketshul.gabbai.core.Nusach
import com.pocketshul.gabbai.core.Opinion
import com.pocketshul.gabbai.core.OpinionKind
import com.pocketshul.gabbai.core.RegionRule
import com.pocketshul.gabbai.core.Tr
import com.pocketshul.gabbai.data.Backup
import com.pocketshul.gabbai.data.BackupCodec
import com.pocketshul.gabbai.data.BoardLayout
import com.pocketshul.gabbai.data.DateStyle
import com.pocketshul.gabbai.data.HomeBlock
import com.pocketshul.gabbai.data.Language
import com.pocketshul.gabbai.data.Totals
import com.pocketshul.gabbai.data.TvLayout
import com.pocketshul.gabbai.design.Surface
import com.pocketshul.gabbai.glance.CandlesWidget
import com.pocketshul.gabbai.glance.NextPrayerWidget
import com.pocketshul.gabbai.glance.ShabbatWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun SettingsScreen() {
    val nav = LocalNav.current
    val format = LocalFormat.current
    val settings = currentSettings
    Page(T.settings()) {
        item {
            ShulCard {
                ItemRow(T.shul(), subtitle = settings.shul(format.hebrew), icon = R.drawable.ic_groups, onClick = { nav.open(Screen.Shul) })
                ItemRow(T.places(), subtitle = shulCalendar.place.displayName(format.hebrew), icon = R.drawable.ic_location_on, onClick = { nav.open(Screen.Places) })
                ItemRow(T.prayerSchedule(), subtitle = T.prayerScheduleBody(), icon = R.drawable.ic_schedule, onClick = { nav.open(Screen.Schedule) })
                ItemRow(T.minhag(), subtitle = T.minhagBody(), icon = R.drawable.ic_menu_book, onClick = { nav.open(Screen.Minhag) })
            }
        }
        item {
            ShulCard {
                ItemRow(T.design(), subtitle = settings.design.theme(Surface.APP).title(format.hebrew), icon = R.drawable.ic_palette, onClick = { nav.open(Screen.Design) })
                ItemRow(T.homeLayout(), subtitle = T.homeLayoutBody(), icon = R.drawable.ic_home, onClick = { nav.open(Screen.HomeLayout) })
                ItemRow(T.shabbatAndTv(), subtitle = T.shabbatAndTvBody(), icon = R.drawable.ic_nights_stay, onClick = { nav.open(Screen.ShabbatAndTv) })
                ItemRow(T.languageAndFormat(), subtitle = T.languageAndFormatBody(), icon = R.drawable.ic_language, onClick = { nav.open(Screen.Language) })
            }
        }
        item {
            ShulCard {
                ItemRow(T.reminders(), subtitle = T.remindersBody(), icon = R.drawable.ic_notifications, onClick = { nav.open(Screen.Reminders) })
                ItemRow(T.backup(), subtitle = "${T.lastBackup()}: ${if (settings.lastBackupAt == 0L) T.never() else format.civil(day(settings.lastBackupAt))}", icon = R.drawable.ic_download, onClick = { nav.open(Screen.Backup) })
                ItemRow(T.about(), subtitle = T.privacyTitle(), icon = R.drawable.ic_lock, onClick = { nav.open(Screen.About) })
            }
        }
    }
}

private fun day(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

@Composable
fun ShulSettingsScreen() {
    val nav = LocalNav.current
    val model = LocalModel.current
    val settings = currentSettings
    var en by rememberSaveable { mutableStateOf(settings.shulName) }
    var he by rememberSaveable { mutableStateOf(settings.shulNameHe) }
    val back = rememberGuardedBack(en != settings.shulName || he != settings.shulNameHe)
    Page(T.shul(), back, footer = { MainButton(T.save(), Modifier.fillMaxWidth()) { model.update { it.copy(shulName = en.trim(), shulNameHe = he.trim()) }; model.say(T.saved); nav.back() } }) {
        item {
            ShulCard {
                Field(en, { en = it }, T.shulName(), limit = 80)
                Field(he, { he = it }, T.shulNameHe(), limit = 80)
            }
        }
    }
}

// ---- Customs ------------------------------------------------------------------------------------------------------

@Composable
fun MinhagScreen() {
    val nav = LocalNav.current
    val model = LocalModel.current
    val format = LocalFormat.current
    val calendar = shulCalendar
    val minhag = calendar.minhag
    fun set(change: (Minhag) -> Minhag) = model.update { it.copy(minhag = change(it.minhag)) }
    var asking by rememberSaveable { mutableStateOf<Nusach?>(null) }
    val friday = calendar.restSpan(currentTime())
    val minutes = T.minutesShort()

    Page(T.minhag(), nav::back, calendar.place.displayName(format.hebrew)) {
        item {
            ShulCard { Options(T.nusach(), Nusach.entries, minhag.nusach, { T.nusach(it)() }) { if (it != minhag.nusach) asking = it } }
        }
        item {
            ShulCard {
                // The result in real times, updated while the opinions below are changed.
                CardTitle(format.spanTitle(friday, calendar), R.drawable.ic_local_fire_department)
                friday.lightings.take(1).forEach { TimeRow(T.candles(), format.zman(Anchor.CANDLES, it.time, calendar.place.zone), strong = true) }
                TimeRow(format.spanEnds(friday), format.zman(Anchor.SHABBAT_END, friday.end, calendar.place.zone), strong = true)
                Divider()
                Stepper(T.candleMinutes(), minhag.candleMinutes, "${minhag.candleMinutes} $minutes", 0..90) { n -> set { it.copy(candleMinutes = n) } }
                calendar.place.candleMinutes?.let { Note("${T.localCandles()}: $it $minutes") }
                OpinionEditor(T.shabbatEndOpinion(), minhag.shabbatEnd, evening = true) { o -> set { it.copy(shabbatEnd = o) } }
            }
        }
        item {
            ShulCard {
                OpinionEditor(T.nightfallOpinion(), minhag.nightfall, evening = true) { o -> set { it.copy(nightfall = o) } }
                OpinionEditor(T.dawnOpinion(), minhag.dawn, evening = false) { o -> set { it.copy(dawn = o) } }
                OpinionEditor(T.misheyakirOpinion(), minhag.misheyakir, evening = false) { o -> set { it.copy(misheyakir = o) } }
                Options(T.plagOpinion(), DayLength.entries, minhag.plagDay, { if (it == DayLength.GRA) T.gra() else T.mga() }) { d -> set { it.copy(plagDay = d) } }
                SwitchRow(T.useElevation(), minhag.useElevation, subtitle = "${T.useElevationBody()} · ${calendar.place.elevation.toInt()} m") { on -> set { it.copy(useElevation = on) } }
            }
        }
        item {
            ShulCard {
                RuleEditor(T.minchaRule(), minhag.mincha) { r -> set { it.copy(mincha = r) } }
                Divider()
                RuleEditor(T.fridayMinchaRule(), minhag.fridayMincha) { r -> set { it.copy(fridayMincha = r) } }
                Divider()
                RuleEditor(T.maarivRule(), minhag.maariv) { r -> set { it.copy(maariv = r) } }
                Divider()
                Options(T.roundTo(), listOf(1, 5, 10, 15), minhag.roundTo, { "$it $minutes" }) { n -> set { it.copy(roundTo = n) } }
            }
        }
        item {
            ShulCard {
                Options(T.holidaysBy(), RegionRule.entries, minhag.holidays, { region(it) }) { r -> set { it.copy(holidays = r) } }
                Options(T.parashaBy(), RegionRule.entries, minhag.parasha, { region(it) }) { r -> set { it.copy(parasha = r) } }
                Options(T.adarCustom(), AdarCustom.entries, minhag.adarYahrzeit, { if (it == AdarCustom.FIRST) T.adarFirst() else T.adarSecond() }) { a -> set { it.copy(adarYahrzeit = a) } }
                SwitchRow(T.modernHolidays(), minhag.modernHolidays) { on -> set { it.copy(modernHolidays = on) } }
            }
        }
        item { Note(T.accuracyBody()) }
    }
    asking?.let { nusach ->
        ShulDialog({ asking = null }, T.nusachChange(), buttons = {
            LinkButton(T.onlyName()) { set { it.copy(nusach = nusach) }; asking = null }
            MainButton(T.alsoOpinions()) {
                val usual = Minhag.defaultsFor(nusach)
                set { it.copy(nusach = nusach, shabbatEnd = usual.shabbatEnd, nightfall = usual.nightfall, dawn = usual.dawn, misheyakir = usual.misheyakir, adarYahrzeit = usual.adarYahrzeit) }
                asking = null
            }
        }) { Note(T.nusachChangeBody()) }
    }
}

@Composable
private fun region(rule: RegionRule): String = when (rule) {
    RegionRule.BY_LOCATION -> T.byLocation()
    RegionRule.ISRAEL -> T.israel()
    RegionRule.DIASPORA -> T.diaspora()
}

@Composable
private fun OpinionEditor(title: String, opinion: Opinion, evening: Boolean, onChange: (Opinion) -> Unit) {
    val degrees = opinion.kind == OpinionKind.DEGREES
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Options(title, OpinionKind.entries, opinion.kind, {
            when (it) { OpinionKind.MINUTES -> T.opinionMinutes(); OpinionKind.ZMANIYOT -> T.opinionZmaniyot(); OpinionKind.DEGREES -> T.opinionDegrees() }
        }) { kind ->
            if (kind != opinion.kind) onChange(Opinion(kind, if (kind == OpinionKind.DEGREES) (if (evening) 8.5 else 16.1) else if (degrees) (if (evening) 42.0 else 72.0) else opinion.value))
        }
        // Tenths of a degree, or whole minutes.
        val value = if (degrees) Math.round(opinion.value * 10).toInt() else Math.round(opinion.value).toInt()
        Stepper(
            if (evening) AFTER_SUNSET() else BEFORE_SUNRISE(), value, if (degrees) "%.1f°".format(java.util.Locale.ROOT, opinion.value) else "$value ${T.minutesShort()}", if (degrees) 30..260 else 5..120,
        ) { onChange(opinion.copy(value = if (degrees) it / 10.0 else it.toDouble())) }
    }
}

private val AFTER_SUNSET = Tr("After sunset", "אחרי השקיעה")
private val BEFORE_SUNRISE = Tr("Before sunrise", "לפני הזריחה")

@Composable
private fun RuleEditor(title: String, rule: AnchorRule, onChange: (AnchorRule) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    Text(title, color = LocalColors.current.accent, style = MaterialTheme.typography.titleMedium)
    AnchorFields(rule.anchor, rule.offset, { choosing = true }) { onChange(rule.copy(offset = it)) }
    if (choosing) AnchorDialog(rule.anchor, { choosing = false }, allowRules = false) { onChange(rule.copy(anchor = it)) }
}

// ---- Display ------------------------------------------------------------------------------------------------------

@Composable
fun HomeLayoutScreen() {
    val nav = LocalNav.current
    val model = LocalModel.current
    val blocks = currentSettings.design.homeBlocks
    fun set(list: List<HomeBlock>) = model.design { it.copy(home = list) }
    fun move(from: Int, to: Int) = set(blocks.toMutableList().apply { add(to, removeAt(from)) })
    Page(T.homeLayout(), nav::back, T.homeLayoutBody()) {
        items(blocks, key = { it.type }) { block ->
            val index = blocks.indexOf(block)
            ShulCard(Modifier.animateItem()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SwitchRow(block.type.title(), block.visible, Modifier.weight(1f)) { on -> set(blocks.map { if (it.type == block.type) it.copy(visible = on) else it }) }
                    IconAction(R.drawable.ic_arrow_upward, "${T.moveUp()}: ${block.type.title()}", enabled = index > 0) { move(index, index - 1) }
                    IconAction(R.drawable.ic_arrow_downward, "${T.moveDown()}: ${block.type.title()}", enabled = index < blocks.lastIndex) { move(index, index + 1) }
                }
            }
        }
    }
}

@Composable
fun LanguageScreen() {
    val nav = LocalNav.current
    val model = LocalModel.current
    val format = LocalFormat.current
    val settings = currentSettings
    Page(T.languageAndFormat(), nav::back) {
        item {
            ShulCard {
                Options(T.language(), listOf(null, Language.ENGLISH, Language.HEBREW), settings.language, { when (it) { null -> T.followsDevice(); Language.ENGLISH -> "English"; Language.HEBREW -> "עברית" } }) { l -> model.update { it.copy(language = l) } }
                Options(T.dateFormat(), DateStyle.entries, settings.dateStyle, { it.title() }) { d -> model.update { it.copy(dateStyle = d) } }
                Note(format.date(shulCalendar.today(currentTime()), true))
                Options(T.clock(), listOf(null, false, true), settings.clock24, { when (it) { null -> T.followsDevice(); false -> "1:30 PM"; true -> "13:30" } }) { c -> model.update { it.copy(clock24 = c) } }
                Options(T.currency(), listOf("₪", "$", "€", "£", "C$", "A$", "R$", "₴", "₽").let { if (settings.currency in it) it else it + settings.currency }, settings.currency, { it }) { c -> model.update { it.copy(currency = c) } }
                SwitchRow(T.haptics(), settings.haptics) { on -> model.update { it.copy(haptics = on) } }
            }
        }
    }
}

@Composable
fun ShabbatAndTvScreen() {
    val nav = LocalNav.current
    val model = LocalModel.current
    val format = LocalFormat.current
    val settings = currentSettings
    val design = settings.design
    val calendar = shulCalendar
    val now = currentTime()
    val notices by model.announcements.collectAsStateWithLifecycle()
    Page(T.shabbatAndTv(), nav::back) {
        item {
            ShulCard {
                Options(T.boardLayout(), BoardLayout.entries, design.boardLayout, { it.title() }) { l -> model.design { it.copy(boardLayout = l) } }
            }
        }
        item {
            ShulCard {
                CardTitle(T.shabbatMode(), R.drawable.ic_nights_stay) { LinkButton(T.openScreen()) { nav.open(Screen.ShabbatMode) } }
                Options(T.shabbatColors(), listOf(true, false), design.shabbatDark, { if (it) T.lightOnDark() else T.darkOnLight() }) { d -> model.design { it.copy(shabbatDark = d) } }
                SwitchRow(T.lockOrientation(), settings.lockOrientation) { on -> model.update { it.copy(lockOrientation = on) } }
                SwitchRow(T.keepAwake(), settings.keepAwake) { on -> model.update { it.copy(keepAwake = on) } }
                ItemRow(T.themeForShabbat(), subtitle = design.theme(Surface.SHABBAT).title(format.hebrew), onClick = { nav.open(Screen.Design) })
                val sheet = remember(calendar, now, notices, settings, format) { Sheets.rest(calendar, calendar.restSpan(now), notices.orEmpty(), settings, format) }
                SheetPreview(sheet, Surface.SHABBAT, 411, 800, still = true)
            }
        }
        item {
            ShulCard {
                CardTitle(T.tvDisplay(), R.drawable.ic_tv) { LinkButton(T.openScreen()) { nav.open(Screen.Tv) } }
                Options(T.tvLayout(), TvLayout.entries, design.tvLayout, { it.title() }) { l -> model.design { it.copy(tvLayout = l) } }
                ItemRow(T.themeForTv(), subtitle = design.theme(Surface.TV).title(format.hebrew), onClick = { nav.open(Screen.Design) })
                val sheet = remember(calendar, now, notices, settings, format) { Sheets.weekday(calendar, now, notices.orEmpty(), settings, format) }
                SheetPreview(sheet, Surface.TV, 960, 540, still = true)
            }
        }
    }
}

// ---- Reminders and widgets ----------------------------------------------------------------------------------------

@Composable
fun RemindersScreen() {
    val nav = LocalNav.current
    val model = LocalModel.current
    val format = LocalFormat.current
    val context = LocalContext.current
    val reminders = currentSettings.reminders
    var blocked by rememberSaveable { mutableStateOf(false) }
    var byHand by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> blocked = !granted }
    fun allow(on: Boolean) {
        if (!on) return
        if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else blocked = !NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    Page(T.reminders(), nav::back) {
        item {
            ShulCard {
                SwitchRow(T.yahrzeitReminders(), reminders.enabled, subtitle = T.yahrzeitRemindersBody(), icon = R.drawable.ic_event) { on -> model.update { it.copy(reminders = it.reminders.copy(enabled = on)) }; allow(on) }
                if (reminders.enabled) {
                    Stepper(T.daysAhead(), reminders.daysBefore, "${reminders.daysBefore}", 0..14) { n -> model.update { it.copy(reminders = it.reminders.copy(daysBefore = n)) } }
                    Stepper(T.atHour(), reminders.hour, format.minuteOfDay(reminders.hour * 60), 5..22) { n -> model.update { it.copy(reminders = it.reminders.copy(hour = n)) } }
                }
                SwitchRow(T.lockScreen(), reminders.lockScreen, subtitle = T.lockScreenBody(), icon = R.drawable.ic_lock) { on -> model.update { it.copy(reminders = it.reminders.copy(lockScreen = on)) }; allow(on) }
                if (blocked && (reminders.enabled || reminders.lockScreen)) {
                    Note(T.notificationsBlocked(), color = LocalColors.current.error)
                    LinkButton(T.openSettings()) {
                        runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", context.packageName, null))) }
                    }
                }
            }
        }
        item {
            ShulCard {
                CardTitle(T.widgets(), R.drawable.ic_auto_awesome)
                listOf(T.nextPrayer to NextPrayerWidget::class.java, T.candles to CandlesWidget::class.java, SHABBAT_TIMES to ShabbatWidget::class.java).forEach { (name, widget) ->
                    ItemRow(name(), subtitle = T.addWidget(), onClick = {
                        val manager = AppWidgetManager.getInstance(context)
                        val asked = Build.VERSION.SDK_INT >= 26 && manager?.isRequestPinAppWidgetSupported == true && runCatching { manager.requestPinAppWidget(ComponentName(context, widget), null, null) }.getOrDefault(false)
                        if (!asked) byHand = true
                    }) { Glyph(R.drawable.ic_add) }
                }
                if (byHand) Note(T.widgetByHand(), color = LocalColors.current.accent)
            }
        }
    }
}

private val SHABBAT_TIMES = Tr("Shabbat times", "זמני שבת")

// ---- Backup -------------------------------------------------------------------------------------------------------

@Composable
fun BackupScreen() {
    val nav = LocalNav.current
    val model = LocalModel.current
    val format = LocalFormat.current
    val settings = currentSettings
    var found by remember { mutableStateOf<Backup?>(null) }
    var working by remember { mutableStateOf(false) }
    var erasing by rememberSaveable { mutableStateOf(false) }
    var undoing by rememberSaveable { mutableStateOf(false) }
    fun now() = model.app.now().toEpochMilli()
    fun work(done: Tr? = null, block: suspend () -> Unit) { working = true; model.run(done) { try { block() } finally { working = false } } }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) work(T.backupSaved) {
            val backup = model.repository.createBackup(now())
            model.write(uri, withContext(Dispatchers.Default) { BackupCodec.encode(backup).encodeToByteArray() })
            model.repository.update { it.copy(lastBackupAt = now()) }
        }
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) work { found = model.read(uri, BackupCodec.MAX_BYTES).let { bytes -> withContext(Dispatchers.Default) { BackupCodec.decode(bytes.decodeToString().removePrefix("\uFEFF")) } } }
    }
    Page(T.backup(), nav::back, "${T.lastBackup()}: ${if (settings.lastBackupAt == 0L) T.never() else format.civil(day(settings.lastBackupAt))}") {
        if (working) item { Loading() }
        item {
            ShulCard {
                ItemRow(T.exportBackup(), subtitle = T.backupBody(), icon = R.drawable.ic_upload, onClick = { runCatching { save.launch("shul-gabbai-${day(now())}.json") }.onFailure { model.say(T.failed) } })
                ItemRow(T.importBackup(), subtitle = T.restoreBody(), icon = R.drawable.ic_download, onClick = { runCatching { load.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }.onFailure { model.say(T.failed) } })
                val copy = remember(working) { model.repository.safetyCopyTime }
                if (copy > 0) ItemRow(T.undoRestore(), subtitle = format.civil(day(copy)) + ". " + T.undoRestoreBody(), icon = R.drawable.ic_history, onClick = { undoing = true })
            }
        }
        item { ShulCard { Note(UNENCRYPTED()) } }
        item { SideButton(T.erase(), Modifier.fillMaxWidth(), R.drawable.ic_delete, color = LocalColors.current.error) { erasing = true } }
    }
    found?.let { backup ->
        ShulDialog({ found = null }, T.restoreTitle(), buttons = {
            LinkButton(T.cancel(), color = LocalColors.current.text) { found = null }
            MainButton(T.restore()) { found = null; work(T.restored) { model.repository.restore(backup, now()) } }
        }) {
            val open = Totals.of(backup.ledger).open
            TimeRow(T.date(), if (backup.exportedAt == 0L) "—" else format.civil(day(backup.exportedAt)))
            TimeRow(T.congregants(), "${backup.people.size}")
            TimeRow(T.history(), "${backup.ledger.size}")
            TimeRow(T.openPledges(), format.money(open))
            TimeRow(T.announcements(), "${backup.announcements.size}")
            TimeRow(T.events(), "${backup.events.size}")
            TimeRow(T.places(), "${backup.places.size}")
            Note(T.restoreBody())
        }
    }
    if (undoing) Confirm(T.undoRestore(), T.undoRestoreBody(), T.restore(), { undoing = false }, danger = false) { work(T.restored) { model.repository.undoRestore(now()) } }
    if (erasing) Confirm(T.eraseTitle(), T.eraseBody(), T.erase(), { erasing = false }) { work(T.deleted) { model.repository.eraseEverything(now()) } }
}

private val UNENCRYPTED = Tr(
    "The file is readable by anyone who has it, names and amounts included. Save it where only you can reach it.",
    "כל מי שהקובץ בידו יכול לקרוא אותו, כולל שמות וסכומים. שמרו אותו במקום שרק לכם יש אליו גישה.",
)

@Composable
fun AboutScreen() {
    val nav = LocalNav.current
    Page(T.about(), nav::back, "${T.version()} ${BuildConfig.VERSION_NAME}") {
        listOf(Triple(R.drawable.ic_lock, T.privacyTitle, T.privacyBody), Triple(R.drawable.ic_wb_twilight, T.accuracyTitle, T.accuracyBody), Triple(R.drawable.ic_info, T.creditsTitle, T.creditsBody)).forEach { (icon, title, body) ->
            item { ShulCard { CardTitle(title(), icon); Text(body(), color = LocalColors.current.text, style = MaterialTheme.typography.bodyLarge) } }
        }
    }
}
