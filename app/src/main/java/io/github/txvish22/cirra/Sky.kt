package io.github.txvish22.cirra

import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.graphics.scale as resize
import android.os.PowerManager
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.isActive
import kotlin.math.*
import kotlin.random.Random

private data class Backdrop(val image:ImageBitmap,val size:IntSize)
private val LocalFrost=staticCompositionLocalOf<Backdrop?> { null }
internal data class Sky(val kind:Int,val code:Int,val day:Boolean)
private fun DrawScope.paintSky(bitmap:ImageBitmap,screen:IntSize,offset:IntOffset) {
    // Keep the mountain silhouettes visible above the forecast, and carry
    // the lake reflection down behind the scrolling panels.
    val portrait=screen.height>screen.width
    val horizon=(screen.height*(if(portrait) .544f else .83f)).roundToInt()
    val width=max(screen.width,(horizon*.76f).roundToInt())
    val water=(bitmap.height*.895f).roundToInt()
    val x=(screen.width-width)/2-offset.x
    drawImage(bitmap,srcSize=IntSize(bitmap.width,water),
        dstOffset=IntOffset(x,-offset.y),dstSize=IntSize(width,horizon),filterQuality=FilterQuality.Low)
    drawImage(bitmap,srcOffset=IntOffset(0,water),srcSize=IntSize(bitmap.width,bitmap.height-water),
        dstOffset=IntOffset(x,horizon-offset.y),dstSize=IntSize(width,screen.height-horizon),filterQuality=FilterQuality.Low)
}

@Composable fun Landscape(report:Report?,content:@Composable ()->Unit) {
    val context=LocalContext.current
    val textures=remember {
        val atlas=BitmapFactory.decodeResource(context.resources,R.drawable.horizon)
        List(4) { i->
            val scene=Bitmap.createBitmap(atlas,i%2*512+2,i/2*768+2,508,764)
            val soft=scene.resize(84,126,true)
            scene.asImageBitmap() to soft.resize(19,29,true).asImageBitmap()
        }
    }
    val sky=Sky(report?.sky ?: 1,report?.code ?: 1,report?.day ?: true)
    var screen by remember { mutableStateOf(IntSize.Zero) }
    Box(Modifier.fillMaxSize().background(Color(0xff0d2039)).onSizeChanged { screen=it }) {
        Crossfade(sky,animationSpec=tween(950),label="Sky") { scene->
            Canvas(Modifier.fillMaxSize()) {
                paintSky(textures[scene.kind].first,IntSize(size.width.toInt(),size.height.toInt()),IntOffset.Zero)
                if(!scene.day && scene.kind==3) drawRect(Color(0x75071433))
                drawRect(Brush.verticalGradient(0f to Color(0x48061126),.32f to Color(0x65042136),.47f to Color(0x05061628),.63f to Color(0x67061529),1f to Color(0xcc061529)))
            }
            Atmosphere(scene)
        }
        CompositionLocalProvider(LocalFrost provides Backdrop(textures[sky.kind].second,screen)) { content() }
    }
}
@Composable fun Glass(modifier:Modifier=Modifier, radius:Int=27, content:@Composable ColumnScope.()->Unit) {
    val bg=LocalFrost.current
    val origin=remember { mutableStateOf(IntOffset.Zero) }
    val shape=RoundedCornerShape(radius.dp)
    Column(modifier.clip(shape).onGloballyPositioned { origin.value=it.positionInRoot().round() }
        .drawWithCache {
            val wash=Brush.linearGradient(listOf(Color(0x92132740),Color(0xAE061729),Color(0x99122137)))
            val gloss=Brush.verticalGradient(listOf(Color(0x29ffffff),Color.Transparent),endY=68.dp.toPx())
            onDrawBehind {
                if(bg!=null && bg.size.width>0) paintSky(bg.image,bg.size,origin.value)
                drawRect(wash)
                drawRect(gloss)
            }
        }.border(1.dp,Brush.linearGradient(listOf(Color(0x75ffffff),Color(0x17ffffff),Color(0x37ffffff))),shape),
        content=content)
}

