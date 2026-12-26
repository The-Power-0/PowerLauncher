package com.omeda.arc;

import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.View;
import android.widget.ImageView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Visible-first artwork loading. Network posters never block installed app banners. */
final class NativeArtwork {
    record Result(Bitmap bitmap, AppArtworkPolicy.Stamp stamp) {}
    interface Decode { Result load(String key); }
    private record Slot(ImageView view,String key,boolean remote) {}
    private final ExecutorService local;
    private final ExecutorService network = Executors.newSingleThreadExecutor(BackgroundWorkers.factory("network-art"));
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ArrayList<Slot> slots = new ArrayList<>();
    private final Set<String> flight = new HashSet<>(), failed = new HashSet<>();
    private final Set<String> stale = new HashSet<>(), invalidatedFlight = new HashSet<>();
    private final Map<String, AppArtworkPolicy.Stamp> systemStamps = new HashMap<>();
    private final LruCache<String, Bitmap> cache;
    private final int workers;
    private long heldUntil;
    private final Runnable resume=this::request;
    private final Decode decoder;
    private final View root;
    private final Rect bounds = new Rect();
    private volatile boolean active, closed;
    private boolean posted;
    private int localCount, networkCount;
    private volatile int epoch, activeEpoch;
    NativeArtwork(View root, Decode decoder, ResourcePolicy.Profile profile) {
        this.root=root;this.decoder=decoder;workers=profile.artworkWorkers();
        local=Executors.newFixedThreadPool(workers,BackgroundWorkers.factory("local-art"));
        cache=new LruCache<>(profile.artworkMb()*1024*1024){
            @Override protected int sizeOf(String key,Bitmap value){return value.getAllocationByteCount();}
        };
    }
    void hold(long duration){
        heldUntil=Math.max(heldUntil,android.os.SystemClock.elapsedRealtime()+duration);
        main.removeCallbacks(resume);
        if(active&&!closed)main.postDelayed(resume,Math.max(0,heldUntil-android.os.SystemClock.elapsedRealtime()));
    }
    private boolean held(){return android.os.SystemClock.elapsedRealtime()<heldUntil;}

