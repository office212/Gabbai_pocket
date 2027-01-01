package com.pocketshul.gabbai.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pocketshul.gabbai.R
import com.pocketshul.gabbai.data.Board
import com.pocketshul.gabbai.design.Colors
import com.pocketshul.gabbai.design.Surface

@Composable
fun ShulRoot(model: AppModel) {
    val stored by model.board.collectAsStateWithLifecycle()
    val board = stored ?: return
    val settings = board.settings
    val context = LocalContext.current
    val format = remember(settings.hebrew, settings.clock24, settings.dateStyle, settings.currency, context) { Format.of(settings, context) }
    val nav = model.nav
    val feedback = LocalHapticFeedback.current
    val haptics by rememberUpdatedState(settings.haptics)
    val snackbar = remember { SnackbarHostState() }
    val ready = settings.onboarded && board.calendar != null

    CompositionLocalProvider(
        LocalModel provides model, LocalNav provides nav, LocalBoard provides board,
        LocalHaptic provides remember(feedback) { { if (haptics) feedback.performHapticFeedback(HapticFeedbackType.ContextClick) } },
    ) {
        ShulTheme(settings.design, if (ready) nav.current.surface else Surface.APP, format) {
            NavigationBarIcons(dark = !LocalColors.current.palette.isDark)
            Messages(model, snackbar, format)
            Box(Modifier.fillMaxSize().background(LocalColors.current.background)) {
                if (ready) Main(board, nav, format) else {
                    LaunchedEffect(Unit) { nav.open(Screen.Home) }
                    Onboarding()
                }
                if (!nav.current.isFullScreen) SnackbarHost(
                    snackbar, Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(bottom = if (ready && nav.current.isTab) 76.dp else 64.dp),
                ) { data -> Snackbar(data, shape = MaterialTheme.shapes.medium, containerColor = LocalColors.current.text, contentColor = LocalColors.current.background, actionColor = LocalColors.current.palette.let { Colors.readable(it.accent, 4.5, it.text).color() }) }
            }
        }
    }
}

@Composable
private fun Messages(model: AppModel, snackbar: SnackbarHostState, format: Format) {
    val language by rememberUpdatedState(format)
    LaunchedEffect(model) {
        model.messages.collect { message ->
            val undo = message.undo
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(language.text(message.text), undo?.let { language.text(T.undo) }, duration = if (undo != null) SnackbarDuration.Long else SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed && undo != null) model.run { undo() }
        }
    }
}

@Composable
private fun NavigationBarIcons(dark: Boolean) {
    val activity = LocalActivity.current ?: return
    SideEffect { WindowCompat.getInsetsController(activity.window, activity.window.decorView).isAppearanceLightNavigationBars = dark }
}

@Composable
private fun Main(board: Board, nav: Nav, format: Format) {
    val holder = rememberSaveableStateHolder()
    BackHandler(nav.depth > 1) { nav.back() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val rail = maxWidth >= 600.dp
        val bars = nav.current.isTab
        val page: @Composable (Modifier) -> Unit = { modifier ->
            AnimatedContent(
                nav.current to nav.depth, modifier, contentKey = { it.first }, label = "page",
                transitionSpec = {
                    val (from, to) = initialState to targetState
                    if (from.first.isTab && to.first.isTab || to.first.isFullScreen || from.first.isFullScreen) fadeIn() togetherWith fadeOut()
                    else {
                        val forward = if ((to.second > from.second) != format.hebrew) 1 else -1
                        (slideInHorizontally { it / 5 * forward } + fadeIn()) togetherWith (slideOutHorizontally { -it / 8 * forward } + fadeOut())
                    }
                },
            ) { (screen, _) ->
                // Each page keeps its own design even while it slides over another one.
                ShulTheme(board.settings.design, screen.surface, format) {
                    holder.SaveableStateProvider(screen.toString()) { ScreenContent(screen) }
                }
            }
        }
        if (rail) Row(Modifier.fillMaxSize()) {
            if (bars) SideRail(nav)
            page(Modifier.weight(1f).fillMaxHeight().then(if (bars) Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)) else Modifier))
        } else Column(Modifier.fillMaxSize()) {
            page(Modifier.weight(1f).fillMaxWidth().then(if (bars) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier))
            if (bars) BottomBar(nav)
        }
    }
    // Forgets the saved state of pages that have been left, so that a form opened again starts afresh.
    val open = nav.screens.map { it.toString() }
    val known = remember { HashSet<String>() }
    LaunchedEffect(open) {
        (known - open.toSet()).filter { key -> Screen.TABS.none { it.toString() == key } }.forEach { holder.removeState(it); known -= it }
        known += open
    }
}

