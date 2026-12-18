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
    // Widget ile aynı palet
    val bg = c(if (night) "#1A1C23" else "#FAFAFC")
    val card = c(if (night) "#242733" else "#FFFFFF")
    val ink = c(if (night) "#ECEEF6" else "#13162B")
    val accent = c(if (night) "#8DAAFF" else "#2855DC")
    val onAccent = c(if (night) "#13162B" else "#FFFFFF")
    val muted = c(if (night) "#9CA3AF" else "#6B7280")
    val knowBg = c(if (night) "#163A33" else "#DDF7EF")
    val knowText = c(if (night) "#6EDDC6" else "#007D6B")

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
