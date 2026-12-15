package com.olcay.b2words

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

/** Widget eklenirken (ve sonradan basılı tutup "ayarla" denince) açılır: 3 mü 5 mi? */
class ConfigActivity : Activity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Kullanıcı geri tuşuna basarsa widget eklenmesin.
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }

        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val bg = if (night) Color.parseColor("#15203A") else Color.parseColor("#F4F7FF")
        val ink = if (night) Color.parseColor("#E6EAF2") else Color.parseColor("#12324F")
        val accent = if (night) Color.parseColor("#8FB3FF") else Color.parseColor("#2F5BD3")
        val onAccent = if (night) Color.parseColor("#15203A") else Color.WHITE
        window.statusBarColor = bg
        window.navigationBarColor = bg

        val current = Words.countFor(this, widgetId)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(bg)
            setPadding(dp(32), dp(32), dp(32), dp(32))
        }
        column.addView(TextView(this).apply {
            text = "Widget'ta kaç kelime olsun?"
            setTextColor(ink)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        })
        column.addView(TextView(this).apply {
            text = "5 kelimede tanımlar tek satıra iner; widget'ı büyük boyuta getirmen iyi olur."
            setTextColor(ink)
            alpha = 0.7f
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(24))
        })

        Words.ALLOWED_COUNTS.forEach { n ->
            column.addView(TextView(this).apply {
                text = "Günde $n kelime" + if (n == current) "  ✓" else ""
                setTextColor(onAccent)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(0, dp(16), 0, dp(16))
                background = GradientDrawable().apply { setColor(accent); cornerRadius = dp(16).toFloat() }
                setOnClickListener { choose(n) }
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(12) })
        }
        setContentView(column)
    }

    private fun choose(n: Int) {
        Words.setCountFor(this, widgetId, n)
        Words.setLastCount(this, n)
        val manager = AppWidgetManager.getInstance(this)
        manager.updateAppWidget(widgetId, WordWidget.buildViews(this, widgetId))
        WordWidget.scheduleMidnight(this)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
