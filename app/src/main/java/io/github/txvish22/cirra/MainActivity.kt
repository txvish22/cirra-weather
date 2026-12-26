package io.github.txvish22.cirra

import android.Manifest.permission.*
import android.annotation.SuppressLint
import android.app.Application
import android.content.*
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.*
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.*
import kotlin.coroutines.resume
import kotlin.math.round

class MainActivity:ComponentActivity() {
    private val model by viewModels<WeatherModel>()
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(androidx.activity.SystemBarStyle.dark(0),androidx.activity.SystemBarStyle.dark(0))
        schedule(this)
        setContent {
            LifecycleResumeEffect(Unit) {
                model.resume()
                onPauseOrDispose { model.pause() }
            }
            Cirra(model)
        }
    }
}

class WeatherModel(val app:Application):AndroidViewModel(app) {
    val store=Store(app)
    var places by mutableStateOf(store.saved)
    var report by mutableStateOf<Report?>(null)
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var locating by mutableStateOf(false)
    var locationError by mutableStateOf<String?>(null)
    var fahrenheit by mutableStateOf(store.fahrenheit)
    var notifications by mutableStateOf(store.notify)
    var panel by mutableStateOf(if(places.isEmpty()) "places" else "")
    private var load:Job?=null
    private var gps:Job?=null
    private var ticker:Job?=null
    private var lastFix=0L

    fun next() {
        if(places.size<2) return
        gps?.cancel()
        locating=false
        update(places.drop(1)+places.first())
    }
    fun select(city:City) {
        if(!city.gps) { gps?.cancel(); locating=false }
        val keep=places.filterNot { it.id==city.id || it.gps && city.gps }
        update(listOf(city)+keep)
        panel=""
    }
    fun remove(city:City) {
        val rest=places-city
        if(places.firstOrNull()==city) update(rest)
        else { places=rest; store.saved=rest; store.remove(city) }
        if(city.gps) { gps?.cancel(); locating=false }
    }
    private fun update(list:List<City>) {
        val old=places
        places=list
        store.saved=list
        old.filter { a->list.none { it.id==a.id } }.forEach(store::remove)
        report=list.firstOrNull()?.let(store::cached)
        if(old.firstOrNull()!=list.firstOrNull()) app.getSystemService(android.app.NotificationManager::class.java).cancel(42)
        refresh(false)
        widgets(app)
    }
    fun refresh(force:Boolean=true) {
        load?.cancel()
        error=null
        loading=false
        val city=places.firstOrNull() ?: return
        load=viewModelScope.launch {
            val cached=withContext(Dispatchers.IO) { store.cached(city) }
            report=cached
            if(!force && cached!=null && System.currentTimeMillis()-cached.checked in 0..899999L) return@launch
            loading=true
            try {
                report=store.refresh(city)
                widgets(app)
            } catch(e:CancellationException) { throw e }
            catch(_:Exception) { error=if(cached!=null) "Update failed · saved forecast" else "Can’t reach the forecast. Check your connection." }
            finally { if(isActive) loading=false }
        }
    }
    fun resume() {
        if(places.firstOrNull()?.gps==true && System.currentTimeMillis()-lastFix>900000 && allowed(app,ACCESS_COARSE_LOCATION)) locate()
        ticker?.cancel()
        ticker=viewModelScope.launch {
            while(isActive) {
                if(load?.isActive!=true) refresh(false)
                delay(900000)
            }
        }
    }
    fun pause() { ticker?.cancel(); gps?.cancel(); locating=false }
    fun locate() {
        if(!allowed(app,ACCESS_COARSE_LOCATION)) { locationError="Allow location access or search for a city."; return }
        gps?.cancel()
        locating=true
        locationError=null
        gps=viewModelScope.launch {
            try {
                val fix=currentFix(app)
                if(fix==null) locationError="No location fix. Check Location settings or search by city."
                else {
                    lastFix=System.currentTimeMillis()
                    select(City("Current location",round(fix.latitude*100)/100,round(fix.longitude*100)/100))
                }
            } finally { if(isActive) locating=false }
        }
    }
}
fun allowed(c:Context,p:String)=ContextCompat.checkSelfPermission(c,p)==PackageManager.PERMISSION_GRANTED

@SuppressLint("MissingPermission")
internal suspend fun currentFix(c:Context):Location? = withTimeoutOrNull(18000L) {
    val manager=c.getSystemService(LocationManager::class.java)
    val sources=listOf("fused",LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
        .filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
        .filter { it!=LocationManager.GPS_PROVIDER || allowed(c,ACCESS_FINE_LOCATION) }
    if(sources.isEmpty()) return@withTimeoutOrNull null
    suspendCancellableCoroutine { cont->
        val signals=sources.map { CancellationSignal() }
        var left=sources.size
        fun result(fix:Location?) {
            if(!cont.isActive) return
            if(--left==0 || fix!=null) {
                cont.resume(fix)
                signals.forEach { it.cancel() }
            }
        }
        cont.invokeOnCancellation { signals.forEach { it.cancel() } }
        sources.forEachIndexed { i,name->
            try { LocationManagerCompat.getCurrentLocation(manager,name,signals[i],ContextCompat.getMainExecutor(c)) { result(it) } }
            catch(_:Exception) { result(null) }
        }
    }
}
