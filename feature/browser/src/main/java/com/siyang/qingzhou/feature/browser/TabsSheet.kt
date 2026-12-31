// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.feature.browser

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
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
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.color.MaterialColors
import com.siyang.qingzhou.core.common.UrlUtils
import com.siyang.qingzhou.core.design.GlassButton
import com.siyang.qingzhou.core.design.GlassCard
import com.siyang.qingzhou.core.design.GlassIconButton
import com.siyang.qingzhou.core.design.GlassTokens
import com.siyang.qingzhou.core.design.MotionUtils
import com.siyang.qingzhou.core.design.UiUtils
import java.util.Locale

/** 1.3.0: bottom tab sheet with live search and staggered entrance animation. */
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
        fun onDismiss()
    }

    private val context: Context = activity
    private val dialog = BottomSheetDialog(activity)
    private val sheetTitle: TextView
    private val adapter = Adapter()
    private var allTabs: List<BrowserTab> = tabs
    private var current: BrowserTab? = current
    private var query = ""

    init {
        @SuppressLint("InflateParams")
        val root = LayoutInflater.from(activity).inflate(R.layout.dialog_tabs, null)
        dialog.setContentView(root)
        dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            ?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        BottomSheetBehavior.from(
            dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
                ?: root
        ).state = BottomSheetBehavior.STATE_EXPANDED
        sheetTitle = root.findViewById(R.id.tabs_sheet_title)
        val search = root.findViewById<EditText>(R.id.tabs_search)
        val recycler = root.findViewById<RecyclerView>(R.id.tabs_recycler)
        val widthDp = activity.resources.configuration.screenWidthDp
        recycler.layoutManager = GridLayoutManager(activity, if (widthDp >= 600) 2 else 1)
        recycler.adapter = adapter

        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: android.text.Editable?) {
                query = s?.toString()?.trim()?.lowercase(Locale.ROOT).orEmpty()
                adapter.notifyDataSetChanged()
            }
        })

        root.findViewById<GlassButton>(R.id.btn_new_tab).setOnClickListener { callbacks.onNewTab() }
        root.findViewById<GlassButton>(R.id.btn_close_all_tabs_sheet)?.setOnClickListener { callbacks.onCloseAll() }
        root.findViewById<GlassButton>(R.id.btn_tabs_done)?.setOnClickListener { dismiss() }
        dialog.setOnDismissListener { callbacks.onDismiss() }
        update(tabs, current)
    }

    fun update(tabs: List<BrowserTab>, current: BrowserTab?) {
        allTabs = tabs.toList()
        this.current = current
        adapter.notifyDataSetChanged()
        sheetTitle.text = context.getString(R.string.tabs_title, allTabs.size)
    }

    fun show() {
        dialog.show()
        @Suppress("UNCHECKED_CAST")
        val behavior = dialog.behavior as BottomSheetBehavior<android.widget.FrameLayout>
        behavior.skipCollapsed = true
        behavior.state = BottomSheetBehavior.STATE_EXPANDED
        val recycler = dialog.findViewById<RecyclerView>(R.id.tabs_recycler)
        MotionUtils.animateList(recycler)
    }

    fun dismiss() {
        if (dialog.isShowing) dialog.dismiss()
    }

    fun isShowing(): Boolean = dialog.isShowing

    private fun visibleTabs(): List<BrowserTab> {
        if (query.isEmpty()) return allTabs
        return allTabs.filter {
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
            val tabs = visibleTabs()
            val tab = tabs[position]
            val selected = tab === current
            holder.title.text = tab.displayTitle()
            holder.url.text = if (tab.home) "轻舟浏览器 · 本地主页" else UrlUtils.prettyUrl(tab.url)

            val icon: Bitmap? = tab.favicon
            if (icon != null) {
                holder.favicon.setImageBitmap(icon)
                ImageViewCompat.setImageTintList(holder.favicon, null)
            } else {
                holder.favicon.setImageResource(R.drawable.ic_globe)
                ImageViewCompat.setImageTintList(
                    holder.favicon,
                    ColorStateList.valueOf(MaterialColors.getColor(
                        holder.favicon, com.google.android.material.R.attr.colorOnSurfaceVariant
                    ))
                )
            }

            holder.card.setTone(
                if (selected) GlassTokens.TONE_TINTED else GlassTokens.TONE_NORMAL
            )

            holder.itemView.setOnClickListener {
                MotionUtils.pulse(holder.card, 0.96f)
                callbacks.onSelectTab(tab)
            }
            holder.close.contentDescription = context.getString(R.string.tabs_close_description, tab.displayTitle())
            holder.close.setOnClickListener { callbacks.onCloseTab(tab) }
            holder.itemView.setOnLongClickListener { view ->
                val menu = PopupMenu(context, view)
                menu.menu.add(0, 1, 0, R.string.tabs_close_others)
                menu.menu.add(0, 2, 1, R.string.action_close_all)
                menu.setOnMenuItemClickListener { item ->
                    if (item.itemId == 1) callbacks.onCloseOthers() else callbacks.onCloseAll()
                    true
                }
                menu.show()
                true
            }
        }

        override fun getItemCount(): Int = visibleTabs().size

        inner class Holder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val card: GlassCard = itemView.findViewById(R.id.tab_card)
            val favicon: ImageView = itemView.findViewById(R.id.tab_favicon)
            val title: TextView = itemView.findViewById(R.id.tab_title)
            val url: TextView = itemView.findViewById(R.id.tab_url)
            val close: GlassIconButton = itemView.findViewById(R.id.tab_close)
        }
    }
}
