package io.github.txvish22.cirra

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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

val ice=Color(0xff99dfff)
val soft=Color(0xffcfdfef)
val accent=Color(0xffffcf83)
val clock:DateTimeFormatter=DateTimeFormatter.ofPattern("HH:mm",Locale.ENGLISH)
private val date=DateTimeFormatter.ofPattern("EEE, d MMM",Locale.ENGLISH)
private val dayName=DateTimeFormatter.ofPattern("EEE",Locale.ENGLISH)

@Composable fun Round(icon:ImageVector,label:String,action:()->Unit) {
    IconButton(onClick=action,modifier=Modifier.size(48.dp).background(Color(0x24132b45),CircleShape)
        .border(1.dp,Color(0x44ffffff),CircleShape)) { Icon(icon,label,tint=Color.White,modifier=Modifier.size(22.dp)) }
}
@Composable fun Caption(title:String,modifier:Modifier=Modifier) {
    Text(title.uppercase(Locale.ENGLISH),modifier,color=soft,fontSize=11.sp,letterSpacing=1.35.sp,fontWeight=FontWeight.SemiBold)
}
@Composable fun Source(label:String,url:String) {
    val uri=LocalUriHandler.current
    Text(label,Modifier.clickable { runCatching { uri.openUri(url) } }.padding(7.dp),color=soft,fontSize=12.sp,
        textAlign=TextAlign.Center,textDecoration=TextDecoration.Underline)
}

