package com.sanmax.solarizator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.time.*
import java.util.*
import kotlin.math.*

// --- МОДЕЛІ ДАНИХ ---

enum class Language { EN, UK }

data class AppStrings(
    val dayIndex: String, val nightIndex: String,
    val realDuration: String, val menu: String, val manualLoc: String, val close: String,
    val aboutBtn: String, val aboutTitle: String, val aboutText: String
)

val stringsEn = AppStrings(
    "DAY INDEX", "NIGHT INDEX", "real duration", "Menu", "Search City...", "Close",
    "About App", "SOLAR TIME CONCEPT",
    "This clock ignores standard 60-minute hours. Instead, it divides daylight and night into exactly 12 'solar hours' each.\n\n" +
            "• In summer, day hours are longer.\n" +
            "• In winter, they are shorter.\n\n" +
            "The 'Index' shows the speed of a solar second relative to a standard one. Calculations are based on your GPS coordinates and the Equation of Time."
)

val stringsUk = AppStrings(
    "ІНДЕКС ДНЯ", "ІНДЕКС НОЧІ", "реальна тривалість", "Меню", "Пошук міста...", "Закрити",
    "Про додаток", "КОНЦЕПЦІЯ СОНЯЧНОГО ЧАСУ",
    "Цей годинник ігнорує стандартні 60-хвилинні години. Замість цього він ділить світловий день та ніч рівно на 12 «сонячних годин» кожен.\n\n" +
            "• Влітку денні години довші.\n" +
            "• Взимку вони коротші.\n\n" +
            "«Індекс» показує швидкість сонячної секунди відносно стандартної. Розрахунки базуються на ваших координатах та рівнянні часу."
)

data class SolarStats(val hourAngle: Float, val minuteAngle: Float, val secondAngle: Float, val daySpeed: Double, val nightSpeed: Double, val isDay: Boolean)
data class SolarTimes(val sunrise: LocalDateTime, val sunset: LocalDateTime, val transit: LocalDateTime)

data class CityResult(
    @SerializedName("display_name") val displayName: String,
    val lat: String, val lon: String
)

// --- МЕРЕЖА ---

interface NominatimApi {
    @GET("search?format=json&limit=5")
    suspend fun searchCity(@Query("q") query: String): List<CityResult>
}

val cityApi: NominatimApi = Retrofit.Builder()
    .baseUrl("https://nominatim.openstreetmap.org/")
    .client(OkHttpClient.Builder().addInterceptor { chain ->
        chain.proceed(chain.request().newBuilder().header("User-Agent", "Solarizator/1.0").build())
    }.build())
    .addConverterFactory(GsonConverterFactory.create())
    .build()
    .create(NominatimApi::class.java)

// --- ГОЛОВНА АКТИВНІСТЬ ---

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var currentLang by remember { mutableStateOf(Language.UK) }
            val strings = if (currentLang == Language.EN) stringsEn else stringsUk

            MaterialTheme {
                HourLengthApp(strings,
                    onLangChange = { currentLang = if (currentLang == Language.EN) Language.UK else Language.EN }
                )
            }
        }
    }
}

@Composable
fun HourLengthApp(s: AppStrings, onLangChange: () -> Unit) {
    var lat by remember { mutableStateOf(50.45) }
    var lon by remember { mutableStateOf(30.52) }
    var showSettings by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) } // Стан для вікна опису
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<CityResult>>(emptyList()) }

    LaunchedEffect(searchQuery) {
        if (searchQuery.length > 2) {
            delay(700)
            searchResults = try {
                withContext(Dispatchers.IO) { cityApi.searchCity(searchQuery) }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    HourLengthScreen(lat, lon, s, onSettingsClick = { showSettings = true })

    // ВІКНО НАЛАШТУВАНЬ
    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            containerColor = Color(0xFF1A1A1A),
            title = { Text(s.menu, color = Color.White) },
            text = {
                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = onLangChange) { Text("🌐 Language", color = Color.Cyan) }
                        TextButton(onClick = { showAbout = true }) {
                            Icon(Icons.Default.Info, null, Modifier.size(18.dp), tint = Color.Yellow)
                            Spacer(Modifier.width(4.dp))
                            Text(s.aboutBtn, color = Color.Yellow)
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text(s.manualLoc) },
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White)
                    )
                    LazyColumn(Modifier.heightIn(max = 200.dp)) {
                        items(searchResults) { city ->
                            Text(
                                text = city.displayName,
                                color = Color.LightGray,
                                modifier = Modifier
                                    .padding(8.dp)
                                    .clickable {
                                        lat = city.lat.toDoubleOrNull() ?: 50.45
                                        lon = city.lon.toDoubleOrNull() ?: 30.52
                                        showSettings = false
                                    }
                            )
                        }
                    }
                }
            },
            confirmButton = { Button(onClick = { showSettings = false }) { Text(s.close) } }
        )
    }

    // ОКРЕМЕ ВІКНО "ПРО ДОДАТОК"
    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            containerColor = Color(0xFF252525),
            title = { Text(s.aboutTitle, color = Color.Yellow, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Text(s.aboutText, color = Color.White, fontSize = 14.sp, lineHeight = 20.sp)
            },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) { Text(s.close, color = Color.Cyan) }
            }
        )
    }
}

