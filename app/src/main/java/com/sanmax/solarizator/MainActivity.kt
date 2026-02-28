package com.sanmax.solarizator

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.delay
import java.time.*
import java.util.*
import kotlin.math.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(color = Color(0xFF0A0A0A)) {
                    SolarizatorApp()
                }
            }
        }
    }
}

@Composable
fun SolarizatorApp() {
    val context = LocalContext.current
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }

    var lat by remember { mutableStateOf(50.45) }
    var lon by remember { mutableStateOf(30.52) }
    var isAutoLocation by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
            isAutoLocation = true
        }
    }

    @SuppressLint("MissingPermission")
    fun updateGPS() {
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
            .addOnSuccessListener { location ->
                location?.let {
                    lat = it.latitude
                    lon = it.longitude
                }
            }
    }

    LaunchedEffect(isAutoLocation) {
        if (isAutoLocation) {
            while (isAutoLocation) {
                updateGPS()
                delay(30000)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        SolarizatorScreen(lat, lon)

        IconButton(
            onClick = { showSettings = true },
            modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
        ) {
            Text("⚙️", fontSize = 24.sp)
        }

        if (showSettings) {
            AlertDialog(
                onDismissRequest = { showSettings = false },
                containerColor = Color(0xFF1A1A1A),
                title = { Text("Settings", color = Color.White) },
                text = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = isAutoLocation,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        val hasPermission = ContextCompat.checkSelfPermission(
                                            context, Manifest.permission.ACCESS_FINE_LOCATION
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasPermission) isAutoLocation = true
                                        else locationPermissionLauncher.launch(
                                            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                                        )
                                    } else isAutoLocation = false
                                }
                            )
                            Text("Auto GPS", color = Color.White)
                        }

                        if (!isAutoLocation) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = lat.toString(),
                                onValueChange = { lat = it.toDoubleOrNull() ?: lat },
                                label = { Text("Latitude") }
                            )
                            OutlinedTextField(
                                value = lon.toString(),
                                onValueChange = { lon = it.toDoubleOrNull() ?: lon },
                                label = { Text("Longitude") }
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = { showSettings = false }) { Text("Save") }
                }
            )
        }
    }
}

@Composable
fun SolarizatorScreen(lat: Double, lon: Double) {
    var currentTime by remember { mutableStateOf(LocalDateTime.now()) }

    LaunchedEffect(Unit) {
        while (true) {
            currentTime = LocalDateTime.now()
            delay(50)
        }
    }

    val solar = calculateSolarTimes(lat, lon, currentTime.toLocalDate())
    val stats = calculateSolarTimeStats(currentTime, solar)
    val activeColor = if (stats.isDay) Color(0xFFFFCC00) else Color(0xFF5D76CB)

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "SOLARIZATOR",
            color = Color.White,
            letterSpacing = 6.sp,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.padding(top = 40.dp)
        )

        Box(contentAlignment = Alignment.Center) {
            SolarClockFace(stats, activeColor)
            Text(
                text = if (stats.isDay) "SOLAR DAY" else "DEEP NIGHT",
                color = activeColor.copy(alpha = 0.5f),
                fontSize = 10.sp,
                modifier = Modifier.offset(y = 40.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 60.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            SpeedModule("DAY INDEX", stats.daySpeed, Color(0xFFFFD700), stats.isDay)
            SpeedModule("NIGHT INDEX", stats.nightSpeed, Color(0xFF4169E1), !stats.isDay)
        }

        Text(
            text = "Lat: ${String.format("%.2f", lat)} Lon: ${String.format("%.2f", lon)}",
            color = Color.Gray,
            fontSize = 10.sp,
            modifier = Modifier.padding(bottom = 10.dp)
        )
    }
}

