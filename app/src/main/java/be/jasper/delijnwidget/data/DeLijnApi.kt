package be.jasper.delijnwidget.data

import android.content.Context
import be.jasper.delijnwidget.BuildConfig
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class DeLijnApi(
    context: Context? = null,
    primaryKey: String? = null,
    secondaryKey: String? = null
) {
    private val activePrimaryKey: String = primaryKey
        ?: context?.let { SettingsStore(it).getPrimaryApiKey() }
        ?: BuildConfig.DELIJN_PRIMARY_KEY

    private val activeSecondaryKey: String = secondaryKey
        ?: context?.let { SettingsStore(it).getSecondaryApiKey() }
        ?: BuildConfig.DELIJN_SECONDARY_KEY

    private val kern = "https://api.delijn.be/DLKernOpenData/api/v1"
    private val zoek = "https://api.delijn.be/DLZoekOpenData/v1"
    private val brussels = TimeZone.getTimeZone("Europe/Brussels")
    private val timeFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
        timeZone = brussels
    }
    private val lineCache = LinkedHashMap<String, LineStyle>(32, 0.75f, true)

    fun searchStops(query: String): List<StopInfo> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed.matches(Regex("\\d{5,7}"))) {
            val stop = trimmed
            val entity = stop.first().toString()
            return listOfNotNull(getStop(entity, stop))
        }
        val encoded = URLEncoder.encode(trimmed, "UTF-8").replace("+", "%20")
        val json = JSONObject(get("$zoek/zoek/haltes/$encoded"))
        val haltes = json.optJSONArray("haltes") ?: return emptyList()
        val out = ArrayList<StopInfo>(haltes.length())
        for (i in 0 until haltes.length()) {
            val h = haltes.getJSONObject(i)
            val number = h.optString("haltenummer")
            val entity = h.optString("entiteitnummer", number.take(1))
            out += StopInfo(
                entityNumber = entity,
                stopNumber = number,
                name = h.optString("omschrijving"),
                extra = number
            )
        }
        return out.distinctBy { it.stopNumber }
    }

    fun nearbyStops(lat: Double, lon: Double): List<StopInfo> {
        val json = JSONObject(get("$kern/haltes/indebuurt/$lat,$lon"))
        val haltes = json.optJSONArray("haltes") ?: return emptyList()
        val out = ArrayList<StopInfo>(haltes.length())
        for (i in 0 until minOf(haltes.length(), 25)) {
            val h = haltes.getJSONObject(i)
            val id = h.optString("id")
            val entity = id.take(1)
            val distance = h.optInt("afstand")
            out += StopInfo(
                entityNumber = entity,
                stopNumber = id,
                name = h.optString("naam"),
                extra = "${distance} m · $id"
            )
        }
        return out
    }

    fun getStop(entity: String, stop: String): StopInfo? {
        return try {
            val h = JSONObject(get("$kern/haltes/$entity/$stop"))
            StopInfo(
                entityNumber = h.optString("entiteitnummer", entity),
                stopNumber = h.optString("haltenummer", stop),
                name = h.optString("omschrijvingLang").ifBlank { h.optString("omschrijving") },
                extra = h.optString("omschrijvingGemeente")
            )
        } catch (_: Exception) {
            null
        }
    }

    fun departures(entity: String, stop: String, max: Int = 8): List<Departure> {
        val json = JSONObject(
            get("$kern/haltes/$entity/$stop/real-time?maxAantalDoorkomsten=$max")
        )
        val halteDoorkomsten = json.optJSONArray("halteDoorkomsten") ?: return emptyList()
        val now = System.currentTimeMillis()
        val out = ArrayList<Departure>()
        for (h in 0 until halteDoorkomsten.length()) {
            val doorkomsten = halteDoorkomsten.getJSONObject(h).optJSONArray("doorkomsten")
                ?: continue
            for (i in 0 until doorkomsten.length()) {
                val d = doorkomsten.getJSONObject(i)
                val statuses = buildSet {
                    val arr = d.optJSONArray("predictionStatussen")
                    if (arr != null) {
                        for (s in 0 until arr.length()) add(arr.optString(s).uppercase())
                    }
                }
                val cancelled = statuses.any {
                    it.contains("ANNUL") || it.contains("UITGEVAL") || it.contains("NIETGEREDEN")
                }
                val scheduled = parseTime(d.optString("dienstregelingTijdstip"))
                val realtimeRaw = d.optString("real-timeTijdstip")
                val expected = if (realtimeRaw.isNullOrBlank() || realtimeRaw == "null") {
                    scheduled
                } else {
                    parseTime(realtimeRaw)
                }
                if (!cancelled && expected < now - 30_000) continue
                val lineEntity = d.optString("entiteitnummer", entity)
                val lineNumber = d.optString("lijnnummer")
                val viasArray = d.optJSONArray("vias")
                val viasFromApi = buildList {
                    if (viasArray != null) {
                        for (v in 0 until viasArray.length()) add(viasArray.optString(v))
                    }
                }.filter { it.isNotBlank() }
                val style = lineStyle(lineEntity, lineNumber)
                val vias = if (viasFromApi.isNotEmpty()) {
                    viasFromApi.joinToString(" - ")
                } else {
                    style.description
                }
                val rit = d.optString("ritnummer").ifBlank {
                    d.optString("vrtnummer").ifBlank {
                        d.optString("voertuignummer")
                    }
                }
                out += Departure(
                    lineNumber = lineNumber,
                    entityNumber = lineEntity,
                    destination = d.optString("bestemming").ifBlank {
                        d.optString("bestemmingKort")
                    },
                    vias = vias,
                    scheduledMs = scheduled,
                    expectedMs = expected,
                    realtime = statuses.contains("REALTIME"),
                    cancelled = cancelled,
                    style = style,
                    ritNumber = rit
                )
            }
        }
        return out.sortedBy { it.expectedMs }
    }

    fun lineStyle(entity: String, lineNumber: String): LineStyle {
        val key = "$entity:$lineNumber"
        lineCache[key]?.let { return it }
        val line = JSONObject(get("$kern/lijnen/$entity/$lineNumber"))
        val colors = JSONObject(get("$kern/lijnen/$entity/$lineNumber/lijnkleuren"))
        val style = LineStyle(
            publicNumber = line.optString("lijnnummerPubliek").ifBlank { lineNumber },
            description = line.optString("omschrijving"),
            foreground = DelijnColors.parse(colors.optJSONObject("voorgrond")?.optString("code")),
            background = DelijnColors.parse(colors.optJSONObject("achtergrond")?.optString("code"))
        )
        if (lineCache.size >= 40) {
            val oldest = lineCache.keys.first()
            lineCache.remove(oldest)
        }
        lineCache[key] = style
        return style
    }

    private fun parseTime(value: String): Long {
        val trimmed = value.substringBefore(".")
        return timeFormat.parse(trimmed)?.time ?: 0L
    }

    private fun get(url: String): String {
        var lastError: Exception? = null
        val keysToTry = listOf(activePrimaryKey, activeSecondaryKey)
            .filter { it.isNotBlank() && it != "YOUR_PRIMARY_KEY" && it != "YOUR_SECONDARY_KEY" }
            .distinct()

        for (key in keysToTry) {
            try {
                return request(url, key)
            } catch (e: ApiException) {
                if (e.code == 401 || e.code == 403) {
                    lastError = e
                    continue
                }
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Geen De Lijn API-sleutel ingesteld")
    }

    private fun request(url: String, key: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Ocp-Apim-Subscription-Key", key)
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-cache")
            connectTimeout = 15_000
            readTimeout = 15_000
        }
        return try {
            val stream = if (connection.responseCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val body = BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use {
                it.readText()
            }
            if (connection.responseCode !in 200..299) {
                throw ApiException(connection.responseCode, body)
            }
            body
        } finally {
            connection.disconnect()
        }
    }

    class ApiException(val code: Int, message: String) : RuntimeException("HTTP $code $message")
}
