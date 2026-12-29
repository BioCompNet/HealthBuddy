package de.healthbuddy.app
import android.graphics.BitmapFactory
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.healthbuddy.app.ai.*
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
@RunWith(AndroidJUnit4::class)
class ProbeTest {
    @Test fun lesen() = runBlocking {
        val i = InstrumentationRegistry.getInstrumentation()
        val app = i.targetContext
        val ai = FoodAi(app, Prefs(app))
        for (n in listOf("o1.jpg", "o2.jpg")) {
            val bmp = i.context.assets.open(n).use { BitmapFactory.decodeStream(it) }
            val t0 = System.currentTimeMillis()
            TextReader.read(bmp).forEach { Log.i("PROBE", "$n ROW ${it.left},${it.top},${it.right},${it.bottom} ${it.text}") }
            Log.i("PROBE", "$n ${System.currentTimeMillis() - t0} ms")
            val d = ai.readRecipe(bmp)
            Log.i("PROBE", "$n NAME=${d?.name} PORTIONEN=${d?.portions} ${d?.portionsText}")
            d?.items?.forEach { x -> val v = ai.ingredient(x, emptyList()); Log.i("PROBE", "$n ITEM ${x.text} | ${v.food.name} ${v.food.grams} g ${v.food.kcal.toInt()} kcal ${v.food.ref}") }
        }
    }
}