@Composable private fun Atmosphere(s:Sky) {
    val owner=LocalLifecycleOwner.current
    val power=LocalContext.current.getSystemService(PowerManager::class.java)
    var seconds by remember { mutableFloatStateOf(0f) }
    val seeds=remember { val r=Random(123); FloatArray(600){r.nextFloat()} }
    LaunchedEffect(owner,s) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if(!ValueAnimator.areAnimatorsEnabled() || power.isPowerSaveMode) return@repeatOnLifecycle
            var zero=0L
            var last=0L
            while(isActive) withInfiniteAnimationFrameNanos { now->
                if(zero==0L) zero=now
                if(s.code>=51 || now-last>=32000000L) {
                    seconds=(now-zero)/1e9f
                    last=now
                }
            }
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        val t=seconds
        val w=size.width
        val h=size.height
        val fog=s.code==45 || s.code==48
        val snow=s.code in 71..77 || s.code in 85..86
        if(s.kind==0 || s.kind==1) {
            val center=Offset(w*(.78f+.034f*sin(t*.08f)),h*if(s.kind==1) .40f else .19f)
            val radius=w*(.36f+.02f*sin(t*.25f))
            drawCircle(Brush.radialGradient(listOf(Color(0x5effeabd),Color.Transparent),center,radius),radius,center)
        }
        if(s.kind==2) repeat(44) { i->
            drawCircle(Color.White.copy(alpha=.42f+.34f*sin(t*1.5f+i)),(.3f+seeds[i]*.8f).dp.toPx(),
                Offset(w*seeds[i+80],h*.63f*seeds[i+160]))
        }
        if(fog || s.code>=1 && s.kind!=2) {
            if(fog) drawRect(Color(0x486e8597))
            scale(1f,.32f,Offset.Zero) {
                repeat(if(fog) 15 else 7) { i->
                    val r=w*(.28f+seeds[i]*.51f)
                    val center=Offset(((seeds[i+20]+t*(.003f+seeds[i]*.007f))%1f*2-0.5f)*w,
                        (if(fog) .25f+seeds[i+40]*.6f else .38f+seeds[i+40]*.27f)*h/.32f)
                    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha=if(fog) .21f else .085f),Color.Transparent),center,r),r,center)
                }
            }
        }
        if(s.code>=95) {
            val flash=exp(-((t%12f-7f)*7).pow(2))
            if(flash>.01f) drawRect(Color.White.copy(alpha=.25f*flash))
        }
        if(s.code>=51) repeat(if(s.code in 51..55) 58 else 124) { i->
            val z=seeds[i]
            val y=(seeds[150+i]+t*(.42f+z*.62f)*(if(snow) .105f else 1f))%1f
            val x=(1f+seeds[300+i]+(if(snow) .055f*sin(t*.85f+i) else -.115f*y))%1f
            val p=Offset(x*w,y*h)
            if(snow) drawCircle(Color.White.copy(alpha=.28f+.55f*z),(.6f+1.7f*z).dp.toPx(),p)
            else drawLine(Color.White.copy(alpha=.09f+z*.24f),p,p+Offset(-1.5f,9f+z*12f)*density,(.4f+.5f*z).dp.toPx())
        }
    }
}

@Composable fun Symbol(code:Int,day:Boolean=true,dpSize:Int=30) {
    Canvas(Modifier.size(dpSize.dp)) {
        scale(size.width/32f,size.height/32f,Offset.Zero) {
            val sun=Color(0xffffd274)
            val rain=Color(0xff86d9ff)
            if(code in 0..2) {
                val p=if(code==0) Offset(16f,16f) else Offset(21f,10.5f)
                if(day) {
                    repeat(8) { rotate(45f*it,p) { drawLine(sun,p+Offset(0f,-8f),p+Offset(0f,-10f),1.65f,StrokeCap.Round) } }
                    drawCircle(sun,6.2f,p)
                } else {
                    val moon=Path.combine(PathOperation.Difference,Path().apply { addOval(Rect(p,8.7f)) },
                        Path().apply { addOval(Rect(p+Offset(4.6f,-3.5f),8f)) })
                    drawPath(moon,Color(0xffe5ecff))
                }
            }
            if(code>0) {
                val y=if(code<4) 21f else 17f
                val white=Color(0xffecf5ff)
                drawCircle(white,7.4f,Offset(14f,y-3))
                drawCircle(white,5.4f,Offset(8f,y))
                drawCircle(white,6.2f,Offset(22f,y-.8f))
                drawRect(white,Offset(8f,y-4f), Size(14f,9.4f))
                when(code) {
                    in 45..48 -> repeat(2){ drawLine(white,Offset(6f,25f+it*3),Offset(25f,25f+it*3),1.35f,StrokeCap.Round) }
                    in 71..77,85,86 -> repeat(3){ drawCircle(white,1.65f,Offset(9f+it*6,26f+it%2*3)) }
                    in 95..99 -> drawPath(Path().apply { moveTo(16f,18f); lineTo(11f,26f); lineTo(16f,26f); lineTo(14f,32f); lineTo(22f,22f); lineTo(17f,22f); lineTo(20f,18f); close() },sun)
                    in 51..82 -> repeat(3) { drawLine(rain,Offset(10f+it*6,25f),Offset(8f+it*6,29f),2f,StrokeCap.Round) }
                }
            }
        }
    }
}
