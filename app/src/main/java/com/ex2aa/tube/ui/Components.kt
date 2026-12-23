package com.ex2aa.tube.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ex2aa.tube.R

/** The soft, lifted surface used for cards and buttons. */
fun Modifier.raised(colors: List<Color>, shape: Shape, elevation: Dp = 6.dp) = this
    .shadow(elevation, shape, ambientColor = Look.Blue, spotColor = Look.Blue)
    .background(Brush.linearGradient(colors), shape)
    .clip(shape)

@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    colors: List<Color> = Look.Card,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .raised(colors, RoundedCornerShape(28.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp),
        content = content,
    )
}

@Composable
fun Symbol(@DrawableRes icon: Int, size: Dp = 24.dp, tint: Color = Look.Navy) {
    Icon(painterResource(icon), contentDescription = null, Modifier.size(size), tint)
}

@Composable
fun RoundButton(
    @DrawableRes icon: Int,
    @StringRes label: Int,
    size: Dp,
    primary: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val description = stringResource(label)
    Box(
        Modifier
            .alpha(if (enabled) 1f else DISABLED)
            .size(size)
            .raised(if (primary) Look.Primary else Look.Card, CircleShape, lift(enabled))
            .clickable(enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Symbol(icon, size * 0.46f, if (primary) Color.White else Look.Navy)
    }
}

/** A coloured square icon with its name underneath. */
@Composable
fun IconTile(
    @DrawableRes icon: Int,
    label: String,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .alpha(if (enabled) 1f else DISABLED)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IconBadge(icon, colors, size, lift(enabled) / 2)
        Text(label, style = Look.strong(size.value.times(0.26f).coerceAtLeast(12f).sp), maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun IconBadge(@DrawableRes icon: Int, colors: List<Color>, size: Dp = 44.dp, elevation: Dp = 3.dp) {
    Box(
        Modifier.size(size).raised(colors, RoundedCornerShape(size * 0.3f), elevation),
        contentAlignment = Alignment.Center,
    ) { Symbol(icon, size * 0.5f, if (colors == Look.Primary) Color.White else Look.Navy) }
}

@Composable
fun ScreenTitle(@StringRes title: Int, @StringRes hint: Int? = null) {
    Column(Modifier.padding(start = 4.dp)) {
        Text(stringResource(title), Modifier.semantics { heading() }, style = Look.heading(30.sp))
        if (hint != null) Text(stringResource(hint), style = Look.body(16.sp))
    }
}

@Composable
fun SectionTitle(@StringRes title: Int, @StringRes hint: Int? = null) {
    Column(Modifier.padding(start = 4.dp, top = 16.dp)) {
        Text(stringResource(title), Modifier.semantics { heading() }, style = Look.heading(22.sp))
        if (hint != null) Text(stringResource(hint), style = Look.body(14.sp))
    }
}

/** Icon, two lines of text, and something at the end. */
@Composable
fun InfoRow(
    @DrawableRes icon: Int,
    colors: List<Color>,
    title: String,
    hint: String?,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        IconBadge(icon, colors)
        Column(Modifier.weight(1f)) {
            Text(title, style = Look.strong(16.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (hint != null) Text(hint, style = Look.body(14.sp))
        }
        trailing()
    }
}

@Composable
fun WideButton(
    @DrawableRes icon: Int,
    @StringRes label: Int,
    colors: List<Color>,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .alpha(if (enabled) 1f else DISABLED)
            .fillMaxWidth()
            .raised(colors, RoundedCornerShape(28.dp), lift(enabled))
            .clickable(enabled, role = Role.Button, onClick = onClick)
            .padding(18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Symbol(icon)
        Box(Modifier.width(12.dp))
        Text(stringResource(label), style = Look.strong(17.sp))
    }
}

/** 75 -> "1:15", 3725 -> "1:02:05". */
fun formatTime(totalSec: Int): String {
    val s = totalSec.coerceAtLeast(0)
    val rest = "%02d".format(s % 60)
    return if (s >= 3600) "%d:%02d:%s".format(s / 3600, s / 60 % 60, rest) else "${s / 60}:$rest"
}

private const val DISABLED = 0.45f

/** Faded controls lie flat: a faded shadow would be cut off at their edges. */
private fun lift(enabled: Boolean) = if (enabled) 6.dp else 0.dp

/** Places the phone and the car home can open with one tap. */
enum class Shortcut(
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
    val colors: List<Color>,
    val url: String,
) {
    YouTube(R.string.youtube, R.drawable.ic_play_arrow_fill, Look.Primary, "https://www.youtube.com/"),
    Music(R.string.youtube_music, R.drawable.ic_music_note, Look.Coral, "https://music.youtube.com/"),
    Subscriptions(R.string.subscriptions, R.drawable.ic_subscriptions, Look.Sky,
        "https://www.youtube.com/feed/subscriptions"),
    WatchLater(R.string.watch_later, R.drawable.ic_schedule, Look.Peach,
        "https://www.youtube.com/playlist?list=WL"),
    History(R.string.youtube_history, R.drawable.ic_history, Look.Sky,
        "https://www.youtube.com/feed/history"),
}
