package com.pocketshul.gabbai.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pocketshul.gabbai.R
import com.pocketshul.gabbai.core.Anchor
import com.pocketshul.gabbai.core.Minhag
import com.pocketshul.gabbai.core.Nusach
import com.pocketshul.gabbai.core.Place
import com.pocketshul.gabbai.core.ShulCalendar
import com.pocketshul.gabbai.data.AppJson
import com.pocketshul.gabbai.data.Language
import com.pocketshul.gabbai.design.BuiltInThemes
import com.pocketshul.gabbai.design.Surface

/** Language, place, congregation and look. Nothing is filled in on the user's behalf except by choice. */
@Composable
fun Onboarding() {
    val model = LocalModel.current
    val settings = currentSettings
    val format = LocalFormat.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    val none = "null"
    var chosen by rememberSaveable { mutableStateOf(none) }
    val place = if (chosen == none) null else AppJson.decodeFromString(Place.serializer(), chosen)
    var en by rememberSaveable { mutableStateOf(settings.shulName) }
    var he by rememberSaveable { mutableStateOf(settings.shulNameHe) }
    var suggest by rememberSaveable { mutableStateOf(true) }
    BackHandler(step > 0) { step-- }

    AnimatedContent(step, label = "onboarding") { shown ->
        when (shown) {
            0 -> Welcome { step = 1 }
            1 -> PlacePicker(T.whereTitle(), { step = 0 }, T.whereBody()) {
                chosen = AppJson.encodeToString(Place.serializer(), it)
                step = 2
            }
            2 -> Page(T.whoTitle(), { step = 1 }, T.whoBody(), footer = {
                MainButton(T.next(), Modifier.fillMaxWidth()) { model.update { it.copy(shulName = en.trim(), shulNameHe = he.trim()) }; step = 3 }
            }) {
                if (place != null) item {
                    // Proof, before going on, that the place is right: its own sunset and candle lighting.
                    val calendar = ShulCalendar(place, settings.minhag)
                    val now = currentTime()
                    val lighting = calendar.nextLighting(now)
                    ShulCard {
                        CardTitle(place.displayName(format.hebrew), R.drawable.ic_location_on) { LinkButton(T.edit()) { step = 1 } }
                        TimeRow("${T.anchor(Anchor.SUNSET)()} · ${T.today()}", format.zman(Anchor.SUNSET, calendar.zmanim(calendar.today(now)).sunset, place.zone))
                        if (lighting != null) TimeRow("${T.candles()} · ${format.weekday(lighting.forDate.minusDays(1))}", format.zman(Anchor.CANDLES, lighting.time, place.zone), strong = true)
                    }
                }
                item {
                    ShulCard {
                        Field(en, { en = it }, "${T.shulName()} · ${T.optional()}", limit = 80)
                        Field(he, { he = it }, "${T.shulNameHe()} · ${T.optional()}", limit = 80)
                        Options(T.nusach(), Nusach.entries, settings.minhag.nusach, { T.nusach(it)() }) { n -> model.update { it.copy(minhag = Minhag.defaultsFor(n).copy(candleMinutes = it.minhag.candleMinutes)) } }
                        val minutes = settings.minhag.candleMinutes
                        Stepper(T.candleMinutes(), minutes, "$minutes ${T.minutesShort()}", 0..90) { n -> model.update { it.copy(minhag = it.minhag.copy(candleMinutes = n)) } }
                        place?.candleMinutes?.let { Note("${T.localCandles()}: $it ${T.minutesShort()}") }
                        SwitchRow(T.suggestTimes(), suggest, subtitle = T.suggestTimesBody()) { suggest = it }
                    }
                }
            }
            else -> Page(T.lookTitle(), { step = 2 }, T.lookBody(), footer = {
                MainButton(T.begin(), Modifier.fillMaxWidth(), R.drawable.ic_check, enabled = place != null) {
                    model.run {
                        if (place != null) model.repository.save(place, suggest)
                        model.repository.update { it.copy(onboarded = true) }
                    }
                }
            }) { themeGrid(BuiltInThemes.all, 2, settings.design.theme(Surface.APP).id, "start") { spec -> model.design { it.withTheme(Surface.APP, spec.id) } } }
        }
    }
}

@Composable
private fun Welcome(onNext: () -> Unit) {
    val model = LocalModel.current
    val settings = currentSettings
    val colors = LocalColors.current
    HeroBackground(Modifier.fillMaxSize()) {
        Column(
            Modifier.align(Alignment.Center).verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.safeDrawing).padding(28.dp).widthIn(max = 480.dp),
            Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally,
        ) {
            Image(painterResource(R.drawable.ic_emblem), null, Modifier.size(112.dp))
            Text(T.welcome(), Modifier.semantics { heading() }, color = colors.heroAccent, style = MaterialTheme.typography.displayLarge, textAlign = TextAlign.Center)
            Text(T.appName(), color = colors.onHero, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            Text(T.welcomeBody(), color = colors.onHero, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            Segments(listOf(Language.ENGLISH, Language.HEBREW), if (settings.hebrew) Language.HEBREW else Language.ENGLISH, { if (it == Language.HEBREW) "עברית" else "English" }, Modifier.padding(top = 20.dp)) { l -> model.update { it.copy(language = l) } }
            MainButton(T.next(), Modifier.fillMaxWidth(), onHero = true, onClick = onNext)
        }
    }
}
