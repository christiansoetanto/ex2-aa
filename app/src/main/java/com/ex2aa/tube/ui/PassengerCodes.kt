package com.ex2aa.tube.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ex2aa.tube.R
import com.ex2aa.tube.Video
import com.ex2aa.tube.YouTubeLinks
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter

internal fun qrMatrix(text: String): BitMatrix =
    QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 0))

@Composable
fun QrCode(text: String, description: String, size: Dp) {
    val matrix = remember(text) { qrMatrix(text) }
    Canvas(
        Modifier
            .size(size)
            .background(Color.White, RoundedCornerShape(20.dp))
            .padding(size * 0.09f)
            .semantics { contentDescription = description },
    ) {
        val cell = this.size.width / matrix.width
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
            // Slightly larger than a cell, so no hairlines show between them.
            if (matrix[x, y]) drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
        }
    }
}

/** A card with a title, an explanation and, once there is something to scan, its QR code. */
@Composable
fun QrCard(
    @DrawableRes icon: Int,
    title: String,
    hint: String,
    code: String?,
    modifier: Modifier = Modifier,
    large: Boolean = false,
    action: @Composable () -> Unit = {},
) {
    SoftCard(modifier) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IconBadge(icon, Look.Sky, if (large) 64.dp else 44.dp)
            Text(title, style = Look.strong(if (large) 26.sp else 18.sp), textAlign = TextAlign.Center)
            if (code != null) QrCode(code, title, if (large) 260.dp else 220.dp)
            Text(hint, style = Look.body(if (large) 24.sp else 14.sp), textAlign = TextAlign.Center)
            action()
        }
    }
}

/** "Watch on your phone": the same video, from the same moment, in the passenger's own YouTube app. */
@Composable
fun WatchCard(video: Video?, modifier: Modifier = Modifier, large: Boolean = false) {
    // Frozen when the card opens, so the code does not change while someone is scanning it.
    val start = remember(video?.id) { video?.takeIf { !it.finished }?.positionSec ?: 0 }
    QrCard(
        R.drawable.ic_smartphone,
        stringResource(R.string.passenger_watch),
        if (video == null) stringResource(R.string.passenger_watch_none)
        else stringResource(R.string.passenger_watch_hint, video.title, formatTime(start)),
        video?.let { YouTubeLinks.shareUrl(it.id, start) },
        modifier,
        large,
    )
}
