package be.jasper.delijnwidget.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.RemoteViews
import be.jasper.delijnwidget.R
import be.jasper.delijnwidget.data.Departure
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object HaltCardBinder {
    private val clock = SimpleDateFormat("HH:mm", Locale.GERMANY).apply {
        timeZone = TimeZone.getTimeZone("Europe/Brussels")
    }

    fun bindRemote(
        context: Context,
        views: RemoteViews,
        stopName: String,
        departure: Departure?
    ) {
        views.setTextViewText(R.id.stopName, stopName)
        views.setViewVisibility(R.id.btnDigitaalOpstappen, View.VISIBLE)
        views.setViewVisibility(R.id.btnIkZitErOp, View.VISIBLE)
        views.setViewVisibility(R.id.btnRefresh, View.VISIBLE)

        if (departure == null) {
            views.setTextViewText(R.id.destination, context.getString(R.string.no_departures))
            views.setTextViewText(R.id.lineNumber, "")
            views.setViewVisibility(R.id.busIcon, View.GONE)
            views.setViewVisibility(R.id.lineBadgeFrame, View.GONE)
            views.setViewVisibility(R.id.ritChip, View.GONE)
            views.setViewVisibility(R.id.cancelledLabel, View.GONE)
            views.setViewVisibility(R.id.etaContainer, View.GONE)
            views.setTextViewText(R.id.vias, "")
            views.setViewVisibility(R.id.timeAndDelayContainer, View.GONE)
            return
        }

        views.setViewVisibility(R.id.busIcon, View.VISIBLE)
        views.setViewVisibility(R.id.lineBadgeFrame, View.VISIBLE)
        views.setTextViewText(R.id.lineNumber, departure.style.publicNumber)
        views.setTextViewText(R.id.destination, departure.destination)
        views.setTextViewText(R.id.vias, departure.vias)

        if (departure.ritNumber.isNotBlank()) {
            views.setViewVisibility(R.id.ritChip, View.VISIBLE)
            views.setTextViewText(R.id.ritNumber, departure.ritNumber)
        } else {
            views.setViewVisibility(R.id.ritChip, View.GONE)
        }

        if (departure.cancelled) {
            views.setViewVisibility(R.id.cancelledLabel, View.VISIBLE)
            views.setViewVisibility(R.id.etaContainer, View.GONE)
            views.setImageViewBitmap(
                R.id.lineBadgeBg,
                roundRect(context, Color.parseColor("#F8BBD0"), 44, 24, 4f)
            )
            views.setTextColor(R.id.lineNumber, Color.parseColor("#C2185B"))

            val scheduled = clock.format(Date(departure.scheduledMs))
            views.setViewVisibility(R.id.timeAndDelayContainer, View.VISIBLE)
            views.setViewVisibility(R.id.scheduledTimeText, View.GONE)
            views.setTextViewText(R.id.delayChipText, scheduled)
            views.setImageViewBitmap(
                R.id.delayChipBg,
                roundRect(context, Color.parseColor("#FFCDD2"), chipWidth(scheduled), 20, 4f)
            )
            views.setTextColor(R.id.delayChipText, Color.parseColor("#C2185B"))
            return
        }

        views.setViewVisibility(R.id.cancelledLabel, View.GONE)
        views.setImageViewBitmap(
            R.id.lineBadgeBg,
            roundRect(context, departure.style.background, 44, 24, 4f)
        )
        views.setTextColor(R.id.lineNumber, departure.style.foreground)

        val minutes = departure.minutesUntil
        views.setViewVisibility(R.id.etaContainer, View.VISIBLE)
        views.setTextViewText(R.id.eta, if (minutes < 0) "0" else minutes.toString())

        val scheduled = clock.format(Date(departure.scheduledMs))
        val delay = departure.delayMinutes
        views.setViewVisibility(R.id.timeAndDelayContainer, View.VISIBLE)

        val (chipText, chipBgColor, chipTextColor, showScheduled) = when {
            delay > 0 -> Tuple("+$delay", Color.parseColor("#E53935"), Color.WHITE, true) // Red for delay
            delay < 0 -> Tuple("$delay", Color.parseColor("#007AFF"), Color.WHITE, true)  // Blue for early
            else -> Tuple(scheduled, Color.parseColor("#2E7D32"), Color.WHITE, false)     // Green for on time
        }

        if (showScheduled) {
            views.setViewVisibility(R.id.scheduledTimeText, View.VISIBLE)
            views.setTextViewText(R.id.scheduledTimeText, scheduled)
        } else {
            views.setViewVisibility(R.id.scheduledTimeText, View.GONE)
        }

        views.setTextViewText(R.id.delayChipText, chipText)
        views.setImageViewBitmap(
            R.id.delayChipBg,
            roundRect(context, chipBgColor, chipWidth(chipText), 20, 4f)
        )
        views.setTextColor(R.id.delayChipText, chipTextColor)
    }

    fun bindView(context: Context, root: View, stopName: String, departure: Departure?) {
        val stopNameTv = root.findViewById<TextView>(R.id.stopName)
        val destTv = root.findViewById<TextView>(R.id.destination)
        val lineTv = root.findViewById<TextView>(R.id.lineNumber)
        val badgeIv = root.findViewById<ImageView>(R.id.lineBadgeBg)
        val busIv = root.findViewById<ImageView>(R.id.busIcon)
        val lineBadgeFrame = root.findViewById<View>(R.id.lineBadgeFrame)
        val ritChip = root.findViewById<View>(R.id.ritChip)
        val ritTv = root.findViewById<TextView>(R.id.ritNumber)
        val cancelledTv = root.findViewById<TextView>(R.id.cancelledLabel)
        val etaContainer = root.findViewById<View>(R.id.etaContainer)
        val etaTv = root.findViewById<TextView>(R.id.eta)
        val viasTv = root.findViewById<TextView>(R.id.vias)
        val timeAndDelayContainer = root.findViewById<View>(R.id.timeAndDelayContainer)
        val scheduledTv = root.findViewById<TextView>(R.id.scheduledTimeText)
        val chipTv = root.findViewById<TextView>(R.id.delayChipText)
        val chipIv = root.findViewById<ImageView>(R.id.delayChipBg)
        val btnRefresh = root.findViewById<View>(R.id.btnRefresh)
        val btnDigitaalOpstappen = root.findViewById<View>(R.id.btnDigitaalOpstappen)
        val btnIkZitErOp = root.findViewById<View>(R.id.btnIkZitErOp)
        val btnNext = root.findViewById<View>(R.id.btnNext)

        btnRefresh?.visibility = View.GONE
        btnDigitaalOpstappen?.visibility = View.GONE
        btnIkZitErOp?.visibility = View.GONE
        btnNext?.visibility = View.GONE

        stopNameTv.text = stopName
        if (departure == null) {
            destTv.text = context.getString(R.string.no_departures)
            lineTv.text = ""
            busIv.visibility = View.GONE
            lineBadgeFrame.visibility = View.GONE
            ritChip.visibility = View.GONE
            cancelledTv.visibility = View.GONE
            etaContainer.visibility = View.GONE
            viasTv.text = ""
            timeAndDelayContainer.visibility = View.GONE
            return
        }

        busIv.visibility = View.VISIBLE
        lineBadgeFrame.visibility = View.VISIBLE
        lineTv.text = departure.style.publicNumber
        destTv.text = departure.destination
        viasTv.text = departure.vias

        if (departure.ritNumber.isNotBlank()) {
            ritChip.visibility = View.VISIBLE
            ritTv.text = departure.ritNumber
        } else {
            ritChip.visibility = View.GONE
        }

        if (departure.cancelled) {
            cancelledTv.visibility = View.VISIBLE
            etaContainer.visibility = View.GONE
            badgeIv.setImageBitmap(roundRect(context, Color.parseColor("#F8BBD0"), 44, 24, 4f))
            lineTv.setTextColor(Color.parseColor("#C2185B"))

            val scheduled = clock.format(Date(departure.scheduledMs))
            timeAndDelayContainer.visibility = View.VISIBLE
            scheduledTv.visibility = View.GONE
            chipTv.text = scheduled
            chipIv.setImageBitmap(roundRect(context, Color.parseColor("#FFCDD2"), chipWidth(scheduled), 20, 4f))
            chipTv.setTextColor(Color.parseColor("#C2185B"))
            return
        }

        cancelledTv.visibility = View.GONE
        badgeIv.setImageBitmap(roundRect(context, departure.style.background, 44, 24, 4f))
        lineTv.setTextColor(departure.style.foreground)

        val minutes = departure.minutesUntil
        etaContainer.visibility = View.VISIBLE
        etaTv.text = if (minutes < 0) "0" else minutes.toString()

        val scheduled = clock.format(Date(departure.scheduledMs))
        val delay = departure.delayMinutes
        timeAndDelayContainer.visibility = View.VISIBLE

        val (chipText, chipBgColor, chipTextColor, showScheduled) = when {
            delay > 0 -> Tuple("+$delay", Color.parseColor("#E53935"), Color.WHITE, true) // Red for delay
            delay < 0 -> Tuple("$delay", Color.parseColor("#007AFF"), Color.WHITE, true)  // Blue for early
            else -> Tuple(scheduled, Color.parseColor("#2E7D32"), Color.WHITE, false)     // Green for on time
        }

        if (showScheduled) {
            scheduledTv.visibility = View.VISIBLE
            scheduledTv.text = scheduled
        } else {
            scheduledTv.visibility = View.GONE
        }

        chipTv.text = chipText
        chipIv.setImageBitmap(roundRect(context, chipBgColor, chipWidth(chipText), 20, 4f))
        chipTv.setTextColor(chipTextColor)
    }

    private data class Tuple<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )

    private fun chipWidth(text: String): Int {
        return (text.length * 9 + 16).coerceAtLeast(28)
    }

    private fun roundRect(
        context: Context,
        color: Int,
        widthDp: Int,
        heightDp: Int,
        radiusDp: Float
    ): Bitmap {
        val density = context.resources.displayMetrics.density
        val w = (widthDp * density).toInt().coerceAtLeast(1)
        val h = (heightDp * density).toInt().coerceAtLeast(1)
        val r = radiusDp * density
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, paint)
        return bmp
    }
}
