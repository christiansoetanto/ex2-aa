package com.ex2aa.tube

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ex2aa.tube.ui.Look
import com.ex2aa.tube.ui.Page
import com.ex2aa.tube.ui.QrCard
import com.ex2aa.tube.ui.RoundButton
import com.ex2aa.tube.ui.ScreenTitle
import com.ex2aa.tube.ui.WatchCard
import com.ex2aa.tube.ui.WideButton

/** QR codes for the passenger: watch on their own phone, or control the car from it. */
class PassengerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CarPlayer.init(this)
        val bars = SystemBarStyle.light(0, 0)
        enableEdgeToEdge(bars, bars)
        setContent {
            PassengerScreen(
                onBack = ::finish,
                onStart = {
                    if (!Passenger.start(this)) Toast.makeText(this, R.string.no_wifi, Toast.LENGTH_LONG).show()
                },
            )
        }
    }
}

@Composable
fun PassengerScreen(onBack: () -> Unit, onStart: () -> Unit) {
    Page {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RoundButton(R.drawable.ic_arrow_back_ios_new, R.string.back, 48.dp, onClick = onBack)
                ScreenTitle(R.string.passenger)
            }
            WatchCard(CarPlayer.currentVideo ?: CarPlayer.library.continueWatching)
            val url = Passenger.url
            QrCard(
                R.drawable.ic_qr_code_2,
                stringResource(R.string.passenger_control),
                stringResource(if (url == null) R.string.passenger_control_hint else R.string.passenger_control_on),
                url,
            ) {
                if (url == null) {
                    WideButton(R.drawable.ic_qr_code_2, R.string.passenger_start, Look.Sky, onClick = onStart)
                } else {
                    WideButton(R.drawable.ic_close, R.string.passenger_stop, Look.Peach) { Passenger.stop() }
                }
            }
        }
    }
}
