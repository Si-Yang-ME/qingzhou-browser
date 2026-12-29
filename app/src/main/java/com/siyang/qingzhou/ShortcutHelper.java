package com.siyang.qingzhou;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.os.Build;

import java.util.Arrays;
import java.util.List;

/** Publishes long-press launcher shortcuts for common browser actions. */
public final class ShortcutHelper {

    private ShortcutHelper() {
    }

    public static void publish(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) {
            return;
        }
        ShortcutManager manager = context.getSystemService(ShortcutManager.class);
        if (manager == null) {
            return;
        }
        List<ShortcutInfo> shortcuts = Arrays.asList(
                build(context, "new_tab", R.string.action_new_tab, R.drawable.ic_add,
                        MainActivity.ACTION_NEW_TAB),
                build(context, "bookmarks", R.string.action_bookmarks_shortcut, R.drawable.ic_bookmark,
                        MainActivity.ACTION_OPEN_LIBRARY),
                build(context, "settings", R.string.action_settings, R.drawable.ic_settings,
                        MainActivity.ACTION_OPEN_SETTINGS)
        );
        try {
            manager.setDynamicShortcuts(shortcuts);
        } catch (RuntimeException ignored) {
            // Launcher shortcuts are optional; never let them crash startup.
        }
    }

    private static ShortcutInfo build(Context context, String id, int labelRes, int iconRes, String action) {
        Intent intent = new Intent(context, MainActivity.class);
        intent.setAction(action);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return new ShortcutInfo.Builder(context, id)
                .setShortLabel(context.getString(labelRes))
                .setLongLabel(context.getString(labelRes))
                .setIcon(Icon.createWithResource(context, iconRes))
                .setIntent(intent)
                .build();
    }
}