@Composable
fun HourLengthScreen(lat: Double, lon: Double, s: AppStrings, onSettingsClick: () -> Unit) {
    var currentTime by remember { mutableStateOf(LocalDateTime.now()) }
    var showDayDetails by remember { mutableStateOf(false) }
    var showNightDetails by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            currentTime = LocalDateTime.now()
            delay(50)
        }
    }

    val solar = calculateSolarTimes(lat, lon, currentTime.toLocalDate())
    val stats = calculateSolarTimeStats(currentTime, solar)

    val contentColor = if (stats.isDay) Color.Black else Color.White

    val backgroundBrush = if (stats.isDay) {
        Brush.verticalGradient(listOf(Color(0xFF4FAAFF), Color(0xFFCAE9FF)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF000428), Color(0xFF004E92)))
    }

    Box(Modifier.fillMaxSize().background(backgroundBrush)) {
        Column(
            modifier = Modifier.fillMaxSize().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.padding(top = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("HOUR LENGTH", color = contentColor, letterSpacing = 6.sp, fontSize = 14.sp)
                Text("CLOCK", color = contentColor, letterSpacing = 12.sp, fontSize = 28.sp, fontWeight = FontWeight.Black)
            }

            SolarClockFace(stats, contentColor)

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 40.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SpeedModule(
                    modifier = Modifier.weight(1f),
                    label = if (showDayDetails) "" else s.dayIndex,
                    speed = stats.daySpeed,
                    activeColor = if (stats.isDay) Color(0xFFE67E22) else Color(0xFFFF8C00),
                    isActive = stats.isDay,
                    contentColor = contentColor,
                    isDetail = showDayDetails,
                    realDurLabel = s.realDuration
                ) { showDayDetails = !showDayDetails }

                Spacer(modifier = Modifier.width(16.dp))

                SpeedModule(
                    modifier = Modifier.weight(1f),
                    label = if (showNightDetails) "" else s.nightIndex,
                    speed = stats.nightSpeed,
                    activeColor = Color(0xFF6495ED),
                    isActive = !stats.isDay,
                    contentColor = contentColor,
                    isDetail = showNightDetails,
                    realDurLabel = s.realDuration
                ) { showNightDetails = !showNightDetails }
            }

            IconButton(onClick = onSettingsClick) {
                Icon(Icons.Default.Settings, null, tint = contentColor.copy(alpha = 0.6f))
            }
        }
    }
}

