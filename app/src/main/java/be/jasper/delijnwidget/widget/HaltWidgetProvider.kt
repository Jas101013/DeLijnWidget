package be.jasper.delijnwidget.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import be.jasper.delijnwidget.MainActivity
import be.jasper.delijnwidget.R
import be.jasper.delijnwidget.data.DeLijnApi
import be.jasper.delijnwidget.data.SettingsStore
import be.jasper.delijnwidget.data.StopStore
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class HaltWidgetProvider : AppWidgetProvider() {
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
        when (intent.action) {
            ACTION_REFRESH, Intent.ACTION_TIME_TICK -> {
                val manager = AppWidgetManager.getInstance(context)
                val ids = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS)
                    ?: manager.getAppWidgetIds(ComponentName(context, HaltWidgetProvider::class.java))
                refresh(context, ids)
                scheduleNextUpdate(context)
            }
            ACTION_WEBHOOK_DIGITAAL_OPSTAPPEN -> {
                val url = SettingsStore(context).getWebhookDigitaalOpstappen()
                if (url.isBlank()) {
                    Toast.makeText(context, R.string.webhook_not_configured, Toast.LENGTH_SHORT).show()
                } else {
                    triggerWebhook(context, url, "Digitaal opstappen verzonden")
                }
            }
            ACTION_WEBHOOK_IK_ZIT_ER_OP -> {
                val url = SettingsStore(context).getWebhookIkZitErOp()
                if (url.isBlank()) {
                    Toast.makeText(context, R.string.webhook_not_configured, Toast.LENGTH_SHORT).show()
                } else {
                    triggerWebhook(context, url, "Ik zit er op verzonden")
                }
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val store = StopStore(context)
        appWidgetIds.forEach(store::deleteWidget)
    }

    companion object {
        const val ACTION_REFRESH = "be.jasper.delijnwidget.action.REFRESH"
        const val ACTION_WEBHOOK_DIGITAAL_OPSTAPPEN = "be.jasper.delijnwidget.action.WEBHOOK_DIGITAAL_OPSTAPPEN"
        const val ACTION_WEBHOOK_IK_ZIT_ER_OP = "be.jasper.delijnwidget.action.WEBHOOK_IK_ZIT_ER_OP"

        private const val DELIJN_PACKAGE = "com.themobilecompany.delijn"

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, HaltWidgetProvider::class.java))
            refresh(context, ids)
        }

        fun scheduleNextUpdate(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, HaltWidgetProvider::class.java).apply {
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
            val intent = Intent(context, HaltWidgetProvider::class.java).apply {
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

        private fun triggerWebhook(context: Context, urlString: String, successMsg: String) {
            val appContext = context.applicationContext
            thread {
                try {
                    val url = URL(urlString)
                    val connection = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 10_000
                        readTimeout = 10_000
                        setRequestProperty("User-Agent", "DeLijnWidget/1.0")
                    }
                    val code = connection.responseCode
                    connection.disconnect()
                    Handler(Looper.getMainLooper()).post {
                        if (code in 200..299) {
                            Toast.makeText(appContext, successMsg, Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(appContext, "HTTP $code", Toast.LENGTH_SHORT).show()
                        }
                    }
                } catch (_: Exception) {
                    Handler(Looper.getMainLooper()).post {
                        Toast.makeText(appContext, "Fout bij verzenden", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        fun refresh(context: Context, appWidgetIds: IntArray) {
            if (appWidgetIds.isEmpty()) return
            val appContext = context.applicationContext
            thread {
                val api = DeLijnApi(appContext)
                val store = StopStore(appContext)
                val settings = SettingsStore(appContext)
                val manager = AppWidgetManager.getInstance(appContext)

                val showDigitaal = settings.isShowBtnDigitaal()
                val showIkZitErOp = settings.isShowBtnIkZitErOp()
                val showRefresh = settings.isShowBtnRefresh()
                val showArrow = settings.isShowBtnArrow()

                for (id in appWidgetIds) {
                    val views = RemoteViews(appContext.packageName, R.layout.widget_halt)
                    val stop = store.widgetStop(id)

                    val pm = appContext.packageManager
                    var launchIntent: Intent? = pm.getLaunchIntentForPackage(DELIJN_PACKAGE)
                    if (launchIntent == null) {
                        launchIntent = Intent().apply {
                            component = ComponentName(
                                DELIJN_PACKAGE,
                                "com.themobilecompany.delijn.mainActivity"
                            )
                            action = Intent.ACTION_MAIN
                            addCategory(Intent.CATEGORY_LAUNCHER)
                        }
                    }
                    if (pm.queryIntentActivities(launchIntent, 0).isEmpty()) {
                        launchIntent = Intent(appContext, MainActivity::class.java)
                    }

                    val open = PendingIntent.getActivity(
                        appContext,
                        id,
                        launchIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.innerCard, open)

                    val nextPending = PendingIntent.getActivity(
                        appContext,
                        id + 6000,
                        launchIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.btnNext, nextPending)

                    val refreshIntent = Intent(appContext, HaltWidgetProvider::class.java).apply {
                        action = ACTION_REFRESH
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(id))
                    }
                    val refreshPendingIntent = PendingIntent.getBroadcast(
                        appContext,
                        id,
                        refreshIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.btnRefresh, refreshPendingIntent)

                    val digitaalIntent = Intent(appContext, HaltWidgetProvider::class.java).apply {
                        action = ACTION_WEBHOOK_DIGITAAL_OPSTAPPEN
                    }
                    val digitaalPending = PendingIntent.getBroadcast(
                        appContext,
                        1001 + id,
                        digitaalIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.btnDigitaalOpstappen, digitaalPending)

                    val ikZitErOpIntent = Intent(appContext, HaltWidgetProvider::class.java).apply {
                        action = ACTION_WEBHOOK_IK_ZIT_ER_OP
                    }
                    val ikZitErOpPending = PendingIntent.getBroadcast(
                        appContext,
                        1002 + id,
                        ikZitErOpIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.btnIkZitErOp, ikZitErOpPending)

                    // Apply user button visibility preferences
                    views.setViewVisibility(R.id.btnDigitaalOpstappen, if (showDigitaal) View.VISIBLE else View.GONE)
                    views.setViewVisibility(R.id.btnIkZitErOp, if (showIkZitErOp) View.VISIBLE else View.GONE)
                    views.setViewVisibility(R.id.btnRefresh, if (showRefresh) View.VISIBLE else View.GONE)
                    views.setViewVisibility(R.id.btnNext, if (showArrow) View.VISIBLE else View.GONE)

                    if (stop == null) {
                        HaltCardBinder.bindRemote(appContext, views, "Kies een halte", null)
                    } else {
                        val next = try {
                            api.departures(stop.entityNumber, stop.stopNumber, 4).firstOrNull()
                        } catch (_: Exception) {
                            null
                        }
                        HaltCardBinder.bindRemote(appContext, views, stop.name, next)
                    }
                    manager.updateAppWidget(id, views)
                }
            }
        }
    }
}