    void reset(boolean clearCache) {
        epoch++;
        slots.clear();failed.clear();stale.clear();invalidatedFlight.clear();
        if(clearCache){cache.evictAll();systemStamps.clear();}
    }
    void attach(ImageView v,String key,boolean remote) {
        // A reused hero view can point at different artwork after focus moves.
        slots.removeIf(s->s.view()==v);
        if(key==null||key.isEmpty()) {v.setImageDrawable(null);return;}
        Bitmap bitmap=cache.get(key);
        if(bitmap!=null)setBitmap(v,bitmap);else if(v.getDrawable()!=null)v.setImageDrawable(null);
        slots.add(new Slot(v,key,remote));
        request();
    }
    void detachUnder(View parent) {
        slots.removeIf(slot->{
            android.view.ViewParent p=slot.view().getParent();
            while(p!=null){if(p==parent)return true;p=p.getParent();}
            return false;
        });
    }
    void invalidate(String key) {
        if(!systemStamps.containsKey(key)&&cache.get(key)==null&&!failed.contains(key)&&
            !flight.contains(key)&&slots.stream().noneMatch(s->s.key().equals(key)))return;
        cache.remove(key);failed.remove(key);systemStamps.remove(key);
        stale.add(key);
        if(flight.contains(key))invalidatedFlight.add(key);
        // Keep the last displayed bitmap until the replacement is available.
        request();
    }
    Map<String, AppArtworkPolicy.Stamp> appStamps(){
        Set<String> live=new HashSet<>(cache.snapshot().keySet());
        for(Slot slot:slots)live.add(slot.key());
        live.addAll(flight);
        systemStamps.keySet().retainAll(live);stale.retainAll(live);
        return new HashMap<>(systemStamps);
    }
    Set<String> appKeys(){
        Set<String> keys=new HashSet<>(systemStamps.keySet());
        for(Slot s:slots)if(s.key().startsWith("app:"))keys.add(s.key());
        for(String key:flight)if(key.startsWith("app:"))keys.add(key);
        for(String key:cache.snapshot().keySet())if(key.startsWith("app:"))keys.add(key);
        return keys;
    }
    void invalidateIfCurrent(String key, AppArtworkPolicy.Stamp expected){
        if(expected.equals(systemStamps.get(key)))invalidate(key);
    }
    void retryAppFailures(){failed.removeIf(key->key.startsWith("app:"));request();}
    void retryFailures(){failed.clear();request();}
    void active(boolean show) {
        if(active!=show)activeEpoch++;
        active=show;
        // A result captured before leaving Home must not arrive after a later
        // foreground metadata check and reintroduce a pre-switch icon.
        if(!show)for(String key:flight)if(key.startsWith("app:"))invalidatedFlight.add(key);
        if(show)request();else main.removeCallbacks(resume);
    }
    void request() {
        if(!active||closed||posted)return;
        if(held()){main.removeCallbacks(resume);main.postDelayed(resume,Math.max(0,heldUntil-android.os.SystemClock.elapsedRealtime()));return;}
        posted=true;
        root.postOnAnimation(()->{posted=false;drain();});
    }
    private void drain() {
        if(!active||closed||held())return;
        for(Slot s:slots) {
            ImageView view=s.view();
            boolean visible=view.isShown()&&view.getGlobalVisibleRect(bounds);
            if(!visible){
                // The cache is bounded; avoid also retaining every offscreen decoder result on very large layouts.
                if(slots.size()>40&&view.getDrawable()!=null)view.setImageDrawable(null);
                continue;
            }
            if((view.getDrawable()!=null&&!stale.contains(s.key()))||failed.contains(s.key()))continue;
            Bitmap existing=cache.get(s.key());
            if(existing!=null) {setBitmap(view,existing);continue;}
            if(flight.contains(s.key()))continue;
            if(s.remote()?networkCount>=1:localCount>=workers)continue;
            launch(s);
        }
    }
    private static void setBitmap(ImageView view,Bitmap bitmap){
        if(view.getDrawable() instanceof android.graphics.drawable.BitmapDrawable current&&current.getBitmap()==bitmap)return;
        view.setImageBitmap(bitmap);
    }
    private void launch(Slot slot) {
        String key=slot.key(); boolean remote=slot.remote();
        int version=epoch, ticket=activeEpoch;
        flight.add(key);
        if(remote)networkCount++;else localCount++;
        (remote?network:local).execute(()->{
            Result result=null;
            try {if(active&&!closed&&activeEpoch==ticket&&epoch==version)result=decoder.load(key);}catch(RuntimeException ignored){}
            Result value=result;
            main.post(()->{
                flight.remove(key);if(remote)networkCount--;else localCount--;
                boolean obsolete=invalidatedFlight.remove(key);
                if(closed)return;
                if(active&&activeEpoch==ticket&&version==epoch&&!obsolete) {
                    if(value==null||value.bitmap()==null)failed.add(key);
                    else {
                        cache.put(key,value.bitmap());stale.remove(key);
                        if(value.stamp()!=null)systemStamps.put(key,value.stamp());
                        else systemStamps.remove(key);
                        // Replace every attached copy. Offscreen copies will pick up the new cache.
                        for(Slot s:slots)if(key.equals(s.key())&&active&&s.view().isShown()&&s.view().getGlobalVisibleRect(bounds))
                            setBitmap(s.view(),value.bitmap());
                    }
                }
                request();
            });
        });
    }
    void trim(long duration) {
        hold(duration);
        invalidatedFlight.addAll(flight);
        cache.evictAll();
        for(Slot s:slots)if(!active||!s.view().getGlobalVisibleRect(bounds))s.view().setImageDrawable(null);
    }
    // Drop artwork buffers when Home is actually stopped; retain the wallpaper poster separately.
    void trimInactive() {
        if(active||closed)return;
        invalidatedFlight.addAll(flight);cache.evictAll();
        for(Slot s:slots)s.view().setImageDrawable(null);
    }
    void close() {
        active=false;closed=true;main.removeCallbacks(resume);slots.clear();cache.evictAll();systemStamps.clear();stale.clear();
        local.shutdownNow();network.shutdownNow();
    }
}