@Composable fun Forecast(city:City,r:Report,f:Boolean,error:String?,refresh:()->Unit,radar:()->Unit) {
    val height=LocalWindowInfo.current.containerSize.height/LocalDensity.current.density
    val width=LocalWindowInfo.current.containerSize.width/LocalDensity.current.density
    val wide=width>620
    val alerts=r.alerts.orEmpty().filter { it.expires>System.currentTimeMillis() }
    var warning by remember(r) { mutableStateOf<Alert?>(null) }
    warning?.let { a->
        AlertDialog(onDismissRequest={warning=null},title={ Text(a.title,maxLines=4,overflow=TextOverflow.Ellipsis) },
            text={ Text(a.detail,Modifier.verticalScroll(rememberScrollState())) },confirmButton={ TextButton(onClick={warning=null}) { Text("Close") } })
    }
    val columns=if(wide) 3 else if(width<340 || LocalDensity.current.fontScale>1.35f) 1 else 2
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(start=16.dp,end=16.dp,bottom=32.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(13.dp)) {
        item {
            Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.fillMaxWidth()
                .heightIn(min=(height*.45f-25).coerceIn(245f,400f).dp).padding(top=12.dp)) {
                val label=if(r.stale || error!=null) "Saved" else "Updated"
                Text("$label  ${r.time.format(date)}  ·  ${r.time.format(clock)}",fontSize=13.sp,color=Color.White.copy(.88f))
                Text(r.temp.temp(f),fontSize=(if(wide) 118 else 106).sp,fontWeight=FontWeight.Thin,
                    letterSpacing=(-5).sp,lineHeight=112.sp,style=LocalTextStyle.current.copy(shadow=Shadow(Color(0x44022036),blurRadius=24f)))
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Symbol(r.code,r.day,29)
                    Text(r.summary,fontWeight=FontWeight.Medium,fontSize=22.sp)
                }
                Text("H ${r.today.max.temp(f)}    L ${r.today.min.temp(f)}   ·   Feels like ${r.feels.temp(f)}",Modifier.padding(top=6.dp),
                    fontSize=16.sp,style=LocalTextStyle.current.copy(shadow=Shadow(Color(0x93011733),blurRadius=10f)))
                if(error!=null || r.stale) TextButton(onClick=refresh,modifier=Modifier.padding(top=8.dp).background(Color(0x88062134),CircleShape)) {
                    Text("${error ?: "Forecast may be out of date"}   ·   Retry",color=Color.White)
                }
            }
        }
        items(alerts) { a-> Glass(Modifier.fillMaxWidth().clickable { warning=a }) {
            Text("NWS  /  ${a.title}  ›",Modifier.padding(20.dp),color=accent,fontWeight=FontWeight.SemiBold)
        } }
        item { Hourly(r,f) }
        item { Daily(r,f) }
        item {
            Glass(Modifier.fillMaxWidth().clickable(onClick=radar)) {
                Row(Modifier.fillMaxWidth().padding(18.dp),verticalAlignment=Alignment.CenterVertically) {
                    RadarMark()
                    Column(Modifier.weight(1f).padding(horizontal=14.dp)) {
                        Text("Precipitation radar",fontSize=18.sp,fontWeight=FontWeight.Medium)
                        Text("Explore the last two hours",color=soft,fontSize=13.sp)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight,"Open radar")
                }
            }
        }
        val uv=r.current.uv
        val stats=listOf(
            Triple("Wind",r.wind.unit(" km/h"),"From ${compass(r.direction)}  ·  ${r.direction.unit("°")}"),
            Triple("Gusts",r.gust.unit(" km/h"),"At 10 m"),
            Triple("Humidity",r.humidity.unit("%"),"Relative humidity"),
            Triple("Visibility",r.current.visibility.unit(" km"),"Horizontal range"),
            Triple("UV index",uv.unit(""),when(uv?.toInt()) { null->"Unavailable"; in 0..2->"Low"; in 3..5->"Moderate"; in 6..7->"High"; in 8..10->"Very high"; else->"Extreme" }),
            Triple("Pressure",r.pressure.unit(" hPa"),"Mean sea level"),
            Triple("Air quality",r.aqi.unit(""),when(r.aqi?.toInt()) { null->"Unavailable"; in 0..50->"Good · US AQI"; in 51..100->"Moderate · US AQI"; in 101..150->"Sensitive groups · US AQI"; in 151..200->"Unhealthy · US AQI"; in 201..300->"Very unhealthy · US AQI"; else->"Hazardous · US AQI" }),
            Triple("Precipitation",r.current.chance.unit("%"),"This hour"),
            Triple("Sunrise",r.today.rise,"Local time"),
            Triple("Sunset",r.today.set,"Local time")
        )

        items(stats.chunked(columns)) { group->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                group.forEach { (title,value,detail)->
                    Glass(Modifier.weight(1f).fillMaxHeight()) {
                        Column(Modifier.padding(17.dp)) {
                            Caption(title)
                            Text(value,Modifier.padding(vertical=9.dp),fontSize=if(value.length>7) 23.sp else 29.sp,fontWeight=FontWeight.Light)
                            Text(detail,color=soft,fontSize=13.sp)
                        }
                    }
                }
            }
        }
        item {
            Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.fillMaxWidth().background(Color(0x77041729),RoundedCornerShape(22.dp)).padding(14.dp)) {
                Text("${city.name}  ·  ${r.zone.id}",fontSize=13.sp,textAlign=TextAlign.Center)
                Text(when { !city.nws ->"Official alerts are limited to US coverage"
                    r.alerts==null -> "NWS alerts unavailable"
                    r.stale || error!=null -> "Saved alerts may be out of date"
                    alerts.isEmpty()->"No active NWS alerts at last check"
                    else->"NWS alerts at last check: ${alerts.size}" },
                    Modifier.padding(8.dp),color=soft,fontSize=13.sp,textAlign=TextAlign.Center)
                Source("Weather by Open-Meteo · CC BY 4.0","https://open-meteo.com/")
                Source("Air quality · CAMS ENSEMBLE via Open-Meteo","https://open-meteo.com/en/docs/air-quality-api")
                Source("Places · GeoNames","https://www.geonames.org/")
                if(city.nws) Source("Warnings · US National Weather Service","https://www.weather.gov/")
            }
        }
    }
}
@Composable private fun Hourly(r:Report,f:Boolean) {
    Glass(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=15.dp),verticalAlignment=Alignment.CenterVertically) {
            Caption("Hourly forecast",Modifier.weight(1f))
            Text("${r.hours.size} h  ›",color=soft,fontSize=13.sp)
        }
        HorizontalDivider(Modifier.padding(horizontal=18.dp),color=Color.White.copy(.14f))
        LazyRow(contentPadding=PaddingValues(10.dp,10.dp,10.dp,16.dp)) {
            itemsIndexed(r.hours) { i,h->
                Column(Modifier.widthIn(min=59.dp).background(if(i==0) Color(0x28e4fbff) else Color.Transparent,RoundedCornerShape(20.dp))
                    .padding(horizontal=6.dp,vertical=8.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Text(if(i==0)"Now" else h.time.format(clock),fontSize=13.sp,color=if(i==0) Color.White else soft)
                    Spacer(Modifier.height(9.dp))
                    Symbol(h.code,h.day,28)
                    Text(h.chance.unit("%"),fontSize=11.sp,color=ice,modifier=Modifier.padding(vertical=4.dp))
                    Text(h.temp.temp(f),fontWeight=FontWeight.Medium,fontSize=19.sp)
                }
            }
        }
    }
}

