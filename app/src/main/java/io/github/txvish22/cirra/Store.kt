package io.github.txvish22.cirra

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.io.IOException

const val AGENT = "Cirra/0.1 (https://github.com/txvish22/cirra-weather)"
fun <T> http(url:String, read:(java.io.InputStream)->T):T {
    val connection=URL(url).openConnection() as HttpURLConnection
    return try {
        connection.connectTimeout=8000
        connection.readTimeout=10000
        connection.useCaches=url.startsWith("https://tile.openstreetmap.org/") || url.startsWith("https://tilecache.rainviewer.com/")
        connection.setRequestProperty("User-Agent",AGENT)
        if(connection.responseCode !in 200..299) throw IOException("HTTP ${connection.responseCode}")
        connection.inputStream.use(read)
    } finally { connection.disconnect() }
}
fun json(url:String) = http(url) { JSONObject(it.bufferedReader().readText()) }
suspend fun search(text:String) = withContext(Dispatchers.IO) {
    cities(json("https://geocoding-api.open-meteo.com/v1/search?name=${URLEncoder.encode(text.trim(),"UTF-8")}&count=8&language=en"))
}
val City.nws get() = country in setOf("US","PR","GU","VI","AS","MP") ||
    (country=="" && ((lat in 24.0..72.0 && lon in -170.0..-65.0) || (lat in 18.0..23.0 && lon in -161.0..-154.0)))
suspend fun retrieve(city:City, fetch:(String)->JSONObject=::json) = coroutineScope {
    val at="latitude=${city.lat}&longitude=${city.lon}"
    val weather=async(Dispatchers.IO) {
        fetch("https://api.open-meteo.com/v1/forecast?$at&timezone=auto&forecast_days=10"+
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,is_day,weather_code,pressure_msl,wind_speed_10m,wind_direction_10m,wind_gusts_10m"+
            "&hourly=temperature_2m,precipitation_probability,weather_code,visibility,uv_index,is_day"+
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,precipitation_probability_max")
    }
    val air=async(Dispatchers.IO) {
        runCatching { fetch("https://air-quality-api.open-meteo.com/v1/air-quality?$at&current=us_aqi")
            .getJSONObject("current").num("us_aqi") }.getOrNull()
    }
    val warnings=async(Dispatchers.IO) {
        if(city.nws) runCatching { fetch("https://api.weather.gov/alerts/active?point=${city.id}") }.getOrNull() else null
    }
    JSONObject().put("checked",System.currentTimeMillis()).put("weather",weather.await())
        .put("aqi",air.await()).put("nws",warnings.await())
}

class Store(context:Context) {
    val prefs=context.getSharedPreferences("cirra",Context.MODE_PRIVATE)
    var saved:List<City>
        get()=runCatching { JSONArray(prefs.getString("places","[]")).objects().map(City::parse) }.getOrDefault(emptyList())
        set(value) { prefs.edit { putString("places",JSONArray(value.map { it.json() }).toString()) } }
    var fahrenheit:Boolean
        get()=prefs.getBoolean("fahrenheit",false)
        set(value) { prefs.edit { putBoolean("fahrenheit",value) } }
    var notify:Boolean
        get()=prefs.getBoolean("notify",false)
        set(value) { prefs.edit { putBoolean("notify",value) } }
    fun cached(city:City) = runCatching { decode(JSONObject(prefs.getString(city.id,null)!!)) }.getOrNull()
    fun remove(city:City) { prefs.edit { remove(city.id) } }
    suspend fun refresh(city:City, fetch:(String)->JSONObject=::json) = withContext(Dispatchers.IO) {
        val data=retrieve(city,fetch)
        val report=decode(data)
        ensureActive()
        if(saved.any { it.id==city.id }) prefs.edit { putString(city.id,data.toString()) }
        report
    }
}
