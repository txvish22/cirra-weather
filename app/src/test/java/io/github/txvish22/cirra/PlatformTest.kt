package io.github.txvish22.cirra

import android.Manifest.permission.*
import android.app.*
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import android.widget.TextView
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class PlatformTest {
    private val app:Application get()=RuntimeEnvironment.getApplication()
    private val place=City("Mumbai",19.076,72.8777,"IN")
    @Test fun widgetAndNotification() {
        val store=Store(app)
        store.saved=listOf(place)
        store.prefs.edit().putString(place.id,snapshot("Mumbai").toString()).commit()
        val root=widgetViews(app).apply(app,android.widget.FrameLayout(app))
        assertEquals("Mumbai",root.findViewById<TextView>(R.id.place).text.toString())
        assertTrue(root.findViewById<TextView>(R.id.temp).text.startsWith("26°"))
        val manager=app.getSystemService(NotificationManager::class.java)
        val r=store.cached(place)!!
        shadowOf(app).denyPermissions(POST_NOTIFICATIONS)
        notifyWeather(app,store,place,r)
        assertNull(shadowOf(manager).getNotification(42))
        shadowOf(app).grantPermissions(POST_NOTIFICATIONS)
        notifyWeather(app,store,place,r)
        assertNotNull(shadowOf(manager).getNotification(42))
    }
    @Test @Config(sdk=[28]) fun gpsFix() {
        shadowOf(app).grantPermissions(ACCESS_FINE_LOCATION,ACCESS_COARSE_LOCATION)
        val lm=app.getSystemService(LocationManager::class.java)
        val provider=LocationManager.GPS_PROVIDER
        shadowOf(lm).setProviderEnabled(provider,true)
        val fix=Location(provider).apply {
            latitude=place.lat
            longitude=place.lon
            accuracy=15f
            time=System.currentTimeMillis()
            elapsedRealtimeNanos=SystemClock.elapsedRealtimeNanos()
        }
        shadowOf(lm).simulateLocation(fix)
        val scope=CoroutineScope(Dispatchers.Main.immediate)
        val result=scope.async { currentFix(app) }
        shadowOf(android.os.Looper.getMainLooper()).idleFor(2,TimeUnit.SECONDS)
        assertTrue(result.isCompleted)
        assertEquals(place.lat,runBlocking { result.await()?.latitude })
        scope.cancel()
    }
    @Test fun noLocationProviders() {
        val lm=shadowOf(app.getSystemService(LocationManager::class.java))
        listOf("fused","gps","network").forEach { lm.setProviderEnabled(it,false) }
        assertNull(runBlocking { currentFix(app) })
    }
}
