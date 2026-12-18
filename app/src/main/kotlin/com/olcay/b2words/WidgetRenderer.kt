package com.olcay.b2words

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.olcay.b2words.core.Highlight
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** RemoteViews üretimi: içerik, düzenleme modu ve yüksekliğe göre yoğunluk. */
object WidgetRenderer {

    private val slotIds = intArrayOf(R.id.slot1, R.id.slot2, R.id.slot3, R.id.slot4, R.id.slot5)
    private val rowIds = intArrayOf(R.id.row1, R.id.row2, R.id.row3, R.id.row4, R.id.row5)
    private val wordIds = intArrayOf(R.id.word1, R.id.word2, R.id.word3, R.id.word4, R.id.word5)
    private val metaIds = intArrayOf(R.id.meta1, R.id.meta2, R.id.meta3, R.id.meta4, R.id.meta5)
    private val defIds = intArrayOf(R.id.def1, R.id.def2, R.id.def3, R.id.def4, R.id.def5)
    private val exIds = intArrayOf(R.id.ex1, R.id.ex2, R.id.ex3, R.id.ex4, R.id.ex5)
    private val removeIds = intArrayOf(R.id.remove1, R.id.remove2, R.id.remove3, R.id.remove4, R.id.remove5)

    /**
     * Yoğunluk seviyeleri. Yazı boyutları küçültülmez; önce boşluklar, sonra satır sayısı azaltılır.
     *  0: tanım ve örnek 2'şer satır · 1: 1'er satır · 2: örnek gizli · 3: yalnız kelime satırı
     */
    private data class Density(val defLines: Int, val exLines: Int, val rowPadDp: Int, val reviewExample: Boolean)

    private val levels = listOf(
        Density(2, 2, 8, true),
        Density(1, 1, 7, true),
        Density(1, 0, 5, false),
        Density(0, 0, 4, false),
    )

    /** Ölçülerin dp karşılığı (yazı satırları sistem yazı boyutu ölçeğiyle çarpılır). */
    private fun estimate(level: Int, count: Int, review: Boolean, f: Float): Float {
        val header = 84f + 17f * f
        val row = when (level) {
            0 -> 99f * f + 17f
            1 -> 61f * f + 15f
            2 -> 42f * f + 11f
            else -> 23f * f + 9f
        }
        val rev = if (!review) 0f else if (level <= 1) 61f * f + 25f else 42f * f + 25f
        return header + count * row + rev
    }

    private fun pickLevel(heightDp: Int, count: Int, review: Boolean, fontScale: Float): Int {
        if (heightDp <= 0) return 1
        return (0..3).firstOrNull { estimate(it, count, review, fontScale) <= heightDp } ?: 3
    }

    fun build(
        context: Context,
        widgetId: Int,
        providerClass: Class<*>,
        count: Int,
        editing: Boolean,
        snap: Progress.Snapshot,
        heightDp: Int,
    ): RemoteViews {
        val words = Words.all(context)
        val views = RemoteViews(context.packageName, R.layout.widget)
        val fontScale = context.resources.configuration.fontScale
        val reviewWord = snap.reviewId?.let { Words.byId(context, it) }
        val shown = snap.current.take(count).mapNotNull { id -> Words.byId(context, id) }
        val d = levels[pickLevel(heightDp, shown.size.coerceAtLeast(1), reviewWord != null, fontScale)]

        // Başlık
        views.setTextViewText(R.id.date, LocalDate.now().format(DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)))
        views.setImageViewResource(R.id.btn_edit, if (editing) R.drawable.ic_check else R.drawable.ic_edit)
        views.setContentDescription(R.id.btn_edit, context.getString(if (editing) R.string.cd_done else R.string.cd_edit))
        views.setOnClickPendingIntent(R.id.btn_edit, broadcast(context, providerClass, widgetId shl 4) {
            action = Widgets.ACTION_TOGGLE_EDIT
            putExtra(Widgets.EXTRA_WIDGET, widgetId)
        })

