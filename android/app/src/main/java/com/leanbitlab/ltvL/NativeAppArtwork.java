package com.omeda.arc;

import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;

/** Resolve TV launcher metadata each time; never ask an inactive alias for artwork. */
final class NativeAppArtwork {
    record Source(String pkg, ApplicationInfo app, AppArtworkPolicy.Stamp stamp) {}

    static Source resolve(PackageManager pm, String pkg) {
        try {
            PackageInfo info = pm.getPackageInfo(pkg, 0);
            ApplicationInfo app = info.applicationInfo;
            if (app == null) return null;
            Intent launch = pm.getLeanbackLaunchIntentForPackage(pkg);
            if (launch == null) launch = pm.getLaunchIntentForPackage(pkg);
            ComponentName component = launch == null ? null : launch.getComponent();
            ActivityInfo activity = component == null ? null : pm.getActivityInfo(component, 0);
            return new Source(pkg, app, new AppArtworkPolicy.Stamp(
                component == null ? "" : component.flattenToString(), info.lastUpdateTime,
                activity == null ? 0 : activity.banner, activity == null ? 0 : activity.icon,
                app.banner, app.icon, activity != null && activity.targetActivity != null));
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            return null;
        }
    }

    static Drawable load(PackageManager pm, Source source) {
        for (int resource : AppArtworkPolicy.resources(source.stamp())) {
            try {
                Drawable drawable = pm.getDrawable(source.pkg(), resource, source.app());
                if (drawable != null) return drawable;
            } catch (RuntimeException ignored) {}
        }
        return pm.getDefaultActivityIcon();
    }
}
