package com.olcay.b2words

import android.app.Activity
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Uygulama açılınca: bugünün kelimeleri + widget'ı nasıl ekleyeceğinin tarifi. */
class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val bg = if (night) Color.parseColor("#15203A") else Color.parseColor("#F4F7FF")
        val ink = if (night) Color.parseColor("#E6EAF2") else Color.parseColor("#12324F")
        val accent = if (night) Color.parseColor("#8FB3FF") else Color.parseColor("#2F5BD3")
        val muted = if (night) Color.parseColor("#9AA4B8") else Color.parseColor("#5B6475")
        window.statusBarColor = bg
        window.navigationBarColor = bg

        val pad = dp(24)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, dp(48), pad, pad)
        }

        fun text(s: String, size: Float, color: Int, bold: Boolean = false, italic: Boolean = false, top: Int = 0) =
            TextView(this).apply {
                text = s
                setTextColor(color)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
                typeface = Typeface.create(Typeface.DEFAULT,
                    when { bold -> Typeface.BOLD; italic -> Typeface.ITALIC; else -> Typeface.NORMAL })
                setPadding(0, dp(top), 0, 0)
                column.addView(this)
            }

        val count = Words.lastCount(this)
        val (day, words) = Words.forDate(this, count)
        text("B2 Words", 28f, ink, bold = true)
        text("Bugünün kelimeleri · Gün $day / ${Words.dayCount(this, count)}", 14f, muted, top = 4)

        words.forEachIndexed { i, w ->
            text("${i + 1}. ${w.word}  ·  ${w.pos}", 20f, accent, bold = true, top = 24)
            text(w.definition, 16f, ink, top = 4)
            text("“${w.example}”", 15f, muted, italic = true, top = 4)
        }

        text("Widget'ı ekle", 18f, ink, bold = true, top = 40)
        text(
            "1. Ana ekranda boş bir yere basılı tut\n" +
                "2. \"Widget'lar\"a dokun\n" +
                "3. Listede \"B2 Words\"ü bul\n" +
                "4. Basılı tutup ana ekrana sürükle\n" +
                "5. Açılan ekranda 3 ya da 5 kelimeyi seç\n\n" +
                "Sonradan değiştirmek için widget'a basılı tut → ayarla (kalem simgesi).\n" +
                "Kelimeler her gece yarısı kendiliğinden değişir. İnternet gerekmez.",
            15f, muted, top = 8
        )

        setContentView(ScrollView(this).apply {
            setBackgroundColor(bg)
            addView(column, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        })
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
