package com.example.ecodriver.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ecodriver.data.ConnectionState
import com.example.ecodriver.data.Cue
import com.example.ecodriver.data.HarshEvent
import com.example.ecodriver.data.KEY_KEEP_SCREEN_ON
import com.example.ecodriver.data.TripState
import com.example.ecodriver.data.ecoPrefs
import com.example.ecodriver.data.ecuStatus
import com.example.ecodriver.data.elapsedText
import com.example.ecodriver.data.instantMpg
import com.example.ecodriver.data.instantMpgText
import com.example.ecodriver.data.tripMpg
import com.example.ecodriver.data.tripMpgText
import com.example.ecodriver.ui.theme.Amber
import com.example.ecodriver.ui.theme.Background
import com.example.ecodriver.ui.theme.Blue
import com.example.ecodriver.ui.theme.ButtonGreen
import com.example.ecodriver.ui.theme.CardBg
import com.example.ecodriver.ui.theme.TextPrimary
import com.example.ecodriver.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

private val DarkOnColor = Color(0xFF1A1200)
private const val SCALE_MAX_MPG = 60.0

@Composable
fun DashboardScreen() {
    val view = LocalView.current
    val keepOn = remember { ecoPrefs(view.context).getBoolean(KEY_KEEP_SCREEN_ON, false) }
    DisposableEffect(keepOn) {
        view.keepScreenOn = keepOn
        onDispose { view.keepScreenOn = false }
    }
    GlanceDashboard(
        connected = ecuStatus == ConnectionState.Connected,
        elapsedMs = TripState.nowMs - TripState.startMs,
        distanceMi = TripState.distanceMi,
        instantMpg = instantMpg(TripState.mph, TripState.galPerHour),
        tripMpg = tripMpg(TripState.distanceMi, TripState.fuelGal),
        cue = TripState.cue,
    )
}

@Composable
private fun GlanceDashboard(
    connected: Boolean,
    elapsedMs: Long,
    distanceMi: Double,
    instantMpg: Double?,
    tripMpg: Double?,
    cue: Cue,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Background)
            .padding(24.dp)
    ) {
        TopRow(connected, elapsedMs, distanceMi)

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("NOW", color = TextSecondary, fontSize = 16.sp, letterSpacing = 3.sp)
            Text(
                instantMpgText(instantMpg),
                color = ButtonGreen,
                fontSize = 168.sp,
                lineHeight = 168.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text("MPG", color = TextPrimary, fontSize = 22.sp)
        }

        TripBar(instantMpg, tripMpg)
        Spacer(Modifier.height(32.dp))
        CueCard(cue)
    }
}

@Composable
private fun TopRow(connected: Boolean, elapsedMs: Long, distanceMi: Double) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(10.dp)
                .background(if (connected) ButtonGreen else TextSecondary, CircleShape)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            if (connected) "Logging · ${elapsedText(elapsedMs)}" else "Waiting for car",
            color = TextPrimary,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f),
        )
        Text(String.format(Locale.US, "%.1f mi", distanceMi), color = TextPrimary, fontSize = 14.sp)
    }
}

