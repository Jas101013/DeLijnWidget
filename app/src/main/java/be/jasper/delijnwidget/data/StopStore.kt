package be.jasper.delijnwidget.data

import android.content.Context

class StopStore(context: Context) {
    private val prefs = context.getSharedPreferences("delijn_widget", Context.MODE_PRIVATE)

    fun saveWidgetStop(widgetId: Int, stop: StopInfo) {
        prefs.edit()
            .putString(key(widgetId, "entity"), stop.entityNumber)
            .putString(key(widgetId, "stop"), stop.stopNumber)
            .putString(key(widgetId, "name"), stop.name)
            .putString("last_entity", stop.entityNumber)
            .putString("last_stop", stop.stopNumber)
            .putString("last_name", stop.name)
            .apply()
    }

    fun widgetStop(widgetId: Int): StopInfo? {
        val entity = prefs.getString(key(widgetId, "entity"), null)
        val stop = prefs.getString(key(widgetId, "stop"), null)
        val name = prefs.getString(key(widgetId, "name"), null)
        if (entity.isNullOrBlank() || stop.isNullOrBlank()) return lastStop()
        return StopInfo(entity, stop, name ?: "Halte")
    }

    fun lastStop(): StopInfo? {
        val entity = prefs.getString("last_entity", null) ?: return null
        val stop = prefs.getString("last_stop", null) ?: return null
        val name = prefs.getString("last_name", "Halte") ?: "Halte"
        return StopInfo(entity, stop, name)
    }

    fun deleteWidget(widgetId: Int) {
        prefs.edit()
            .remove(key(widgetId, "entity"))
            .remove(key(widgetId, "stop"))
            .remove(key(widgetId, "name"))
            .apply()
    }

    private fun key(widgetId: Int, field: String) = "w_${widgetId}_$field"
}
