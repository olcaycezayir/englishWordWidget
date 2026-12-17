package com.olcay.b2words

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView

/** Uygulama açılınca: Molly, ilerleme, şu anki kelimeler (Biliyorum tuşuyla), Öğrendiklerim ve widget tarifi. */
class MainActivity : Activity() {

    private lateinit var ui: Ui

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ui = Ui(this)
        ui.applyWindow()
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        val words = Words.all(this)
        val current = Progress.current(this)
        val known = Progress.known(this)
        val learned = Progress.learned(this)
        val review = Progress.inReview(this)
        val pad = ui.dp(24)

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, ui.dp(40), pad, pad)
        }

        // Başlık: Molly
        column.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(ImageView(context).apply { setImageResource(R.drawable.molly) },
                LinearLayout.LayoutParams(ui.dp(64), ui.dp(64)))
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(ui.dp(12), 0, 0, 0)
                addView(ui.text("Molly", 28f, ui.ink, Typeface.BOLD))
                addView(ui.text("B2–C2 English Words", 14f, ui.muted))
            })
        })

        // İlerleme
        val seen = Progress.seenCount(this)
        column.addView(ui.text(
            if (review) "Tüm ${words.size} kelime bitti 🎉 Molly şimdi Öğrendiklerini tekrar ettiriyor."
            else "Görülen: $seen / ${words.size}\nÖğrendiklerim: ${learned.size}  ·  Bildiklerim (silindi): ${known.size}",
            15f, ui.ink, top = 20
        ))

        // Şu anki kelimeler
        column.addView(ui.text(if (review) "Tekrar kelimeleri" else "Şu anki kelimeler", 18f, ui.ink, Typeface.BOLD, top = 24))
        val shown = Progress.shownCount(this).coerceAtLeast(3)
        current.take(shown).forEach { index ->
            val w = words.getOrNull(index) ?: return@forEach
            column.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = ui.rounded(ui.card)
                setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12))
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    addView(ui.text(w.word, 20f, ui.accent, Typeface.BOLD),
                        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    addView(ui.pill("✓ Biliyorum", ui.knowText, ui.knowBg) {
                        Progress.markKnown(this@MainActivity, index)
                        WordWidget.refreshAll(this@MainActivity)
                        render()
                    })
                })
                addView(ui.text(if (w.level == "C2") "${w.pos} · C2" else w.pos, 13f, ui.muted))
                addView(ui.text(w.definition, 16f, ui.ink, top = 4))
                addView(ui.text("“${w.example}”", 15f, ui.muted, Typeface.ITALIC, top = 4))
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = ui.dp(10) })
        }

        // Öğrendiklerim
        column.addView(ui.pill("📚 Öğrendiklerim (${learned.size})  →", ui.bg, ui.accent) {
            startActivity(Intent(this, LearnedActivity::class.java))
        }.apply { gravity = Gravity.CENTER; textSize = 16f },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = ui.dp(24) })

        // Yanlışlıkla silinenleri geri almak için: son silinenler
        if (known.isNotEmpty()) {
            column.addView(ui.text("Son sildiklerin (Biliyorum)", 16f, ui.ink, Typeface.BOLD, top = 28))
            column.addView(ui.text("Yanlışlıkla bastıysan ↺ ile geri al.", 13f, ui.muted, top = 2))
            known.takeLast(10).reversed().forEach { index ->
                val w = words.getOrNull(index) ?: return@forEach
                column.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, ui.dp(8), 0, 0)
                    addView(ui.text(w.word, 16f, ui.ink),
                        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    addView(ui.pill("↺ Geri al", ui.muted, ui.card) {
                        Progress.undoKnown(this@MainActivity, index)
                        WordWidget.refreshAll(this@MainActivity)
                        render()
                    })
                })
            }
        }

        // Widget tarifi
        column.addView(ui.text("Widget'ı ekle", 18f, ui.ink, Typeface.BOLD, top = 32))
        column.addView(ui.text(
            "1. Ana ekranda boş bir yere basılı tut\n" +
                "2. \"Widget'lar\"a dokun, \"B2 Words\"ü bul\n" +
                "3. Basılı tutup ana ekrana sürükle\n" +
                "4. 3 ya da 5 kelimeyi seç\n\n" +
                "• Bildiğin kelimede \"✓ Biliyorum\"a bas: kelime silinir, yerine yenisi gelir.\n" +
                "• Bilmediğin kelimeler gün bitince Öğrendiklerim'e geçer, yeni kelimeler gelir.\n" +
                "• ${words.size} kelimenin hepsi bitince Molly sadece Öğrendiklerim'i tekrar ettirir.\n" +
                "• Sonradan 3/5 ayarı için widget'a basılı tut → ayarla (kalem).",
            15f, ui.muted, top = 8
        ))

        setContentView(ScrollView(this).apply {
            setBackgroundColor(ui.bg)
            addView(column, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        })
    }
}
