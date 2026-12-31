// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.feature.library

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.PopupMenu
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.siyang.qingzhou.core.common.model.LibraryItem
import com.siyang.qingzhou.core.design.GlassIconButton

/** RecyclerView adapter for the library screen (bookmarks, history, downloads, reading list). */
internal class LibraryAdapter(
    private val context: Context,
    private val itemLayoutRes: Int,
    private val listener: Listener
) : RecyclerView.Adapter<LibraryAdapter.Holder>() {

    interface Listener {
        fun onOpen(item: LibraryItem, newTab: Boolean)
        fun onDelete(item: LibraryItem)
        fun onEdit(item: LibraryItem)
        fun onRemoveDownloadRecord(item: LibraryItem)
        fun onCopyLink(item: LibraryItem)
        fun onRedownload(item: LibraryItem)
    }

    private val items = mutableListOf<LibraryItem>()

    fun setItems(newItems: List<LibraryItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val view = LayoutInflater.from(parent.context).inflate(itemLayoutRes, parent, false)
        return Holder(view)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        holder.icon.setImageResource(iconFor(item.type))
        holder.title.text = item.title
        holder.subtitle.text = item.subtitle
        holder.itemView.setOnClickListener { listener.onOpen(item, false) }
        holder.itemView.setOnLongClickListener { showMenu(holder.more, item); true }
        holder.more.setOnClickListener { showMenu(holder.more, item) }
    }

    override fun getItemCount(): Int = items.size

    private fun showMenu(anchor: View, item: LibraryItem) {
        val popup = PopupMenu(context, anchor)
        popup.menu.add(0, 1, 0, R.string.action_open)
        if (item.type != LibraryItem.TYPE_DOWNLOAD) {
            popup.menu.add(0, 2, 1, R.string.action_open_new_tab)
            if (item.type == LibraryItem.TYPE_BOOKMARK) popup.menu.add(0, 5, 2, R.string.action_edit)
            popup.menu.add(0, 3, 3, R.string.action_delete)
        } else {
            popup.menu.add(0, 4, 1, R.string.action_remove_record)
            if (item.url.isNotEmpty()) {
                popup.menu.add(0, 6, 2, R.string.action_copy_link)
                popup.menu.add(0, 7, 3, R.string.action_redownload)
            }
        }
        popup.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                1 -> listener.onOpen(item, false)
                2 -> listener.onOpen(item, true)
                3 -> listener.onDelete(item)
                4 -> listener.onRemoveDownloadRecord(item)
                5 -> listener.onEdit(item)
                6 -> listener.onCopyLink(item)
                7 -> listener.onRedownload(item)
            }
            true
        }
        popup.show()
    }

    private fun iconFor(type: Int): Int = when (type) {
        LibraryItem.TYPE_HISTORY -> R.drawable.ic_history
        LibraryItem.TYPE_DOWNLOAD -> R.drawable.ic_download
        LibraryItem.TYPE_READ_LATER -> R.drawable.ic_reader
        else -> R.drawable.ic_bookmark
    }

    internal class Holder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val icon: ImageView = itemView.findViewById(R.id.item_icon)
        val title: TextView = itemView.findViewById(R.id.item_title)
        val subtitle: TextView = itemView.findViewById(R.id.item_subtitle)
        val more: GlassIconButton = itemView.findViewById(R.id.item_more)
    }
}
