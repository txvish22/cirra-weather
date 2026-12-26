package io.github.txvish22.cirra

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.time.LocalDateTime

fun fixture(name:String)=JSONObject(WeatherTest::class.java.getResourceAsStream("/$name.json")!!.bufferedReader().readText())
fun snapshot(name:String)=JSONObject().put("weather",fixture(name)).put("checked",System.currentTimeMillis())
class WeatherTest {
    @Test fun conversions() {
        assertEquals("32°",0.0.temp(true))
        assertEquals("-40°",(-40.0).temp(true))
        assertEquals("26°",25.5.temp(false))
        assertEquals("—",null.temp(false))
        assertEquals("N",compass(359.9))
        assertEquals("NW",compass(317.0))
    }
    @Test fun cityResults() {
        val cities=cities(fixture("cities"))
        assertEquals("AU",cities.first().country)
        assertEquals(cities.first(),City.parse(cities.first().json()))
        assertTrue(cities(JSONObject()).isEmpty())
    }
    @Test fun localForecast() {
        val report=decode(snapshot("Sydney").put("aqi",37))
        assertEquals(10,report.days.size)
        assertEquals(48,report.hours.size)
        assertEquals("Australia/Sydney",report.zone.id)
        assertEquals(LocalDateTime.parse("2026-12-26T21:00"),report.current.time)
        assertEquals(37.0,report.aqi)
        assertEquals(85.0,report.humidity)
        assertEquals(21.4,report.feels)
        assertEquals(13.3,report.gust)
        assertEquals("20:07",report.today.set)
        assertEquals("Drizzle",report.summary)
        assertFalse(report.day)
        assertNotNull(report.current.visibility)
        assertNotNull(report.current.uv)
        assertNotNull(report.current.chance)
        assertNotNull(report.pressure)
    }
    @Test fun partialData() {
        val j=snapshot("Mumbai")
        j.getJSONObject("weather").getJSONObject("current").put("wind_gusts_10m",JSONObject.NULL)
        assertNull(decode(j).gust)
        assertTrue(runCatching {decode(JSONObject())}.isFailure)
        assertTrue(decode(j.put("checked",1)).stale)
    }
    @Test fun skies() {
        val r=decode(snapshot("Mumbai"))
        assertEquals(0,r.sky)
        assertEquals(1,r.copy(time=r.time.withHour(18)).sky)
        assertEquals(2,r.copy(day=false).sky)
        assertEquals(3,r.copy(code=96).sky)
        assertEquals("Snow",condition(75))
        assertEquals("Fog",condition(48))
    }
    @Test fun radarGeometryAndTimes() {
        val point=project(City("Origin",0.0,0.0))
        assertEquals(.5f,point.x)
        assertEquals(.5f,point.y)
        val frames=frames(fixture("radar"))
        assertTrue(frames.size>1)
        assertTrue(frames.zipWithNext().all { it.second.time>it.first.time })
    }
    @Test fun alertsAndAir() = runBlocking {
        val report=decode(retrieve(City("Seattle",47.61,-122.33,"US")) {
            when { it.contains("weather.gov")->fixture("nws")
                it.contains("air-quality")->fixture("air")
                else->fixture("Seattle") }
        })
        assertEquals(2,report.alerts?.size)
        assertTrue(report.alerts!!.first().detail.isNotBlank())
        assertEquals(37.0,report.aqi)
    }
    @Test fun providerFailuresAreIsolated() = runBlocking {
        val city=City("Seattle",47.61,-122.33,"US")
        val r=decode(retrieve(city) { if(it.contains("/forecast")) fixture("Seattle") else throw IOException() })
        assertNull(r.alerts)
        assertNull(r.aqi)
        assertTrue(runCatching { retrieve(city) { throw IOException() } }.isFailure)
    }
}
