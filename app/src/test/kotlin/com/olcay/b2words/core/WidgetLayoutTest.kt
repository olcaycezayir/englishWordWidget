package com.olcay.b2words.core

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Ana ekran widget'ları yalnız RemoteViews'in izin verdiği görünümleri kullanabilir.
 * İzin verilmeyen bir etiket (ör. düz <View>) widget'ı "Couldn't add widget" hatasıyla tamamen bozar.
 */
class WidgetLayoutTest {
    private val allowed = setOf(
        "FrameLayout", "LinearLayout", "RelativeLayout", "GridLayout",
        "TextView", "ImageView", "ImageButton", "Button", "ProgressBar", "Chronometer", "AnalogClock",
        "ListView", "GridView", "StackView", "ViewFlipper", "AdapterViewFlipper", "ViewStub",
    )

    @Test fun `widget duzenleri yalniz RemoteViews uyumlu gorunumler kullanir`() {
        val dir = File("src/main/res/layout")
        val files = dir.listFiles { f -> f.name.startsWith("widget") && f.name.endsWith(".xml") }.orEmpty()
        assertTrue("widget düzeni bulunamadı: ${dir.absolutePath}", files.isNotEmpty())
        val tag = Regex("<([A-Za-z][A-Za-z0-9_.]*)")
        val bad = files.flatMap { f ->
            tag.findAll(f.readText()).map { it.groupValues[1] }
                .filter { it != "xml" && it !in allowed }.map { "${f.name}: <$it>" }.toList()
        }
        assertTrue("İzin verilmeyen görünümler: $bad", bad.isEmpty())
    }
}
