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

import android.graphics.BitmapFactory
import android.net.http.HttpResponseCache
import android.util.LruCache
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import kotlin.math.*

data class Frame(val path:String,val time:Long)
fun frames(j:JSONObject)=j.getJSONObject("radar").getJSONArray("past").objects().map {
    val path=it.getString("path")
    require(Regex("/v2/radar/[a-zA-Z0-9_-]+").matches(path))
    Frame(path,it.getLong("time"))
}.sortedBy { it.time }

fun project(city:City):Offset {
    val lat=Math.toRadians(city.lat.coerceIn(-85.05,85.05))
    return Offset(((city.lon+180)/360).toFloat(),((1-asinh(tan(lat))/PI)/2).toFloat())
}
@Composable fun RadarMark() {
    Canvas(Modifier.size(44.dp)) {
        drawCircle(ice.copy(.16f))
        repeat(3) { drawCircle(ice.copy(.65f),size.width*(it+1)/6,style=Stroke(1.dp.toPx())) }
        drawArc(ice.copy(.36f),-98f,54f,true)
        drawLine(ice,center,center+Offset(size.width*.34f,-size.height*.34f),1.5.dp.toPx())
        drawCircle(Color.White,2.dp.toPx())
    }
}
private val pool=Semaphore(4)
private val bitmaps=object:LruCache<String,ImageBitmap>(48){}
private suspend fun tile(url:String) = withContext(Dispatchers.IO) {
    bitmaps.get(url) ?: pool.withPermit {
        ensureActive()
        http(url) { stream -> requireNotNull(BitmapFactory.decodeStream(stream)).asImageBitmap() }
            .also { bitmaps.put(url,it) }
    }
}
private data class Tile(val x:Int,val y:Int,val left:Int,val top:Int)
private const val host="https://tilecache.rainviewer.com"

@Composable fun Radar(city:City, zone:ZoneId) {
    val context=LocalContext.current
    val focus=remember(city) { project(city) }
    var center by remember { mutableStateOf(focus) }
    var z by remember { mutableIntStateOf(7) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var history by remember { mutableStateOf(emptyList<Frame>()) }
    var index by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var missing by remember { mutableStateOf(false) }
    val step=with(LocalDensity.current) { 256.dp.roundToPx() }
    val n=1 shl z
    val world=(step*n).toFloat()
    val frame=history.getOrNull(index)
    LaunchedEffect(retry) {
        error=false
        try {
            history=withContext(Dispatchers.IO) {
                runCatching { if(HttpResponseCache.getInstalled()==null) HttpResponseCache.install(context.cacheDir.resolve("tiles"),32L*1024*1024) }
                frames(json("https://api.rainviewer.com/public/weather-maps.json")).also { require(it.isNotEmpty()) }
            }
            index=history.lastIndex
        } catch(e:CancellationException) {throw e} catch(_:Exception) { error=true }
    }
    val left=center.x*world-viewport.width/2f
    val top=center.y*world-viewport.height/2f
    val tiles=buildList {
        for(x in floor(left/step).toInt()..floor((left+viewport.width)/step).toInt())
            for(y in floor(top/step).toInt()..floor((top+viewport.height)/step).toInt())
                if(y in 0 until n) add(Tile(x.mod(n),y,(x*step-left).roundToInt(),(y*step-top).roundToInt()))
    }
    val images=remember { mutableStateMapOf<String,ImageBitmap>() }
    fun urls(t:Tile):List<String> {
        val path="$z/${t.x}/${t.y}"
        return listOf("https://tile.openstreetmap.org/$path.png","$host/v2/coverage/0/256/$path/0/0_0.png",
            "$host${frame?.path}/256/$path/2/1_1.png")
    }
    val visible=tiles.flatMap(::urls).distinct()
    LaunchedEffect(visible,retry) {
        if(frame==null || viewport.width==0) return@LaunchedEffect
        busy=true
        missing=false
        delay(220)
        images.keys.toList().filterNot(visible::contains).forEach { images.remove(it) }
        coroutineScope {
            visible.filterNot(images::containsKey).map { url->launch {
                try { images[url]=tile(url) }
                catch(e:CancellationException) {throw e} catch(_:Exception) { missing=true }
            } }
        }
        busy=false
    }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Text(city.name,Modifier.padding(bottom=12.dp),fontSize=20.sp)
        Box(Modifier.fillMaxWidth().height((LocalWindowInfo.current.containerSize.height/LocalDensity.current.density*.48f).coerceIn(235f,530f).dp)
            .clip(RoundedCornerShape(26.dp)).background(Color(0xff17344c)).onSizeChanged { viewport=it }) {
            Canvas(Modifier.fillMaxSize().pointerInput(world) {
                detectDragGestures { change,amount->
                    change.consume()
                    val next=center-amount/world
                    center=Offset(next.x.mod(1f),next.y.coerceIn(0f,1f))
                }
            }) {
                tiles.forEach { t->
                    urls(t).forEachIndexed { layer,url->
                        images[url]?.let { b->drawImage(b,dstOffset=IntOffset(t.left,t.top),dstSize=IntSize(step,step),
                            alpha=when(layer){0->.95f;1->.55f;else->.78f}) }
                    }
                }
                val dx=focus.x-center.x
                val point=this.center+Offset(dx-round(dx),focus.y-center.y)*world
                drawCircle(Color.White,7.dp.toPx(),point)
                drawCircle(Color(0xff173db9),4.5.dp.toPx(),point)
            }
            Column(Modifier.align(Alignment.TopEnd).padding(12.dp).background(Color(0xdd0e2139),CircleShape)) {
                TextButton(onClick={z++},enabled=z<7) { Text("+",fontSize=22.sp) }
                TextButton(onClick={z--},enabled=z>3) { Text("−",fontSize=22.sp) }
                Round(Icons.Default.LocationOn,"Recenter") { center=focus }
            }
            if((busy || frame==null) && !error) LinearProgressIndicator(Modifier.fillMaxWidth())
            Row(Modifier.align(Alignment.BottomStart).background(Color(0xee07152a))) {
                Source("© OpenStreetMap contributors","https://www.openstreetmap.org/copyright")
                Source("RainViewer","https://www.rainviewer.com/")
            }
        }
        if(error || missing) TextButton(onClick={retry++}) { Text("Map data incomplete · Retry",color=accent) }
        if(frame!=null) {
            val stamp=Instant.ofEpochSecond(frame.time).atZone(zone)
            Text(stamp.format(DateTimeFormatter.ofPattern("EEE d MMM  ·  HH:mm z",Locale.ENGLISH)),Modifier.padding(top=16.dp),fontSize=20.sp)
            if(history.size>1) {
                Slider(index.toFloat(),{index=it.roundToInt().coerceIn(history.indices)},valueRange=0f..history.lastIndex.toFloat(),steps=history.size-2)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    Text("Earlier",color=soft)
                    Text("Latest",color=soft)
                }
            }
        }
        Text("Drag to pan. Move the slider to compare radar observations. Dark shading marks gaps in coverage. Missing radar does not imply dry conditions.",
            Modifier.padding(vertical=16.dp),color=soft,fontSize=14.sp)
    }
}
