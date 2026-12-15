package com.olcay.b2words

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class WordWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, buildViews(context, it)) }
        scheduleMidnight(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_MIDNIGHT, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> refreshAll(context)
        }
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        ids.forEach { Words.removeWidget(context, it) }
    }

    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(midnightIntent(context))
    }

    companion object {
        const val ACTION_MIDNIGHT = "com.olcay.b2words.MIDNIGHT"

        private val slotIds = intArrayOf(R.id.slot1, R.id.slot2, R.id.slot3, R.id.slot4, R.id.slot5)
        private val wordIds = intArrayOf(R.id.word1, R.id.word2, R.id.word3, R.id.word4, R.id.word5)
        private val posIds = intArrayOf(R.id.pos1, R.id.pos2, R.id.pos3, R.id.pos4, R.id.pos5)
        private val defIds = intArrayOf(R.id.def1, R.id.def2, R.id.def3, R.id.def4, R.id.def5)
        private val exIds = intArrayOf(R.id.ex1, R.id.ex2, R.id.ex3, R.id.ex4, R.id.ex5)

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, WordWidget::class.java))
            ids.forEach { manager.updateAppWidget(it, buildViews(context, it)) }
            if (ids.isNotEmpty()) scheduleMidnight(context)
        }

        fun buildViews(context: Context, widgetId: Int): RemoteViews {
            val count = Words.countFor(context, widgetId)
            val today = LocalDate.now()
            val (day, words) = Words.forDate(context, count, today)
            val views = RemoteViews(context.packageName, R.layout.widget)

            val dateText = today.format(DateTimeFormatter.ofPattern("d MMM", Locale("tr")))
            views.setTextViewText(R.id.date, "$dateText · Gün $day")

            // 5 kelimede yer daralır: tanım ve örnek tek satıra iner.
            val lines = if (count >= 5) 1 else 2

            for (i in slotIds.indices) {
                val w = words.getOrNull(i)
                if (i >= count || w == null) {
                    views.setViewVisibility(slotIds[i], View.GONE)
                    continue
                }
                views.setViewVisibility(slotIds[i], View.VISIBLE)
                views.setTextViewText(wordIds[i], w.word)
                views.setTextViewText(posIds[i], w.pos)
                views.setTextViewText(defIds[i], w.definition)
                views.setTextViewText(exIds[i], "“${w.example}”")
                views.setInt(defIds[i], "setMaxLines", lines)
                views.setInt(exIds[i], "setMaxLines", lines)
            }

            val open = PendingIntent.getActivity(
                context, widgetId,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.root, open)
            return views
        }

        private fun midnightIntent(context: Context): PendingIntent =
            PendingIntent.getBroadcast(
                context, 1,
                Intent(context, WordWidget::class.java).setAction(ACTION_MIDNIGHT),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

        /** Gece yarısından hemen sonra widget'ı yeniler. Özel izin gerektirmeyen esnek alarm. */
        fun scheduleMidnight(context: Context) {
            val next = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault())
                .toInstant().toEpochMilli() + 60_000L
            context.getSystemService(AlarmManager::class.java)
                .set(AlarmManager.RTC, next, midnightIntent(context))
        }
    }
}
