package be.jasper.delijnwidget.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import be.jasper.delijnwidget.MainActivity
import be.jasper.delijnwidget.R
import be.jasper.delijnwidget.data.DeLijnApi
import be.jasper.delijnwidget.data.RouteStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.concurrent.thread

import be.jasper.delijnwidget.data.SettingsStore

class RouteWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        refresh(context, appWidgetIds)
        scheduleNextUpdate(context)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        scheduleNextUpdate(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        cancelScheduledUpdate(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val manager = AppWidgetManager.getInstance(context)
        val defaultIds by lazy {
            manager.getAppWidgetIds(ComponentName(context, RouteWidgetProvider::class.java))
        }

        when (intent.action) {
            ACTION_REFRESH, Intent.ACTION_TIME_TICK -> {
                val ids = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS) ?: defaultIds
                refresh(context, ids)
                scheduleNextUpdate(context)
            }
            ACTION_SELECT_ROUTE -> {
                val widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                val routeId = intent.getStringExtra(EXTRA_ROUTE_ID)
                if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID && !routeId.isNullOrBlank()) {
                    val store = RouteStore(context)
                    store.setActiveRoute(widgetId, routeId, System.currentTimeMillis())
                    refresh(context, intArrayOf(widgetId))
                }
            }
            ACTION_RESET_ROUTE -> {
                val widgetId = intent.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    val store = RouteStore(context)
                    store.setActiveRoute(widgetId, null)
                    refresh(context, intArrayOf(widgetId))
                }
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val store = RouteStore(context)
        appWidgetIds.forEach(store::deleteWidget)
    }

    companion object {
        const val ACTION_REFRESH = "be.jasper.delijnwidget.action.ROUTE_REFRESH"
        const val ACTION_SELECT_ROUTE = "be.jasper.delijnwidget.action.SELECT_ROUTE"
        const val ACTION_RESET_ROUTE = "be.jasper.delijnwidget.action.RESET_ROUTE"

        const val EXTRA_WIDGET_ID = "extra_widget_id"
        const val EXTRA_ROUTE_ID = "extra_route_id"

        private val clock = SimpleDateFormat("HH:mm", Locale.GERMANY).apply {
            timeZone = TimeZone.getTimeZone("Europe/Brussels")
        }

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, RouteWidgetProvider::class.java))
            refresh(context, ids)
        }

        fun scheduleNextUpdate(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, RouteWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val triggerMs = SystemClock.elapsedRealtime() + 60_000L
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME, triggerMs, pendingIntent)
            } catch (_: Exception) {
                alarmManager.set(AlarmManager.ELAPSED_REALTIME, triggerMs, pendingIntent)
            }
        }

        fun cancelScheduledUpdate(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, RouteWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                0,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent)
            }
        }

        fun refresh(context: Context, appWidgetIds: IntArray) {
            if (appWidgetIds.isEmpty()) return
            val appContext = context.applicationContext
            thread {
                val api = DeLijnApi(appContext)
                val store = RouteStore(appContext)
                val settings = SettingsStore(appContext)
                val manager = AppWidgetManager.getInstance(appContext)
                val routes = store.getRoutes()

                val showDigitaal = settings.isShowBtnDigitaal()
                val showIkZitErOp = settings.isShowBtnIkZitErOp()
                val showRefresh = settings.isShowBtnRefresh()
                val showArrow = settings.isShowBtnArrow()

                for (id in appWidgetIds) {
                    val views = RemoteViews(appContext.packageName, R.layout.widget_route)

                    val openMainIntent = Intent(appContext, MainActivity::class.java)
                    val openPending = PendingIntent.getActivity(
                        appContext,
                        id,
                        openMainIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widgetTitle, openPending)

                    val nextPending = PendingIntent.getActivity(
                        appContext,
                        id + 6000,
                        openMainIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.btnNext, nextPending)

                    val refreshIntent = Intent(appContext, RouteWidgetProvider::class.java).apply {
                        action = ACTION_REFRESH
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(id))
                    }
                    val refreshPending = PendingIntent.getBroadcast(
                        appContext,
                        id + 2000,
                        refreshIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.btnRefresh, refreshPending)

                    val resetIntent = Intent(appContext, RouteWidgetProvider::class.java).apply {
                        action = ACTION_RESET_ROUTE
                        putExtra(EXTRA_WIDGET_ID, id)
                    }
                    val resetPending = PendingIntent.getBroadcast(
                        appContext,
                        id + 3000,
                        resetIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.btnReset, resetPending)

                    val digitaalIntent = Intent(appContext, HaltWidgetProvider::class.java).apply {
                        action = HaltWidgetProvider.ACTION_WEBHOOK_DIGITAAL_OPSTAPPEN
                    }
                    val digitaalPending = PendingIntent.getBroadcast(
                        appContext,
                        id + 4000,
                        digitaalIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.btnDigitaalOpstappen, digitaalPending)

                    val ikZitErOpIntent = Intent(appContext, HaltWidgetProvider::class.java).apply {
                        action = HaltWidgetProvider.ACTION_WEBHOOK_IK_ZIT_ER_OP
                    }
                    val ikZitErOpPending = PendingIntent.getBroadcast(
                        appContext,
                        id + 5000,
                        ikZitErOpIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.btnIkZitErOp, ikZitErOpPending)

                    // Apply user button visibility preferences
                    views.setViewVisibility(R.id.btnDigitaalOpstappen, if (showDigitaal) View.VISIBLE else View.GONE)
                    views.setViewVisibility(R.id.btnIkZitErOp, if (showIkZitErOp) View.VISIBLE else View.GONE)
                    views.setViewVisibility(R.id.btnRefresh, if (showRefresh) View.VISIBLE else View.GONE)
                    views.setViewVisibility(R.id.btnNext, if (showArrow) View.VISIBLE else View.GONE)

                    val activeRouteId = store.getActiveRouteId(id)
                    val activeRoute = routes.firstOrNull { it.id == activeRouteId }

                    if (activeRoute == null) {
                        // STATE 1: Select route UI
                        views.setViewVisibility(R.id.state1Container, View.VISIBLE)
                        views.setViewVisibility(R.id.state2Container, View.GONE)
                        views.setViewVisibility(R.id.btnReset, View.GONE)

                        if (routes.isEmpty()) {
                            views.setViewVisibility(R.id.emptyRoutesText, View.VISIBLE)
                            views.setOnClickPendingIntent(R.id.emptyRoutesText, openPending)
                            views.setViewVisibility(R.id.routeSlot1, View.GONE)
                            views.setViewVisibility(R.id.routeSlot2, View.GONE)
                            views.setViewVisibility(R.id.routeSlot3, View.GONE)
                            views.setViewVisibility(R.id.routeSlot4, View.GONE)
                        } else {
                            views.setViewVisibility(R.id.emptyRoutesText, View.GONE)
                            val slotIds = intArrayOf(
                                R.id.routeSlot1, R.id.routeSlot2, R.id.routeSlot3, R.id.routeSlot4
                            )
                            val slotBgIds = intArrayOf(
                                R.id.slot1LineBg, R.id.slot2LineBg, R.id.slot3LineBg, R.id.slot4LineBg
                            )
                            val slotNumIds = intArrayOf(
                                R.id.slot1LineNumber, R.id.slot2LineNumber, R.id.slot3LineNumber, R.id.slot4LineNumber
                            )
                            val slotNameIds = intArrayOf(
                                R.id.slot1Name, R.id.slot2Name, R.id.slot3Name, R.id.slot4Name
                            )

                            for (i in 0..3) {
                                if (i < routes.size) {
                                    val r = routes[i]
                                    views.setViewVisibility(slotIds[i], View.VISIBLE)
                                    views.setTextViewText(slotNumIds[i], r.lineNumber)
                                    views.setTextColor(slotNumIds[i], r.lineFgColor)
                                    views.setTextViewText(slotNameIds[i], r.name)
                                    views.setImageViewBitmap(
                                        slotBgIds[i],
                                        roundRect(appContext, r.lineBgColor, 36, 20, 4f)
                                    )

                                    val selectIntent = Intent(appContext, RouteWidgetProvider::class.java).apply {
                                        action = ACTION_SELECT_ROUTE
                                        putExtra(EXTRA_WIDGET_ID, id)
                                        putExtra(EXTRA_ROUTE_ID, r.id)
                                    }
                                    val selectPending = PendingIntent.getBroadcast(
                                        appContext,
                                        id * 100 + i,
                                        selectIntent,
                                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                                    )
                                    views.setOnClickPendingIntent(slotIds[i], selectPending)
                                } else {
                                    views.setViewVisibility(slotIds[i], View.GONE)
                                }
                            }
                        }
                    } else {
                        // STATE 2: Route progress UI
                        views.setViewVisibility(R.id.state1Container, View.GONE)
                        views.setViewVisibility(R.id.state2Container, View.VISIBLE)
                        views.setViewVisibility(R.id.btnReset, View.VISIBLE)

                        val toDepartures = runCatching {
                            api.departures(activeRoute.toStop.entityNumber, activeRoute.toStop.stopNumber, 8)
                        }.getOrDefault(emptyList())

                        val fromDepartures = runCatching {
                            api.departures(activeRoute.fromStop.entityNumber, activeRoute.fromStop.stopNumber, 8)
                        }.getOrDefault(emptyList())

                        val toDep = toDepartures.firstOrNull {
                            it.lineNumber == activeRoute.lineNumber || it.style.publicNumber == activeRoute.lineNumber
                        } ?: toDepartures.firstOrNull()

                        val fromDep = fromDepartures.firstOrNull {
                            it.lineNumber == activeRoute.lineNumber || it.style.publicNumber == activeRoute.lineNumber
                        }

                        val activeStart = store.getActiveStartTime(id)
                        val now = System.currentTimeMillis()

                        val candidateFromTime = fromDep?.expectedMs
                        val startTimeMs = if (candidateFromTime != null && candidateFromTime <= now && candidateFromTime > now - 60 * 60_000L) {
                            minOf(activeStart, candidateFromTime)
                        } else {
                            minOf(activeStart, now)
                        }

                        val rawDestTimeMs = toDep?.expectedMs ?: (startTimeMs + 15 * 60_000L)
                        val destTimeMs = maxOf(startTimeMs + 180_000L, rawDestTimeMs)

                        val totalDurationMs = maxOf(60_000L, destTimeMs - startTimeMs)
                        val elapsedMs = maxOf(0L, now - startTimeMs)
                        val progressPercent = ((elapsedMs.toDouble() / totalDurationMs.toDouble()) * 100)
                            .toInt()
                            .coerceIn(0, 100)

                        val remainingMin = maxOf(0, ((destTimeMs - now) / 60_000L).toInt())

                        val lineNum = toDep?.style?.publicNumber ?: activeRoute.lineNumber
                        val bgCol = toDep?.style?.background ?: activeRoute.lineBgColor
                        val fgCol = toDep?.style?.foreground ?: activeRoute.lineFgColor

                        views.setTextViewText(R.id.lineNumber, lineNum)
                        views.setTextColor(R.id.lineNumber, fgCol)
                        views.setImageViewBitmap(
                            R.id.lineBadgeBg,
                            roundRect(appContext, bgCol, 44, 24, 4f)
                        )

                        views.setTextViewText(R.id.routeTitle, activeRoute.name)
                        views.setTextViewText(
                            R.id.fromStopInfo,
                            "Vertrek: ${activeRoute.fromStop.name} (${clock.format(Date(startTimeMs))})"
                        )
                        views.setTextViewText(
                            R.id.toStopInfo,
                            "Bestemming: ${activeRoute.toStop.name} (~${clock.format(Date(destTimeMs))})"
                        )

                        views.setProgressBar(R.id.progressBar, 100, progressPercent, false)
                        views.setTextViewText(R.id.progressPercentText, "$progressPercent%")

                        val statusText = when {
                            toDep?.cancelled == true -> "Rit vervallen"
                            now >= destTimeMs -> "Bestemming bereikt!"
                            else -> "Nog $remainingMin min tot bestemming"
                        }
                        views.setTextViewText(R.id.remainingText, statusText)
                    }

                    manager.updateAppWidget(id, views)
                }
            }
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
}
