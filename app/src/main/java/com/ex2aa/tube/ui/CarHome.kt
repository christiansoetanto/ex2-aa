package com.ex2aa.tube.ui

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ex2aa.tube.CarPlayer
import com.ex2aa.tube.Library
import com.ex2aa.tube.Passenger
import com.ex2aa.tube.R
import com.ex2aa.tube.Video
import kotlinx.coroutines.delay
import java.util.Date

/** Drawn over the browser: the car home, or a button back to it, and the touchpad's pointer. */
@Composable
fun CarOverlay() {
    Box(Modifier.fillMaxSize()) {
        var passenger by remember { mutableStateOf(false) }
        if (CarPlayer.showHome && passenger) {
            CarPassenger { passenger = false }
        } else if (CarPlayer.showHome) {
            CarHome(CarPlayer.library, onPassenger = { passenger = true })
        } else if (!CarPlayer.fullscreen) {
            Box(Modifier.align(Alignment.BottomStart).padding(24.dp).alpha(0.9f)) {
                RoundButton(R.drawable.ic_home, R.string.car_home, 72.dp, primary = true) { CarPlayer.goHome() }
            }
        }
        CarPlayer.touchPoint?.let { point ->
            Box(
                Modifier
                    .offset { IntOffset(point.x.toInt() - 22.dp.roundToPx(), point.y.toInt() - 22.dp.roundToPx()) }
                    .alpha(0.6f)
                    .size(44.dp)
                    .raised(Look.Primary, CircleShape)
            )
        }
    }
}

/** Sizes follow Google's car guidelines: 24sp text and 64dp targets as a minimum. */
@Composable
fun CarHome(library: Library, onPassenger: () -> Unit) {
    Page {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(stringResource(R.string.app_name), style = Look.heading(34.sp))
                Clock()
            }
            library.continueWatching?.let { ContinueCard(it) }
            Row(
                Modifier
                    .fillMaxWidth()
                    .raised(Look.Card, RoundedCornerShape(36.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Shortcut.entries.forEach {
                    IconTile(it.icon, stringResource(it.label), it.colors, Modifier.width(200.dp), 94.dp) {
                        CarPlayer.load(it.url)
                    }
                }
                IconTile(R.drawable.ic_group, stringResource(R.string.passenger), Look.Coral,
                    Modifier.width(200.dp), 94.dp, onClick = onPassenger)
            }
            Shelf(R.string.queue, library.queue)
            Shelf(R.string.favorites, library.favorites)
            Shelf(R.string.history, library.history.take(10))
        }
    }
}

/** The passenger's QR codes, big enough to scan from the seat. Only reachable while parked. */
@Composable
fun CarPassenger(onClose: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Passenger.start(context) }
    Page {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                RoundButton(R.drawable.ic_arrow_back_ios_new, R.string.back, 72.dp, onClick = onClose)
                Text(stringResource(R.string.passenger), style = Look.heading(34.sp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                val url = Passenger.url
                WatchCard(CarPlayer.currentVideo ?: CarPlayer.library.continueWatching, Modifier.weight(1f), large = true)
                QrCard(
                    R.drawable.ic_qr_code_2, stringResource(R.string.passenger_control),
                    stringResource(if (url == null) R.string.no_wifi else R.string.passenger_control_on),
                    url, Modifier.weight(1f), large = true,
                )
            }
        }
    }
}

@Composable
private fun Clock() {
    val context = LocalContext.current
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(60_000 - now.time % 60_000)
        }
    }
    Text(DateFormat.getTimeFormat(context).format(now), style = Look.heading(34.sp))
}

@Composable
private fun ContinueCard(video: Video) {
    Row(
        Modifier
            .fillMaxWidth()
            .raised(Look.Card, RoundedCornerShape(36.dp))
            .clickable(role = Role.Button) { CarPlayer.play(video) }
            .padding(24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        IconBadge(R.drawable.ic_play_arrow_fill, Look.Primary, 80.dp)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.continue_watching), style = Look.body(24.sp))
            Text(video.title, style = Look.strong(28.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            "${formatTime(video.positionSec)} / ${formatTime(video.durationSec)}",
            style = Look.body(24.sp),
        )
    }
}

@Composable
private fun Shelf(@StringRes title: Int, videos: List<Video>) {
    if (videos.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(title), style = Look.heading(28.sp))
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            videos.forEach { video ->
                Box(
                    Modifier
                        .size(width = 340.dp, height = 120.dp)
                        .raised(Look.Card, RoundedCornerShape(28.dp))
                        .clickable(role = Role.Button) { CarPlayer.play(video) }
                        .padding(20.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(video.title, style = Look.strong(24.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
