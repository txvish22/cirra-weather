package io.github.txvish22.cirra

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.*

data class City(val name: String, val lat: Double, val lon: Double, val country: String = "", val region: String = "") {
    val id get() = "$lat,$lon"
    val gps get() = name == "Current location" && region.isEmpty()
    fun json() = JSONObject().put("name",name).put("latitude",lat).put("longitude",lon)
        .put("country_code",country).put("admin1",region)
    companion object {
        fun parse(j: JSONObject) = City(j.getString("name"), j.getDouble("latitude"), j.getDouble("longitude"),
            j.optString("country_code"), j.optString("admin1"))
    }
}
fun JSONArray.objects() = List(length()) { getJSONObject(it) }
fun cities(j: JSONObject) = j.optJSONArray("results")?.objects()?.map(City::parse).orEmpty().distinctBy { it.id }
fun Double?.temp(f: Boolean) = this?.let { "${(if(f) it*1.8+32 else it).roundToInt()}°" } ?: "—"
fun Double?.unit(s: String) = this?.let { "${it.roundToInt()}$s" } ?: "—"
fun compass(d: Double?) = if (d==null) "—" else listOf("N","NE","E","SE","S","SW","W","NW")[((d+22.5)/45).toInt().mod(8)]
fun condition(code: Int, day: Boolean = true) = when(code) {
    0 -> if(day) "Sunny" else "Clear"
    1 -> "Mostly clear"
    2 -> "Partly cloudy"
    3 -> "Overcast"
    45,48 -> "Fog"
    in 51..55 -> "Drizzle"
    56,57,66,67 -> "Freezing rain"
    61 -> "Light rain"
    63 -> "Rain"
    65 -> "Heavy rain"
    in 71..77 -> "Snow"
    in 80..82 -> "Rain showers"
    85,86 -> "Snow showers"
    95 -> "Thunderstorms"
    96,99 -> "Storms with hail"
    else -> "Conditions unavailable"
}
data class Hour(val time: LocalDateTime, val temp: Double?, val chance: Double?, val code: Int,
    val day: Boolean, val uv: Double?, val visibility: Double?)
data class Day(val date: LocalDate, val code: Int, val min: Double?, val max: Double?, val chance: Double?,
    val rise: String, val set: String)
data class Alert(val title: String, val detail: String, val expires: Long)
data class Report(val time: LocalDateTime, val zone: ZoneId, val temp: Double, val feels: Double?,
    val day: Boolean, val code: Int, val humidity: Double?, val pressure: Double?, val wind: Double?,
    val direction: Double?, val gust: Double?, val hours: List<Hour>, val days: List<Day>,
    val aqi: Double?, val alerts: List<Alert>?, val checked: Long) {
    val current get() = hours.first()
    val summary get() = condition(code,day)
    val today get() = days.first()
    val stale get() = System.currentTimeMillis()-checked !in 0..5400000L
    val sky get(): Int {
        val sun = listOf(today.rise,today.set).any {
            it!="—" && abs(java.time.Duration.between(time.toLocalTime(), java.time.LocalTime.parse(it)).toMinutes()) < 45
        }
        return when {
            code>=45 || code==3 -> 3
            sun -> 1
            !day -> 2
            else -> 0
        }
    }
}
fun JSONObject.num(key: String, i: Int?=null): Double? =
    (if(i==null) optDouble(key) else optJSONArray(key)?.optDouble(i))?.takeIf { it.isFinite() }

fun alerts(j: JSONObject) = j.getJSONArray("features").objects().mapNotNull {
    val p=it.getJSONObject("properties")
    if(p.optString("status")!="Actual") return@mapNotNull null
    Alert(p.optString("headline").takeUnless { it.isBlank() || it=="null" } ?: p.getString("event"),
        listOf("description","instruction").map { k->p.optString(k) }.filter { v->v.isNotBlank() && v!="null" }.joinToString("\n\n"),
        java.time.OffsetDateTime.parse(p.getString("expires")).toInstant().toEpochMilli())
}
fun decode(bundle: JSONObject): Report {
    val root=bundle.getJSONObject("weather")
    val c=root.getJSONObject("current")
    val time=LocalDateTime.parse(c.getString("time"))
    val h=root.getJSONObject("hourly")
    val d=root.getJSONObject("daily")
    val times=h.getJSONArray("time")
    val start=time.withMinute(0).format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm",Locale.US))
    val index=(0 until times.length()).first { times.getString(it)>=start }
    val hours=(index until min(index+48,times.length())).map { i->
        Hour(LocalDateTime.parse(times.getString(i)),h.num("temperature_2m",i),
            h.num("precipitation_probability",i),h.num("weather_code",i)?.toInt() ?: -1,
            h.num("is_day",i)==1.0,h.num("uv_index",i),h.num("visibility",i)?.div(1000))
    }
    val days=List(d.getJSONArray("time").length()) { i->
        fun clock(key:String)=d.optJSONArray(key)?.optString(i)?.substringAfter("T","—") ?: "—"
        Day(LocalDate.parse(d.getJSONArray("time").getString(i)),d.num("weather_code",i)?.toInt() ?: -1,
            d.num("temperature_2m_min",i),d.num("temperature_2m_max",i),d.num("precipitation_probability_max",i),
            clock("sunrise"),clock("sunset"))
    }
    require(days.isNotEmpty() && hours.isNotEmpty())
    return Report(time,ZoneId.of(root.getString("timezone")),requireNotNull(c.num("temperature_2m")),
        c.num("apparent_temperature"),c.getInt("is_day")==1,c.getInt("weather_code"),c.num("relative_humidity_2m"),
        c.num("pressure_msl"),c.num("wind_speed_10m"),c.num("wind_direction_10m"),c.num("wind_gusts_10m"),hours,days,
        bundle.num("aqi"),bundle.optJSONObject("nws")?.let { runCatching { alerts(it) }.getOrNull() },bundle.getLong("checked"))
}
