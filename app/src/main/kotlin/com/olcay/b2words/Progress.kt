package com.olcay.b2words

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import java.time.LocalDate

/**
 * Öğrenme durumu (telefonda saklanır, internet gerekmez).
 *
 *  - current : şu an ekranda olan kelimeler (en fazla 5; 3'lük widget ilk 3'ünü gösterir)
 *  - pos     : listede sıradaki gösterilmemiş kelime
 *  - known   : "Biliyorum" denen kelimeler, öğrenilme sırasıyla
 *  - again   : öğrenilenlerden geri alınanlar; önce bunlar gösterilir
 *
 * Akış: her gece ekrandaki kelimeler (gösterilen sayı kadar) çıkar, sıradakiler gelir.
 * "Biliyorum" → kelime öğrenilenlere geçer, yerine hemen yenisi gelir.
 * 5000 kelime bitince (pos sona gelince) widget öğrenilen kelimeleri sırayla tekrar göstermeye başlar.
 */
object Progress {
    const val SLOTS = 5
    const val DEFAULT_COUNT = 3
    val ALLOWED_COUNTS = listOf(3, 5)

    private fun prefs(c: Context) = c.getSharedPreferences("b2words", Context.MODE_PRIVATE)

    private fun ints(s: String?): MutableList<Int> =
        s?.split(",")?.mapNotNull { it.toIntOrNull() }?.toMutableList() ?: mutableListOf()

    private fun str(list: List<Int>) = list.joinToString(",")

    // ---------- Widget başına 3/5 ayarı ----------
    fun countFor(c: Context, widgetId: Int) = prefs(c).getInt("count_$widgetId", DEFAULT_COUNT)
    fun setCountFor(c: Context, widgetId: Int, n: Int) = prefs(c).edit().putInt("count_$widgetId", n).apply()
    fun removeWidget(c: Context, widgetId: Int) = prefs(c).edit().remove("count_$widgetId").apply()

    /** Ekrandaki widget'ların en büyük kelime sayısı (gece kaç kelimenin "görüldü" sayılacağı). */
    fun shownCount(c: Context): Int {
        val ids = AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c, WordWidget::class.java))
        return ids.maxOfOrNull { countFor(c, it) } ?: DEFAULT_COUNT
    }

    // ---------- Durum ----------
    @Synchronized
    fun current(c: Context): List<Int> {
        ensureToday(c)
        return ints(prefs(c).getString("current", null))
    }

    @Synchronized
    fun known(c: Context): List<Int> = ints(prefs(c).getString("known", null))

    fun seenCount(c: Context): Int = minOf(prefs(c).getInt("pos", 0), Words.all(c).size)

    fun inReview(c: Context): Boolean = prefs(c).getInt("pos", 0) >= Words.all(c).size

    /** Gün değiştiyse dünkü kelimeleri çıkarır ve boşlukları doldurur. */
    @Synchronized
    fun ensureToday(c: Context) {
        val p = prefs(c)
        val today = LocalDate.now().toEpochDay()
        val last = p.getLong("lastDay", Long.MIN_VALUE)
        val current = ints(p.getString("current", null))
        if (last != today) {
            if (last != Long.MIN_VALUE) {
                repeat(minOf(shownCount(c), current.size)) { current.removeAt(0) }
            }
            p.edit().putLong("lastDay", today).apply()
        }
        fill(c, current)
    }

    /** "Biliyorum": kelimeyi öğrenilenlere ekler, ekrandan çıkarır, yerine yenisini koyar. */
    @Synchronized
    fun markKnown(c: Context, index: Int) {
        val p = prefs(c)
        val known = ints(p.getString("known", null))
        if (index !in known) known.add(index)
        p.edit().putString("known", str(known)).apply()
        val current = ints(p.getString("current", null))
        current.remove(index)
        fill(c, current)
    }

    /** Öğrenilenlerden geri al: kelime tekrar öğrenilecekler arasına, en öne girer. */
    @Synchronized
    fun unmarkKnown(c: Context, index: Int) {
        val p = prefs(c)
        val known = ints(p.getString("known", null)).apply { remove(index) }
        val again = ints(p.getString("again", null)).apply { if (index !in this) add(0, index) }
        p.edit().putString("known", str(known)).putString("again", str(again)).apply()
    }

    private fun fill(c: Context, current: MutableList<Int>) {
        val p = prefs(c)
        val size = Words.all(c).size
        val known = ints(p.getString("known", null))
        val again = ints(p.getString("again", null))
        var pos = p.getInt("pos", 0)
        var reviewPos = p.getInt("reviewPos", 0)

        // Öğrenme modunda öğrenilmiş kelime ekranda kalmasın (geri alma/işaretleme sonrası).
        if (pos < size) current.removeAll { it in known }

        fun next(): Int? {
            while (again.isNotEmpty()) {
                val i = again.removeAt(0)
                if (i !in current && i !in known) return i
            }
            while (pos < size) {
                val i = pos++
                if (i !in known && i !in current) return i
            }
            // Liste bitti → öğrenilen kelimeleri sırayla döndür.
            if (known.isEmpty()) return null
            repeat(known.size) {
                val i = known[reviewPos % known.size]
                reviewPos = (reviewPos + 1) % known.size
                if (i !in current) return i
            }
            return null
        }

        while (current.size < SLOTS) current.add(next() ?: break)
        p.edit()
            .putString("current", str(current))
            .putString("again", str(again))
            .putInt("pos", pos)
            .putInt("reviewPos", reviewPos)
            .apply()
    }
}