        // İlerleme: learned / (toplam − zaten bilinen); kalan = toplam − learned − bilinen
        val c = snap.counts
        val nf = NumberFormat.getIntegerInstance(Locale.ENGLISH)
        views.setProgressBar(R.id.progress, 1000, (c.progress * 1000).toInt().coerceIn(0, 1000), false)
        views.setTextViewText(R.id.learned_text, "${nf.format(c.learned)} learned")
        views.setTextViewText(R.id.left_text, "${nf.format(c.remaining)} left")

        // Yeni kelimeler
        val accent = context.getColor(R.color.w_accent)
        for (i in slotIds.indices) {
            val w = shown.getOrNull(i)
            if (i >= count || w == null) { views.setViewVisibility(slotIds[i], View.GONE); continue }
            views.setViewVisibility(slotIds[i], View.VISIBLE)
            val pad = dp(context, d.rowPadDp)
            views.setViewPadding(rowIds[i], 0, pad, 0, pad)
            views.setTextViewText(wordIds[i], w.word)
            views.setTextViewText(metaIds[i], "${w.type} · ${w.level}")
            setLines(views, defIds[i], w.definition, d.defLines)
            setLines(views, exIds[i], highlighted(w, accent), d.exLines)

            views.setViewVisibility(removeIds[i], if (editing) View.VISIBLE else View.GONE)
            if (editing) {
                views.setOnClickPendingIntent(removeIds[i], broadcast(context, providerClass, (widgetId shl 4) + i + 1) {
                    action = Widgets.ACTION_REMOVE
                    putExtra(Widgets.EXTRA_WIDGET, widgetId)
                    putExtra(Widgets.EXTRA_SLOT, i)
                    putExtra(Widgets.EXTRA_WORD, w.id)
                })
            }
        }

        // REVIEW (learned boşsa gizli)
        if (reviewWord == null) {
            views.setViewVisibility(R.id.review, View.GONE)
        } else {
            views.setViewVisibility(R.id.review, View.VISIBLE)
            views.setTextViewText(R.id.rword, reviewWord.word)
            views.setTextViewText(R.id.rmeta, "${reviewWord.type} · ${reviewWord.level}")
            setLines(views, R.id.rdef, reviewWord.definition, 1)
            setLines(views, R.id.rex, highlighted(reviewWord, context.getColor(R.color.w_review_accent)),
                if (d.reviewExample) 1 else 0)
        }

        // Normal modda widget'a dokununca uygulama açılır; düzenleme modunda yanlışlıkla açılmasın.
        if (!editing) {
            views.setOnClickPendingIntent(android.R.id.background, PendingIntent.getActivity(
                context, widgetId, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ))
        }
        return views
    }

    private fun setLines(views: RemoteViews, id: Int, text: CharSequence, lines: Int) {
        if (lines <= 0) { views.setViewVisibility(id, View.GONE); return }
        views.setViewVisibility(id, View.VISIBLE)
        views.setTextViewText(id, text)
        views.setInt(id, "setMaxLines", lines)
    }

    /** Örnek cümlede hedef kelime (çekimli hâli dahil) kalın ve renkli. */
    private fun highlighted(w: Word, color: Int): CharSequence {
        val s = SpannableString(w.example)
        Highlight.range(w.example, w.highlight, w.word)?.let { r ->
            s.setSpan(StyleSpan(Typeface.BOLD), r.first, r.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            s.setSpan(ForegroundColorSpan(color), r.first, r.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return s
    }

    private fun broadcast(context: Context, cls: Class<*>, requestCode: Int, fill: Intent.() -> Unit): PendingIntent =
        PendingIntent.getBroadcast(
            context, requestCode, Intent(context, cls).apply(fill),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun dp(context: Context, v: Int) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), context.resources.displayMetrics).toInt()
}
