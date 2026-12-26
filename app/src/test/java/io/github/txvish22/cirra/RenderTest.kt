package io.github.txvish22.cirra

import android.app.Application
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.core.view.drawToBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.File
import kotlinx.coroutines.runBlocking

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[34],qualifiers="w393dp-h851dp-xxhdpi")
class RenderTest {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    private val app:Application get()=RuntimeEnvironment.getApplication()
    private fun render(name:String) {
        val r=decode(snapshot(name))
        val store=Store(app)
        val city=City(name,fixture(name).getDouble("latitude"),fixture(name).getDouble("longitude"))
        store.saved=listOf(city)
        val model=WeatherModel(app)
        model.report=r
        rule.setContent { Cirra(model) }
        rule.onNodeWithText(name).assertIsDisplayed()
        rule.onNodeWithText("HOURLY FORECAST").assertExists()
        val bitmap=rule.runOnIdle { rule.activity.window.decorView.drawToBitmap() }
        val file=File("build/screens/$name.png")
        file.parentFile?.mkdirs()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNodeWithText("°F  Fahrenheit").performClick()
        assertTrue(store.fahrenheit)
        rule.onNodeWithContentDescription("Close").performClick()
        rule.onNodeWithContentDescription("Locations").performClick()
        rule.onNodeWithText("Use current location").assertExists()
    }
    @Test fun phone() = render("Mumbai")
    @Test @Config(sdk=[35],qualifiers="w360dp-h740dp-xhdpi") fun compact() = render("Sydney")
    @Test @Config(sdk=[34],qualifiers="w800dp-h1100dp-mdpi") fun tablet() = render("Seattle")
    @Test @Config(sdk=[28],qualifiers="w360dp-h740dp-mdpi") fun legacy() {
        val store=Store(app)
        val oslo=City("Oslo",59.91,10.75,"NO")
        store.saved=listOf(oslo)
        runBlocking {
            store.refresh(oslo) { if(it.contains("/forecast")) fixture("Oslo") else throw java.io.IOException() }
            assertTrue(runCatching {store.refresh(oslo) {throw java.io.IOException()} }.isFailure)
        }
        assertEquals("Light rain",Store(app).cached(oslo)?.summary)
        store.remove(oslo)
        assertNull(store.cached(oslo))
    }
    @Test fun deniedLocation() {
        shadowOf(app).denyPermissions(android.Manifest.permission.ACCESS_COARSE_LOCATION)
        val m=WeatherModel(app)
        m.locate()
        assertFalse(m.locating)
        assertNotNull(m.locationError)
    }
}
