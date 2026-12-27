package com.siyang.qingzhou;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;

import java.util.ArrayList;
import java.util.List;

/** Bottom sheet listing open tabs with favicon, title and URL. */
final class TabsSheet {

    interface Callbacks {
        void onSelectTab(BrowserTab tab);

        void onCloseTab(BrowserTab tab);

        void onNewTab();

        void onDismiss();
    }

    private final Context context;
    private final Callbacks callbacks;
    private final BottomSheetDialog dialog;
    private final TextView sheetTitle;
    private final Adapter adapter;
    private List<BrowserTab> tabs = new ArrayList<>();
    private BrowserTab current;

    @SuppressLint("InflateParams")
    TabsSheet(Activity activity, List<BrowserTab> tabs, BrowserTab current, Callbacks callbacks) {
        this.context = activity;
        this.callbacks = callbacks;
        this.dialog = new BottomSheetDialog(activity);
        View root = LayoutInflater.from(activity).inflate(R.layout.dialog_tabs, null);
        dialog.setContentView(root);

        sheetTitle = root.findViewById(R.id.tabs_sheet_title);
        RecyclerView recycler = root.findViewById(R.id.tabs_recycler);
        int widthDp = activity.getResources().getConfiguration().screenWidthDp;
        recycler.setLayoutManager(new GridLayoutManager(activity, widthDp >= 600 ? 2 : 1));
        adapter = new Adapter();
        recycler.setAdapter(adapter);

        MaterialButton newTab = root.findViewById(R.id.btn_new_tab);
        newTab.setOnClickListener(v -> callbacks.onNewTab());

        dialog.setOnDismissListener(d -> callbacks.onDismiss());
        update(tabs, current);
    }

    void update(List<BrowserTab> tabs, BrowserTab current) {
        this.tabs = new ArrayList<>(tabs);
        this.current = current;
        adapter.notifyDataSetChanged();
        sheetTitle.setText(context.getString(R.string.tabs_title, this.tabs.size()));
    }

    void show() {
        dialog.show();
        BottomSheetBehavior<android.widget.FrameLayout> behavior = dialog.getBehavior();
        behavior.setSkipCollapsed(true);
        behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
    }

    void dismiss() {
        if (dialog.isShowing()) {
            dialog.dismiss();
        }
    }

    boolean isShowing() {
        return dialog.isShowing();
    }

    private final class Adapter extends RecyclerView.Adapter<Adapter.Holder> {

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_tab, parent, false);
            return new Holder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            BrowserTab tab = tabs.get(position);
            boolean selected = tab == current;
            holder.title.setText(tab.displayTitle());
            holder.url.setText(tab.home ? "轻舟浏览器 · 本地主页" : UrlUtils.prettyUrl(tab.url));

            Bitmap icon = tab.favicon;
            if (icon != null) {
                holder.favicon.setImageBitmap(icon);
                ImageViewCompat.setImageTintList(holder.favicon, null);
            } else {
                holder.favicon.setImageResource(R.drawable.ic_globe);
                ImageViewCompat.setImageTintList(holder.favicon,
                        ColorStateList.valueOf(MaterialColors.getColor(holder.favicon,
                                com.google.android.material.R.attr.colorOnSurfaceVariant)));
            }

            holder.card.setStrokeWidth(UiUtils.dp(context, selected ? 2 : 1));
            holder.card.setStrokeColor(selected
                    ? MaterialColors.getColor(holder.card, androidx.appcompat.R.attr.colorPrimary)
                    : MaterialColors.getColor(holder.card, com.google.android.material.R.attr.colorOutlineVariant));

            holder.itemView.setOnClickListener(v -> callbacks.onSelectTab(tab));
            String closeLabel = context.getString(R.string.tabs_close_description, tab.displayTitle());
            holder.close.setContentDescription(closeLabel);
            holder.close.setOnClickListener(v -> callbacks.onCloseTab(tab));
        }

        @Override
        public int getItemCount() {
            return tabs.size();
        }

        final class Holder extends RecyclerView.ViewHolder {
            final MaterialCardView card;
            final ImageView favicon;
            final TextView title;
            final TextView url;
            final ImageButton close;

            Holder(@NonNull View itemView) {
                super(itemView);
                card = itemView.findViewById(R.id.tab_card);
                favicon = itemView.findViewById(R.id.tab_favicon);
                title = itemView.findViewById(R.id.tab_title);
                url = itemView.findViewById(R.id.tab_url);
                close = itemView.findViewById(R.id.tab_close);
            }
        }
    }
}
