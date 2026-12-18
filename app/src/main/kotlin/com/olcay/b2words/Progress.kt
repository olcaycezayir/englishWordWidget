package com.olcay.b2words

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import com.olcay.b2words.core.Counts
import com.olcay.b2words.core.ProgressEngine
import com.olcay.b2words.core.ProgressState
import java.time.LocalDate
import kotlin.random.Random

/**
 * Android tarafı: durumu SharedPreferences'ta saklar, mantığı [ProgressEngine]'e bırakır.
 * Anahtarlar v1 ile aynıdır (current, known, learned, again, pos, reviewPos, lastDay, count_*),
 * böylece güncellemede kullanıcı ilerlemesi kaybolmaz; v2 yalnızca yeni anahtarlar ekler.
 */
object Progress {
    const val SMALL_COUNT = 3
    const val LARGE_COUNT = 5
    val ALLOWED_COUNTS = listOf(SMALL_COUNT, LARGE_COUNT)

    private const val PREFS = "molly_v2"
    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun ints(s: String?): MutableList<Int> =
        s?.split(",")?.mapNotNull { it.trim().toIntOrNull() }?.toMutableList() ?: mutableListOf()

    private fun str(list: List<Int>) = list.joinToString(",")

    // ---------- Widget ayarları ----------
    /** Small widget'ta kullanıcı (v1'den kalan) 5 seçmiş olabilir; Large her zaman 5. */
    fun smallCount(c: Context, widgetId: Int) = prefs(c).getInt("count_$widgetId", SMALL_COUNT)
    fun setSmallCount(c: Context, widgetId: Int, n: Int) = prefs(c).edit().putInt("count_$widgetId", n).apply()

    fun isEditing(c: Context, widgetId: Int) = prefs(c).getBoolean("edit_$widgetId", false)
    fun setEditing(c: Context, widgetId: Int, on: Boolean) = prefs(c).edit().putBoolean("edit_$widgetId", on).apply()

    fun removeWidget(c: Context, widgetId: Int) =
        prefs(c).edit().remove("count_$widgetId").remove("edit_$widgetId").apply()

    fun smallIds(c: Context): IntArray =
        AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c, WordWidget::class.java))

    fun largeIds(c: Context): IntArray =
        AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c, WordWidgetLarge::class.java))

    /**
     * Gün sonunda kaç kelimenin öğrenilmiş sayılacağı: yalnız Small → 3, Large varsa → 5.
     * İkisi birlikte → ilk 3 ortak olduğu için yine 5 (aynı kelime iki kez sayılmaz).
     */
    fun shownCount(c: Context): Int {
        val counts = smallIds(c).map { smallCount(c, it) } + largeIds(c).map { LARGE_COUNT }
        return counts.maxOrNull() ?: SMALL_COUNT
    }

    // ---------- Durum ----------
    private fun load(c: Context): ProgressState {
        val p = prefs(c)
        return ProgressState(
            current = ints(p.getString("current", null)),
            known = ints(p.getString("known", null)),
            learned = ints(p.getString("learned", null)),
            again = ints(p.getString("again", null)),
            pos = p.getInt("pos", 0),
            reviewPos = p.getInt("reviewPos", 0),
            lastDay = if (p.contains("lastDay")) p.getLong("lastDay", 0L).takeIf { it != Long.MIN_VALUE } else null,
            reviewId = if (p.contains("reviewId")) p.getInt("reviewId", -1).takeIf { it >= 0 } else null,
            prevReviewId = if (p.contains("prevReviewId")) p.getInt("prevReviewId", -1).takeIf { it >= 0 } else null,
        )
    }

    private fun save(c: Context, s: ProgressState) {
        val ed = prefs(c).edit()
            .putString("current", str(s.current))
            .putString("known", str(s.known))
            .putString("learned", str(s.learned))
            .putString("again", str(s.again))
            .putInt("pos", s.pos)
            .putInt("reviewPos", s.reviewPos)
            .putInt("reviewId", s.reviewId ?: -1)
            .putInt("prevReviewId", s.prevReviewId ?: -1)
        s.lastDay?.let { ed.putLong("lastDay", it) }
        ed.commit() // senkron yazım: art arda dokunuşlarda her işlem bir öncekinin sonucunu görür
    }

    private fun engine(c: Context, today: Long) =
        ProgressEngine(Words.total(c), Random(today * 31 + 7))

    private fun today() = LocalDate.now().toEpochDay()

    /** Tüm okuma/yazma bu kilit altında: widget dokunuşları ve gece yenilemesi çakışmaz. */
    private inline fun <T> withState(c: Context, block: (ProgressEngine, ProgressState) -> T): T =
        synchronized(this) {
            val t = today()
            val s = load(c)
            val e = engine(c, t)
            if (e.ensureDay(s, t, shownCount(c))) {
                // Yeni gün: tüm widget'lar normal moda döner.
                val ed = prefs(c).edit()
                (smallIds(c) + largeIds(c)).forEach { ed.putBoolean("edit_$it", false) }
                ed.apply()
            }
            val r = block(e, s)
            save(c, s)
            r
        }

    data class Snapshot(val current: List<Int>, val reviewId: Int?, val counts: Counts, val exhausted: Boolean)

    fun snapshot(c: Context): Snapshot = withState(c) { e, s ->
        Snapshot(s.current.toList(), s.reviewId, e.counts(s), e.poolExhausted(s))
    }

    /** Widget eksi ikonu: yalnız satırda hâlâ aynı kelime varsa uygulanır. */
    fun replace(c: Context, slot: Int, wordId: Int): Boolean = withState(c) { e, s -> e.replace(s, slot, wordId) }

    fun markKnown(c: Context, wordId: Int) = withState(c) { e, s -> e.markKnown(s, wordId) }
    fun undoKnown(c: Context, wordId: Int) = withState(c) { e, s -> e.undoKnown(s, wordId) }

    fun known(c: Context): List<Int> = withState(c) { _, s -> s.known.toList() }
    fun learned(c: Context): List<Int> = withState(c) { _, s -> s.learned.toList() }
}
