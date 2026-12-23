package com.ex2aa.tube

import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ex2aa.tube.ui.Look
import com.ex2aa.tube.ui.Page
import com.ex2aa.tube.ui.RoundButton
import com.ex2aa.tube.ui.raised

/** The phone as a touchscreen for the car: the blue area has the car screen's shape. */
class TouchpadActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CarPlayer.init(this)
        val bars = SystemBarStyle.light(0, 0)
        enableEdgeToEdge(bars, bars)
        setContent { TouchpadScreen(onBack = ::finish) }
    }
}

@Composable
fun TouchpadScreen(onBack: () -> Unit) {
    Page {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RoundButton(R.drawable.ic_arrow_back_ios_new, R.string.back, 48.dp, onClick = onBack)
                Column {
                    Text(stringResource(R.string.touchpad_title), style = Look.heading(20.sp))
                    Text(stringResource(R.string.touchpad_subtitle), style = Look.body(14.sp))
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .aspectRatio(CarPlayer.carAspect, matchHeightConstraintsFirst = CarPlayer.carAspect < 2.2f)
                        .raised(listOf(Color(0xFF7E9DBB), Color(0xFF4F6E8E), Look.Navy), RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(if (CarPlayer.carOpen) R.string.touchpad_area else R.string.touchpad_closed),
                        style = Look.strong(16.sp).copy(color = Color.White.copy(alpha = 0.85f)),
                        textAlign = TextAlign.Center,
                    )
                    AndroidView(::TouchpadView, Modifier.fillMaxSize())
                }
            }
        }
    }
}

private class TouchpadView(context: Context) : View(context) {
    // It relays raw touches; a click on this view itself means nothing.
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        CarPlayer.touch(event, width, height)
        return true
    }
}
