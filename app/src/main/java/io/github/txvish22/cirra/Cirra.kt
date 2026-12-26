package io.github.txvish22.cirra

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import java.time.format.DateTimeFormatter
import java.util.Locale

import android.Manifest.permission.*
import android.app.NotificationManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.*
import androidx.compose.ui.semantics.*

@Composable fun Cirra(m:WeatherModel) {
    MaterialTheme(colorScheme=darkColorScheme(primary=ice,background=Color(0xff091b32),surface=Color(0xff102942))) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            val city=m.places.firstOrNull()
            val close={ m.panel="" }
            BackHandler(m.panel!="" && city!=null,close)
            Landscape(m.report) {
                Box(Modifier.fillMaxSize().safeDrawingPadding(),contentAlignment=Alignment.TopCenter) {
                    val r=m.report
                    Column(Modifier.widthIn(max=790.dp).fillMaxSize()) {
                        if(city!=null) {
                            Row(Modifier.fillMaxWidth().padding(18.dp,6.dp),verticalAlignment=Alignment.CenterVertically) {
                                Round(Icons.Default.Menu,"Locations") { m.panel="places" }
                                Column(Modifier.weight(1f).clickable { m.panel="places" }.padding(horizontal=6.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                                    Text(city.name,fontSize=26.sp,fontWeight=FontWeight.Medium,letterSpacing=(-.6).sp,
                                        maxLines=1,overflow=TextOverflow.Ellipsis)
                                }
                                Round(Icons.Default.Settings,"Settings") { m.panel="settings" }
                            }
                            if(m.places.size>1) Row(Modifier.align(Alignment.CenterHorizontally).clickable { m.next() }
                                .semantics { contentDescription="Switch to ${m.places[1].name}" }.padding(horizontal=26.dp,vertical=6.dp),
                                horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                                repeat(m.places.size.coerceAtMost(8)) { i-> Box(Modifier.size(if(i==0) 15.dp else 5.dp,5.dp)
                                    .background(if(i==0) Color.White else Color.White.copy(.4f),CircleShape)) }
                            }
                            if(m.loading) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
                            if(r!=null) AnimatedContent(city to r,transitionSpec={
                                (fadeIn()+slideInHorizontally { it/8 }) togetherWith fadeOut()
                            },contentKey={it.first.id},label="Location") { (place,report)->
                                Forecast(place,report,m.fahrenheit,m.error,{m.refresh()}) { m.panel="radar" }
                            } else Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center) {
                                Glass(Modifier.padding(20.dp)) {
                                    Column(Modifier.padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                                        Text(m.error ?: "Getting the forecast…")
                                        if(m.error!=null) Button(onClick={m.refresh()}) { Text("Retry") }
                                    }
                                }
                            }
                        }
                    }
                }
                AnimatedVisibility(m.panel!="",enter=fadeIn()+slideInVertically { it/12 },exit=fadeOut()) {
                    Box(Modifier.fillMaxSize().background(if(city==null) Color(0x8507192d) else Color(0xef07192d)).clickable(enabled=false){}.safeDrawingPadding(),contentAlignment=Alignment.TopCenter) {
                        Column(Modifier.widthIn(max=720.dp).fillMaxSize().padding(horizontal=20.dp)) {
                            Row(Modifier.fillMaxWidth().padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically) {
                                Text(when(m.panel) { "settings"->"Settings"; "radar"->"Radar"; else->if(city==null)"Cirra" else "Locations" },
                                    Modifier.weight(1f),fontSize=32.sp,fontWeight=FontWeight.Light)
                                if(city!=null) Round(Icons.Default.Close,"Close",close)
                            }
                            when(m.panel) {
                                "places"->Places(m)
                                "settings"->Settings(m)
                                "radar"->if(city!=null && m.report!=null) Radar(city,m.report!!.zone)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun Places(m:WeatherModel) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(emptyList<City>()) }
    var message by remember { mutableStateOf("") }
    var retry by remember { mutableIntStateOf(0) }
    val permissions=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { m.locate() }
    LaunchedEffect(query,retry) {
        results=emptyList()
        message=""
        if(query.trim().length>=2) {
            message="Searching…"
            delay(400)
            try { results=search(query); message=if(results.isEmpty()) "No cities found" else "" }
            catch(e:CancellationException) { throw e }
            catch(_:Exception) { message="Search unavailable. Tap to retry." }
        }
    }
    LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        if(m.places.isEmpty()) item {
            Text("Your sky, hour by hour.",fontSize=24.sp)
            Text("Find a city or use your location to get started.",Modifier.padding(vertical=8.dp),color=soft)
        }
        item { OutlinedTextField(query,{query=it.take(80)},Modifier.fillMaxWidth(),singleLine=true,shape=CircleShape,
            placeholder={Text("Search cities worldwide")},leadingIcon={Icon(Icons.Default.Search,null)},
            trailingIcon={ if(query!="") IconButton(onClick={query=""}) { Icon(Icons.Default.Close,"Clear") } }) }
        if(message!="") item { Text(message,Modifier.clickable { retry++ }.padding(10.dp),color=soft) }
        items(results,key={ "result"+it.id }) { city->
            Row(Modifier.fillMaxWidth().clickable { m.select(city) }.padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(city.name,fontSize=19.sp)
                    Text(listOf(city.region,city.country).filter { it!="" }.joinToString(", "),color=soft)
                }
                Icon(Icons.Default.Add,"Save and open")
            }
        }
        item {
            Button(onClick={
                if(allowed(m.app,ACCESS_COARSE_LOCATION)) m.locate()
                else permissions.launch(arrayOf(ACCESS_FINE_LOCATION,ACCESS_COARSE_LOCATION))
            },modifier=Modifier.fillMaxWidth().heightIn(min=54.dp),enabled=!m.locating) {
                Icon(Icons.Default.LocationOn,null)
                Text(if(m.locating) "Finding location…" else "Use current location",Modifier.padding(start=9.dp))
            }
            m.locationError?.let {Text(it,Modifier.padding(10.dp),color=accent)}
            Text("Cirra shares rounded coordinates with weather providers. Location updates only while the app is open. Search works without permission.",
                Modifier.padding(8.dp),fontSize=13.sp,lineHeight=19.sp,color=soft)
        }
        if(m.places.isNotEmpty()) item { Caption("Saved places") }
        items(m.places,key={it.id}) { city->
            Glass(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(start=18.dp,end=5.dp),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { m.select(city) }.padding(vertical=16.dp)) {
                        Text(city.name,fontSize=21.sp)
                        Text(if(city.gps) "${city.lat}, ${city.lon}" else listOf(city.region,city.country).filter { it!="" }.joinToString(", "),color=soft,fontSize=13.sp)
                    }
                    if(city==m.places.first()) Icon(Icons.Default.Check,"Selected",tint=ice)
                    IconButton(onClick={m.remove(city)}) { Icon(Icons.Default.Delete,"Remove ${city.name}") }
                }
            }
        }
        item { Source("City search by Open-Meteo · GeoNames","https://open-meteo.com/en/docs/geocoding-api") }
    }
}

