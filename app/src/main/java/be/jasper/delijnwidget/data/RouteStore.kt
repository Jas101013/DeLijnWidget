package be.jasper.delijnwidget.data

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

class RouteStore(context: Context) {
    private val prefs = context.getSharedPreferences("delijn_route_widget", Context.MODE_PRIVATE)

    fun getRoutes(): List<BusRoute> {
        val jsonString = prefs.getString("routes_json", null) ?: return emptyList()
        return try {
            val jsonArray = JSONArray(jsonString)
            val list = mutableListOf<BusRoute>()
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                list.add(obj.toBusRoute())
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getRoute(id: String): BusRoute? {
        return getRoutes().firstOrNull { it.id == id }
    }

    fun saveRoute(route: BusRoute) {
        val current = getRoutes().toMutableList()
        val index = current.indexOfFirst { it.id == route.id }
        if (index >= 0) {
            current[index] = route
        } else {
            current.add(route)
        }
        saveAll(current)
    }

    fun deleteRoute(id: String) {
        val current = getRoutes().filterNot { it.id == id }
        saveAll(current)
    }

    private fun saveAll(routes: List<BusRoute>) {
        val jsonArray = JSONArray()
        routes.forEach { jsonArray.put(it.toJson()) }
        prefs.edit().putString("routes_json", jsonArray.toString()).apply()
    }

    fun getActiveRouteId(widgetId: Int): String? {
        return prefs.getString("w_${widgetId}_active_route_id", null)
    }

    fun getActiveStartTime(widgetId: Int): Long {
        return prefs.getLong("w_${widgetId}_active_start_time", System.currentTimeMillis())
    }

    fun setActiveRoute(widgetId: Int, routeId: String?, startTimeMs: Long = System.currentTimeMillis()) {
        val editor = prefs.edit()
        if (routeId.isNullOrBlank()) {
            editor.remove("w_${widgetId}_active_route_id")
                .remove("w_${widgetId}_active_start_time")
        } else {
            editor.putString("w_${widgetId}_active_route_id", routeId)
                .putLong("w_${widgetId}_active_start_time", startTimeMs)
        }
        editor.apply()
    }

    fun deleteWidget(widgetId: Int) {
        prefs.edit()
            .remove("w_${widgetId}_active_route_id")
            .remove("w_${widgetId}_active_start_time")
            .apply()
    }

    private fun BusRoute.toJson(): JSONObject {
        return JSONObject().apply {
            put("id", id)
            put("name", name)
            put("lineNumber", lineNumber)
            put("from_entity", fromStop.entityNumber)
            put("from_stop", fromStop.stopNumber)
            put("from_name", fromStop.name)
            put("from_extra", fromStop.extra)
            put("to_entity", toStop.entityNumber)
            put("to_stop", toStop.stopNumber)
            put("to_name", toStop.name)
            put("to_extra", toStop.extra)
            put("line_bg_color", lineBgColor)
            put("line_fg_color", lineFgColor)
        }
    }

    private fun JSONObject.toBusRoute(): BusRoute {
        return BusRoute(
            id = getString("id"),
            name = getString("name"),
            lineNumber = getString("lineNumber"),
            fromStop = StopInfo(
                entityNumber = getString("from_entity"),
                stopNumber = getString("from_stop"),
                name = getString("from_name"),
                extra = optString("from_extra", "")
            ),
            toStop = StopInfo(
                entityNumber = getString("to_entity"),
                stopNumber = getString("to_stop"),
                name = getString("to_name"),
                extra = optString("to_extra", "")
            ),
            lineBgColor = optInt("line_bg_color", Color.parseColor("#0083C9")),
            lineFgColor = optInt("line_fg_color", Color.WHITE)
        )
    }
}
