package io.github.txvish22.cirra

import android.Manifest.permission.POST_NOTIFICATIONS
import android.annotation.SuppressLint
import android.app.*
import android.appwidget.*
import android.content.*
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.edit
import androidx.work.*
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

fun schedule(c:Context) {
    val work=PeriodicWorkRequestBuilder<WeatherWorker>(1,TimeUnit.HOURS)
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
    WorkManager.getInstance(c).enqueueUniquePeriodicWork("cirra-hourly",ExistingPeriodicWorkPolicy.KEEP,work)
}
private fun openApp(c:Context)=PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java)
    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

class ForecastWidget:AppWidgetProvider() {
    override fun onUpdate(context:Context,m:AppWidgetManager,ids:IntArray) {
        schedule(context)
        widgets(context)
    }
}
fun widgets(context:Context) {
    val manager=AppWidgetManager.getInstance(context) ?: return
    val ids=manager.getAppWidgetIds(ComponentName(context,ForecastWidget::class.java))
    if(ids.isEmpty()) return
    manager.updateAppWidget(ids,widgetViews(context))
}
internal fun widgetViews(context:Context):RemoteViews {
    val store=Store(context)
    val city=store.saved.firstOrNull()
    val r=city?.let(store::cached)
    val f=store.fahrenheit
    val views=RemoteViews(context.packageName,R.layout.widget)
    views.setTextViewText(R.id.place,city?.name ?: "Cirra")
    views.setTextViewText(R.id.temp,r?.let { "${it.temp.temp(f)}  ${it.summary}" } ?: "Tap for weather")
    views.setTextViewText(R.id.meta,r?.let {
        "↑ ${it.today.max.temp(f)}   ↓ ${it.today.min.temp(f)}   ·   ${it.time.format(DateTimeFormatter.ofPattern("MMM d HH:mm"))}"
    } ?: "Choose a location")
    views.setOnClickPendingIntent(R.id.widget,openApp(context))
    return views
}
class WeatherWorker(context:Context,params:WorkerParameters):CoroutineWorker(context,params) {
    override suspend fun doWork():Result {
        val store=Store(applicationContext)
        val city=store.saved.firstOrNull() ?: return Result.success()
        val report=try { store.refresh(city) }
        catch(e:kotlinx.coroutines.CancellationException) { throw e }
        catch(_:Exception) { return if(runAttemptCount<2) Result.retry() else Result.failure() }
        if(store.saved.firstOrNull()!=city) return Result.success()
        widgets(applicationContext)
        if(store.notify) notifyWeather(applicationContext,store,city,report)
        return Result.success()
    }
}
@SuppressLint("MissingPermission")
fun notifyWeather(c:Context,store:Store,city:City,r:Report) {
    if(Build.VERSION.SDK_INT>=33 && !allowed(c,POST_NOTIFICATIONS)) return
    val manager=c.getSystemService(NotificationManager::class.java)
    if(!manager.areNotificationsEnabled()) return
    val warning=r.alerts?.firstOrNull { it.expires>System.currentTimeMillis() }
    val channel=if(warning==null) "conditions" else "warnings"
    val title=if(warning==null) "${city.name} · ${r.temp.temp(store.fahrenheit)} ${r.summary}" else "NWS · ${city.name}"
    val detail=warning?.title ?: "Feels like ${r.feels.temp(store.fahrenheit)}   ·   Precipitation ${r.current.chance.unit("%")}"
    manager.createNotificationChannel(NotificationChannel(channel,if(warning==null) "Hourly conditions" else "Weather alerts",
        if(warning==null) NotificationManager.IMPORTANCE_LOW else NotificationManager.IMPORTANCE_DEFAULT))
    val notification=NotificationCompat.Builder(c,channel).setContentTitle(title).setContentText(detail)
        .setStyle(NotificationCompat.BigTextStyle().bigText(detail)).setSmallIcon(R.drawable.weather)
        .setOnlyAlertOnce(store.prefs.getString("last",null)==detail)
        .setContentIntent(openApp(c)).setAutoCancel(true).setTimeoutAfter(5400000).build()
    manager.notify(42,notification)
    store.prefs.edit { putString("last",detail) }
}