@Composable
private fun TripBar(instantMpg: Double?, tripMpg: Double?) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            Text("Trip average", color = TextSecondary, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Text("${tripMpgText(tripMpg)} MPG", color = TextPrimary, fontSize = 16.sp)
        }
        Spacer(Modifier.height(12.dp))

        // Scale labels over their tick marks, like a car's bar-graph MPG meter
        Box(Modifier.fillMaxWidth()) {
            Text("0", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.align(Alignment.CenterStart))
            Text("${SCALE_MAX_MPG.toInt() / 2}", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.align(Alignment.Center))
            Text("${SCALE_MAX_MPG.toInt()}", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.align(Alignment.CenterEnd))
        }
        val lit = litSegments(instantMpg)
        val tripIndex = tripMpg?.let(::segmentIndex)
        Canvas(Modifier.fillMaxWidth().height(52.dp)) {
            val gap = 3.dp.toPx()
            val segW = (size.width - gap * (GAUGE_SEGMENTS - 1)) / GAUGE_SEGMENTS
            val tickH = 6.dp.toPx()
            val barTop = tickH + 4.dp.toPx()
            val barH = size.height - barTop
            val radius = CornerRadius(2.dp.toPx())

            // Tick under 0, half and full scale; dots at the quarters
            for (q in 0..4) {
                val x = (q / 4f) * (size.width - segW) + segW / 2
                val w = if (q % 2 == 0) 6.dp.toPx() else 4.dp.toPx()
                val h = if (q % 2 == 0) tickH else 4.dp.toPx()
                drawRect(TextSecondary, Offset(x - w / 2, tickH - h), Size(w, h))
            }
            for (i in 0 until GAUGE_SEGMENTS) {
                val x = i * (segW + gap)
                val isTrip = i == tripIndex
                // The trip-average segment stands taller, the rest leave room above
                val top = if (isTrip) barTop else barTop + barH * 0.3f
                val color = when {
                    isTrip -> TextPrimary
                    i < lit -> ButtonGreen
                    else -> CardBg
                }
                drawRoundRect(color, Offset(x, top), Size(segW, size.height - top), radius)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            LegendKey(ButtonGreen, "Now")
            Spacer(Modifier.width(16.dp))
            LegendKey(TextPrimary, "Trip average")
        }
    }
}

@Composable
private fun LegendKey(color: Color, label: String) {
    Box(Modifier.size(10.dp).background(color, RoundedCornerShape(2.dp)))
    Spacer(Modifier.width(6.dp))
    Text(label, color = TextSecondary, fontSize = 12.sp)
}

private const val GAUGE_SEGMENTS = 20 // 3 MPG each on a 0-60 scale

/** Segments lit for this MPG: each one lights once the value reaches its upper edge (rounded). */
internal fun litSegments(mpg: Double?): Int =
    mpg?.let { (it / SCALE_MAX_MPG * GAUGE_SEGMENTS).roundToInt().coerceIn(0, GAUGE_SEGMENTS) } ?: 0

/** Segment that contains this MPG; anything past full scale lands on the last one. */
internal fun segmentIndex(mpg: Double): Int =
    (mpg / SCALE_MAX_MPG * GAUGE_SEGMENTS).toInt().coerceIn(0, GAUGE_SEGMENTS - 1)

@Composable
private fun CueCard(cue: Cue) {
    val (bg, icon, title, body) = when (cue) {
        is Cue.Harsh -> if (cue.event == HarshEvent.Brake) {
            CueStyle(Amber, "!", "Harsh braking", "Ease off sooner before stops")
        } else {
            CueStyle(Amber, "!", "Hard acceleration", "Press the gas more gently")
        }
        is Cue.Idling -> CueStyle(Amber, "!", "Idling ${cue.seconds} s", "Turn the engine off if you'll wait longer.")
        Cue.Coasting -> CueStyle(Blue, "↓", "Coasting · fuel cut", "Nice, keep lifting early.")
        Cue.Steady -> CueStyle(CardBg, "✓", "Steady", "Smooth driving saves fuel.")
    }
    val fg = if (bg == CardBg) TextPrimary else DarkOnColor

    Row(
        Modifier
            .fillMaxWidth()
            .background(bg, RoundedCornerShape(20.dp))
            .padding(22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .background(fg.copy(alpha = 0.15f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(icon, color = fg, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(16.dp))
        Column {
            Text(title, color = fg, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Text(body, color = fg, fontSize = 16.sp)
        }
    }
}

private data class CueStyle(val bg: Color, val icon: String, val title: String, val body: String)

@Preview(widthDp = 390, heightDp = 844)
@Composable
internal fun GlanceDashboardPreview() {
    GlanceDashboard(
        connected = true,
        elapsedMs = 12 * 60_000L + 48_000L,
        distanceMi = 6.3,
        instantMpg = 42.0,
        tripMpg = 29.6,
        cue = Cue.Harsh(HarshEvent.Brake),
    )
}
