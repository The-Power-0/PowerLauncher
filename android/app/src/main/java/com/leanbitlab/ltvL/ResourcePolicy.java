package com.omeda.arc;

/** Conservative budgets for known Fire TV builds. Unknown devices retain the
 * original defaults unless Android reports a low-RAM configuration. */
final class ResourcePolicy {
    record Profile(String name,int artworkMb,int videoMb,int artworkWorkers,int appArtHeight,int posterWidth) {}
    static Profile profile(String model,boolean lowRam){
        if("AFTSS".equalsIgnoreCase(model)||lowRam)return new Profile("low-memory",4,4,1,144,480);
        if("AFTMA08C15".equalsIgnoreCase(model))return new Profile("fire-4k-plus",8,8,2,180,560);
        return new Profile("standard",12,8,2,180,560);
    }
    static final long PACKAGE_QUIET_MS=7000, MEMORY_QUIET_MS=15000, CRITICAL_QUIET_MS=30000;
    private long until;
    void hold(long now,long duration){until=Math.max(until,now+duration);}
    long remaining(long now){return Math.max(0,until-now);}
}
