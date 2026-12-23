package com.ex2aa.tube.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ex2aa.tube.CarPlayer
import com.ex2aa.tube.Library
import com.ex2aa.tube.R
import com.ex2aa.tube.Video
import kotlinx.coroutines.delay

private enum class Tab(@StringRes val label: Int, @DrawableRes val icon: Int) {
    Home(R.string.tab_home, R.drawable.ic_home),
    Remote(R.string.tab_remote, R.drawable.ic_play_circle),
    Services(R.string.tab_services, R.drawable.ic_grid_view),
    Settings(R.string.tab_settings, R.drawable.ic_settings),
}

/** [onSend] returns false if the text was not something the car can open. */
@Composable
fun PhoneApp(
    onSend: (String) -> Boolean,
    onTouchpad: () -> Unit,
    onPassenger: () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onCheckAccount: () -> Unit,
    onTestHere: () -> Unit,
    onTestSound: () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    Page {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(key(tab) { rememberScrollState() })
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (tab) {
                    Tab.Home -> HomeTab(CarPlayer.library)
                    Tab.Remote -> RemoteTab(CarPlayer.library, onSend, onTouchpad, onPassenger)
                    Tab.Services -> ServicesTab()
                    Tab.Settings -> {
                        LaunchedEffect(Unit) { onCheckAccount() }
                        SettingsTab(CarPlayer.library, onSignIn, onSignOut, onTestHere, onTestSound)
                    }
                }
            }
            TabBar(tab) { tab = it }
        }
    }
}

@Composable
private fun TabBar(selected: Tab, onSelect: (Tab) -> Unit) {
    val pill = RoundedCornerShape(32.dp)
    Row(
        Modifier
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .fillMaxWidth()
            .raised(Look.Card, pill, 10.dp)
            .padding(7.dp),
    ) {
        Tab.entries.forEach { tab ->
            val on = tab == selected
            Column(
                Modifier
                    .weight(1f)
                    .clip(pill)
                    .then(if (on) Modifier.background(Brush.linearGradient(Look.Primary)) else Modifier)
                    .selectable(on, role = Role.Tab) { onSelect(tab) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val tint = if (on) Color.White else Look.Muted
                Symbol(tab.icon, tint = tint)
                Text(stringResource(tab.label), style = Look.strong(12.sp).copy(color = tint))
            }
        }
    }
}

// --- Home ---

@Composable
private fun HomeTab(library: Library) {
    ScreenTitle(R.string.app_name)
    CarStatus()
    SectionTitle(R.string.car_screen, R.string.car_screen_hint)
    CarPreview(library.continueWatching)
    WideButton(R.drawable.ic_home, R.string.car_home, Look.Sky, enabled = CarPlayer.carOpen) {
        CarPlayer.goHome()
    }

    val nothing = library.queue.isEmpty() && library.favorites.isEmpty() && library.history.isEmpty()
    if (nothing) {
        Text(stringResource(R.string.library_empty), Modifier.padding(4.dp), style = Look.body(14.sp))
    }
    VideoList(R.string.queue, R.drawable.ic_queue_music, library.queue) { library.removeFromQueue(it.id) }
    VideoList(R.string.favorites, R.drawable.ic_star_fill, library.favorites) { library.toggleFavorite(it) }
    VideoList(R.string.history, R.drawable.ic_history, library.history.take(10)) {
        library.removeFromHistory(it.id)
    }
}

@Composable
private fun CarStatus() {
    val (title, hint) = when {
        CarPlayer.carOpen -> R.string.car_open to R.string.car_open_hint
        CarPlayer.audioOnly -> R.string.car_audio to R.string.car_audio_hint
        CarPlayer.hasPending -> R.string.car_queued to R.string.car_queued_hint
        else -> R.string.car_closed to R.string.car_closed_hint
    }
    val on = CarPlayer.carOpen || CarPlayer.audioOnly || CarPlayer.hasPending
    SoftCard(colors = if (on) Look.Sky else Look.Peach) {
        InfoRow(
            when {
                CarPlayer.carOpen -> R.drawable.ic_play_circle
                CarPlayer.audioOnly -> R.drawable.ic_volume_up
                else -> R.drawable.ic_desktop_windows
            },
            Look.Card, stringResource(title), stringResource(hint),
        )
    }
}

/** A small copy of the car home inside a dark frame. */
@Composable
private fun CarPreview(continueWatching: Video?) {
    Column(
        Modifier
            .fillMaxWidth()
            .raised(listOf(Color(0xFF6E8BA9), Look.Navy, Look.Navy), RoundedCornerShape(28.dp))
            .padding(6.dp)
            .background(
                Brush.linearGradient(listOf(Color(0xFFD5E5F4), Color(0xFFF9E1D5))),
                RoundedCornerShape(22.dp),
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.app_name), Modifier.padding(start = 4.dp), style = Look.strong(17.sp))
        if (continueWatching != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .raised(Look.Card, RoundedCornerShape(24.dp), 2.dp)
                    .clickable(role = Role.Button) { CarPlayer.play(continueWatching) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconBadge(R.drawable.ic_play_arrow_fill, Look.Primary, 40.dp)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.continue_watching), style = Look.body(12.sp))
                    Text(continueWatching.title, style = Look.strong(14.sp), maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .raised(Look.Card, RoundedCornerShape(24.dp), 2.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            Shortcut.entries.forEach {
                IconTile(it.icon, stringResource(it.label), it.colors, Modifier.width(96.dp), 48.dp) {
                    CarPlayer.load(it.url)
                }
            }
        }
    }
}

@Composable
private fun VideoList(
    @StringRes title: Int,
    @DrawableRes icon: Int,
    videos: List<Video>,
    onRemove: (Video) -> Unit,
) {
    if (videos.isEmpty()) return
    SectionTitle(title)
    SoftCard {
        videos.forEachIndexed { i, video ->
            if (i > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp), color = Look.Line)
            val time = if (video.durationSec > 0)
                "${formatTime(video.positionSec)} / ${formatTime(video.durationSec)}" else null
            InfoRow(
                icon, Look.Peach, video.title, time,
                Modifier.clickable(role = Role.Button) { CarPlayer.play(video) },
            ) {
                val remove = stringResource(R.string.remove, video.title)
                Box(
                    Modifier
                        .size(48.dp)
                        .clickable(role = Role.Button) { onRemove(video) }
                        .semantics { contentDescription = remove },
                    contentAlignment = Alignment.Center,
                ) { Symbol(R.drawable.ic_close, 20.dp, Look.Muted) }
            }
        }
    }
}