@Composable
private fun ScreenContent(screen: Screen) {
    when (screen) {
        Screen.Home -> HomeScreen()
        Screen.Times -> TimesScreen()
        Screen.Ledger -> LedgerScreen()
        Screen.Board -> BoardScreen()
        Screen.Settings -> SettingsScreen()
        Screen.Schedule -> ScheduleScreen()
        is Screen.EditRule -> EditRuleScreen(screen.id)
        Screen.Places -> PlacesScreen()
        Screen.AddPlace -> AddPlaceScreen()
        is Screen.EditPlace -> EditPlaceScreen(screen.id)
        is Screen.Person -> PersonScreen(screen.id)
        is Screen.EditPerson -> EditPersonScreen(screen.id)
        is Screen.EditEntry -> EditEntryScreen(screen.personId, screen.id)
        is Screen.EditEvent -> EditEventScreen(screen.id, screen.personId)
        is Screen.EditNotice -> EditNoticeScreen(screen.id)
        Screen.Shul -> ShulSettingsScreen()
        Screen.Minhag -> MinhagScreen()
        Screen.Design -> DesignScreen()
        is Screen.Theme -> ThemeScreen(screen.id)
        is Screen.EditTheme -> EditThemeScreen(screen.id)
        Screen.HomeLayout -> HomeLayoutScreen()
        Screen.Language -> LanguageScreen()
        Screen.ShabbatAndTv -> ShabbatAndTvScreen()
        Screen.Reminders -> RemindersScreen()
        Screen.Backup -> BackupScreen()
        Screen.About -> AboutScreen()
        Screen.ShabbatMode -> ShabbatModeScreen()
        Screen.Tv -> TvScreen()
    }
}

private val TAB_LOOKS = listOf(
    Triple(Screen.Home, R.drawable.ic_home, T.home), Triple(Screen.Times, R.drawable.ic_schedule, T.times), Triple(Screen.Ledger, R.drawable.ic_receipt_long, T.ledger),
    Triple(Screen.Board, R.drawable.ic_campaign, T.board), Triple(Screen.Settings, R.drawable.ic_settings, T.settings),
)

@Composable
private fun BottomBar(nav: Nav) {
    val colors = LocalColors.current
    Column(Modifier.fillMaxWidth().background(colors.surface)) {
        Box(Modifier.fillMaxWidth().heightIn(min = 1.dp, max = 1.dp).background(colors.border))
        Row(Modifier.windowInsetsPadding(WindowInsets.navigationBars).fillMaxWidth().heightIn(min = 64.dp).selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
            // Five names have to fit side by side, so they stop growing at some point; the icons carry the rest.
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.25f))) {
                TAB_LOOKS.forEach { (screen, icon, name) -> TabItem(icon, name(), nav.tab == screen, Modifier.weight(1f)) { nav.open(screen) } }
            }
        }
    }
}

@Composable
private fun SideRail(nav: Nav) {
    val colors = LocalColors.current
    Row(Modifier.fillMaxHeight().background(colors.surface)) {
        Column(
            Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)).width(104.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = 16.dp).selectableGroup(),
        ) { TAB_LOOKS.forEach { (screen, icon, name) -> TabItem(icon, name(), nav.tab == screen, Modifier.fillMaxWidth().padding(vertical = 6.dp)) { nav.open(screen) } } }
        Box(Modifier.width(1.dp).fillMaxHeight().background(colors.border))
    }
}

@Composable
private fun TabItem(icon: Int, name: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = LocalColors.current
    Column(modifier.selectable(selected, role = Role.Tab, onClick = onClick).padding(vertical = 7.dp, horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.clip(RoundedCornerShape(50)).background(if (selected) colors.accentContainer else colors.surface).padding(horizontal = 18.dp, vertical = 4.dp)) {
            Glyph(icon, tint = if (selected) colors.onAccentContainer else colors.muted)
        }
        Text(name, color = if (selected) colors.text else colors.muted, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 1)
    }
}

