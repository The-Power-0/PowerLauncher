// SPDX-License-Identifier: GPL-3.0-only
package com.omeda.arc;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/**
 * One-way, sender-permission-protected command. The manifest requires
 * android.permission.DUMP. It accepts no URI, arguments, or other state changes.
 * When no launcher activity exists, record one pending request without opening it.
 * All methods run on the Android main thread.
 */
public final class WallpaperRefreshReceiver extends BroadcastReceiver {
    public static final String ACTION = "com.power.powerlauncher.REFRESH_WALLPAPER";
    private static final String STORE = "powerlauncher_controls";
    private static final String PENDING = "wallpaper_refresh_pending";
    private static Runnable listener;

    static void setListener(Runnable callback) {
        listener = callback;
    }

    static boolean consumePending(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
        boolean pending = prefs.getBoolean(PENDING, false);
        if (pending) prefs.edit().remove(PENDING).apply();
        return pending;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!ACTION.equals(intent.getAction())) return;
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE)
                .edit().putBoolean(PENDING, true).apply();
        Runnable callback = listener;
        if (callback != null) callback.run();
    }
}