// --- Remote ---

@Composable
private fun RemoteTab(
    library: Library,
    onSend: (String) -> Boolean,
    onTouchpad: () -> Unit,
    onPassenger: () -> Unit,
) {
    ScreenTitle(R.string.remote_title, R.string.remote_hint)
    CarStatus()
    SoftCard {
        SearchBox(onSend)
        Box(Modifier.height(16.dp))
        InfoRow(
            R.drawable.ic_music_note, Look.Peach,
            CarPlayer.title ?: stringResource(R.string.nothing_playing), null,
        )
        SeekBar()
        Transport(library)
        HorizontalDivider(Modifier.padding(vertical = 14.dp), color = Look.Line)
        val open = CarPlayer.carOpen
        val page = open && !CarPlayer.showHome
        val video = CarPlayer.currentVideo
        val starred = library.isFavorite(video?.id)
        val last = library.continueWatching
        Row {
            val cell = Modifier.weight(1f)
            IconTile(R.drawable.ic_arrow_back_ios_new, stringResource(R.string.back), Look.Sky, cell,
                enabled = page) { CarPlayer.goBack() }
            IconTile(
                if (starred) R.drawable.ic_star_fill else R.drawable.ic_star,
                stringResource(if (starred) R.string.unfavorite else R.string.favorite), Look.Peach, cell,
                enabled = video != null,
            ) { video?.let { library.toggleFavorite(it) } }
            IconTile(R.drawable.ic_play_circle, stringResource(R.string.resume), Look.Coral, cell,
                enabled = last != null) { last?.let { CarPlayer.play(it) } }
        }
        Box(Modifier.height(8.dp))
        Row {
            val cell = Modifier.weight(1f)
            IconTile(R.drawable.ic_home, stringResource(R.string.car_home), Look.Sky, cell, enabled = page) {
                CarPlayer.goHome()
            }
            IconTile(R.drawable.ic_fullscreen, stringResource(R.string.fullscreen), Look.Peach, cell,
                enabled = page && library.desktopSite) { CarPlayer.toggleFullscreen() }
            IconTile(R.drawable.ic_refresh, stringResource(R.string.reload), Look.Coral, cell,
                enabled = page) { CarPlayer.reload() }
        }
    }
    SectionTitle(R.string.other_ways)
    SoftCard(colors = listOf(Color(0xFFEEF3F7), Color(0xFFD6E8F6)), onClick = onTouchpad) {
        InfoRow(R.drawable.ic_touchpad_mouse, Look.Sky, stringResource(R.string.touchpad),
            stringResource(R.string.touchpad_hint)) {
            Symbol(R.drawable.ic_chevron_right, tint = Look.Muted)
        }
    }
    SoftCard(onClick = onPassenger) {
        InfoRow(R.drawable.ic_group, Look.Primary, stringResource(R.string.passenger),
            stringResource(R.string.passenger_hint)) {
            Symbol(R.drawable.ic_chevron_right, tint = Look.Muted)
        }
    }
}