@Composable private fun Settings(m:WeatherModel) {
    var denied by remember { mutableStateOf(false) }
    fun enable(on:Boolean) {
        val manager=m.app.getSystemService(NotificationManager::class.java)
        denied=on && !manager.areNotificationsEnabled()
        m.notifications=on && !denied
        m.store.notify=m.notifications
        if(!m.notifications) manager.cancel(42)
        else m.report?.takeUnless { it.stale }?.let { notifyWeather(m.app,m.store,m.places.first(),it) }
    }
    val request=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { enable(it); denied=!it }
    Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Caption("Temperature")
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            listOf(false,true).forEach { f->
                FilterChip(selected=m.fahrenheit==f,onClick={m.fahrenheit=f;m.store.fahrenheit=f;widgets(m.app)},
                    label={Text(if(f)"°F  Fahrenheit" else "°C  Celsius")},modifier=Modifier.weight(1f).heightIn(min=48.dp))
            }
        }
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Weather notifications",Modifier.weight(1f),fontSize=19.sp)
            Switch(m.notifications,{ on->
                if(on && Build.VERSION.SDK_INT>=33 && !allowed(m.app,POST_NOTIFICATIONS)) request.launch(POST_NOTIFICATIONS)
                else enable(on)
            })
        }
        if(denied) Text("Notifications are disabled in Android settings.",color=accent)
        Text("Your widget and hourly updates follow the selected location. Android may delay background updates. US National Weather Service alerts are checked at refresh and may be delayed. Use official channels for emergencies.",color=soft)
        Button(onClick={m.panel="";m.refresh()},modifier=Modifier.fillMaxWidth()) { Text("Refresh forecast") }
        Caption("Data & privacy")
        Text("Saved places and forecasts stay on this device. Open-Meteo receives searches and coordinates. US alerts use weather.gov. Radar uses RainViewer and OpenStreetMap tiles. Remove a location to delete its saved forecast.",color=soft,fontSize=14.sp)
        Source("Open-Meteo and CAMS · adapted under CC BY 4.0","https://creativecommons.org/licenses/by/4.0/")
        Source("Open-Meteo terms and privacy","https://open-meteo.com/en/terms")
        Source("Cirra 0.1.0  /  txvish22","https://github.com/txvish22")
    }
}
