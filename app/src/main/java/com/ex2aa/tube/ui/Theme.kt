package com.ex2aa.tube.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import com.ex2aa.tube.R

/** Colours and type sampled from the Figma screens. */
object Look {
    val Navy = Color(0xFF203E60)
    val Muted = Color(0xFF566B83)
    val Blue = Color(0xFF336FA3)
    val Line = Color(0xFFE3EAF2)
    val Field = Color(0xFFEFF4FA)

    val Card = listOf(Color.White, Color(0xFFF1F5FB))
    val Primary = listOf(Color(0xFF6EA3D4), Color(0xFF336FA3))
    val Sky = listOf(Color(0xFFD6E8F6), Color(0xFFA8CDE8))
    val Peach = listOf(Color(0xFFFFE6D6), Color(0xFFFFD3B6))
    val Coral = listOf(Color(0xFFFAD3CC), Color(0xFFEEACA0))
    val Page = listOf(Color(0xFFFCE6D8), Color(0xFFF1F4FA), Color(0xFFD9E8F5), Color(0xFFECE8EF))

    private val Jakarta = FontFamily(
        Font(R.font.jakarta_medium, FontWeight.Medium),
        Font(R.font.jakarta_semibold, FontWeight.SemiBold),
        Font(R.font.jakarta_bold, FontWeight.Bold),
    )
    private val Bricolage = FontFamily(Font(R.font.bricolage_bold, FontWeight.Bold))

    fun heading(size: TextUnit) =
        TextStyle(color = Navy, fontFamily = Bricolage, fontWeight = FontWeight.Bold, fontSize = size)

    fun strong(size: TextUnit) =
        TextStyle(color = Navy, fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = size)

    fun body(size: TextUnit) =
        TextStyle(color = Muted, fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = size)
}

/** The peach-to-blue page every screen sits on. */
@Composable
fun Page(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    MaterialTheme(
        lightColorScheme(primary = Look.Blue, onSurface = Look.Navy, onSurfaceVariant = Look.Muted)
    ) {
        Box(
            modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        Look.Page,
                        start = Offset(Float.POSITIVE_INFINITY, 0f),
                        end = Offset(0f, Float.POSITIVE_INFINITY),
                    )
                ),
            content = content,
        )
    }
}