@Composable
private fun SearchBox(onSend: (String) -> Boolean) {
    var text by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val send = {
        if (text.isNotBlank() && onSend(text)) {
            text = ""
            focus.clearFocus()
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        val hint = stringResource(R.string.search_hint)
        BasicTextField(
            text,
            { text = it },
            Modifier.weight(1f).semantics { contentDescription = hint },
            textStyle = Look.strong(15.sp),
            singleLine = true,
            cursorBrush = SolidColor(Look.Blue),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { send() }),
        ) { field ->
            Row(
                Modifier
                    .height(54.dp)
                    .background(Look.Field, RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Symbol(R.drawable.ic_search, 22.dp, Look.Muted)
                Box(Modifier.weight(1f)) {
                    if (text.isEmpty()) {
                        Text(hint, style = Look.body(15.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    field()
                }
            }
        }
        RoundButton(R.drawable.ic_arrow_forward, R.string.send, 54.dp, primary = true) { send() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeekBar() {
    val duration = CarPlayer.durationSec.toInt()
    val state = remember(duration) {
        SliderState(CarPlayer.currentPositionSec.toFloat(), 0, 0f..duration.coerceAtLeast(1).toFloat())
    }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(state, CarPlayer.playing, CarPlayer.videoId, dragging) {
        while (!dragging) {
            state.value = CarPlayer.currentPositionSec.toFloat()
            delay(500)
        }
    }
    val description = stringResource(R.string.seek)
    Slider(
        state = state,
        onValueChange = {
            dragging = true
            state.value = it
        },
        onValueChangeFinished = {
            CarPlayer.seekTo(state.value.toDouble())
            dragging = false
        },
        modifier = Modifier.semantics { contentDescription = description },
        enabled = CarPlayer.canControl && duration > 0,
        thumb = {
            Box(
                Modifier
                    .size(24.dp)
                    .raised(listOf(Color.White, Color.White), CircleShape, 3.dp)
                    .border(3.dp, if (duration > 0) Look.Blue else Look.Sky.last(), CircleShape)
            )
        },
        track = {
            SliderDefaults.Track(
                it,
                Modifier.height(6.dp),
                thumbTrackGapSize = 0.dp,
                drawStopIndicator = null,
                colors = SliderDefaults.colors(
                    activeTrackColor = Look.Blue,
                    inactiveTrackColor = Look.Line,
                    disabledActiveTrackColor = Look.Line,
                    disabledInactiveTrackColor = Look.Line,
                ),
            )
        },
    )
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(formatTime(state.value.toInt()), style = Look.body(13.sp))
        Text(if (duration > 0) formatTime(duration) else "-:--", style = Look.body(13.sp))
    }
}

@Composable
private fun Transport(library: Library) {
    val on = CarPlayer.canControl
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundButton(R.drawable.ic_skip_previous_fill, R.string.previous, 48.dp, enabled = on) {
            CarPlayer.previous()
        }
        RoundButton(R.drawable.ic_replay_10, R.string.rewind, 48.dp, enabled = on) { CarPlayer.seekBy(-10.0) }
        if (CarPlayer.playing) {
            RoundButton(R.drawable.ic_pause_fill, R.string.pause, 72.dp, primary = true, enabled = on) {
                CarPlayer.togglePlay()
            }
        } else {
            RoundButton(R.drawable.ic_play_arrow_fill, R.string.play, 72.dp, primary = true, enabled = on) {
                CarPlayer.togglePlay()
            }
        }
        RoundButton(R.drawable.ic_forward_10, R.string.forward, 48.dp, enabled = on) { CarPlayer.seekBy(10.0) }
        RoundButton(R.drawable.ic_skip_next_fill, R.string.next, 48.dp,
            enabled = on || (CarPlayer.carOpen && library.queue.isNotEmpty())) { CarPlayer.next() }
    }
}

// --- Services ---

@Composable
private fun ServicesTab() {
    ScreenTitle(R.string.services_title, R.string.services_hint)
    CarStatus()
    Shortcut.entries.forEach {
        SoftCard(onClick = { CarPlayer.load(it.url) }) {
            InfoRow(it.icon, it.colors, stringResource(it.label), null) {
                Symbol(R.drawable.ic_chevron_right, tint = Look.Muted)
            }
        }
    }
}

// --- Settings ---

@Composable
private fun SettingsTab(
    library: Library,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onTestHere: () -> Unit,
    onTestSound: () -> Unit,
) {
    ScreenTitle(R.string.settings_title)
    SectionTitle(R.string.account)
    AccountCard(library.signedIn, onSignIn, onSignOut)
    SectionTitle(R.string.playback)
    SoftCard {
        SwitchRow(R.drawable.ic_volume_up, Look.Sky, R.string.keep_audio, R.string.keep_audio_hint,
            library.keepAudio) { library.keepAudio(it) }
        HorizontalDivider(Modifier.padding(vertical = 14.dp), color = Look.Line)
        SwitchRow(R.drawable.ic_desktop_windows, Look.Peach, R.string.desktop_site, R.string.desktop_site_hint,
            library.desktopSite) { CarPlayer.useDesktopSite(it) }
    }
    SectionTitle(R.string.testing)
    SoftCard(onClick = onTestHere) {
        InfoRow(R.drawable.ic_smartphone, Look.Sky, stringResource(R.string.test_here),
            stringResource(R.string.test_here_hint)) {
            Symbol(R.drawable.ic_chevron_right, tint = Look.Muted)
        }
    }
    SoftCard(onClick = onTestSound) {
        InfoRow(R.drawable.ic_music_note, Look.Sky, stringResource(R.string.test_sound),
            stringResource(R.string.test_sound_hint)) {
            Symbol(R.drawable.ic_chevron_right, tint = Look.Muted)
        }
    }
    SectionTitle(R.string.privacy)
    SoftCard(onClick = { library.clearHistory() }) {
        InfoRow(R.drawable.ic_delete, Look.Coral, stringResource(R.string.clear_history),
            stringResource(R.string.clear_history_hint, library.history.size))
    }
}

@Composable
private fun AccountCard(signedIn: Boolean?, onSignIn: () -> Unit, onSignOut: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    if (signedIn == true) {
        SoftCard {
            InfoRow(R.drawable.ic_account_circle, Look.Primary, stringResource(R.string.signed_in),
                stringResource(R.string.signed_in_hint)) {
                TextButton({ asking = true }) {
                    Text(stringResource(R.string.sign_out), style = Look.strong(14.sp).copy(color = Look.Blue))
                }
            }
        }
    } else {
        SoftCard(onClick = onSignIn) {
            InfoRow(R.drawable.ic_account_circle, Look.Sky, stringResource(R.string.sign_in),
                stringResource(if (signedIn == null) R.string.sign_in_checking else R.string.sign_in_hint)) {
                Symbol(R.drawable.ic_chevron_right, tint = Look.Muted)
            }
        }
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.sign_out_title), style = Look.heading(22.sp)) },
            text = { Text(stringResource(R.string.sign_out_hint), style = Look.body(15.sp)) },
            confirmButton = {
                TextButton({
                    asking = false
                    onSignOut()
                }) { Text(stringResource(R.string.sign_out), style = Look.strong(15.sp).copy(color = Look.Blue)) }
            },
            dismissButton = {
                TextButton({ asking = false }) {
                    Text(stringResource(R.string.cancel), style = Look.strong(15.sp).copy(color = Look.Blue))
                }
            },
            containerColor = Color.White,
        )
    }
}

@Composable
private fun SwitchRow(
    @DrawableRes icon: Int,
    colors: List<Color>,
    @StringRes title: Int,
    @StringRes hint: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    InfoRow(icon, colors, stringResource(title), stringResource(hint),
        Modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange)) {
        Switch(checked, onCheckedChange = null, colors = SwitchDefaults.colors(
            checkedTrackColor = Look.Blue, uncheckedTrackColor = Look.Line))
    }
}
