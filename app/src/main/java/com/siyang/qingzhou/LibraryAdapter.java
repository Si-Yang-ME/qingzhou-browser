package com.siyang.qingzhou;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

/** RecyclerView adapter for the library screen (bookmarks, history, downloads). */
final class LibraryAdapter extends RecyclerView.Adapter<LibraryAdapter.Holder> {

    interface Listener {
        void onOpen(LibraryItem item, boolean newTab);

        void onDelete(LibraryItem item);

        void onEdit(LibraryItem item);

        void onRemoveDownloadRecord(LibraryItem item);
    }

    private final Context context;
    private final Listener listener;
    private final int itemLayoutRes;
    private final List<LibraryItem> items = new ArrayList<>();

    LibraryAdapter(Context context, int itemLayoutRes, Listener listener) {
        this.context = context;
        this.itemLayoutRes = itemLayoutRes;
        this.listener = listener;
    }

    void setItems(List<LibraryItem> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(itemLayoutRes, parent, false);
        return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        LibraryItem item = items.get(position);
        holder.icon.setImageResource(iconFor(item.type));
        holder.title.setText(item.title);
        holder.subtitle.setText(item.subtitle);
        holder.itemView.setOnClickListener(v -> listener.onOpen(item, false));
        holder.itemView.setOnLongClickListener(v -> {
            showMenu(holder.more, item);
            return true;
        });
        holder.more.setOnClickListener(v -> showMenu(holder.more, item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private void showMenu(View anchor, LibraryItem item) {
        PopupMenu popup = new PopupMenu(context, anchor);
        popup.getMenu().add(0, 1, 0, R.string.action_open);
        if (item.type != LibraryItem.TYPE_DOWNLOAD) {
            popup.getMenu().add(0, 2, 1, R.string.action_open_new_tab);
            if (item.type == LibraryItem.TYPE_BOOKMARK) {
                popup.getMenu().add(0, 5, 2, R.string.action_edit);
            }
            popup.getMenu().add(0, 3, 3, R.string.action_delete);
        } else {
            popup.getMenu().add(0, 4, 1, R.string.action_remove_record);
        }
        popup.setOnMenuItemClickListener(menuItem -> {
            switch (menuItem.getItemId()) {
                case 1:
                    listener.onOpen(item, false);
                    return true;
                case 2:
                    listener.onOpen(item, true);
                    return true;
                case 3:
                    listener.onDelete(item);
                    return true;
                case 4:
                    listener.onRemoveDownloadRecord(item);
                    return true;
                case 5:
                    listener.onEdit(item);
                    return true;
                default:
                    return false;
            }
        });
        popup.show();
    }

    private static int iconFor(int type) {
        switch (type) {
            case LibraryItem.TYPE_HISTORY:
                return R.drawable.ic_history;
            case LibraryItem.TYPE_DOWNLOAD:
                return R.drawable.ic_download;
            case LibraryItem.TYPE_READ_LATER:
                return R.drawable.ic_reader;
            case LibraryItem.TYPE_BOOKMARK:
            default:
                return R.drawable.ic_bookmark;
        }
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView title;
        final TextView subtitle;
        final ImageButton more;

        Holder(@NonNull View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.item_icon);
            title = itemView.findViewById(R.id.item_title);
            subtitle = itemView.findViewById(R.id.item_subtitle);
            more = itemView.findViewById(R.id.item_more);
        }
    }
}
