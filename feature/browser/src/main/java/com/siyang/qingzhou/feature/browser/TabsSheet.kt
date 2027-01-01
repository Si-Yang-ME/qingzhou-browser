// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.feature.browser

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.PopupMenu
import android.widget.TextView
import androidx.core.widget.ImageViewCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.color.MaterialColors
import com.siyang.qingzhou.core.common.UrlUtils
import com.siyang.qingzhou.core.design.AdaptiveWindow
import com.siyang.qingzhou.core.design.GlassCard
import com.siyang.qingzhou.core.design.GlassIconButton
import com.siyang.qingzhou.core.design.GlassTokens
import com.siyang.qingzhou.core.design.MotionUtils
import com.siyang.qingzhou.core.design.UiUtils
import java.util.Locale

/**
 * Self-drawn iOS-style tab manager. Replaces the old BottomSheetDialog wrapper that
 * collided with the glass card and hid the toolbar, search field and batch actions.
 */
internal class TabsSheet(
    activity: Activity,
    tabs: List<BrowserTab>,
    current: BrowserTab?,
    private val callbacks: Callbacks
) {

    interface Callbacks {
        fun onSelectTab(tab: BrowserTab)
        fun onCloseTab(tab: BrowserTab)
        fun onCloseOthers()
        fun onCloseAll()
        fun onNewTab()
        fun onNewIncognitoTab()
        fun onDismiss()
    }

    private val context: Context = activity
    private val dialog: Dialog
    private val sheetTitle: TextView
    private val adapter = Adapter()
    private var allTabs: List<BrowserTab> = tabs
    private var current: BrowserTab? = current
    private var query = ""
    private var filtered: List<BrowserTab> = tabs.toList()

    init {
        @SuppressLint("InflateParams")
        val root = LayoutInflater.from(activity).inflate(R.layout.dialog_tabs, null)
        dialog = Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar).apply {
            setContentView(root)
            setCancelable(true)
            setOnDismissListener { callbacks.onDismiss() }
            window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                setDimAmount(0.42f)
                val metrics = AdaptiveWindow.metricsOf(activity)
                val width = UiUtils.dp(activity, minOf(metrics.widthDp - 20f, 560f).coerceAtLeast(240f))
                setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
                attributes = attributes.apply {
                    gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                    y = UiUtils.dp(activity, 10f)
                }
            }
        }
        sheetTitle = root.findViewById(R.id.tabs_sheet_title)
        val search = root.findViewById<EditText>(R.id.tabs_search)
        val recycler = root.findViewById<RecyclerView>(R.id.tabs_recycler)
        val widthDp = AdaptiveWindow.metricsOf(activity).widthDp
        recycler.layoutManager = GridLayoutManager(activity, if (widthDp >= 600f) 2 else 1)
        recycler.adapter = adapter
        recycler.setHasFixedSize(false)

        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: android.text.Editable?) {
                query = s?.toString()?.trim()?.lowercase(Locale.ROOT).orEmpty()
                refreshVisibleTabs()
                adapter.notifyDataSetChanged()
            }
        })

        root.findViewById<View>(R.id.btn_new_tab).setOnClickListener { callbacks.onNewTab() }
        root.findViewById<View>(R.id.btn_new_incognito_tab).setOnClickListener { callbacks.onNewIncognitoTab() }
        root.findViewById<View>(R.id.btn_close_all_tabs_sheet).setOnClickListener { callbacks.onCloseAll() }
        root.findViewById<View>(R.id.btn_close_others_tabs_sheet).setOnClickListener { callbacks.onCloseOthers() }
        root.findViewById<View>(R.id.btn_tabs_done).setOnClickListener { dismiss() }
        update(tabs, current)
    }

    fun update(tabs: List<BrowserTab>, current: BrowserTab?) {
        allTabs = tabs.toList()
        this.current = current
        refreshVisibleTabs()
        adapter.notifyDataSetChanged()
        sheetTitle.text = context.getString(R.string.tabs_title, allTabs.size)
    }

    fun show() {
        if (!dialog.isShowing) {
            dialog.show()
            dialog.window?.decorView?.let { MotionUtils.fadeIn(it) }
        }
        dialog.findViewById<RecyclerView>(R.id.tabs_recycler)?.let { MotionUtils.animateList(it) }
    }

    fun dismiss() {
        try {
            if (dialog.isShowing) dialog.dismiss()
        } catch (_: Exception) {
            // Activity may already be finishing.
        }
    }

    fun isShowing(): Boolean = dialog.isShowing

    private fun refreshVisibleTabs() {
        filtered = if (query.isEmpty()) allTabs else allTabs.filter {
            it.displayTitle().lowercase(Locale.ROOT).contains(query) ||
                it.url.lowercase(Locale.ROOT).contains(query)
        }
    }

    private inner class Adapter : RecyclerView.Adapter<Adapter.Holder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_tab, parent, false)
            return Holder(view)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val tab = filtered[position]
            val selected = tab === current
            holder.title.text = tab.displayTitle()
            holder.url.text = if (tab.home) "轻舟浏览器 · 本地主页" else UrlUtils.prettyUrl(tab.url)
            holder.title.setTextColor(GlassTokens.resolveOnSurface(context))
            holder.title.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)

            val icon: android.graphics.Bitmap? = tab.favicon
            if (icon != null) {
                holder.favicon.setImageBitmap(icon)
                ImageViewCompat.setImageTintList(holder.favicon, null)
            } else {
                holder.favicon.setImageResource(R.drawable.ic_globe)
                ImageViewCompat.setImageTintList(
                    holder.favicon,
                    android.content.res.ColorStateList.valueOf(
                        MaterialColors.getColor(
                            holder.favicon, com.google.android.material.R.attr.colorOnSurfaceVariant
                        )
                    )
                )
            }

            holder.card.setTone(if (selected) GlassTokens.TONE_TINTED else GlassTokens.TONE_NORMAL)
            holder.itemView.setOnClickListener {
                MotionUtils.pulse(holder.card, 0.985f)
                callbacks.onSelectTab(tab)
            }
            holder.close.contentDescription = context.getString(R.string.tabs_close_description, tab.displayTitle())
            holder.close.setOnClickListener { callbacks.onCloseTab(tab) }
            holder.itemView.setOnLongClickListener { view ->
                val menu = PopupMenu(context, view)
                menu.menu.add(0, 1, 0, R.string.tabs_close_others)
                menu.menu.add(0, 2, 1, R.string.tabs_close_all)
                menu.setOnMenuItemClickListener { item ->
                    if (item.itemId == 1) callbacks.onCloseOthers() else callbacks.onCloseAll()
                    true
                }
                menu.show()
                true
            }
        }

        override fun getItemCount(): Int = filtered.size

        inner class Holder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val card: GlassCard = itemView.findViewById(R.id.tab_card)
            val favicon: ImageView = itemView.findViewById(R.id.tab_favicon)
            val title: TextView = itemView.findViewById(R.id.tab_title)
            val url: TextView = itemView.findViewById(R.id.tab_url)
            val close: GlassIconButton = itemView.findViewById(R.id.tab_close)
        }
    }
}
