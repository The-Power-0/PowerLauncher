package com.omeda.arc;

import java.util.LinkedHashSet;

/** Artwork identity is scoped to the resolved launcher component, not just the APK. */
final class AppArtworkPolicy {
    record Stamp(String component, long updated, int banner, int icon,
                 int appBanner, int appIcon, boolean alias) {}

    static int[] resources(Stamp stamp) {
        LinkedHashSet<Integer> ids = new LinkedHashSet<>();
        // Some Android/Fire OS versions ignore an alias's banner or inherit the
        // app-wide banner. A distinct alias icon is more current than that fallback.
        boolean aliasIcon = stamp.alias() && stamp.icon() != 0 && stamp.icon() != stamp.appIcon();
        boolean distinctBanner = stamp.banner() != 0 && stamp.banner() != stamp.appBanner();
        if (distinctBanner) ids.add(stamp.banner());
        if (aliasIcon) ids.add(stamp.icon());
        ids.add(stamp.banner());
        ids.add(stamp.appBanner());
        ids.add(stamp.icon());
        ids.add(stamp.appIcon());
        ids.remove(0);
        return ids.stream().mapToInt(Integer::intValue).toArray();
    }

    static boolean changed(Stamp previous, Stamp current) {
        // No result can be a transient alias switch or package replacement.
        return current != null && (previous.component().isEmpty() || !current.component().isEmpty())
            && !current.equals(previous);
    }
}
