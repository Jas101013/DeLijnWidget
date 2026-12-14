package be.jasper.delijnwidget.data

import android.graphics.Color

data class StopInfo(
    val entityNumber: String,
    val stopNumber: String,
    val name: String,
    val extra: String = ""
)

data class LineStyle(
    val publicNumber: String,
    val description: String,
    val foreground: Int,
    val background: Int
)

data class Departure(
    val lineNumber: String,
    val entityNumber: String,
    val destination: String,
    val vias: String,
    val scheduledMs: Long,
    val expectedMs: Long,
    val realtime: Boolean,
    val cancelled: Boolean,
    val style: LineStyle,
    val ritNumber: String = ""
) {
    val delayMinutes: Int
        get() = ((expectedMs - scheduledMs) / 60000L).toInt()

    val minutesUntil: Int
        get() = ((expectedMs - System.currentTimeMillis()) / 60000L).toInt()
}

data class BusRoute(
    val id: String,
    val name: String,
    val lineNumber: String,
    val fromStop: StopInfo,
    val toStop: StopInfo,
    val lineBgColor: Int = Color.parseColor("#0083C9"),
    val lineFgColor: Int = Color.WHITE
)