@Composable
fun SpeedModule(
    modifier: Modifier = Modifier,
    label: String, speed: Double, activeColor: Color, isActive: Boolean,
    contentColor: Color, isDetail: Boolean, realDurLabel: String, onClick: () -> Unit
) {
    val surfaceColor = if (contentColor == Color.Black) Color.Black.copy(alpha = 0.05f)
    else Color.White.copy(alpha = 0.1f)
    val borderColor = if (isActive) activeColor.copy(alpha = 0.5f) else contentColor.copy(alpha = 0.15f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(surfaceColor)
            .border(width = 1.dp, color = borderColor, shape = RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(12.dp)
            .height(95.dp),
        verticalArrangement = Arrangement.Center
    ) {
        val labelColor = if (isActive) activeColor else contentColor.copy(alpha = 0.7f)
        val valueColor = if (isActive) activeColor else contentColor.copy(alpha = 0.6f)

        if (label.isNotEmpty()) {
            Text(label, color = labelColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        val timeText = if (isDetail) {
            val totalSec = (3600.0 / speed).toInt()
            "${totalSec / 60}m ${totalSec % 60}s"
        } else String.format(Locale.US, "%.3f", speed)

        Text(text = timeText, color = valueColor, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(text = if (isDetail) realDurLabel else "rel/sec", color = contentColor.copy(alpha = 0.5f), fontSize = 9.sp)
    }
}

@Composable
fun SolarClockFace(stats: SolarStats, contentColor: Color) {
    Canvas(Modifier.size(280.dp)) {
        val center = Offset(size.width / 2, size.height / 2)
        val radius = size.width / 2
        for (i in 0 until 60) {
            val angle = i * 6f
            val isH = i % 5 == 0
            val lineLen = if(isH) 20f else 8f
            val start = Offset(
                center.x + (radius - lineLen) * cos(Math.toRadians(angle.toDouble())).toFloat(),
                center.y + (radius - lineLen) * sin(Math.toRadians(angle.toDouble())).toFloat()
            )
            val end = Offset(
                center.x + radius * cos(Math.toRadians(angle.toDouble())).toFloat(),
                center.y + radius * sin(Math.toRadians(angle.toDouble())).toFloat()
            )
            drawLine(contentColor.copy(alpha = if (isH) 0.6f else 0.2f), start, end, strokeWidth = if (isH) 4f else 2f)
        }
        rotate(stats.hourAngle - 90f, center) { drawLine(contentColor, center, center.copy(x = center.x + radius * 0.5f), 8f, StrokeCap.Round) }
        rotate(stats.minuteAngle - 90f, center) { drawLine(contentColor.copy(alpha = 0.7f), center, center.copy(x = center.x + radius * 0.7f), 5f, StrokeCap.Round) }
        rotate(stats.secondAngle - 90f, center) { drawLine(if(stats.isDay) Color(0xFFE67E22) else Color(0xFF6495ED), center, center.copy(x = center.x + radius * 0.85f), 3f, StrokeCap.Round) }
    }
}

// --- РОЗРАХУНКИ (БЕЗ ЗМІН) ---

fun calculateSolarTimes(lat: Double, lon: Double, date: LocalDate): SolarTimes {
    val dayOfYear = date.dayOfYear
    val bVal = Math.toRadians(360.0 / 365.0 * (dayOfYear - 81))
    val eot = 9.87 * sin(2 * bVal) - 7.53 * cos(bVal) - 1.5 * sin(bVal)
    val zoneOffset = OffsetDateTime.now().offset.totalSeconds / 3600.0
    val lonCorr = (lon - (zoneOffset * 15.0)) * 4
    val noonMin = (12 * 60) - eot - lonCorr
    val transit = LocalDateTime.of(date, LocalTime.MIDNIGHT).plusMinutes(noonMin.toLong())
    val declination = 23.45 * sin(Math.toRadians(360.0 / 365.0 * (dayOfYear - 81)))
    val cosH = -tan(Math.toRadians(lat)) * tan(Math.toRadians(declination))
    val hDegrees = if (cosH >= 1.0) 0.0 else if (cosH <= -1.0) 180.0 else Math.toDegrees(acos(cosH))
    return SolarTimes(transit.minusMinutes((hDegrees * 4).toLong()), transit.plusMinutes((hDegrees * 4).toLong()), transit)
}

fun calculateSolarTimeStats(now: LocalDateTime, solar: SolarTimes): SolarStats {
    val isDay = now.isAfter(solar.sunrise) && now.isBefore(solar.sunset)
    val dayDur = max(1.0, Duration.between(solar.sunrise, solar.sunset).seconds.toDouble())
    val nightDur = 86400.0 - dayDur
    val dSpd = 43200.0 / dayDur
    val nSpd = 43200.0 / nightDur
    val solarSec: Double = if (isDay) 21600.0 + (Duration.between(solar.sunrise, now).toMillis() / 1000.0 * dSpd)
    else {
        val sinceSunset = if (now.isAfter(solar.sunset)) Duration.between(solar.sunset, now) else Duration.between(solar.sunset.minusDays(1), now)
        64800.0 + (sinceSunset.toMillis() / 1000.0 * nSpd)
    }
    val finalSec = solarSec % 86400.0
    return SolarStats((finalSec / 3600.0 * 30.0).toFloat(), ((finalSec % 3600.0) / 60.0 * 6.0).toFloat(), (finalSec % 60.0 * 6.0).toFloat(), dSpd, nSpd, isDay)
}