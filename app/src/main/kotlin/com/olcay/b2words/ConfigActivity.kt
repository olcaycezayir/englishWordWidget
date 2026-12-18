package com.olcay.b2words

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout

/**
 * Small widget için isteğe bağlı ayar (Android 12+'da eklerken açılmaz; basılı tut → ayarla ile açılır).
 * v1'de 5 kelime seçmiş kullanıcıların ayarı korunur.
 */
class ConfigActivity : Activity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }

        val ui = Ui(this)
        ui.applyWindow()
        val current = Progress.smallCount(this, widgetId)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(ui.bg)
            setPadding(ui.dp(32), ui.dp(32), ui.dp(32), ui.dp(32))
        }
        column.addView(ui.text("How many new words per day?", 22f, ui.ink, Typeface.BOLD).apply { gravity = Gravity.CENTER })
        column.addView(ui.text("A review word is always added at the bottom.", 14f, ui.muted, top = 8).apply {
            gravity = Gravity.CENTER; setPadding(0, ui.dp(8), 0, ui.dp(24))
        })
        Progress.ALLOWED_COUNTS.forEach { n ->
            column.addView(
                ui.pill("$n new + 1 review" + if (n == current) "  ✓" else "", ui.onAccent, ui.accent) { choose(n) }
                    .apply { gravity = Gravity.CENTER; textSize = 18f; setPadding(0, ui.dp(16), 0, ui.dp(16)) },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                    .apply { topMargin = ui.dp(12) },
            )
        }
        setContentView(column)
    }

    private fun choose(n: Int) {
        Progress.setSmallCount(this, widgetId, n)
        Widgets.refreshAll(this)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }
}
