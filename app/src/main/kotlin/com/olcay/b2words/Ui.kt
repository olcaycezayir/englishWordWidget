package com.olcay.b2words

import android.app.Activity
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.widget.TextView

/** Uygulama ekranları için ortak renkler ve küçük yardımcılar (kütüphane kullanmadan). */
class Ui(private val a: Activity) {
    private val night = (a.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    val bg = c(if (night) "#15203A" else "#F4F7FF")
    val card = c(if (night) "#1C2948" else "#FFFFFF")
    val ink = c(if (night) "#E6EAF2" else "#12324F")
    val accent = c(if (night) "#8FB3FF" else "#2F5BD3")
    val muted = c(if (night) "#9AA4B8" else "#5B6475")
    val knowBg = c(if (night) "#1F3B33" else "#DDF3E4")
    val knowText = c(if (night) "#8EE0AE" else "#1E7A44")

    private fun c(hex: String) = Color.parseColor(hex)

    fun dp(v: Int) = (v * a.resources.displayMetrics.density).toInt()

    fun text(s: String, size: Float, color: Int, style: Int = Typeface.NORMAL, top: Int = 0) =
        TextView(a).apply {
            text = s
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
            typeface = Typeface.create(Typeface.DEFAULT, style)
            setPadding(0, dp(top), 0, 0)
        }

    fun rounded(color: Int, radius: Int = 14) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }

    fun pill(s: String, fg: Int, bgColor: Int, onClick: () -> Unit) =
        text(s, 13f, fg, Typeface.BOLD).apply {
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = rounded(bgColor, 12)
            setOnClickListener { onClick() }
        }

    fun applyWindow() {
        a.window.statusBarColor = bg
        a.window.navigationBarColor = bg
    }
}
