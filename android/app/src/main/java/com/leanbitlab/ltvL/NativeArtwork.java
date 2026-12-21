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
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Visible-first artwork loading. Network posters never block installed app banners. */
final class NativeArtwork {
    interface Decode { Bitmap load(String key); }
    private record Slot(ImageView view,String key,boolean remote) {}
    private final ExecutorService local = Executors.newFixedThreadPool(2);
    private final ExecutorService network = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ArrayList<Slot> slots = new ArrayList<>();
    private final Set<String> flight = new HashSet<>(), failed = new HashSet<>();
    private final LruCache<String, Bitmap> cache = new LruCache<>(12*1024*1024) {
        @Override protected int sizeOf(String key,Bitmap value) {return value.getAllocationByteCount();}
    };
    private final Decode decoder;
    private final View root;
    private final Rect bounds = new Rect();
    private boolean active, posted, closed;
    private int localCount, networkCount, epoch;
    NativeArtwork(View root, Decode decoder) { this.root=root;this.decoder=decoder; }

    void reset(boolean clearCache) {
        epoch++;
        slots.clear();failed.clear();
        if(clearCache)cache.evictAll();
    }
    void attach(ImageView v,String key,boolean remote) {
        // A reused hero view can point at different artwork after focus moves.
        slots.removeIf(s->s.view()==v);
        if(key==null||key.isEmpty()) {v.setImageDrawable(null);return;}
        Bitmap bitmap=cache.get(key);
        if(bitmap!=null)v.setImageBitmap(bitmap);else v.setImageDrawable(null);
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
        epoch++;cache.remove(key);failed.remove(key);
        for(Slot s:slots)if(s.key().equals(key))s.view().setImageDrawable(null);
        request();
    }
    void retryFailures(){failed.clear();request();}
    void active(boolean show) {active=show;if(show)request();}
    void request() {
        if(!active||closed||posted)return;
        posted=true;
        root.postOnAnimation(()->{posted=false;drain();});
    }
    private void drain() {
        if(!active||closed)return;
        for(Slot s:slots) {
            ImageView view=s.view();
            boolean visible=view.isShown()&&view.getGlobalVisibleRect(bounds);
            if(!visible){
                // The cache is bounded; avoid also retaining every offscreen decoder result on very large layouts.
                if(slots.size()>40&&view.getDrawable()!=null)view.setImageDrawable(null);
                continue;
            }
            if(view.getDrawable()!=null||failed.contains(s.key()))continue;
            Bitmap existing=cache.get(s.key());
            if(existing!=null) {view.setImageBitmap(existing);continue;}
            if(flight.contains(s.key()))continue;
            if(s.remote()?networkCount>=1:localCount>=2)continue;
            launch(s);
        }
    }
    private void launch(Slot slot) {
        String key=slot.key(); boolean remote=slot.remote();
        int version=epoch;
        flight.add(key);
        if(remote)networkCount++;else localCount++;
        (remote?network:local).execute(()->{
            Bitmap result=null;
            try {result=decoder.load(key);}catch(RuntimeException ignored){}
            Bitmap value=result;
            main.post(()->{
                flight.remove(key);if(remote)networkCount--;else localCount--;
                if(closed)return;
                if(version==epoch) {
                    if(value==null)failed.add(key);
                    else {
                        cache.put(key,value);
                        if(active)for(Slot s:slots)if(key.equals(s.key())&&s.view().getGlobalVisibleRect(bounds))s.view().setImageBitmap(value);
                    }
                }
                request();
            });
        });
    }
    void trim() {
        cache.evictAll();
        for(Slot s:slots)if(!active||!s.view().getGlobalVisibleRect(bounds))s.view().setImageDrawable(null);
        if(active)request();
    }
    void close() {
        active=false;closed=true;slots.clear();cache.evictAll();
        local.shutdownNow();network.shutdownNow();
    }
}