@Composable
fun SolarClockFace(stats: SolarStats, accentColor: Color) {
    Canvas(modifier = Modifier.size(280.dp)) {
        val center = Offset(size.width / 2, size.height / 2)
        val radius = size.width / 2

        for (i in 0 until 60) {
            val isHour = i % 5 == 0
            val angle = i * 6f
            val lineLength = if (isHour) 25f else 10f
            val stroke = if (isHour) 3f else 1f
            val color = if (isHour) Color.White.copy(alpha = 0.6f) else Color.Gray.copy(alpha = 0.3f)

            val start = Offset(
                center.x + (radius - lineLength) * cos(Math.toRadians(angle.toDouble())).toFloat(),
                center.y + (radius - lineLength) * sin(Math.toRadians(angle.toDouble())).toFloat()
            )
            val end = Offset(
                center.x + radius * cos(Math.toRadians(angle.toDouble())).toFloat(),
                center.y + radius * sin(Math.toRadians(angle.toDouble())).toFloat()
            )
            drawLine(color, start, end, strokeWidth = stroke)
        }

        rotate(stats.hourAngle - 90f, center) {
            drawLine(Color.White, center, center.copy(x = center.x + radius * 0.5f), strokeWidth = 10f, cap = StrokeCap.Round)
        }
        rotate(stats.minuteAngle - 90f, center) {
            drawLine(Color.White.copy(alpha = 0.8f), center, center.copy(x = center.x + radius * 0.75f), strokeWidth = 6f, cap = StrokeCap.Round)
        }
        rotate(stats.secondAngle - 90f, center) {
            drawLine(accentColor, center, center.copy(x = center.x + radius * 0.9f), strokeWidth = 3f, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun SpeedModule(label: String, speed: Double, color: Color, isActive: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = if (isActive) color else Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text(
            text = String.format(Locale.US, "%.3f", speed),
            color = if (isActive) color else Color.DarkGray,
            fontSize = 28.sp,
            fontWeight = FontWeight.Light
        )
        Text("rel/sec", color = Color.DarkGray, fontSize = 9.sp)
    }
}

data class SolarStats(
    val hourAngle: Float,
    val minuteAngle: Float,
    val secondAngle: Float,
    val daySpeed: Double,
    val nightSpeed: Double,
    val isDay: Boolean
)

data class SolarTimes(val sunrise: LocalDateTime, val sunset: LocalDateTime)

fun calculateSolarTimes(lat: Double, lon: Double, date: LocalDate): SolarTimes {
    val dayOfYear = date.dayOfYear
    val declination = 23.45 * sin(Math.toRadians(360.0 / 365.0 * (dayOfYear - 81)))
    val hAngle = acos(-tan(Math.toRadians(lat)) * tan(Math.toRadians(declination)))
    val dayLengthHours = 2 * Math.toDegrees(hAngle) / 15.0

    val transit = LocalDateTime.of(date, LocalTime.of(12, 0))
    val halfDayMinutes = (dayLengthHours * 60 / 2).toLong()

    return SolarTimes(
        sunrise = transit.minusMinutes(halfDayMinutes),
        sunset = transit.plusMinutes(halfDayMinutes)
    )
}

fun calculateSolarTimeStats(now: LocalDateTime, solar: SolarTimes): SolarStats {
    val dayDurationSec = max(1.0, Duration.between(solar.sunrise, solar.sunset).seconds.toDouble())
    val nightDurationSec = max(1.0, 86400.0 - dayDurationSec)

    val daySpeed = 43200.0 / dayDurationSec
    val nightSpeed = 43200.0 / nightDurationSec

    val isCurrentDay = isDay()

    val totalSecondsInSolarCycle = if (isCurrentDay) {
        val elapsedDaySec = Duration.between(solar.sunrise, now).toMillis() / 1000.0
        (elapsedDaySec * daySpeed) + (6.0 * 3600.0)
    } else {
        val timeSinceSunset = if (now.isAfter(solar.sunset)) {
            Duration.between(solar.sunset, now).toMillis() / 1000.0
        } else {
            Duration.between(solar.sunset.minusDays(1), now).toMillis() / 1000.0
        }
        (timeSinceSunset * nightSpeed) + (18.0 * 3600.0)
    }

    return SolarStats(
        hourAngle = (totalSecondsInSolarCycle / 3600.0).toFloat() * 30f,
        minuteAngle = ((totalSecondsInSolarCycle % 3600.0) / 60.0).toFloat() * 6f,
        secondAngle = (totalSecondsInSolarCycle % 60.0).toFloat() * 6f,
        daySpeed = daySpeed,
        nightSpeed = nightSpeed,
        isDay = isCurrentDay
    )
}