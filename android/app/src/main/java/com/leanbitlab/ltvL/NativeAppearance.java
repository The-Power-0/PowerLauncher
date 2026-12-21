package com.omeda.arc;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;
import android.widget.TextView;
import android.util.TypedValue;

/** Native Home chrome. All gradients are static drawables; only focused cards animate. */
final class NativeAppearance {
    final Context context;
    final SharedPreferences prefs, legacy;
    final int accent, surface, radius, gap;
    final boolean labels, animate, borders;
    final int border;
    final String style;

    NativeAppearance(Context context, SharedPreferences prefs, SharedPreferences legacy) {
        this.context = context; this.prefs = prefs; this.legacy = legacy;
        style = string("native_style", "cinematic");
        int color = 0xff65d8ff;
        try { color = Color.parseColor("#" + string("accent_color", "65D8FF")); }
        catch (IllegalArgumentException ignored) {}
        accent = color;
        labels = bool("show_app_names_below_icons", true);
        animate = bool("app_highlight_animation_enabled", true);
        borders = bool("show_focus_borders", true);
        double thickness = 2.0;
        Object v = prefs.getAll().get("focus_border_thickness");
        if (v == null) v = legacy.getAll().get("flutter.focus_border_thickness");
        if (v instanceof Number n) thickness = n.doubleValue();
        else if (v instanceof String s) try {
            // Flutter shared_preferences encodes doubles with a prefixed string on older Android.
            thickness = Double.parseDouble(s.replaceFirst("^[^0-9.+-]+", ""));
        } catch (Exception ignored) {}
        border = Math.max(1, dp((float)Math.max(1, Math.min(3, thickness))));
        radius = dp(style.equals("compact") ? 7 : 11);
        gap = dp(style.equals("compact") ? 4 : 6);
        surface = style.equals("minimal") ? 0x9b101723 : 0xde131c2b;
    }
    boolean bool(String key, boolean fallback) {
        return prefs.getBoolean(key, legacy.getBoolean("flutter." + key, fallback));
    }
    String string(String key,String fallback) {
        return prefs.getString(key, legacy.getString("flutter." + key, fallback));
    }
    int dp(float n) { return Math.round(n*context.getResources().getDisplayMetrics().density); }
    GradientDrawable shape(int color, int corner, int stroke, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(corner);
        if(stroke>0) d.setStroke(stroke,strokeColor);
        return d;
    }
    GradientDrawable panel(boolean dark) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            dark ? new int[]{0xf0162034,0xe90a111e} : new int[]{0xb31c2738,0xac0a111e});
        d.setCornerRadius(dp(16)); d.setStroke(dp(1),0x386b8ea7);
        return d;
    }
    GradientDrawable shade() {
        String level = string("wallpaper_shade", "balanced");
        if ("clear".equals(level)) return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0x66050c18,0x0c050c18,0x30050c18});
        if ("dark".equals(level)) return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xcc050c18,0x88050c18,0xb3050c18});
        return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xb9050c18,0x42050c18,0x78050c18});
    }
    void card(View view, boolean transparent) {
        view.setBackground(shape(transparent ? 0x00000000 : surface,radius,0,0));
        view.setClipToOutline(!transparent);
        StateListDrawable ring = new StateListDrawable();
        ring.addState(new int[]{android.R.attr.state_pressed},shape(0x2affffff,radius,border,accent));
        // The brightness change is a visible focus cue even if the ring is disabled.
        ring.addState(new int[]{android.R.attr.state_focused},shape(borders?0x00000000:0x26ffffff,
            radius,borders?border:0,accent));
        ring.addState(new int[]{},shape(0x00000000,radius,dp(.65f),0x32ffffff));
        view.setForeground(ring);
    }
    void artwork(View v) {
        v.setBackground(shape(0xff111b2b,radius,0,0));v.setClipToOutline(true);
    }
    TextView label(String s,float size,boolean strong) {
        TextView t = new TextView(context);
        t.setText(s);t.setTextSize(TypedValue.COMPLEX_UNIT_SP,size);
        t.setTextColor(0xfff2f5ff);t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setTypeface(Typeface.create("sans-serif",strong?Typeface.BOLD:Typeface.NORMAL));
        t.setIncludeFontPadding(false);
        t.setPadding(dp(8),dp(6),dp(8),dp(6));
        return t;
    }
    void focus(View v,boolean on) {
        v.animate().cancel();
        float scale = on && animate && borders ? 1.045f : 1f;
        // No elevation animation or offscreen hardware layers.
        if (animate && borders) v.animate().scaleX(scale).scaleY(scale).setDuration(105).start();
        else { v.setScaleX(1);v.setScaleY(1); }
        v.setTranslationZ(on ? dp(2) : 0);
    }
}
