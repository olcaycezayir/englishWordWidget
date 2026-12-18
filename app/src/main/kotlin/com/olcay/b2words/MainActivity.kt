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
        val snap = Progress.snapshot(this)
        val current = snap.current
        val known = Progress.known(this)
        val learned = Progress.learned(this)
        val review = snap.exhausted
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
        column.addView(ui.text(
            if (review) "Tüm ${words.size} kelime bitti 🎉 Molly şimdi Öğrendiklerini tekrar ettiriyor."
            else "Öğrendiklerim: ${snap.counts.learned}  ·  Kalan: ${snap.counts.remaining}\nZaten bildiklerim: ${known.size}",
            15f, ui.ink, top = 20
        ))

        // Şu anki kelimeler
        column.addView(ui.text(if (review) "Tekrar kelimeleri" else "Bugünün kelimeleri", 18f, ui.ink, Typeface.BOLD, top = 24))
        val shown = Progress.shownCount(this).coerceAtLeast(3)
        current.take(shown).forEachIndexed { slot, index ->
            val w = words.getOrNull(index) ?: return@forEachIndexed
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
                        Progress.replace(this@MainActivity, slot, index)
                        Widgets.refreshAll(this@MainActivity)
                        render()
                    })
                })
                addView(ui.text("${w.type} · ${w.level}", 13f, ui.muted))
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
                        Widgets.refreshAll(this@MainActivity)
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
                "3. \"Today's words · 3+1\" ya da \"· 5+1\"i ana ekrana sürükle\n\n" +
                "• Sağ üstteki kaleme dokun → kelimelerin solunda kırmızı eksi çıkar.\n" +
                "• Eksi = \"bunu zaten biliyorum\": kelime silinir, aynı satıra yenisi gelir.\n" +
                "• Bitince onay (✓) ikonuna dokun.\n" +
                "• Silmediğin kelimeler gün bitince Öğrendiklerim'e geçer.\n" +
                "• En alttaki REVIEW, öğrendiklerinden her gün bir kelimeyi tekrar ettirir.\n" +
                "• ${words.size} kelimenin hepsi bitince Molly sadece Öğrendiklerim'i tekrar ettirir.",
            15f, ui.muted, top = 8
        ))

        setContentView(ScrollView(this).apply {
            setBackgroundColor(ui.bg)
            addView(column, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        })
    }
}
