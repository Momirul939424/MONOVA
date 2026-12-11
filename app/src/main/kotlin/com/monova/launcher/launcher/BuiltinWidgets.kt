package com.monova.launcher.launcher

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.BatteryManager
import android.view.KeyEvent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.clickable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun BuiltinWidget(type: String, weather: String, onWeatherEdit: () -> Unit, modifier: Modifier = Modifier) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
    Surface(modifier.padding(4.dp).clip(shape), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)) {
        Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.CenterStart) {
            when (type) {
                "clock" -> ClockW(); "date" -> DateW(); "battery" -> BatteryW()
                "calendar" -> CalendarW(); "weather" -> WeatherW(weather, onWeatherEdit); "music" -> MusicW()
            }
        }
    }
}

@Composable private fun now(): LocalDateTime {
    var t by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { t = LocalDateTime.now(); delay(1000L * (60 - t.second)) } }
    return t
}

@Composable private fun ClockW() {
    val t = now()
    Column {
        Text(t.format(DateTimeFormatter.ofPattern("HH:mm")), fontSize = 40.sp, fontWeight = FontWeight.Light)
    }
}
@Composable private fun DateW() {
    val t = now()
    Text(t.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())), fontSize = 16.sp, fontWeight = FontWeight.Medium)
}
@Composable private fun BatteryW() {
    val ctx = LocalContext.current
    var pct by remember { mutableIntStateOf(-1) }; var charging by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) {
        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (i != null) {
            pct = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) * 100 / i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val s = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1); charging = s == BatteryManager.BATTERY_STATUS_CHARGING || s == BatteryManager.BATTERY_STATUS_FULL
        }
        delay(30_000) } }
    Text("Battery $pct%${if (charging) " ⚡" else ""}", fontSize = 14.sp)
}
@Composable private fun CalendarW() {
    val today = LocalDate.now(); val first = today.withDayOfMonth(1)
    val offset = (first.dayOfWeek.value - 1) // Monday-first
    Column {
        Text(today.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())), fontWeight = FontWeight.Medium, fontSize = 13.sp)
        LazyVerticalGrid(GridCells.Fixed(7), userScrollEnabled = false) {
            items(offset + today.lengthOfMonth()) { i ->
                val d = i - offset + 1
                val isToday = d == today.dayOfMonth
                Text(if (d > 0) "$d" else "", fontSize = 11.sp,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
/** Weather is manual: MONOVA requests no INTERNET/location permission, so it never fetches live data. */
@Composable private fun WeatherW(w: String, onEdit: () -> Unit) {
    val (temp, cond) = w.split("|").let { it[0] to it.getOrElse(1) { "" } }
    Row(Modifier.clickable(onClick = onEdit), verticalAlignment = Alignment.CenterVertically) {
        Text(temp, fontSize = 30.sp, fontWeight = FontWeight.Light); Spacer(Modifier.width(10.dp)); Text("$cond  ·  tap to edit", fontSize = 12.sp)
    }
}
/** Music: sends standard media key events to whichever player is active (no notification-listener permission). */
@Composable private fun MusicW() {
    val ctx = LocalContext.current
    fun send(code: Int) {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code)); am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        TextButton({ send(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }) { Text("⏮") }
        TextButton({ send(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }) { Text("⏯") }
        TextButton({ send(KeyEvent.KEYCODE_MEDIA_NEXT) }) { Text("⏭") }
    }
}
