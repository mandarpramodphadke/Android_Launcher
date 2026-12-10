package com.ailauncher.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ailauncher.domain.model.HomeLayout
import com.ailauncher.domain.model.HomePart
import com.ailauncher.presentation.theme.LauncherTheme

/*
 * DRAWER_STYLES (1.19): a sketch of the home screen with the chosen layout and parts, redrawn as
 * they change. Sample shapes only: the real home screen shows the user's own apps and readings.
 */

private val Wallpaper = Brush.verticalGradient(listOf(Color(0xFF26364F), Color(0xFF3E5A7A), Color(0xFF6F7FA0)))
private val Ink = Color.White
private val Veil = Color.White.copy(alpha = 0.18f)

@Composable
internal fun HomeLayoutPreview(layout: HomeLayout, parts: Set<HomePart>, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(LauncherTheme.tokens.radii.l)
    val described = parts.joinToString { it.label }.ifEmpty { "the clock only" }
    Box(
        modifier
            .fillMaxWidth()
            .height(230.dp)
            .clip(shape)
            .background(Wallpaper)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clearAndSetSemantics { contentDescription = "Preview of the ${layout.label} home layout: $described" },
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
            val clockSize = when (layout) {
                HomeLayout.FOCUS -> 46.sp
                HomeLayout.PRODUCTIVITY, HomeLayout.TECHNICAL -> 32.sp
                else -> 38.sp
            }
            Text("9:41", style = TextStyle(fontSize = clockSize, fontWeight = FontWeight.Light, color = Ink, letterSpacing = (-1).sp))
            Text("Thu 10 Dec", style = MaterialTheme.typography.labelSmall, color = Ink.copy(alpha = 0.85f))
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (HomePart.CHIPS in parts || HomePart.STATUS_LINE in parts) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (HomePart.STATUS_LINE in parts) Pill("Battery 82% · RAM 61%")
                        if (HomePart.CHIPS in parts) {
                            Pill("Gym 7:00")
                            Pill("3 to-dos")
                        }
                    }
                }
                if (HomePart.AGENDA in parts) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        AgendaSample("NOW", "Deep work")
                        AgendaSample("PLAN", "Review 14:00")
                        AgendaSample("TO-DOS", "3 open")
                    }
                }
                if (HomePart.SYSTEM_READOUT in parts) ReadoutSample()
            }
            Spacer(Modifier.weight(1f))
            repeat(2) {
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    repeat(4) { Box(Modifier.size(20.dp).background(Veil, RoundedCornerShape(6.dp))) }
                }
            }
            if (HomePart.PAGE_INDICATOR in parts) {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.Center) {
                    Box(Modifier.size(width = 10.dp, height = 4.dp).background(Ink, CircleShape))
                    Spacer(Modifier.width(3.dp))
                    Box(Modifier.size(4.dp).background(Ink.copy(alpha = 0.5f), CircleShape))
                }
            }
            if (HomePart.SWIPE_HINT in parts) {
                Text("⌃", color = Ink.copy(alpha = 0.8f), fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp).background(Veil, CircleShape).padding(6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                repeat(5) { Box(Modifier.size(16.dp).background(Ink.copy(alpha = 0.55f), CircleShape)) }
            }
        }
    }
}

@Composable
private fun Pill(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = Ink,
        maxLines = 1,
        modifier = Modifier.background(Veil, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
private fun AgendaSample(label: String, text: String) {
    Column(Modifier.background(Veil, RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 3.dp)) {
        Text(label, fontSize = 7.sp, color = Ink.copy(alpha = 0.8f), maxLines = 1)
        Text(text, style = MaterialTheme.typography.labelSmall, color = Ink, maxLines = 1)
    }
}

@Composable
private fun ReadoutSample() {
    Row(Modifier.fillMaxWidth().background(Veil, RoundedCornerShape(8.dp)).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("CPU" to 0.54f, "RAM" to 0.61f, "BAT" to 0.82f, "DISK" to 0.41f).forEach { (name, fill) ->
            Column(Modifier.weight(1f)) {
                Text(name, fontSize = 8.sp, fontFamily = FontFamily.Monospace, color = Ink)
                Box(Modifier.fillMaxWidth().height(2.dp).background(Ink.copy(alpha = 0.3f))) {
                    Box(Modifier.fillMaxWidth(fill).height(2.dp).background(Ink))
                }
            }
        }
    }
}
