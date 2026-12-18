package com.olcay.b2words

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import java.time.LocalDate
import java.time.ZoneId

/** Small: 3 yeni + 1 tekrar (v1'de 5 seçilmiş widget'lar 5'i korur). Sınıf adı v1 ile aynı: ana ekrandaki widget'lar çalışmaya devam eder. */
class WordWidget : BaseWordWidget() {
    override fun newWordCount(context: Context, widgetId: Int) = Progress.smallCount(context, widgetId)
}

/** Large: 5 yeni + 1 tekrar. */
class WordWidgetLarge : BaseWordWidget() {
    override fun newWordCount(context: Context, widgetId: Int) = Progress.LARGE_COUNT
}

abstract class BaseWordWidget : AppWidgetProvider() {

    abstract fun newWordCount(context: Context, widgetId: Int): Int

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        Widgets.refreshAll(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        // Yeniden boyutlandırma: yeni yüksekliğe göre yerleşim yoğunluğunu yeniden hesapla.
        Widgets.update(context, manager, id, javaClass, newWordCount(context, id))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val widgetId = intent.getIntExtra(Widgets.EXTRA_WIDGET, AppWidgetManager.INVALID_APPWIDGET_ID)
        when (intent.action) {
            Widgets.ACTION_TOGGLE_EDIT -> if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                Progress.setEditing(context, widgetId, !Progress.isEditing(context, widgetId))
                Widgets.update(context, AppWidgetManager.getInstance(context), widgetId, javaClass, newWordCount(context, widgetId))
            }
            Widgets.ACTION_REMOVE -> {
                val slot = intent.getIntExtra(Widgets.EXTRA_SLOT, -1)
                val word = intent.getIntExtra(Widgets.EXTRA_WORD, -1)
                // Yalnız o satırda hâlâ aynı kelime varsa uygulanır (hızlı/art arda dokunuş koruması).
                if (slot >= 0 && word >= 0 && Progress.replace(context, slot, word)) Widgets.refreshAll(context)
            }
            Widgets.ACTION_MIDNIGHT, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> Widgets.refreshAll(context)
        }
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        ids.forEach { Progress.removeWidget(context, it) }
    }

    override fun onDisabled(context: Context) {
        if (Progress.smallIds(context).isEmpty() && Progress.largeIds(context).isEmpty()) Widgets.cancelMidnight(context)
    }
}

/** Tüm widget'ları güncelleme ve zamanlama. Sürekli çalışan servis yok: gece için tek bir esnek alarm. */
object Widgets {
    const val ACTION_MIDNIGHT = "com.olcay.b2words.MIDNIGHT"
    const val ACTION_TOGGLE_EDIT = "com.olcay.b2words.TOGGLE_EDIT"
    const val ACTION_REMOVE = "com.olcay.b2words.REMOVE"
    const val EXTRA_WIDGET = "widget"
    const val EXTRA_SLOT = "slot"
    const val EXTRA_WORD = "word"

    /** Gün kontrolü bir kez yapılır; ardından tüm widget'lar aynı durumu (ortak kelimeler, ortak ilerleme) çizer. */
    fun refreshAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val snap = Progress.snapshot(context)
        Progress.smallIds(context).forEach {
            update(context, manager, it, WordWidget::class.java, Progress.smallCount(context, it), snap)
        }
        Progress.largeIds(context).forEach {
            update(context, manager, it, WordWidgetLarge::class.java, Progress.LARGE_COUNT, snap)
        }
        scheduleMidnight(context)
    }

    fun update(
        context: Context, manager: AppWidgetManager, widgetId: Int, providerClass: Class<*>, count: Int,
        snap: Progress.Snapshot = Progress.snapshot(context),
    ) {
        val options = manager.getAppWidgetOptions(widgetId)
        val views = WidgetRenderer.build(
            context = context,
            widgetId = widgetId,
            providerClass = providerClass,
            count = count,
            editing = Progress.isEditing(context, widgetId),
            snap = snap,
            heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0),
        )
        manager.updateAppWidget(widgetId, views)
    }

    private fun midnightIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context, 1,
            Intent(context, WordWidget::class.java).setAction(ACTION_MIDNIGHT),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    /**
     * Gece yarısından hemen sonra yenileme. Esnek (inexact) alarm: özel izin gerekmez, pil dostu.
     * Gecikirse sorun olmaz: her çizimde tarih kontrol edilir ve gün değişimi yalnız bir kez yapılır.
     * Telefon yeniden başlayınca sistem widget'ları günceller (onUpdate) ve alarm yeniden kurulur.
     */
    fun scheduleMidnight(context: Context) {
        val next = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 60_000L
        context.getSystemService(AlarmManager::class.java).set(AlarmManager.RTC, next, midnightIntent(context))
    }

    fun cancelMidnight(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(midnightIntent(context))
    }
}
