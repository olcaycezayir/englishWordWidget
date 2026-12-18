package com.olcay.b2words

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.ListView

/** Öğrendiklerim: gün bitince Biliyorum denmemiş kelimeler. En yenisi en üstte. "✓ Biliyorum" listeden siler. */
class LearnedActivity : Activity() {

    private lateinit var ui: Ui
    private var items: List<Int> = emptyList()
    private lateinit var adapter: BaseAdapter
    private lateinit var title: android.widget.TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ui = Ui(this)
        ui.applyWindow()
        val words = Words.all(this)

        adapter = object : BaseAdapter() {
            override fun getCount() = items.size
            override fun getItem(position: Int) = items[position]
            override fun getItemId(position: Int) = items[position].toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val index = items[position]
                val w = Words.byId(this@LearnedActivity, index) ?: words[0]
                return LinearLayout(this@LearnedActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(ui.dp(20), ui.dp(12), ui.dp(20), ui.dp(12))
                    addView(LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        addView(ui.text(w.word, 18f, ui.accent, Typeface.BOLD),
                            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                        addView(ui.pill("✓ Biliyorum", ui.knowText, ui.knowBg) {
                            Progress.markKnown(this@LearnedActivity, index)
                            Widgets.refreshAll(this@LearnedActivity)
                            reload()
                        })
                    })
                    addView(ui.text("${w.type} · ${w.level}", 12f, ui.muted))
                    addView(ui.text(w.definition, 15f, ui.ink, top = 2))
                    addView(ui.text("“${w.example}”", 14f, ui.muted, Typeface.ITALIC, top = 2))
                }
            }
        }

        title = ui.text("", 24f, ui.ink, Typeface.BOLD).apply {
            setPadding(ui.dp(20), ui.dp(40), ui.dp(20), ui.dp(8))
        }
        val list = ListView(this).apply {
            this.adapter = this@LearnedActivity.adapter
            divider = null
            setBackgroundColor(ui.bg)
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(ui.bg)
            addView(title)
            addView(list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        })
        reload()
    }

    private fun reload() {
        items = Progress.learned(this).reversed()
        title.text = if (items.isEmpty()) "Henüz öğrenilen kelime yok" else "Öğrendiklerim (${items.size})"
        adapter.notifyDataSetChanged()
    }
}
