package com.sanmax.solarizator
import java.util.Calendar

fun isDay(): Boolean {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return hour in 6..21
}