@Composable private fun Daily(r:Report,f:Boolean) {
    val min=r.days.mapNotNull { it.min }.minOrNull() ?: 0.0
    val max=r.days.mapNotNull { it.max }.maxOrNull() ?: min
    var opened by remember(r) { mutableIntStateOf(-1) }
    Glass(Modifier.fillMaxWidth()) {
        Caption("${r.days.size}-day forecast",Modifier.padding(20.dp,17.dp))
        r.days.forEachIndexed { i,d->
            HorizontalDivider(Modifier.padding(horizontal=18.dp),color=Color.White.copy(.13f))
            Column(Modifier.clickable { opened=if(opened==i) -1 else i }.padding(horizontal=18.dp)) {
                Row(Modifier.fillMaxWidth().heightIn(min=54.dp),verticalAlignment=Alignment.CenterVertically) {
                    Text(if(i==0 && !r.stale) "Today" else d.date.format(dayName),Modifier.weight(1.35f),fontSize=16.sp)
                    Column(horizontalAlignment=Alignment.CenterHorizontally) {
                        Symbol(d.code,true,25)
                        if((d.chance ?: 0.0)>0) Text(d.chance.unit("%"),fontSize=11.sp,color=ice)
                    }
                    Text(d.min.temp(f),Modifier.weight(1f),textAlign=TextAlign.End,color=soft)
                    Canvas(Modifier.weight(2f).padding(horizontal=12.dp).height(10.dp)) {
                        fun x(t:Double)=size.width*((t-min)/(max-min).coerceAtLeast(1.0)).toFloat()
                        drawLine(Color.White.copy(.16f),Offset(0f,center.y),Offset(size.width,center.y),5.dp.toPx(),StrokeCap.Round)
                        if(d.min!=null && d.max!=null) drawLine(Brush.horizontalGradient(listOf(ice,Color(0xffb4edd4),accent,Color(0xffff976b))),
                            Offset(x(d.min),center.y),Offset(x(d.max),center.y),5.dp.toPx(),StrokeCap.Round)
                        if(i==0) {
                            val p=Offset(x(r.temp).coerceIn(0f,size.width),center.y)
                            drawCircle(Color(0xff194765),5.dp.toPx(),p)
                            drawCircle(Color.White,3.dp.toPx(),p)
                        }
                    }
                    Text(d.max.temp(f),Modifier.weight(.82f),textAlign=TextAlign.End)
                }
                AnimatedVisibility(opened==i) { Text("${d.date.format(date)}  ·  ${condition(d.code)}\nSunrise ${d.rise}   /   Sunset ${d.set}",Modifier.padding(bottom=15.dp),color=soft,fontSize=14.sp) }
            }
        }
    }
}
