/*
 * FLauncher
 * Copyright (C) 2021  Oscar Rojas
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.omeda.arc;

import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.*;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Pair;
import android.media.tv.TvContract;
import android.database.Cursor;
import android.Manifest;


import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.io.ByteArrayOutputStream;
import java.io.File;
import android.app.usage.NetworkStats;
import android.app.usage.NetworkStatsManager;
import android.app.AppOpsManager;
import android.os.RemoteException;








import tv.projectivy.plugin.wallpaperprovider.api.Event;
import tv.projectivy.plugin.wallpaperprovider.api.IWallpaperProviderService;
import tv.projectivy.plugin.wallpaperprovider.api.Wallpaper;

import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.Callable;
import java.util.Random;
import java.util.concurrent.CompletionService;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;


import android.app.*;
import android.widget.*;
import android.view.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import android.util.LruCache;
import android.util.Log;
import android.media.MediaPlayer;
import android.media.AudioManager;

public final class MainActivity extends Activity {
    private static final String PERMISSION_READ_TV_LISTINGS = "android.permission.READ_TV_LISTINGS";
    private static final int REQUEST_CODE_READ_TV_LISTINGS = 1001;
    private static final String COLUMN_ASPECT_RATIO = "aspect_ratio";
    private static final String POWERBACKDROP_UUID="7f3d06ee-90e1-4d4b-a1da-fcb5fa7d8f38";
    private static final String WALLPAPER_PROVIDER_ACTION = "tv.projectivy.plugin.WALLPAPER_PROVIDER";
private List<Map<String, Serializable>> getWallpaperProviders() {
        List<Map<String, Serializable>> providers = new ArrayList<>();
        Intent intent = new Intent(WALLPAPER_PROVIDER_ACTION);
        List<ResolveInfo> services = getPackageManager().queryIntentServices(intent, PackageManager.GET_META_DATA);

        for (ResolveInfo resolveInfo : services) {
            ServiceInfo serviceInfo = resolveInfo.serviceInfo;
            if (serviceInfo == null) {
                continue;
            }
            Bundle metaData = serviceInfo.metaData;
            String uuid = metaData == null ? null : metaData.getString("uuid");
            if (uuid == null || uuid.isEmpty()) {
                continue;
            }

            Map<String, Serializable> provider = new HashMap<>();
            provider.put("packageName", serviceInfo.packageName);
            // "name" meta-data is often a @string resource id; fall back to the service label.
            Object name = metaData.get("name");
            provider.put("name", name instanceof String s ? s : serviceInfo.loadLabel(getPackageManager()).toString());
            provider.put("uuid", uuid);
            provider.put("apiVersion", metaData.containsKey("apiVersion") ? metaData.getInt("apiVersion") : 0);
            provider.put("settingsActivity", metaData.getString("settingsActivity"));
            providers.add(provider);
        }
        return providers;
    }

    private ResolveInfo findWallpaperProvider(String uuid) {
        if (uuid == null || uuid.isEmpty()) {
            return null;
        }
        List<ResolveInfo> services =
                getPackageManager().queryIntentServices(new Intent(WALLPAPER_PROVIDER_ACTION), PackageManager.GET_META_DATA);
        for (ResolveInfo resolveInfo : services) {
            if (resolveInfo.serviceInfo == null || resolveInfo.serviceInfo.metaData == null) {
                continue;
            }
            if (uuid.equals(resolveInfo.serviceInfo.metaData.getString("uuid"))) {
                return resolveInfo;
            }
        }
        return null;
    }

    /**
     * Binds the selected wallpaper provider plugin, asks it for wallpapers on a
     * TimeElapsed event, picks a random usable item and returns it. Runs on the
     * image executor: the bind round-trip and any byte read never touch the
     * main thread. The connection is released as soon as the item is read, so
     * no cross-app binding is held on screen.
     *
     * Videos stream by uri (never copied into memory); images come back as
     * bytes (content:// or https).
     */
    private Map<String,Object> providerUnavailable(String uuid){
        Map<String,Object> result=new HashMap<>();
        if(POWERBACKDROP_UUID.equals(uuid))result.put("pending",true);
        return result;
    }
    private Map<String, Object> getPluginWallpaper(String uuid, int fallback, String knownPoster, int ticket) {
        if(!wallWorkCurrent(ticket))return providerUnavailable(uuid);
        ResolveInfo provider = findWallpaperProvider(uuid);
        if (provider == null || provider.serviceInfo == null) {
            return providerUnavailable(uuid);
        }

        Intent serviceIntent = new Intent(WALLPAPER_PROVIDER_ACTION)
                .setComponent(new ComponentName(provider.serviceInfo.packageName, provider.serviceInfo.name));

        CompletableFuture<IWallpaperProviderService> serviceFuture = new CompletableFuture<>();
        ServiceConnection connection = new ServiceConnection() {
            @Override
            public void onServiceConnected(ComponentName name, IBinder binder) {
                serviceFuture.complete(IWallpaperProviderService.Stub.asInterface(binder));
            }

            @Override
            public void onServiceDisconnected(ComponentName name) {
            }
        };

        try{
            if(!bindService(serviceIntent,connection,Context.BIND_AUTO_CREATE))return providerUnavailable(uuid);
        }catch(RuntimeException e){return providerUnavailable(uuid);}

        try {
            IWallpaperProviderService service = serviceFuture.get(10, TimeUnit.SECONDS);
            if(!wallWorkCurrent(ticket))return providerUnavailable(uuid);
            // WallpaperType.IMAGE / WallpaperType.VIDEO
            List<Wallpaper> usable = new ArrayList<>();
            boolean powerBackdrop="com.power.powerbackdrop".equals(provider.serviceInfo.packageName);
            if(powerBackdrop)try{service.setPreferences(new org.json.JSONObject().put("fallback",fallback).toString());}catch(Exception ignored){}
            if(!wallWorkCurrent(ticket))return providerUnavailable(uuid);
            List<Wallpaper> wallpapers=service.getWallpapers(Event.TimeElapsed.INSTANCE);
            if(!wallWorkCurrent(ticket))return providerUnavailable(uuid);
            Map<String, Object> result = new HashMap<>();
            if(powerBackdrop){
                try{
                    org.json.JSONObject status=new org.json.JSONObject(service.getPreferences());
                    result.put("pending",status.optBoolean("pending",false));
                    result.put("fallback",status.optInt("fallback",0));
                }
                catch(Exception ignored){}
            }
            if(wallpapers==null)return result;
            for (Wallpaper wallpaper : wallpapers) {
                if (wallpaper != null && !wallpaper.getUri().isEmpty()
                        && (wallpaper.getType() == 0 || wallpaper.getType() == 4)) usable.add(wallpaper);
            }
            if(usable.isEmpty())return result;
            Wallpaper chosen=usable.get(new Random().nextInt(usable.size()));
            // PowerBackdrop v2 supplies the assigned video followed by its static
            // poster. Other providers retain the original random selection logic.
            if(powerBackdrop)for(Wallpaper item:usable)if(item.getType()==4){chosen=item;break;}
            if(chosen.getType()==4){
                result.put("type","video");result.put("uri",chosen.getUri());
                if(powerBackdrop)for(Wallpaper item:usable)if(item.getType()==0){
                    String posterUri=item.getUri();
                    result.put("posterUri",posterUri);
                    // The cached video hash identifies its paired immutable
                    // poster. On an unchanged assignment, avoid another read.
                    if(!posterUri.equals(knownPoster)||!posterUri.matches("content://com[.]power[.]powerbackdrop[.]wallpapers/poster/[a-f0-9]{64}"))
                        result.put("bytes",loadContentUriImage(posterUri));
                    break;
                }
            }else{
                String uri=chosen.getUri();
                result.put("type","image");result.put("uri",uri);
                result.put("bytes",uri.startsWith("content://")?loadContentUriImage(uri):downloadImage(uri));
            }
            return result;
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Error fetching plugin wallpaper", e);
            return providerUnavailable(uuid);
        } finally {
            unbindService(connection);
        }
    }

    /**
     * Opens the settingsActivity of the provider plugin matching the given uuid,
     * so the user can configure the provider itself (e.g. Aerial Views
     * playlists). The activity name may be relative to the provider package.
     */
    private boolean checkWatchNextPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return true;
        }
        return checkSelfPermission(PERMISSION_READ_TV_LISTINGS) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestWatchNextPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return;
        }
        if (checkWatchNextPermission()) {
            return;
        }
        requestPermissions(
                new String[]{PERMISSION_READ_TV_LISTINGS},
                REQUEST_CODE_READ_TV_LISTINGS);
    }

    private Cursor queryWatch(String[] projection,String sortOrder){
        try{return getContentResolver().query(TvContract.WatchNextPrograms.CONTENT_URI,projection,null,null,sortOrder);}
        catch(IllegalArgumentException e){
            String[] compatible=Arrays.stream(projection).filter(c->!c.equals(TvContract.WatchNextPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS)).toArray(String[]::new);
            return getContentResolver().query(TvContract.WatchNextPrograms.CONTENT_URI,compatible,null,null,sortOrder);
        }
    }
    private List<Map<String, Object>> getWatchNextItems(int limit) {
        List<Map<String, Object>> items = new ArrayList<>();

        if (!checkWatchNextPermission()) {
            android.util.Log.w("MainActivity", "READ_TV_LISTINGS permission not granted");
            return items;
        }

        try {
            String[] projection = {
                TvContract.WatchNextPrograms._ID,
                TvContract.WatchNextPrograms.COLUMN_TITLE,
                TvContract.WatchNextPrograms.COLUMN_SHORT_DESCRIPTION,
                TvContract.WatchNextPrograms.COLUMN_EPISODE_TITLE,
                TvContract.WatchNextPrograms.COLUMN_SEASON_DISPLAY_NUMBER,
                TvContract.WatchNextPrograms.COLUMN_EPISODE_DISPLAY_NUMBER,
                TvContract.WatchNextPrograms.COLUMN_POSTER_ART_URI,
                TvContract.WatchNextPrograms.COLUMN_THUMBNAIL_URI,
                TvContract.WatchNextPrograms.COLUMN_PACKAGE_NAME,
                TvContract.WatchNextPrograms.COLUMN_INTERNAL_PROVIDER_ID,
                TvContract.WatchNextPrograms.COLUMN_DURATION_MILLIS,
                TvContract.WatchNextPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS,
                TvContract.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS,
                TvContract.WatchNextPrograms.COLUMN_INTENT_URI,
                TvContract.WatchNextPrograms.COLUMN_WATCH_NEXT_TYPE
            };

            String sortOrder = TvContract.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS + " DESC";

            try (Cursor cursor = queryWatch(projection,sortOrder)) {

                if (cursor != null && cursor.moveToFirst()) {
                    int count = 0;
                    int fetchLimit = Math.max(limit * 3, 150);

                    do {
                        try {
                            Map<String, Object> item = new HashMap<>();

                            int idIndex = cursor.getColumnIndex(TvContract.WatchNextPrograms._ID);
                            int titleIndex = cursor.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_TITLE);
                            int descIndex = cursor.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_SHORT_DESCRIPTION);
                            int episodeTitleIndex = cursor.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_EPISODE_TITLE);
                            int seasonNumberIndex = cursor.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_SEASON_DISPLAY_NUMBER);
                            int episodeNumberIndex = cursor.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_EPISODE_DISPLAY_NUMBER);
                            int posterIndex = cursor.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_POSTER_ART_URI);
                            int thumbIndex = cursor.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_THUMBNAIL_URI);
                            int pkgIndex = cursor.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_PACKAGE_NAME);
                            int contentIdIndex = cursor.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_INTERNAL_PROVIDER_ID);
                            int durationIndex = cursor.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_DURATION_MILLIS);
                            int lastEngIndex = cursor.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS);
                            int intentUriIndex = cursor.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_INTENT_URI);
                            int watchTypeIndex = cursor.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_WATCH_NEXT_TYPE);
                            int aspectRatioIndex = cursor.getColumnIndex(COLUMN_ASPECT_RATIO);

                            String title = (titleIndex >= 0 && !cursor.isNull(titleIndex))
                                ? cursor.getString(titleIndex) : null;
                            if (title == null || title.isEmpty()) {
                                continue;
                            }

                            String posterUri = (posterIndex >= 0 && !cursor.isNull(posterIndex))
                                ? cursor.getString(posterIndex) : null;
                            if ((posterUri == null || posterUri.trim().isEmpty()) && thumbIndex >= 0 && !cursor.isNull(thumbIndex)) {
                                posterUri = cursor.getString(thumbIndex);
                            }

                            item.put("id", idIndex >= 0 ? cursor.getLong(idIndex) : 0);
                            item.put("title", title);
                            item.put("description", (descIndex >= 0 && !cursor.isNull(descIndex))
                                ? cursor.getString(descIndex) : null);
                            item.put("episodeTitle", (episodeTitleIndex >= 0 && !cursor.isNull(episodeTitleIndex))
                                ? cursor.getString(episodeTitleIndex) : null);
                            item.put("seasonNumber", (seasonNumberIndex >= 0 && !cursor.isNull(seasonNumberIndex))
                                ? cursor.getString(seasonNumberIndex) : null);
                            item.put("episodeNumber", (episodeNumberIndex >= 0 && !cursor.isNull(episodeNumberIndex))
                                ? cursor.getString(episodeNumberIndex) : null);
                            item.put("posterUri", posterUri);
                            item.put("packageName", (pkgIndex >= 0 && !cursor.isNull(pkgIndex))
                                ? cursor.getString(pkgIndex) : null);
                            item.put("contentId", (contentIdIndex >= 0 && !cursor.isNull(contentIdIndex))
                                ? cursor.getString(contentIdIndex) : null);
                            item.put("duration", (durationIndex >= 0 && !cursor.isNull(durationIndex))
                                ? cursor.getInt(durationIndex) : null);

                            item.put("intentUri", (intentUriIndex >= 0 && !cursor.isNull(intentUriIndex))
                                ? cursor.getString(intentUriIndex) : null);

                            item.put("watchNextType", (watchTypeIndex >= 0 && !cursor.isNull(watchTypeIndex))
                                ? cursor.getInt(watchTypeIndex) : 0);

                            item.put("aspectRatio", (aspectRatioIndex >= 0 && !cursor.isNull(aspectRatioIndex))
                                ? cursor.getString(aspectRatioIndex) : null);

                            if (lastEngIndex >= 0 && !cursor.isNull(lastEngIndex)) {
                                item.put("lastEngagementDate", cursor.getLong(lastEngIndex));
                            }

                            int posIndex=cursor.getColumnIndex(TvContract.WatchNextPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS);
                            long duration=durationIndex>=0 ? cursor.getLong(durationIndex) : 0;
                            long position=posIndex>=0 ? cursor.getLong(posIndex) : 0;
                            item.put("progressPercent",duration>0?(int)Math.min(100,Math.max(0,100.0*position/duration)):0);

                            items.add(item);
                            count++;
                        } catch (Exception rowEx) {
                            android.util.Log.w("MainActivity", "Error parsing Watch Next row", rowEx);
                        }
                    } while (cursor.moveToNext() && count < fetchLimit);
                }
            }
        } catch (SecurityException e) {
            android.util.Log.w("MainActivity", "SecurityException when querying Watch Next: " + e.getMessage());
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Error querying Watch Next", e);
        }

        android.util.Log.d("MainActivity", "getWatchNextItems: total retrieved = " + items.size() + ", limit = " + limit);
        return items.subList(0, Math.min(items.size(), limit));
    }

    private byte[] loadContentUriImage(String contentUri) {
        
        try {
            android.net.Uri uri = android.net.Uri.parse(contentUri);
            

            try (java.io.InputStream inputStream = getContentResolver().openInputStream(uri)) {
                if (inputStream != null) {
                    java.io.ByteArrayOutputStream byteArrayOutputStream = new java.io.ByteArrayOutputStream();
                    byte[] buffer = new byte[8192];  // Increased buffer size
                    int length;
                    while ((length = inputStream.read(buffer)) != -1) {
                        if (byteArrayOutputStream.size()+length > 16777216) return new byte[0];
                        byteArrayOutputStream.write(buffer, 0, length);
                    }
                    byte[] result = byteArrayOutputStream.toByteArray();
                    android.util.Log.d("MainActivity", "Loaded " + result.length + " bytes from content URI");
                    return result;
                } else {
                    android.util.Log.w("MainActivity", "openInputStream returned null for: " + contentUri);
                }
            }
        } catch (SecurityException e) {
            android.util.Log.w("MainActivity", "SecurityException loading content URI: " + e.getMessage());
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Error loading content URI image: " + contentUri, e);
        }
        android.util.Log.w("MainActivity", "Returning empty byte array for: " + contentUri);
        return new byte[0];
    }

    private static byte[] downloadImage(String url) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                return new byte[0];
            }
            try (InputStream inputStream = connection.getInputStream()) {
                ByteArrayOutputStream stream = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int length;
                while ((length = inputStream.read(buffer)) != -1) {
                    if (stream.size()+length > 16777216) return new byte[0];
                    stream.write(buffer, 0, length);
                }
                return stream.toByteArray();
            }
        } catch (IOException | IllegalArgumentException e) {
            android.util.Log.w("MainActivity", "Could not download Watch Next image: " + e.getMessage());
            return new byte[0];
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

        private final ExecutorService data = Executors.newSingleThreadExecutor(BackgroundWorkers.factory("layout"));
    private final ExecutorService walls = Executors.newSingleThreadExecutor(BackgroundWorkers.factory("wallpaper"));
    // Diagnostic delivery must never delay cached playback or provider refresh.
    private final ExecutorService wallReports = new java.util.concurrent.ThreadPoolExecutor(
        1,1,0L,TimeUnit.MILLISECONDS,new java.util.concurrent.ArrayBlockingQueue<>(1),
        BackgroundWorkers.factory("reports"),new java.util.concurrent.ThreadPoolExecutor.DiscardOldestPolicy());
    private final ExecutorService watchWork = Executors.newSingleThreadExecutor(BackgroundWorkers.factory("watch"));
    private final Handler ui = new Handler(Looper.getMainLooper());
    private SharedPreferences legacy,prefs;
    private NativeAppearance appearance;
    private NativeLayout layout;
    private NativeLayout.Snapshot snapshot;
    private NativeArtwork artwork;
    private ResourcePolicy.Profile profile;
    private final CodecModePolicy codecMode=new CodecModePolicy();
    private String displayedPosterUri;
    private final ResourcePolicy resourcePolicy=new ResourcePolicy();
    private boolean deferredWatchForce;
    private FrameLayout root;
    private View shade;
    private GradientDrawable fallbackGradient;
    private boolean videoVisible,groupsRenderDeferred,watchRenderDeferred;
    private LinearLayout body,bar,home,watchArea,groupsArea;
    private ScrollView scroll;
    private TextClock clock,date;
    private TextView network,usage,menu,headerBrand;
    private ImageView headerLogo;
    private boolean wallpaperOnly, wakeTouch;
    private String wallpaperFocus="";
    private int previousDescendantFocusability;
    private final HomeIdlePolicy.WakeKeys wallpaperWakeKeys=new HomeIdlePolicy.WakeKeys();
    private final Runnable wallpaperIdle=()->{if(canEnterWallpaperOnly())enterWallpaperOnly();};
    private ImageView poster,heroImage;
    private TextView heroTitle,heroDetail,heroDescription;
    private VideoView video; // Other plugin/local media retain the established path.
    private HardwareWallpaperPlayer hardwareVideo;
    private int providerFallback,activeFallback,hardwareGeneration;
    private long lastRecoveryFetch=-60000L,lastHealthSample,lastPlayingReport;
    private static final long RECOVERY_FETCH_INTERVAL_MS=30000L;
    private final Runnable playbackSample=this::samplePlayback;
    private int playbackSamples;
    private File docs;
    private volatile boolean foreground,closed;
    private boolean busy,pending,dirty=true,watchBusy,watchPending;
    private volatile int revision,generation,watchGeneration,foregroundEpoch;
    private final ForegroundPolicy foregroundPolicy=new ForegroundPolicy();
    private int width;
    private String focused="",activeUri,wallKey="";
    private int providerRetry;
    private boolean providerPending;
    private List<Map<String,Object>> displayedNext=Collections.emptyList();
    private List<Map<String,Object>> rawNext=Collections.emptyList();
    private long lastWatch;
    private final Runnable poll=()->wallpaper(true);
    private final Runnable watchPoll=()->refreshWatch(true);
    private final Runnable usagePoll=()->updateStatus();
    private final Runnable heroUpdate=this::updateHeroNow;
    private Map<String,Object> heroItem;
    private final Map<String,View> focusViews=new HashMap<>();
    private final Set<String> pendingAppArtwork=new HashSet<>();
    private boolean packageLayoutDirty, artworkCheckBusy, artworkCheckPending;
    private final Runnable appArtworkCheck=this::checkAppArtwork;
    private LauncherApps launcherApps;
    private final LauncherApps.Callback appChanges=new LauncherApps.Callback(){
        @Override public void onPackageAdded(String pkg,android.os.UserHandle user){queuePackageChange(pkg);}
        @Override public void onPackageRemoved(String pkg,android.os.UserHandle user){queuePackageChange(pkg);}
        @Override public void onPackageChanged(String pkg,android.os.UserHandle user){queuePackageChange(pkg);}
        @Override public void onPackagesAvailable(String[] pkgs,android.os.UserHandle user,boolean replacing){for(String pkg:pkgs)queuePackageChange(pkg);}
        @Override public void onPackagesUnavailable(String[] pkgs,android.os.UserHandle user,boolean replacing){for(String pkg:pkgs)queuePackageChange(pkg);}
    };
    private final BroadcastReceiver packages=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            if(i.getData()!=null)queuePackageChange(i.getData().getSchemeSpecificPart());
        }
    };
    private void queuePackageChange(String pkg){
        if(closed||pkg==null||pkg.isEmpty())return;
        // Installing/updating apps can temporarily steal decoder resources.
        // Keep the surface attached and avoid performance-driven downgrades.
        videoWatchdog.pressure(android.os.SystemClock.elapsedRealtime(),30000L);
        pendingAppArtwork.add("app:"+pkg);
        dirty=true;packageLayoutDirty=true;
        // Component aliases may be enabled and disabled in separate calls on older Fire OS.
        holdNonessential(ResourcePolicy.PACKAGE_QUIET_MS);
        scheduleArtworkCheck(300);
    }
    private long quietRemaining(){return resourcePolicy.remaining(android.os.SystemClock.elapsedRealtime());}
    private void holdNonessential(long duration){
        resourcePolicy.hold(android.os.SystemClock.elapsedRealtime(),duration);
        if(artwork!=null)artwork.hold(duration);
    }
    private void scheduleArtworkCheck(long delay){
        if(closed||!foreground||wallpaperOnly)return;
        ui.removeCallbacks(appArtworkCheck);
        ui.postDelayed(appArtworkCheck,Math.max(delay,quietRemaining()));
    }
    private void checkAppArtwork(){
        if(closed||!foreground||wallpaperOnly||artwork==null)return;
        if(quietRemaining()>0){scheduleArtworkCheck(0);return;}
        if(packageLayoutDirty){packageLayoutDirty=false;reload();}
        for(String key:pendingAppArtwork)artwork.invalidate(key);
        pendingAppArtwork.clear();
        artwork.retryAppFailures();
        if(artworkCheckBusy){artworkCheckPending=true;return;}
        // Only metadata for artwork already decoded is checked; newly visible tiles
        // resolve on their first decode. Never decode all bitmaps on every Home press.
        Map<String,AppArtworkPolicy.Stamp> previous=artwork.appStamps();
        if(previous.isEmpty())return;
        artworkCheckBusy=true;int ticket=foregroundEpoch;
        data.execute(()->{
            Map<String,AppArtworkPolicy.Stamp> changed=new HashMap<>();
            PackageManager pm=getPackageManager();
            for(var entry:previous.entrySet()){
                if(!foreground||foregroundEpoch!=ticket)break;
                NativeAppArtwork.Source current=NativeAppArtwork.resolve(pm,entry.getKey().substring(4));
                if(AppArtworkPolicy.changed(entry.getValue(),current==null?null:current.stamp()))
                    changed.put(entry.getKey(),entry.getValue());
            }
            ui.post(()->{
                artworkCheckBusy=false;if(closed)return;
                if(foreground&&foregroundEpoch==ticket)changed.forEach(artwork::invalidateIfCurrent);
                else artworkCheckPending=true;
                if(artworkCheckPending){artworkCheckPending=false;scheduleArtworkCheck(0);}
            });
        });
    }
    private void refreshAllAppArtwork(){
        for(String key:artwork.appKeys())artwork.invalidate(key);
        toast("App artwork refresh requested");
    }
    private final BroadcastReceiver statusChanged=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            String action=i.getAction();
            if(Intent.ACTION_SCREEN_OFF.equals(action)||Intent.ACTION_SCREEN_ON.equals(action)){
                foregroundPolicy.interactive=Intent.ACTION_SCREEN_ON.equals(action);reconcileForeground("screen");
            }else if(foreground)updateStatus();
        }
    };
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private boolean flag(String k,boolean d){return prefs.getBoolean(k,legacy.getBoolean("flutter."+k,d));}
    private String setting(String k){return prefs.getString(k,legacy.getString("flutter."+k,""));}
    private String value(String k,String d){return prefs.getString(k,legacy.getString("flutter."+k,d));}
    private int number(String k,int d) {
        Object stored=prefs.getAll().get(k);
        if(stored==null)stored=legacy.getAll().get("flutter."+k);
        return stored instanceof Number n?n.intValue():d;
    }
    private void toast(String t){Toast.makeText(this,t,Toast.LENGTH_SHORT).show();}
    private LinearLayout line(boolean horizontal){
        LinearLayout l=new LinearLayout(this);l.setOrientation(horizontal?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        l.setGravity(horizontal?Gravity.CENTER_VERTICAL:Gravity.TOP);
        l.setClipChildren(false);l.setClipToPadding(false);return l;
    }
    private TextView text(String s,int size){return appearance.label(s,size,false);}
    private TextView sectionTitle(String s) {
        TextView t=appearance.label(s,17,true);t.setLetterSpacing(.015f);
        t.setShadowLayer(dp(2),0,dp(1),0xb9000000);t.setPadding(dp(6),dp(10),dp(6),dp(4));return t;
    }
    private LinearLayout.LayoutParams box(int w,int h){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w,h);
        p.setMargins(appearance.gap,appearance.gap,appearance.gap,appearance.gap);return p;
    }
    private void interactive(View v,String key,Runnable click,Runnable onFocus) {
        v.setFocusable(true);v.setClickable(true);
        v.setSoundEffectsEnabled(flag("app_key_click_enabled",true));
        appearance.card(v,false);
        v.setOnClickListener(x->click.run());
        v.setOnFocusChangeListener((x,on)->{
            appearance.focus(x,on);
            if(on){
                focused=key;updateHeaderVisibility();
                if(onFocus!=null)onFocus.run();
                artwork.request();
            }
        });
        focusViews.put(key,v);
    }
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        prefs=getSharedPreferences("native_home",0);
        legacy=getSharedPreferences("FlutterSharedPreferences",0);
        docs=getDir("flutter",0);layout=new NativeLayout(this,prefs,docs);
        // Previous native-mode preferences and legacy provider selection stay readable.
        // Ignore any old request to start the retired Classic activity.
        if(prefs.contains("classic"))prefs.edit().remove("classic").apply();
        appearance=new NativeAppearance(this,prefs,legacy);
        width=getResources().getDisplayMetrics().widthPixels;
        root=new FrameLayout(this);
        backgroundGradient();
        poster=new ImageView(this);poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
        poster.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(poster,-1,-1);
        shade=new View(this);shade.setBackground(appearance.shade());root.addView(shade,-1,-1);
        body=line(false);body.setPadding(dp(26),dp(12),dp(26),0);
        bar=line(true);bar.setMinimumHeight(dp(40));
        body.addView(bar,-1,-2);
        scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);scroll.setClipChildren(false);
        scroll.setFillViewport(false);
        home=line(false);home.setPadding(0,dp(6),0,dp(32));
        watchArea=line(false);groupsArea=line(false);
        home.addView(watchArea,-1,-2);home.addView(groupsArea,-1,-2);
        scroll.addView(home,-1,-2);body.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        root.addView(body,-1,-1);setContentView(root);
        android.app.ActivityManager am=(android.app.ActivityManager)getSystemService(ACTIVITY_SERVICE);
        profile=ResourcePolicy.profile(Build.MODEL,am!=null&&am.isLowRamDevice());
        Log.i("PowerLauncher","Resource profile: "+profile.name());
        artwork=new NativeArtwork(home,this::decodeArtwork,profile);
        root.addOnLayoutChangeListener((v,l,t,r,bottom,ol,ot,or,ob)->artwork.request());
        home.getViewTreeObserver().addOnScrollChangedListener(()->artwork.request());
        createHeader();
        IntentFilter changes=new IntentFilter();
        changes.addAction(Intent.ACTION_PACKAGE_ADDED);changes.addAction(Intent.ACTION_PACKAGE_REMOVED);
        changes.addAction(Intent.ACTION_PACKAGE_CHANGED);changes.addDataScheme("package");
        registerReceiver(packages,changes);
        try{
            launcherApps=(LauncherApps)getSystemService(LAUNCHER_APPS_SERVICE);
            if(launcherApps!=null)launcherApps.registerCallback(appChanges,ui);
        }catch(RuntimeException e){launcherApps=null;Log.w("PowerLauncher","Package callback unavailable; using broadcasts and Home checks",e);}
        IntentFilter status=new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION);
        status.addAction(Intent.ACTION_SCREEN_OFF);status.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(statusChanged,status);
    }
    private void createHeader(){
        bar.removeAllViews();
        ImageView logo=new ImageView(this);headerLogo=logo;logo.setImageResource(R.mipmap.ic_launcher);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        bar.addView(logo,dp(38),dp(35));
        TextView brand=appearance.label("PowerLauncher",22,true);headerBrand=brand;brand.setLetterSpacing(.005f);
        brand.setPadding(dp(6),0,0,0);
        bar.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        network=text("",13);usage=text("",12);
        bar.addView(network);bar.addView(usage);
        date=new TextClock(this);clock=new TextClock(this);
        for(TextClock c:new TextClock[]{date,clock}){
            c.setTextColor(0xffe6eefc);c.setTextSize(c==clock?20:13);
            c.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            c.setPadding(dp(9),0,dp(10),0);
            c.setIncludeFontPadding(false);
        }
        String datePattern=value("date_format","EEE, MMM d");
        String timePattern=value("time_format",android.text.format.DateFormat.is24HourFormat(this)?"HH:mm":"h:mm a");
        date.setFormat12Hour(datePattern);date.setFormat24Hour(datePattern);
        clock.setFormat12Hour(timePattern);clock.setFormat24Hour(timePattern);
        date.setVisibility(flag("show_date_in_status_bar",false)?View.VISIBLE:View.GONE);
        clock.setVisibility(flag("show_time_in_status_bar",true)?View.VISIBLE:View.GONE);
        bar.addView(date);bar.addView(clock);
        menu=appearance.label("Settings",14,true);
        menu.setPadding(dp(13),dp(9),dp(13),dp(9));
        interactive(menu,"menu",this::settings,null);
        bar.addView(menu,box(-2,-2));
        updateStatus();
    }
    private void updateHeaderVisibility(){
        if(bar==null)return;
        boolean hide=!wallpaperOnly&&flag("hide_status_bar_in_grid",false)&&focused.startsWith("app.");
        // Keep Settings reachable, even when the status area is hidden.
        network.setVisibility(!hide&&flag("show_network_indicator_in_status_bar",true)?View.VISIBLE:View.GONE);
        usage.setVisibility(!hide&&flag("show_wifi_widget_in_status_bar",false)?View.VISIBLE:View.GONE);
        date.setVisibility(!hide&&flag("show_date_in_status_bar",false)?View.VISIBLE:View.GONE);
        clock.setVisibility(!hide&&flag("show_time_in_status_bar",true)?View.VISIBLE:View.GONE);
    }
    private void updateStatus(){
        if(closed||network==null)return;
        ui.removeCallbacks(usagePoll);
        try{
            ConnectivityManager cm=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
            NetworkCapabilities caps=cm.getNetworkCapabilities(cm.getActiveNetwork());
            String status=caps==null?"Offline":caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)?"Wi-Fi":caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)?"Ethernet":"Connected";
            if(!status.contentEquals(network.getText()))network.setText(status);
        }catch(RuntimeException e){network.setText("");}
        updateHeaderVisibility();
        if(!foreground||!flag("show_wifi_widget_in_status_bar",false))return;
        TextView target=usage;
        String period=value("wifi_usage_period","daily");
        int ticket=foregroundEpoch;
        watchWork.execute(()->{
            if(!foreground||foregroundEpoch!=ticket)return;
            String result="Usage unavailable";
            try{
                AppOpsManager ops=(AppOpsManager)getSystemService(APP_OPS_SERVICE);
                if(ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,android.os.Process.myUid(),getPackageName())==AppOpsManager.MODE_ALLOWED){
                    Calendar start=Calendar.getInstance();
                    if("weekly".equals(period))start.set(Calendar.DAY_OF_WEEK,start.getFirstDayOfWeek());
                    if("monthly".equals(period))start.set(Calendar.DAY_OF_MONTH,1);
                    start.set(Calendar.HOUR_OF_DAY,0);start.set(Calendar.MINUTE,0);start.set(Calendar.SECOND,0);start.set(Calendar.MILLISECOND,0);
                    NetworkStatsManager nm=(NetworkStatsManager)getSystemService(NETWORK_STATS_SERVICE);
                    NetworkStats.Bucket bucket=nm.querySummaryForDevice(ConnectivityManager.TYPE_WIFI,"",start.getTimeInMillis(),System.currentTimeMillis());
                    result=android.text.format.Formatter.formatShortFileSize(this,bucket.getRxBytes()+bucket.getTxBytes())+"  "+("weekly".equals(period)?"week":"monthly".equals(period)?"month":"today");
                }else result="Usage access needed";
            }catch(Exception ignored){}
            String message=result;ui.post(()->{if(foreground&&foregroundEpoch==ticket&&usage==target&&!message.contentEquals(target.getText()))target.setText(message);});
        });
        ui.postDelayed(usagePoll,300000);
    }
    @Override protected void onResume(){
        super.onResume();if(isFinishing()||root==null)return;
        foregroundPolicy.resumed=true;foregroundPolicy.focused=hasWindowFocus();
        android.os.PowerManager power=(android.os.PowerManager)getSystemService(POWER_SERVICE);
        foregroundPolicy.interactive=power==null||power.isInteractive();
        reconcileForeground("resume");
    }
    private void reconcileForeground(String reason){
        if(root==null||artwork==null||closed)return;
        boolean allow=foregroundPolicy.allowsWork()&&!isFinishing();
        if(allow==foreground)return;
        if(!allow){suspendForeground(reason);return;}
        foreground=true;foregroundEpoch++;
        Log.i("PowerLauncher","Foreground resources active: "+reason);
        exitWallpaperOnly();videoWatchdog.resetBudget();artwork.active(true);updateStatus();
        videoWatchdog.pressure(android.os.SystemClock.elapsedRealtime(),20000L);
        scheduleWallpaperIdle();
        WallpaperRefreshReceiver.setListener(()->{
            if(foreground&&WallpaperRefreshReceiver.consumePending(this))refreshPreferredWallpaper();
        });
        boolean refresh=WallpaperRefreshReceiver.consumePending(this);
        if(refresh)refreshPreferredWallpaper();
        else {
            // Do not wait for HA, image decoding or the provider worker when the
            // previous verified local media is still the selected wallpaper.
            resumeCachedVideo();
            wallpaper(pending||providerPending||poster.getDrawable()==null||System.currentTimeMillis()-prefs.getLong("lastFetch",0)>1800000);
        }
        if(snapshot==null||(dirty&&quietRemaining()==0)){packageLayoutDirty=false;reload();}
        else if(dirty)packageLayoutDirty=true;
        scheduleArtworkCheck(0);
        refreshWatch(false);
    }
    private void suspendForeground(String reason){
        if(!foreground)return;
        foreground=false;foregroundEpoch++;revision++;generation++;watchGeneration++;
        if(busy)pending=true;
        if(watchBusy)watchPending=true;
        ui.removeCallbacks(wallpaperIdle);wallpaperWakeKeys.clear();wakeTouch=false;
        ui.removeCallbacks(poll);ui.removeCallbacks(watchPoll);ui.removeCallbacks(heroUpdate);ui.removeCallbacks(usagePoll);
        ui.removeCallbacks(appArtworkCheck);
        if(artwork!=null)artwork.active(false);
        WallpaperRefreshReceiver.setListener(null);
        if(root!=null)stopVideo();
        Log.i("PowerLauncher","Foreground resources suspended: "+reason+"; video references cleared="+(hardwareVideo==null&&video==null));
    }
    @Override protected void onPause(){
        foregroundPolicy.resumed=false;reconcileForeground("pause");super.onPause();
    }
    @Override protected void onStop(){
        foregroundPolicy.resumed=false;reconcileForeground("stop");
        if(artwork!=null)artwork.trimInactive();super.onStop();
    }
    @Override public void onTopResumedActivityChanged(boolean top){
        super.onTopResumedActivityChanged(top);
        foregroundPolicy.top=top;reconcileForeground("top-resumed="+top);
    }
    @Override protected void onDestroy(){
        suspendForeground("destroy");closed=true;ui.removeCallbacks(wallpaperIdle);generation++;watchGeneration++;if(root!=null)stopVideo();
        if(root!=null){unregisterReceiver(packages);unregisterReceiver(statusChanged);}
        if(launcherApps!=null)try{launcherApps.unregisterCallback(appChanges);}catch(RuntimeException ignored){}
        ui.removeCallbacks(appArtworkCheck);
        if(artwork!=null)artwork.close();data.shutdownNow();walls.shutdownNow();wallReports.shutdownNow();watchWork.shutdownNow();
        super.onDestroy();
    }
    @Override public void onTrimMemory(int level){
        super.onTrimMemory(level);
        if(level>=android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW&&artwork!=null){
            long duration=level==android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL
                ?ResourcePolicy.CRITICAL_QUIET_MS:ResourcePolicy.MEMORY_QUIET_MS;
            holdNonessential(duration);artwork.trim(duration);
        }
        if(root!=null&&level==android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL){
            // The artwork cache and offscreen images have already been trimmed.
            // A memory hint does not establish that the foreground decoder has
            // stopped. Keep its surface and let the frame watchdog handle a real stall.
            videoWatchdog.pressure(android.os.SystemClock.elapsedRealtime(),30000L);
            if(hardwareVideo!=null&&foreground)Log.w("PowerLauncher","Critical memory pressure; retaining foreground video");
            else if(!foreground&&(hardwareVideo!=null||video!=null))stopVideo();
            // A pending cached retry stays armed.
        }
    }
    // Wallpaper-only mode changes only foreground chrome; the wallpaper surface stays attached.
    private boolean canEnterWallpaperOnly(){
        return HomeIdlePolicy.canArm(foreground&&!closed,hasWindowFocus(),wallpaperOnly,number("wallpaper_idle_seconds",30));
    }
    private void scheduleWallpaperIdle(){
        ui.removeCallbacks(wallpaperIdle);
        if(root!=null&&canEnterWallpaperOnly())
            ui.postDelayed(wallpaperIdle,HomeIdlePolicy.delayMillis(number("wallpaper_idle_seconds",30)));
    }
    private void enterWallpaperOnly(){
        if(wallpaperOnly||!foreground||closed||!hasWindowFocus()||body==null)return;
        ui.removeCallbacks(wallpaperIdle);
        wallpaperOnly=true;wallpaperFocus=focused;
        // No hidden grid work while the video and status bar are on screen.
        ui.removeCallbacks(appArtworkCheck);ui.removeCallbacks(watchPoll);ui.removeCallbacks(heroUpdate);
        artwork.active(false);
        previousDescendantFocusability=body.getDescendantFocusability();
        body.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        body.setFocusableInTouchMode(true);body.requestFocus();
        scroll.setVisibility(View.INVISIBLE);
        headerLogo.setVisibility(View.INVISIBLE);headerBrand.setVisibility(View.INVISIBLE);
        menu.setVisibility(View.GONE);shade.setVisibility(View.INVISIBLE);
        updateHeaderVisibility();
    }
    private void exitWallpaperOnly(){
        if(!wallpaperOnly)return;
        wallpaperOnly=false;
        scroll.setVisibility(View.VISIBLE);
        headerLogo.setVisibility(View.VISIBLE);headerBrand.setVisibility(View.VISIBLE);
        menu.setVisibility(View.VISIBLE);shade.setVisibility(View.VISIBLE);
        body.setDescendantFocusability(previousDescendantFocusability);
        body.setFocusableInTouchMode(false);body.setFocusable(false);
        View restore=focusViews.get(wallpaperFocus);
        if(restore==null||!restore.isShown()||!restore.requestFocus())homeTop();
        updateHeaderVisibility();artwork.active(foreground);
        if(groupsRenderDeferred){groupsRenderDeferred=false;renderGroups();}
        if(watchRenderDeferred){watchRenderDeferred=false;renderWatch(true);}
        updateHeroNow();
        scheduleArtworkCheck(0);refreshWatch(false);
        scheduleWallpaperIdle();
    }
    @Override public void onWindowFocusChanged(boolean hasFocus){
        super.onWindowFocusChanged(hasFocus);
        foregroundPolicy.focused=hasFocus;reconcileForeground("window-focus="+hasFocus);
    }
    private boolean wallpaperNavigationKey(int key){
        return switch(key){
            case KeyEvent.KEYCODE_DPAD_UP,KeyEvent.KEYCODE_DPAD_DOWN,KeyEvent.KEYCODE_DPAD_LEFT,
                KeyEvent.KEYCODE_DPAD_RIGHT,KeyEvent.KEYCODE_DPAD_CENTER,KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_NUMPAD_ENTER,KeyEvent.KEYCODE_BUTTON_A,KeyEvent.KEYCODE_BUTTON_B,
                KeyEvent.KEYCODE_BACK,KeyEvent.KEYCODE_HOME,KeyEvent.KEYCODE_MENU,
                KeyEvent.KEYCODE_ESCAPE,KeyEvent.KEYCODE_TAB->true;
            default->false;
        };
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        int key=e.getKeyCode();
        boolean down=e.getAction()==KeyEvent.ACTION_DOWN,up=e.getAction()==KeyEvent.ACTION_UP;
        if(down&&hardwareVideo!=null&&wallpaperNavigationKey(key))hardwareVideo.navigation(android.os.SystemClock.uptimeMillis()-e.getEventTime());
        if(wallpaperWakeKeys.consume(key,down,up,e.getRepeatCount(),wallpaperOnly&&wallpaperNavigationKey(key))){
            if(wallpaperOnly)exitWallpaperOnly();
            scheduleWallpaperIdle();
            return true;
        }
        if(down||up)scheduleWallpaperIdle();
        return super.dispatchKeyEvent(e);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
            wakeTouch=wallpaperOnly;
            if(wakeTouch)exitWallpaperOnly();
        }
        if(wakeTouch){
            if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL)wakeTouch=false;
            scheduleWallpaperIdle();return true;
        }
        scheduleWallpaperIdle();return super.dispatchTouchEvent(e);
    }
    @Override public void onBackPressed(){
        if(wallpaperOnly){exitWallpaperOnly();return;}
        String action=value("back_button_action","WALLPAPER");
        if(action.isEmpty()||"WALLPAPER".equals(action)){enterWallpaperOnly();return;}
        if("CLOCK".equals(action)||"SCREENSAVER".equals(action)){
            try{startActivity(new Intent("android.intent.action.MAIN").setClassName("com.android.systemui","com.android.systemui.Somnambulator"));return;}
            catch(Exception ignored){toast("Screensaver is unavailable on this TV");}
        }
        homeTop();
    }
    private void homeTop(){
        if(scroll==null)return;
        scroll.smoothScrollTo(0,0);View first=null;
        for(View v:focusViews.values())if(v.isFocused()){first=v;break;}
        if(first==menu)return;
        if(watchArea.getVisibility()==View.VISIBLE&&watchArea.requestFocus(View.FOCUS_FORWARD))return;
        if(!groupsArea.requestFocus(View.FOCUS_FORWARD))menu.requestFocus();
    }
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);if(wallpaperOnly)exitWallpaperOnly();else homeTop();scheduleWallpaperIdle();scheduleArtworkCheck(0);}
    @Override public boolean onKeyDown(int key,KeyEvent e){
        if(key==KeyEvent.KEYCODE_MENU){if(e.getRepeatCount()==0)settings();return true;}
        return super.onKeyDown(key,e);
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] result){
        super.onRequestPermissionsResult(request,permissions,result);
        if(request==REQUEST_CODE_READ_TV_LISTINGS)refreshWatch(true);
    }
    private void open(Intent i){
        try{if(i==null)throw new ActivityNotFoundException();startActivity(i);}
        catch(Exception e){toast("Unavailable on this TV");}
    }
    private void launch(String pkg){
        PackageManager pm=getPackageManager();Intent i=pm.getLeanbackLaunchIntentForPackage(pkg);
        if(i==null)i=pm.getLaunchIntentForPackage(pkg);
        if(i!=null){
            prefs.edit().putLong("used."+pkg,System.currentTimeMillis()).apply();
            if(snapshot!=null&&snapshot.groups().stream().anyMatch(g->g.sort==2))dirty=true;
        }
        open(i);
    }
    private void showMenu(String title,String[] items,java.util.function.IntConsumer action){
        new AlertDialog.Builder(this).setTitle(title).setItems(items,(d,n)->action.accept(n)).setNegativeButton("Back",null).show();
    }
    private void choose(String title,String[] names,int selected,java.util.function.IntConsumer action){
        new AlertDialog.Builder(this).setTitle(title).setSingleChoiceItems(names,selected,(d,n)->{d.dismiss();action.accept(n);})
            .setNegativeButton("Cancel",null).show();
    }
    private void toggle(String name,String key,boolean fallback,Runnable change){
        prefs.edit().putBoolean(key,!flag(key,fallback)).apply();change.run();
    }
    private String checked(String name,boolean on){return (on?"✓  ":"     ")+name;}
    private String installedVersion(){
        try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception e){return "Beta";}
    }
    private void settings(){
        showMenu("PowerLauncher Settings",new String[]{
            "Appearance & focus","Home layout & categories","Watch Next","Wallpaper & PowerBackdrop",
            "Status bar & clock","Remote & screensaver","System settings","About","App artwork"
        },n->{switch(n){
            case 0->appearanceSettings();
            case 1->layoutSettings();
            case 2->watchSettings();
            case 3->wallpaperSettings();
            case 4->statusSettings();
            case 5->remoteSettings();
            case 6->open(new Intent(Settings.ACTION_SETTINGS));
            case 7->new AlertDialog.Builder(this).setTitle("PowerLauncher").setMessage(
                "Native Home • "+installedVersion()+"\nAndroid Views, no live blur.\n" +
                "PowerBackdrop refresh and existing app layouts are retained.\n" +
                "Native Android app. Update through Home Assistant or GitHub.\nhttps://github.com/The-Power-0/PowerLauncher")
                .setPositiveButton("Close",null).show();
            case 8->new AlertDialog.Builder(this).setTitle("Dynamic App Artwork")
                .setMessage("Home automatically follows the current app icon or TV banner. Custom artwork always takes priority.")
                .setPositiveButton("Refresh all app artwork",(d,n2)->refreshAllAppArtwork())
                .setNegativeButton("Back",null).show();
        }});
    }
    private void refreshAppearance(){
        appearance=new NativeAppearance(this,prefs,legacy);
        shade.setBackground(appearance.shade());
        String key=focused;
        createHeader();renderGroups();renderWatch(true);
        home.post(()->{View v=focusViews.get(key);if(v!=null)v.requestFocus();else menu.requestFocus();artwork.request();});
    }
    private void appearanceSettings(){
        showMenu("Appearance & focus",new String[]{
            "Card style","Wallpaper dimming","Accent color","Focus border thickness",
            checked("Focus border",flag("show_focus_borders",true)),checked("Focus animation",flag("app_highlight_animation_enabled",true)),
            checked("App names",flag("show_app_names_below_icons",true)),checked("Category titles",flag("show_category_titles",true)),
            checked("Dark favorites dock",flag("dock_dark_background",false)), "Restore appearance defaults"
        },n->{switch(n){
            case 0->{String[] v={"cinematic","minimal","compact"};
                choose("Card style",new String[]{"Cinematic · rounded artwork","Minimal · artwork first","Compact · smaller gaps"},Arrays.asList(v).indexOf(value("native_style","cinematic")),i->{prefs.edit().putString("native_style",v[i]).apply();refreshAppearance();});}
            case 1->{String[] v={"clear","balanced","dark"};
                choose("Wallpaper dimming",new String[]{"Light","Balanced","Dark"},Arrays.asList(v).indexOf(value("wallpaper_shade","balanced")),i->{prefs.edit().putString("wallpaper_shade",v[i]).apply();refreshAppearance();});}
            case 2->{String[] values={"65D8FF","2979FF","7C4DFF","F052EF","FFFFFF","FF1744","FFB300","00C853","00BFA5"};
                choose("Accent color",new String[]{"Power cyan","Blue","Violet","Magenta","White","Red","Amber","Green","Teal"},Arrays.asList(values).indexOf(value("accent_color","65D8FF")),i->{prefs.edit().putString("accent_color",values[i]).apply();refreshAppearance();});}
            case 3->choose("Focus border",new String[]{"Thin","Medium","Bold"},Math.max(0,Math.min(2,number("focus_border_thickness",2)-1)),i->{prefs.edit().putInt("focus_border_thickness",i+1).apply();refreshAppearance();});
            case 4->toggle("","show_focus_borders",true,this::refreshAppearance);
            case 5->toggle("","app_highlight_animation_enabled",true,this::refreshAppearance);
            case 6->toggle("","show_app_names_below_icons",true,this::refreshAppearance);
            case 7->toggle("","show_category_titles",true,this::refreshAppearance);
            case 8->toggle("","dock_dark_background",false,this::refreshAppearance);
            case 9->{SharedPreferences.Editor e=prefs.edit();
                for(String k:new String[]{"native_style","wallpaper_shade","accent_color","focus_border_thickness","show_focus_borders","app_highlight_animation_enabled","show_app_names_below_icons","show_category_titles","dock_dark_background"})e.remove(k);
                e.apply();refreshAppearance();}
        }});
    }
    private void statusSettings(){
        showMenu("Status bar & clock",new String[]{
            checked("Clock",flag("show_time_in_status_bar",true)),checked("Date",flag("show_date_in_status_bar",false)),
            checked("Connection type",flag("show_network_indicator_in_status_bar",true)),
            checked("Wi-Fi usage",flag("show_wifi_widget_in_status_bar",false)),"Wi-Fi usage period","Grant usage access","Time format","Date format",
            checked("Hide status while browsing apps",flag("hide_status_bar_in_grid",false))
        },n->{switch(n){
            case 0->toggle("","show_time_in_status_bar",true,this::refreshAppearance);
            case 1->toggle("","show_date_in_status_bar",false,this::refreshAppearance);
            case 2->toggle("","show_network_indicator_in_status_bar",true,this::refreshAppearance);
            case 3->toggle("","show_wifi_widget_in_status_bar",false,this::refreshAppearance);
            case 4->{String[] periods={"daily","weekly","monthly"};choose("Wi-Fi usage",new String[]{"Today","This week","This month"},Arrays.asList(periods).indexOf(value("wifi_usage_period","daily")),i->{prefs.edit().putString("wifi_usage_period",periods[i]).apply();updateStatus();});}
            case 5->open(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
            case 6->{String[] formats={"h:mm a","HH:mm"};choose("Clock format",new String[]{"12-hour","24-hour"},Arrays.asList(formats).indexOf(value("time_format","")),i->{prefs.edit().putString("time_format",formats[i]).apply();refreshAppearance();});}
            case 7->{String[] formats={"EEE, MMM d","EEEE d","MMM d","d MMM yyyy"};choose("Date format",new String[]{"Sat, Dec 20","Saturday 20","Dec 20","20 Dec 2026"},Arrays.asList(formats).indexOf(value("date_format","")),i->{prefs.edit().putString("date_format",formats[i]).apply();refreshAppearance();});}
            case 8->toggle("","hide_status_bar_in_grid",false,this::updateHeaderVisibility);
        }});
    }
    private void remoteSettings(){
        showMenu("Remote & screensaver",new String[]{
            checked("Remote key sound",flag("app_key_click_enabled",true)),"Back button behavior","Clock style","System screensaver settings",
            "Wallpaper-only idle timeout · "+HomeIdlePolicy.label(number("wallpaper_idle_seconds",30))
        },n->{switch(n){
            case 0->toggle("","app_key_click_enabled",true,this::refreshAppearance);
            case 1->{String[] v={"WALLPAPER","TOP","SCREENSAVER"};String current=value("back_button_action","WALLPAPER");
                if(current.isEmpty())current="WALLPAPER";if("CLOCK".equals(current))current="SCREENSAVER";
                choose("Back button",new String[]{"Wallpaper-only mode","Return to top","Start system screensaver"},Arrays.asList(v).indexOf(current),i->prefs.edit().putString("back_button_action",v[i]).apply());}
            case 2->{String[] v={"minimal","bold","retro","elegant","neon","pixel","digital"};choose("Clock style",new String[]{"Minimal","Bold","Retro","Elegant","Neon","Pixel","Digital"},Arrays.asList(v).indexOf(value("screensaver_clock_style","minimal")),i->prefs.edit().putString("screensaver_clock_style",v[i]).apply());}
            case 3->open(new Intent("android.settings.DREAM_SETTINGS"));
            case 4->choose("Wallpaper-only idle timeout",HomeIdlePolicy.labels(),HomeIdlePolicy.selected(number("wallpaper_idle_seconds",30)),i->{prefs.edit().putInt("wallpaper_idle_seconds",HomeIdlePolicy.seconds(i)).apply();scheduleWallpaperIdle();});
        }});
    }
    private void watchSettings(){
        showMenu("Watch Next",new String[]{
            checked("Show Watch Next",flag("show_watch_next_section",false)),
            checked("Big picture preview",flag("watch_next_big_picture_mode",false)),
            checked("Hide items without artwork",flag("watch_next_hide_programs_without_images",false)),
            "Maximum items","App filters","Refresh now","Grant TV listings access"
        },n->{switch(n){
            case 0->toggle("","show_watch_next_section",false,()->{if(flag("show_watch_next_section",false)&&!checkWatchNextPermission())requestWatchNextPermission();refreshWatch(true);});
            case 1->toggle("","watch_next_big_picture_mode",false,()->renderWatch(true));
            case 2->toggle("","watch_next_hide_programs_without_images",false,()->renderWatch(true));
            case 3->{int[] limits={0,5,10,15,20,25,30,50};choose("Maximum items",new String[]{"All (up to 50)","5","10","15","20","25","30","50"},-1,i->{prefs.edit().putInt("watch_next_max_items",limits[i]).apply();renderWatch(true);});}
            case 4->watchFilters();
            case 5->refreshWatch(true);
            case 6->requestWatchNextPermission();
        }});
    }
    private Set<String> excludedWatch(){
        if(prefs.contains("excluded_watch"))return new HashSet<>(prefs.getStringSet("excluded_watch",Collections.emptySet()));
        // Legacy Flutter list strings are platform-encoded. Preserve them when readable;
        // unsupported encodings remain intact for Classic.
        Object legacyValue=legacy.getAll().get("flutter.watch_next_excluded_packages");
        Set<String> result=new HashSet<>();
        if(legacyValue instanceof Set<?> set)for(Object item:set)if(item instanceof String pkg)result.add(pkg);
        if(legacyValue instanceof String raw){
            int open=raw.indexOf('[');
            if(open>=0)try{org.json.JSONArray a=new org.json.JSONArray(raw.substring(open));for(int i=0;i<a.length();i++)result.add(a.getString(i));}catch(Exception ignored){}
        }
        return result;
    }
    private void watchFilters(){
        Set<String> excluded=excludedWatch();
        TreeSet<String> packages=new TreeSet<>();
        for(Map<String,Object> item:rawNext)if(item.get("packageName") instanceof String p)packages.add(p);
        if(snapshot!=null)packages.addAll(snapshot.names().keySet());
        String[] ids=packages.toArray(new String[0]);
        if(ids.length==0){toast("No apps found");return;}
        String[] names=new String[ids.length];boolean[] checked=new boolean[ids.length];
        for(int i=0;i<ids.length;i++){names[i]=snapshot==null?ids[i]:snapshot.names().getOrDefault(ids[i],ids[i]);checked[i]=!excluded.contains(ids[i]);}
        new AlertDialog.Builder(this).setTitle("Include apps in Watch Next").setMultiChoiceItems(names,checked,(d,i,on)->{
            if(on)excluded.remove(ids[i]);else excluded.add(ids[i]);
        }).setPositiveButton("Save",(d,i)->{prefs.edit().putStringSet("excluded_watch",excluded).apply();renderWatch(true);}).setNegativeButton("Cancel",null).show();
    }
    private void layoutSettings(){
        showMenu("Home layout",new String[]{"Manage categories & spacers","Create category","Add spacer","Hidden apps","Default columns (all categories)","Restore removed categories"},n->{switch(n){
            case 0->groupList();
            case 1->createCategory(null);
            case 2->{String id="native-spacer."+UUID.randomUUID();Set<String> ids=new HashSet<>(prefs.getStringSet("spacers",Collections.emptySet()));ids.add(id);prefs.edit().putStringSet("spacers",ids).apply();reload();}
            case 3->hiddenApps();
            case 5->{SharedPreferences.Editor e=prefs.edit();for(String k:prefs.getAll().keySet())if(k.startsWith("deleted."))e.remove(k);e.apply();reload();}
            case 4->choose("Default columns",new String[]{"4","5","6","7","8"},number("columns",6)-4,i->{prefs.edit().putInt("columns",i+4).apply();reload();});
        }});
    }
    private void groupList(){
        if(snapshot==null)return;
        List<NativeLayout.Group> groups=snapshot.groups();
        String[] titles=groups.stream().map(g->g.spacer>0?"Spacer · "+g.spacer+" dp":g.title+(g.dock?" · Dock":"")+" ("+g.apps.size()+")").toArray(String[]::new);
        showMenu("Categories & spacers",titles,i->manageGroup(groups.get(i)));
    }
    private void renameGroup(NativeLayout.Group g){
        EditText input=new EditText(this);input.setSingleLine(true);input.setText(g.title);input.setSelectAllOnFocus(true);
        new AlertDialog.Builder(this).setTitle("Category name").setView(input).setPositiveButton("Save",(d,i)->{
            String name=input.getText().toString().trim();if(!name.isEmpty()&&name.length()<=48){prefs.edit().putString("title."+g.id,name).apply();reload();}
        }).setNegativeButton("Cancel",null).show();
    }
    private void reorderGroup(NativeLayout.Group g,int direction){
        List<String> ids=new ArrayList<>();
        for(NativeLayout.Group item:snapshot.groups())ids.add(item.id);
        int from=ids.indexOf(g.id),to=from+direction;
        if(from<0||to<0||to>=ids.size())return;
        Collections.swap(ids,from,to);
        prefs.edit().putString("section_order",new org.json.JSONArray(ids).toString()).apply();reload();
    }
    private void manageGroup(NativeLayout.Group g){
        if(g.spacer>0){showMenu("Spacer",new String[]{"Height","Move up","Move down","Remove"},i->{switch(i){
            case 0->choose("Spacer height",new String[]{"8","16","24","40","64","96"},-1,n->{int[] heights={8,16,24,40,64,96};prefs.edit().putInt("height."+g.id,heights[n]).apply();reload();});
            case 1->reorderGroup(g,-1);
            case 2->reorderGroup(g,1);
            case 3->removeGroup(g);
        }});return;}
        showMenu(g.title,new String[]{"Rename","Edit apps","Layout: "+(g.horizontal?"Row":"Grid"),"Columns / tiles per screen","Row height","Sorting",
            checked("Favorites dock",g.dock),"Move up","Move down","Remove category","Reset native category edits"},i->{switch(i){
            case 0->renameGroup(g);
            case 1->groupMembers(g);
            case 2->{prefs.edit().putBoolean("row."+g.id,!g.horizontal).apply();reload();}
            case 3->choose("Columns",new String[]{"3","4","5","6","7","8","9","10"},g.columns-3,n->{prefs.edit().putInt("columns."+g.id,n+3).apply();reload();});
            case 4->{int[] heights={72,90,110,130,150};choose("Row height",new String[]{"72","90","110","130","150"},-1,n->{prefs.edit().putInt("height."+g.id,heights[n]).apply();reload();});}
            case 5->choose("Sorting",new String[]{"Manual","Alphabetical","Recently used"},g.sort,n->{prefs.edit().putInt("sort."+g.id,n).apply();reload();});
            case 6->{prefs.edit().putBoolean("dock."+g.id,!g.dock).apply();reload();}
            case 7->reorderGroup(g,-1);
            case 8->reorderGroup(g,1);
            case 9->removeGroup(g);
            case 10->{SharedPreferences.Editor e=prefs.edit();
                for(String key:new String[]{"title.","row.","columns.","height.","sort.","dock.","add.","remove.","order.","deleted."})e.remove(key+g.id);
                e.apply();reload();}
        }});
    }
    private void groupMembers(NativeLayout.Group g){
        if(snapshot==null)return;
        if(g.protectedAll){toast("All Apps membership is automatic. Use other categories or Hide app.");return;}
        String[] ids=sortedPackages(false);
        String[] names=new String[ids.length];boolean[] on=new boolean[ids.length];
        for(int i=0;i<ids.length;i++){names[i]=snapshot.names().get(ids[i]);on[i]=g.apps.contains(ids[i]);}
        new AlertDialog.Builder(this).setTitle("Apps in "+g.title).setMultiChoiceItems(names,on,(d,i,checked)->on[i]=checked)
            .setPositiveButton("Save",(d,n)->{
                Set<String> add=new HashSet<>(prefs.getStringSet("add."+g.id,Collections.emptySet()));
                Set<String> remove=new HashSet<>(prefs.getStringSet("remove."+g.id,Collections.emptySet()));
                for(int i=0;i<ids.length;i++){if(on[i]){add.add(ids[i]);remove.remove(ids[i]);}else{remove.add(ids[i]);add.remove(ids[i]);}}
                prefs.edit().putStringSet("add."+g.id,add).putStringSet("remove."+g.id,remove).apply();reload();
            }).setNegativeButton("Cancel",null).show();
    }
    private void removeGroup(NativeLayout.Group g){
        if(g.protectedAll){toast("All Apps is kept as a recovery section");return;}
        new AlertDialog.Builder(this).setTitle("Remove "+g.title+" from Native Home?").setMessage("Installed apps and imported layout data will be preserved.")
            .setPositiveButton("Remove",(d,i)->{prefs.edit().putBoolean("deleted."+g.id,true).apply();reload();}).setNegativeButton("Cancel",null).show();
    }
    private String[] sortedPackages(boolean hiddenOnly){
        if(snapshot==null)return new String[0];
        return snapshot.names().keySet().stream().filter(p->hiddenOnly==snapshot.hidden().contains(p))
            .sorted(Comparator.comparing(snapshot.names()::get,String.CASE_INSENSITIVE_ORDER)).toArray(String[]::new);
    }
    private void hiddenApps(){
        if(snapshot==null)return;
        List<String> ids=new ArrayList<>(snapshot.names().keySet());
        ids.sort(Comparator.comparing(snapshot.names()::get,String.CASE_INSENSITIVE_ORDER));
        String[] names=ids.stream().map(snapshot.names()::get).toArray(String[]::new);
        boolean[] hidden=new boolean[ids.size()];for(int i=0;i<ids.size();i++)hidden[i]=snapshot.hidden().contains(ids.get(i));
        new AlertDialog.Builder(this).setTitle("Hidden apps").setMultiChoiceItems(names,hidden,(d,i,on)->hidden[i]=on)
            .setPositiveButton("Save",(d,n)->{SharedPreferences.Editor ed=prefs.edit();for(int i=0;i<ids.size();i++)ed.putBoolean("hidden."+ids.get(i),hidden[i]);ed.apply();reload();})
            .setNegativeButton("Cancel",null).show();
    }
    private void createCategory(String pkg){
        EditText input=new EditText(this);input.setSingleLine(true);
        new AlertDialog.Builder(this).setTitle("New category").setView(input).setPositiveButton("Create",(d,n)->{
            String name=input.getText().toString().trim();if(name.isEmpty()||name.length()>48)return;
            Set<String> groups=new HashSet<>(prefs.getStringSet("groups",Collections.emptySet()));groups.add(name);
            String id="group."+name;
            Set<String> members=new HashSet<>(prefs.getStringSet(id,Collections.emptySet()));if(pkg!=null)members.add(pkg);
            prefs.edit().putStringSet("groups",groups).putStringSet(id,members).remove("deleted."+id).apply();reload();
        }).setNegativeButton("Cancel",null).show();
    }
    private void editApp(NativeLayout.Group g,String pkg){
        Set<String> pins=new HashSet<>(prefs.getStringSet("pins",Collections.emptySet()));
        showMenu(snapshot.names().getOrDefault(pkg,pkg),new String[]{pins.contains(pkg)?"Unpin":"Pin to favorites dock","Move earlier","Move later","Add to category","Remove from this category","Hide app","Choose custom artwork","Use current app artwork","App info","Refresh app artwork"},n->{switch(n){
            case 0->{boolean removing=pins.remove(pkg)||g.id.equals("pins");if(!removing)pins.add(pkg);
                Set<String> add=new HashSet<>(prefs.getStringSet("add.pins",Collections.emptySet())),remove=new HashSet<>(prefs.getStringSet("remove.pins",Collections.emptySet()));
                if(removing){add.remove(pkg);remove.add(pkg);}else{add.add(pkg);remove.remove(pkg);}
                prefs.edit().putStringSet("pins",pins).putStringSet("add.pins",add).putStringSet("remove.pins",remove).remove("deleted.pins").apply();reload();}
            case 1,2->{int from=g.apps.indexOf(pkg),to=from+(n==1?-1:1);if(from>=0&&to>=0&&to<g.apps.size()){
                List<String> copy=new ArrayList<>(g.apps);Collections.swap(copy,from,to);
                prefs.edit().putInt("sort."+g.id,0).putString("order."+g.id,android.text.TextUtils.join(",",copy)).apply();reload();}}
            case 3->assignApp(pkg);
            case 4->{if(g.protectedAll){toast("Use Hide app or add the app to another category");return;}Set<String> remove=new HashSet<>(prefs.getStringSet("remove."+g.id,Collections.emptySet()));remove.add(pkg);prefs.edit().putStringSet("remove."+g.id,remove).apply();reload();}
            case 5->{prefs.edit().putBoolean("hidden."+pkg,true).apply();reload();}
            case 6->chooseImage("custom_banner_"+pkg,false);
            case 7->{prefs.edit().putString("custom_banner_"+pkg,"").apply();artwork.invalidate("app:"+pkg);}
            case 8->open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+pkg)));
            case 9->{artwork.invalidate("app:"+pkg);toast("App artwork refresh requested");}
        }});
    }
    private void assignApp(String pkg){
        List<NativeLayout.Group> groups=new ArrayList<>();
        for(NativeLayout.Group g:snapshot.groups())if(g.spacer==0)groups.add(g);
        List<String> names=new ArrayList<>();for(var g:groups)names.add(g.title);names.add("Create category…");
        showMenu("Add app to category",names.toArray(new String[0]),n->{
            if(n==groups.size()){createCategory(pkg);return;}
            String id=groups.get(n).id;
            Set<String> add=new HashSet<>(prefs.getStringSet("add."+id,Collections.emptySet())),remove=new HashSet<>(prefs.getStringSet("remove."+id,Collections.emptySet()));
            add.add(pkg);remove.remove(pkg);prefs.edit().putStringSet("add."+id,add).putStringSet("remove."+id,remove).apply();reload();
        });
    }
    private void reload(){
        if(closed||data.isShutdown())return;
        dirty=true;int token=++generation;
        if(!foreground)return;
        data.execute(()->{
            if(!foreground||generation!=token)return;
            NativeLayout.Snapshot result;
            try {result=layout.load();}catch(RuntimeException e){Log.w("PowerLauncher","Layout refresh failed",e);return;}
            ui.post(()->{
                if(closed||!foreground||generation!=token)return;
                boolean changed=!NativeLayout.samePresentation(snapshot,result);
                snapshot=result;dirty=false;if(changed)renderGroups();reportFullyDrawn();
            });
        });
    }
    private void clearSection(LinearLayout area,String prefix) {
        artwork.detachUnder(area);
        focusViews.keySet().removeIf(key->key.startsWith(prefix));
        area.removeAllViews();
    }
    private void renderGroups(){
        if(snapshot==null||closed)return;
        if(wallpaperOnly){groupsRenderDeferred=true;return;}
        groupsRenderDeferred=false;
        String previous=focused;
        clearSection(groupsArea,"app.");
        View first=null;
        for(NativeLayout.Group g:snapshot.groups()){
            if(g.spacer>0){
                View spacer=new View(this);groupsArea.addView(spacer,-1,dp(g.spacer));continue;
            }
            if(g.apps.isEmpty())continue;
            LinearLayout section=line(false);
            if(g.dock){
                section.setBackground(appearance.panel(flag("dock_dark_background",false)));
                section.setPadding(dp(8),dp(3),dp(8),dp(5));
                LinearLayout.LayoutParams dock=new LinearLayout.LayoutParams(-1,-2);
                dock.setMargins(0,dp(4),0,dp(6));groupsArea.addView(section,dock);
            }else groupsArea.addView(section,-1,-2);
            if(flag("show_category_titles",true)||g.dock)section.addView(sectionTitle(g.title));
            int available=width-dp(52)-(g.dock?dp(16):0);
            int columns=NativeLayout.clamp(g.columns,3,10);
            int w=Math.max(dp(50),available/columns-appearance.gap*2);
            int h=Math.min(w*9/16,dp(g.height));
            if(g.dock)h=Math.min(h,dp(84));
            LinearLayout row=g.horizontal?strip(section):null;
            for(int i=0;i<g.apps.size();i++){
                if(!g.horizontal&&i%columns==0){row=line(true);section.addView(row,-1,-2);}
                String pkg=g.apps.get(i),key="app."+g.id+"."+pkg;
                String name=snapshot.names().getOrDefault(pkg,pkg);
                LinearLayout tile=line(false);
                tile.setContentDescription(name);tile.setMinimumWidth(w);
                ImageView image=new ImageView(this);
                image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                appearance.artwork(image);tile.addView(image,-1,Math.max(dp(35),h));
                if(appearance.labels){
                    TextView label=appearance.label(name,13,true);label.setPadding(dp(9),dp(7),dp(9),dp(8));tile.addView(label,-1,-2);
                }
                interactive(tile,key,()->launch(pkg),null);
                tile.setOnLongClickListener(v->{editApp(g,pkg);return true;});
                row.addView(tile,box(w,-2));
                artwork.attach(image,"app:"+pkg,false);
                if(first==null)first=tile;
            }
        }
        if(first==null){
            TextView empty=text("No visible apps. Open Settings to manage hidden apps.",15);
            groupsArea.addView(empty);first=menu;
        }
        View restore=focusViews.get(previous);
        if(restore!=null)restore.requestFocus();
        else if(!previous.startsWith("watch.")&&!"menu".equals(previous))first.requestFocus();
        home.post(artwork::request);
    }
    private LinearLayout strip(LinearLayout parent){
        HorizontalScrollView scroller=new HorizontalScrollView(this);scroller.setHorizontalScrollBarEnabled(false);
        scroller.setClipToPadding(false);scroller.setClipChildren(false);
        LinearLayout row=line(true);scroller.addView(row,-2,-2);parent.addView(scroller,-1,-2);return row;
    }
    private void refreshWatch(boolean force){
        ui.removeCallbacks(watchPoll);
        if(!foreground||closed)return;
        if(wallpaperOnly){deferredWatchForce|=force;return;}
        if(quietRemaining()>0){
            deferredWatchForce|=force;
            ui.postDelayed(watchPoll,quietRemaining());return;
        }
        force|=deferredWatchForce;deferredWatchForce=false;
        if(force)artwork.retryFailures();
        if(!flag("show_watch_next_section",false)||Build.VERSION.SDK_INT<26){
            watchGeneration++;rawNext=Collections.emptyList();renderWatch(true);return;
        }
        if(!force&&lastWatch>0&&System.currentTimeMillis()-lastWatch<300000){
            renderWatch(false);ui.postDelayed(watchPoll,Math.max(1000,300000-(System.currentTimeMillis()-lastWatch)));return;
        }
        if(watchBusy){watchPending|=force;return;}
        watchBusy=true;int version=++watchGeneration;
        watchWork.execute(()->{
            List<Map<String,Object>> result=foreground&&watchGeneration==version?getWatchNextItems(50):Collections.emptyList();
            ui.post(()->{
                watchBusy=false;
                if(closed)return;
                if(version==watchGeneration&&foreground&&flag("show_watch_next_section",false)){
                    rawNext=new ArrayList<>(result);lastWatch=System.currentTimeMillis();
                    if(quietRemaining()==0)renderWatch(false);
                }
                if(watchPending){watchPending=false;refreshWatch(true);}
                else if(foreground&&!wallpaperOnly&&flag("show_watch_next_section",false))ui.postDelayed(watchPoll,quietRemaining()>0?quietRemaining():300000);
            });
        });
    }
    private List<Map<String,Object>> filteredWatch(){
        List<Map<String,Object>> list=new ArrayList<>();
        if(!flag("show_watch_next_section",false))return list;
        int wanted=number("watch_next_max_items",0);
        int limit=wanted<=0?50:Math.min(50,wanted);
        Set<String> excluded=excludedWatch();
        for(Map<String,Object> item:rawNext){
            String pkg=(String)item.get("packageName");
            if(pkg==null||pkg.equals(getPackageName())||excluded.contains(pkg))continue;
            if(flag("watch_next_hide_programs_without_images",false)&&artKey(item)==null)continue;
            list.add(item);if(list.size()>=limit)break;
        }
        return list;
    }
    private String artKey(Map<String,Object> item){
        Object uri=item.get("posterUri");
        if(uri instanceof String u&&(u.startsWith("content://")||u.startsWith("https://")||u.startsWith("http://")))return "poster:"+u;
        return null;
    }
    private String string(Map<String,Object> item,String key){Object v=item.get(key);return v==null?"":v.toString();}
    private void renderWatch(boolean force){
        if(closed||watchArea==null)return;
        if(wallpaperOnly){watchRenderDeferred=true;return;}
        watchRenderDeferred=false;
        List<Map<String,Object>> next=filteredWatch();
        if(!force&&displayedNext.equals(next))return;
        String previous=focused;displayedNext=next;
        clearSection(watchArea,"watch.");
        heroImage=null;heroItem=null;ui.removeCallbacks(heroUpdate);
        watchArea.setVisibility(next.isEmpty()?View.GONE:View.VISIBLE);
        if(next.isEmpty()){
            if(previous.startsWith("watch."))groupsArea.requestFocus(View.FOCUS_FORWARD);
            return;
        }
        boolean hero=flag("watch_next_big_picture_mode",false);
        if(hero)createHero(next.get(0));
        watchArea.addView(sectionTitle("Watch Next"));
        LinearLayout row=strip(watchArea);
        int count=appearance.style.equals("compact")?6:5;
        int w=Math.max(dp(130),(width-dp(52))/count-appearance.gap*2);
        for(Map<String,Object> item:next){
            String key="watch."+item.get("id");
            LinearLayout card=line(false);
            ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            FrameLayout artFrame=new FrameLayout(this);
            appearance.artwork(artFrame);artFrame.addView(image,-1,-1);
            int progress=item.get("progressPercent") instanceof Number n?n.intValue():0;
            if(progress>0){
                android.widget.ProgressBar progressBar=new android.widget.ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
                progressBar.setMax(100);progressBar.setProgress(progress);
                progressBar.setProgressTintList(android.content.res.ColorStateList.valueOf(appearance.accent));
                FrameLayout.LayoutParams progressParams=new FrameLayout.LayoutParams(-1,dp(3),Gravity.BOTTOM);
                artFrame.addView(progressBar,progressParams);
            }
            card.addView(artFrame,-1,w*9/16);
            TextView title=appearance.label(string(item,"title"),14,true);
            title.setPadding(dp(9),dp(7),dp(9),dp(8));card.addView(title,-1,-2);
            String episode=episode(item);
            if(!episode.isEmpty()&&!appearance.style.equals("compact")){
                TextView subtitle=text(episode,11);subtitle.setTextColor(0xffbcc9de);subtitle.setPadding(dp(9),0,dp(9),dp(8));card.addView(subtitle,-1,-2);
            }
            card.setContentDescription(string(item,"title")+(episode.isEmpty()?"":" "+episode));
            interactive(card,key,()->launchWatch(item),()->{if(hero){heroItem=item;ui.removeCallbacks(heroUpdate);ui.postDelayed(heroUpdate,130);}});
            card.setOnLongClickListener(v->{
                showMenu(string(item,"title"),new String[]{"Play","Exclude this app from Watch Next"},i->{
                    if(i==0)launchWatch(item);else{
                        Set<String> excluded=excludedWatch();excluded.add(string(item,"packageName"));prefs.edit().putStringSet("excluded_watch",excluded).apply();renderWatch(true);
                    }
                });return true;
            });
            row.addView(card,box(w,-2));
            String artworkKey=artKey(item);
            artwork.attach(image,artworkKey!=null?artworkKey:"app:"+string(item,"packageName"),artworkKey!=null);
        }
        View restore=focusViews.get(previous);
        if(previous.startsWith("watch.")){
            if(restore!=null)restore.requestFocus();else watchArea.requestFocus(View.FOCUS_FORWARD);
        }
        watchArea.post(artwork::request);
    }
    private String episode(Map<String,Object> item){
        String s=string(item,"seasonNumber"),e=string(item,"episodeNumber");
        if(!s.isEmpty()&&!e.isEmpty())return "S"+s+" · E"+e;
        return string(item,"episodeTitle");
    }
    private void createHero(Map<String,Object> item){
        LinearLayout panel=line(true);panel.setBackground(appearance.panel(false));
        panel.setPadding(dp(14),dp(10),dp(10),dp(10));
        LinearLayout details=line(false);details.setGravity(Gravity.CENTER_VERTICAL);
        heroTitle=appearance.label("",26,true);heroTitle.setMaxLines(2);heroTitle.setSingleLine(false);
        heroDetail=text("",13);heroDetail.setTextColor(0xffa5b9d0);
        heroDescription=text("",13);heroDescription.setSingleLine(false);heroDescription.setMaxLines(3);heroDescription.setTextColor(0xffd4ddeb);
        details.addView(heroTitle,-1,-2);details.addView(heroDetail,-1,-2);details.addView(heroDescription,-1,-2);
        panel.addView(details,new LinearLayout.LayoutParams(0,-1,1));
        heroImage=new ImageView(this);appearance.artwork(heroImage);heroImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        int heroWidth=Math.min(dp(300),(width-dp(52))*2/5);
        panel.addView(heroImage,heroWidth,heroWidth*9/16);
        watchArea.addView(panel,-1,-2);heroItem=item;updateHeroNow();
    }
    private void updateHeroNow(){
        if(!foreground)return;
        if(heroItem==null||heroImage==null||closed||wallpaperOnly)return;
        heroTitle.setText(string(heroItem,"title"));heroDetail.setText(episode(heroItem));
        heroDescription.setText(string(heroItem,"description"));
        String key=artKey(heroItem);artwork.attach(heroImage,key!=null?key:"app:"+string(heroItem,"packageName"),key!=null);
    }
    private void launchWatch(Map<String,Object> item){
        String pkg=string(item,"packageName"), action=string(item,"intentUri");
        if(action.isEmpty()){launch(pkg);return;}
        try {
            // Constrain the deep link to the package that owns this Watch Next item.
            Intent parsed=Intent.parseUri(action,Intent.URI_INTENT_SCHEME);
            Intent play=new Intent(parsed.getAction()==null?Intent.ACTION_VIEW:parsed.getAction(),parsed.getData());
            play.setPackage(pkg);
            if(parsed.getComponent()!=null&&pkg.equals(parsed.getComponent().getPackageName()))play.setComponent(parsed.getComponent());
            if(parsed.getExtras()!=null)play.putExtras(parsed.getExtras());
            if(play.resolveActivity(getPackageManager())!=null){startActivity(play);return;}
        }catch(Exception ignored){}
        launch(pkg);
    }
    private Bitmap decode(byte[] bytes,String path,int target){
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
        if(bytes!=null)BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);else BitmapFactory.decodeFile(path,o);
        if(o.outWidth<=0||o.outHeight<=0)return null;
        o.inSampleSize=1;
        while(o.outWidth/o.inSampleSize>target*1.5||o.outHeight/o.inSampleSize>target)o.inSampleSize*=2;
        o.inJustDecodeBounds=false;
        return bytes!=null?BitmapFactory.decodeByteArray(bytes,0,bytes.length,o):BitmapFactory.decodeFile(path,o);
    }
    private Bitmap contentBitmap(String uri,int target){
        byte[] bytes=loadContentUriImage(uri);
        return bytes.length==0?null:decode(bytes,null,target);
    }
    private NativeArtwork.Result decodeArtwork(String key){
        if(key.startsWith("poster:")){
            String path=key.substring(7);
            if(path.startsWith("content://"))return new NativeArtwork.Result(contentBitmap(path,profile.posterWidth()),null);
            if(path.startsWith("https://")||path.startsWith("http://"))return new NativeArtwork.Result(decode(downloadImage(path),null,profile.posterWidth()),null);
            return null;
        }
        if(!key.startsWith("app:"))return null;
        String pkg=key.substring(4);
        try{
            String path=setting("custom_banner_"+pkg);
            Bitmap b=null;
            try{if(!path.isEmpty())b=path.startsWith("content://")?contentBitmap(path,420):decode(null,path,420);}
            catch(RuntimeException ignored){}
            if(b!=null)return new NativeArtwork.Result(b,null);
            PackageManager pm=getPackageManager();
            NativeAppArtwork.Source source=NativeAppArtwork.resolve(pm,pkg);
            if(source==null)return null;
            Drawable icon=NativeAppArtwork.load(pm,source);
            int h=profile.appArtHeight(),w=Math.max(1,Math.min(h*2,h*Math.max(1,icon.getIntrinsicWidth())/Math.max(1,icon.getIntrinsicHeight())));
            b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            icon.setBounds(0,0,w,h);icon.draw(new Canvas(b));
            return new NativeArtwork.Result(b,source.stamp());
        }catch(Exception ignored){return null;}
    }
    private void wallpaperSettings(){
        showMenu("Wallpaper & PowerBackdrop",new String[]{
            "Select wallpaper provider","Configure selected provider","Refresh wallpaper now",
            "Choose local image","Choose local video","Choose slideshow images","Slideshow interval",
            checked("Time-based wallpaper",flag("time_based_wallpaper_enabled",false)),
            "Day hours / media","Night hours / media",checked("Play video wallpaper",flag("native_video_enabled",true)),
            "Gradient fallback",checked("Experimental asynchronous decoder (Android 7–11)",flag("native_async_decoder",false))
        },i->{switch(i){
            case 0->sources();
            case 1->configureProvider();
            case 2->refreshPreferredWallpaper();
            case 3->chooseImage("localPhoto",false);
            case 4->chooseImage("localVideo",true);
            case 5->chooseImage("album",false);
            case 6->{int[] minutes={5,10,30,60};
                choose("Slideshow interval",new String[]{"5 minutes","10 minutes","30 minutes","60 minutes"},-1,
                    n->{prefs.edit().putInt("album_interval",minutes[n]).apply();wallpaper(false);});}
            case 7->toggle("","time_based_wallpaper_enabled",false,()->wallpaper(false));
            case 8->timeWallpaper(true);
            case 9->timeWallpaper(false);
            case 10->toggle("","native_video_enabled",true,()->{if(!flag("native_video_enabled",true))stopVideo();wallpaper(true);});
            case 11->choose("Gradient fallback",new String[]{"Midnight","Aurora","Ember","Black"},number("native_gradient",0),
                n->{prefs.edit().putInt("native_gradient",n).apply();backgroundGradient();});
            case 12->toggle("","native_async_decoder",false,()->{
                codecMode.reset();
                if(cachedBackdrop(activeUri)){String source=activeUri;stopVideo();play(source);}
            });
        }});
    }
    private void backgroundGradient(){
        int[][] colors={{0xff0d172b,0xff1c1640,0xff0a1424},{0xff0a2934,0xff164e63,0xff16244d},
                        {0xff1e111c,0xff63343a,0xff2e121f},{0xff090909,0xff111111,0xff090909}};
        fallbackGradient=new GradientDrawable(GradientDrawable.Orientation.TL_BR,colors[NativeLayout.clamp(number("native_gradient",0),0,3)]);
        if(!videoVisible)root.setBackground(fallbackGradient);
    }
    /** The SurfaceView provides the moving background. Drop the decorative
     * gradient from the window's draw tree only after a rendered frame. */
    private void showVideoFrame(boolean shown){
        if(poster==null||root==null)return;
        if(videoVisible!=shown){
            videoVisible=shown;
            root.setBackground(shown?null:fallbackGradient);
        }
        int visibility=shown?View.INVISIBLE:View.VISIBLE;
        if(poster.getVisibility()!=visibility)poster.setVisibility(visibility);
    }
    private void timeWallpaper(boolean day){
        String part=day?"day":"night";
        showMenu(day?"Day wallpaper":"Night wallpaper",new String[]{"Starting hour","Choose image","Choose video","Use previously saved media"},i->{
            if(i==0){String[] hours=new String[24];for(int n=0;n<24;n++)hours[n]=String.format(Locale.ROOT,"%02d:00",n);
                choose("Start hour",hours,number("time_based_"+part+"_start_hour",day?6:18),n->{
                    prefs.edit().putInt("time_based_"+part+"_start_hour",n).apply();wallpaper(false);
                });}
            if(i==1)chooseImage(part+"Photo",false);
            if(i==2)chooseImage(part+"Video",true);
            if(i==3){prefs.edit().remove(part+"Photo").remove(part+"Video").apply();wallKey="";wallpaper(false);}
        });
    }
    private void sources(){
        List<Map<String,Serializable>> list=getWallpaperProviders();
        List<String> names=new ArrayList<>();names.add("Use previous provider selection");names.add("Local / gradient");
        int selected=0;String uuid=setting("wallpaper_provider_uuid");
        if(prefs.contains("wallpaper_provider_uuid")&&uuid.isEmpty())selected=1;
        for(var row:list){names.add(String.valueOf(row.get("name")));if(uuid.equals(row.get("uuid")))selected=names.size()-1;}
        choose("Wallpaper provider",names.toArray(new String[0]),selected,i->{
            SharedPreferences.Editor edit=prefs.edit().remove("album").remove("localPhoto").remove("localVideo");
            if(i==0)edit.remove("wallpaper_provider_uuid");else edit.putString("wallpaper_provider_uuid",i==1?"":String.valueOf(list.get(i-2).get("uuid")));
            edit.apply();stopVideo();activeUri=null;wallKey="";providerRetry=0;providerPending=false;wallpaper(true);
        });
    }
    private void configureProvider(){
        ResolveInfo r=findWallpaperProvider(setting("wallpaper_provider_uuid"));
        if(r==null||r.serviceInfo==null){toast("Select a wallpaper provider first");return;}
        String name=r.serviceInfo.metaData.getString("settingsActivity");
        if(name==null||name.isEmpty()){toast("This provider has no settings activity");return;}
        String pkg=r.serviceInfo.packageName;
        if(name.startsWith("."))name=pkg+name;else if(!name.contains("."))name=pkg+"."+name;
        prefs.edit().putLong("lastFetch",0).apply();providerRetry=0;
        open(new Intent().setComponent(new ComponentName(pkg,name)));
    }
    private void chooseImage(String key,boolean movie){
        prefs.edit().putString("picker",key).apply();
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE);
        if(key.equals("album"))i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
        i.setType(movie?"video/*":"image/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try{startActivityForResult(i,52);}catch(ActivityNotFoundException e){
            prefs.edit().remove("picker").apply();toast("No document picker on this TV. You can use PowerBackdrop instead.");
        }
    }
    @Override protected void onActivityResult(int code,int result,Intent intent){
        super.onActivityResult(code,result,intent);
        if(code!=52)return;
        String key=prefs.getString("picker","");
        prefs.edit().remove("picker").apply();
        if(result!=RESULT_OK||intent==null||key.isEmpty())return;
        try{
            List<String> items=new ArrayList<>();
            android.content.ClipData clip=intent.getClipData();
            int count=key.equals("album")&&clip!=null?Math.min(50,clip.getItemCount()):1;
            for(int n=0;n<count;n++){
                Uri u=clip!=null?clip.getItemAt(n).getUri():intent.getData();
                if(u==null||!"content".equals(u.getScheme()))continue;
                getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);
                items.add(u.toString());
            }
            if(items.isEmpty())return;
            SharedPreferences.Editor edit=prefs.edit().putString(key,android.text.TextUtils.join("\n",items));
            if(key.startsWith("custom_banner_")){
                edit.apply();artwork.invalidate("app:"+key.substring("custom_banner_".length()));return;
            }
            edit.putString("wallpaper_provider_uuid","");
            if(key.equals("album"))edit.remove("localPhoto").remove("localVideo").putBoolean("time_based_wallpaper_enabled",false);
            if(key.equals("localPhoto")||key.equals("localVideo")){
                edit.remove("album").remove(key.equals("localPhoto")?"localVideo":"localPhoto").putBoolean("time_based_wallpaper_enabled",false);
            }
            if(key.startsWith("day")||key.startsWith("night")){
                edit.remove(key.replace("Photo","@").replace("Video","Photo").replace("@","Video"))
                    .putBoolean("time_based_wallpaper_enabled",true);
            }
            edit.apply();wallKey="";if(foreground){stopVideo();activeUri=null;wallpaper(true);}else activeUri=null;
        }catch(SecurityException e){toast("This file provider cannot grant persistent access");}
    }
    // One lightweight watchdog callback, only while a cached video is active.
    private final VideoWatchdog videoWatchdog=new VideoWatchdog();
    private String retryVideoUri;
    private final Runnable videoCheck=this::checkVideo;
    private final Runnable videoStartup=()->{
        if(hardwareVideo!=null&&poster.getVisibility()==View.VISIBLE)recoverHardware(hardwareVideo,"first-frame timeout");
        VideoView current=video;
        if(current!=null&&poster.getVisibility()==View.VISIBLE)recoverVideo(current,"preparation timeout");
    };
    private final Runnable videoRetry=()->{
        String source=retryVideoUri;retryVideoUri=null;
        if(canRecoverCached(source)&&video==null&&hardwareVideo==null)play(source);
    };
    private boolean cachedBackdrop(String uri){
        String prefix="content://com.power.powerbackdrop.wallpapers/media/";
        return uri!=null&&uri.startsWith(prefix)&&uri.substring(prefix.length()).matches("[a-f0-9]{64}");
    }
    private boolean canRecoverCached(String source){
        return foreground&&!closed&&root!=null&&flag("native_video_enabled",true)
            &&cachedBackdrop(source)&&source.equals(activeUri);
    }
    private void resumeCachedVideo(){
        if(root==null||prefs==null||!canRecoverCached(activeUri)||hardwareVideo!=null||retryVideoUri!=null)return;
        String uuid=setting("wallpaper_provider_uuid");
        if(!uuid.isEmpty()&&wallKey.equals("provider:"+uuid))play(activeUri);
    }
    private void refreshPreferredWallpaper(){
        providerRetry=0;providerFallback=0;videoWatchdog.resetBudget();
        lastRecoveryFetch=-60000L;
        ui.removeCallbacks(videoRetry);retryVideoUri=null;
        resumeCachedVideo();
        wallpaper(true);
    }
    private void scheduleCachedRetry(String source,long delay){
        if(!canRecoverCached(source))return;
        ui.removeCallbacks(videoRetry);
        retryVideoUri=source;
        Log.i("PowerLauncher","Retry cached wallpaper in "+delay+" ms");
        ui.postDelayed(videoRetry,delay);
    }
    private void checkVideo(){
        HardwareWallpaperPlayer current=hardwareVideo;
        if(current==null||!canRecoverCached(activeUri))return;
        try{
            HardwareWallpaperPlayer.Progress sample=current.progress();
            if(!sample.surfaceReady())showVideoFrame(false);
            String reason=videoWatchdog.observe(sample.frames(),sample.position(),sample.surfaceReady(),
                sample.playing(),sample.buffering(),android.os.SystemClock.elapsedRealtime());
            if(reason!=null){recoverHardware(current,reason);return;}
            if(videoWatchdog.progressed())showVideoFrame(true);
            if(!sample.playing()&&!sample.buffering())current.resumeIfPaused();
        }catch(RuntimeException e){recoverHardware(current,"decoder state unavailable");return;}
        ui.postDelayed(videoCheck,videoWatchdog.nextDelay());
    }
    private void recoverVideo(VideoView failed,String reason){
        if(video!=failed)return;
        stopVideo();
        Log.w("PowerLauncher","Video wallpaper stopped: "+reason);
    }
    private void samplePlayback(){
        HardwareWallpaperPlayer current=hardwareVideo;
        if(current==null||!canRecoverCached(activeUri))return;
        long now=android.os.SystemClock.elapsedRealtime();
        // Grace overlaps an entire measurement window, so a package install or
        // a just-returned Home cannot turn transient drops into a downgrade.
        boolean eligible=!videoWatchdog.inGrace(now)&&!videoWatchdog.inGrace(lastHealthSample)
            &&now-lastHealthSample<=60000L;
        lastHealthSample=now;
        try{
            boolean poor=current.underperforming(eligible);
            if(current.healthySample()){
                videoWatchdog.healthySample(now);
                if(activeFallback>0&&activeFallback==providerFallback&&!busy&&!providerPending
                    &&videoWatchdog.canRestore(now)){
                    videoWatchdog.restorationAttempted(now);
                    providerFallback=0;providerRetry=0;
                    Log.i("PowerLauncher","Stable wallpaper; retrying preferred quality");
                    wallpaper(true);
                }
            }else videoWatchdog.interruptStability();
            // A moving decoder with inadequate throughput is not a decoder
            // failure. Preserve playback while HA prepares a lower tier.
            if(poor&&!busy&&!providerPending&&providerFallback==activeFallback&&providerFallback<2
                &&now-lastRecoveryFetch>=RECOVERY_FETCH_INTERVAL_MS){
                lastRecoveryFetch=now;
                advanceFallbackTier(now);
                Log.w("PowerLauncher","Preparing fallback without stopping active video: "+current.intervalSummary());
                wallpaper(true);
            }
            if(++playbackSamples<=2||now-lastPlayingReport>=(poor?60000L:300000L)){
                lastPlayingReport=now;
                reportPlayback(current,"playing",poor?"Low throughput: "+current.intervalSummary():"");
            }
        }catch(RuntimeException e){
            // Diagnostics must never interrupt a moving wallpaper. The render
            // watchdog remains responsible for actual decoder stalls.
            videoWatchdog.interruptStability();
            Log.w("PowerLauncher","Playback health sample unavailable",e);
        }
        if(hardwareVideo==current)ui.postDelayed(playbackSample,30000L);
    }

    private void reportPlayback(HardwareWallpaperPlayer current,String state,String reason){
        if(current==null||!cachedBackdrop(activeUri))return;
        String revision=Uri.parse(activeUri).getLastPathSegment();
        if(revision==null||!revision.matches("[a-f0-9]{64}"))return;
        org.json.JSONObject snapshot=current.snapshot(revision,state,reason);
        Log.i("PowerLauncher","Wallpaper playback: "+snapshot);
        // Never block the UI or the wallpaper worker with diagnostic network I/O.
        // The single pending report is replaceable if the server is slow.
        try{wallReports.execute(()->{
            try{
                snapshot.put("memory_kb",Math.max(0,android.os.Debug.getPss()));
                Bundle extras=new Bundle();extras.putString("snapshot",snapshot.toString());
                getContentResolver().call(Uri.parse("content://com.power.powerbackdrop.wallpapers"),"reportPlayback",null,extras);
            }catch(Exception ignored){}
        });}catch(java.util.concurrent.RejectedExecutionException ignored){}
    }

    private void recoverHardware(HardwareWallpaperPlayer failed,String reason){recoverHardware(failed,reason,false);}
    private void recoverHardware(HardwareWallpaperPlayer failed,String reason,boolean memoryPressure){
        if(hardwareVideo!=failed)return;
        String source=activeUri;
        try{reportPlayback(failed,"failed",reason);}catch(RuntimeException ignored){}
        boolean compatibilityRetry=!memoryPressure&&codecMode.reject(failed.experimentalAsync());
        if(compatibilityRetry)Log.w("PowerLauncher","Experimental asynchronous codec failed; using Media3 default");
        hardwareVideo=null;
        try{failed.release();}catch(RuntimeException e){Log.w("PowerLauncher","Decoder release",e);}
        stopVideo();
        recoverCachedSource(source,reason,memoryPressure||compatibilityRetry);
    }
    private void recoverCachedSource(String source,String reason,boolean memoryPressure){
        if(!canRecoverCached(source))return;
        long now=android.os.SystemClock.elapsedRealtime();
        long delay=videoWatchdog.failureDelay(now,memoryPressure);
        if(memoryPressure)delay=Math.max(delay,5000L);
        Log.w("PowerLauncher","Wallpaper interrupted: "+reason);
        scheduleCachedRetry(source,delay);
        // Always keep retrying the local file. Only contact HA after repeated,
        // non-transient failures; never advance past the two supported tiers.
        if(!memoryPressure&&videoWatchdog.canDowngrade(now)&&!busy
            &&now-lastRecoveryFetch>=RECOVERY_FETCH_INTERVAL_MS){
            lastRecoveryFetch=now;
            if(providerFallback==activeFallback&&providerFallback<2)advanceFallbackTier(now);
            wallpaper(true); // also revalidate a stale/missing cache at the final tier
        }
    }
    private void advanceFallbackTier(long now){
        providerFallback++;providerRetry=0;
        videoWatchdog.fallbackRequested(now);
        Log.w("PowerLauncher","Requesting temporary wallpaper quality tier "+providerFallback);
    }
    private void playHardware(Uri source){
        final int token=++hardwareGeneration;
        boolean forceAsync=codecMode.forceAsync(flag("native_async_decoder",false),Build.VERSION.SDK_INT);
        try{
            hardwareVideo=new HardwareWallpaperPlayer(this,root,profile,forceAsync,new HardwareWallpaperPlayer.Callbacks(){
                public void firstFrame(){
                    // Callbacks from a released decoder must not affect another
                    // decoder even if it is playing the exact same URI.
                    if(token!=hardwareGeneration||hardwareVideo==null||!canRecoverCached(source.toString()))return;
                    HardwareWallpaperPlayer.Progress sample;
                    try{sample=hardwareVideo.progress();}catch(RuntimeException e){failure("first-frame state unavailable");return;}
                    long now=android.os.SystemClock.elapsedRealtime();
                    videoWatchdog.firstFrame(sample.frames(),sample.position(),now);
                    showVideoFrame(true);
                    ui.removeCallbacks(videoStartup);
                    ui.removeCallbacks(videoCheck);ui.postDelayed(videoCheck,videoWatchdog.nextDelay());
                    playbackSamples=0;lastHealthSample=now;lastPlayingReport=now;
                    ui.removeCallbacks(playbackSample);ui.postDelayed(playbackSample,30000L);
                }
                public void failure(String reason){
                    // Release outside the Media3 listener dispatch.
                    ui.post(()->{
                        if(token==hardwareGeneration&&hardwareVideo!=null&&source.toString().equals(activeUri))
                            recoverHardware(hardwareVideo,reason);
                    });
                }
            });
            ui.postDelayed(videoStartup,20000L);
            hardwareVideo.start(source);
        }catch(RuntimeException e){
            if(hardwareVideo!=null)recoverHardware(hardwareVideo,"player initialization failed");
            else {
                Log.w("PowerLauncher","Hardware player unavailable",e);
                stopVideo();
                recoverCachedSource(source.toString(),"player initialization failed",codecMode.reject(forceAsync));
            }
        }
    }
    private void stopVideo(){
        hardwareGeneration++;
        ui.removeCallbacks(videoCheck);ui.removeCallbacks(videoStartup);ui.removeCallbacks(videoRetry);
        retryVideoUri=null;ui.removeCallbacks(playbackSample);
        if(hardwareVideo!=null){
            HardwareWallpaperPlayer old=hardwareVideo;hardwareVideo=null;
            try{reportPlayback(old,"stopped","");}catch(RuntimeException ignored){}
            try{old.release();Log.i("PowerLauncher","Wallpaper hardware player released");}catch(RuntimeException e){Log.w("PowerLauncher","Hardware video release",e);}
        }
        if(video!=null){VideoView old=video;video=null;try{old.stopPlayback();}catch(RuntimeException e){Log.w("PowerLauncher","Video release failed",e);}finally{root.removeView(old);}}
        showVideoFrame(false);
    }
    private void play(String uri){
        if(!foreground||!flag("native_video_enabled",true)||uri==null)return;
        if((video!=null||hardwareVideo!=null)&&uri.equals(activeUri))return;
        // Provider polls/refresh completion must not bypass local backoff.
        if(uri.equals(retryVideoUri))return;
        stopVideo();activeUri=uri;
        Uri source=Uri.parse(uri);
        if(!Arrays.asList("content","https","http","file").contains(source.getScheme()))return;
        boolean monitored=cachedBackdrop(uri);
        if(monitored){videoWatchdog.begin(uri,android.os.SystemClock.elapsedRealtime());playHardware(source);return;}
        VideoView v=new VideoView(this);video=v;v.setFocusable(false);v.setClickable(false);
        if(Build.VERSION.SDK_INT>=26)v.setAudioFocusRequest(AudioManager.AUDIOFOCUS_NONE);
        root.addView(v,0,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        v.setOnPreparedListener(player->{
            if(video!=v||!foreground)return;
            player.setLooping(true);player.setVolume(0,0);v.start();
        });
        v.setOnInfoListener((p,what,extra)->{
            if(video==v&&what==MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START){
                showVideoFrame(true);ui.removeCallbacks(videoStartup);
            }
            return false;
        });
        v.setOnErrorListener((p,what,extra)->{if(video==v)recoverVideo(v,"decoder error "+what+"/"+extra);return true;});
        ui.postDelayed(videoStartup,12000);
        v.setVideoURI(source);v.setFocusable(false);v.setFocusableInTouchMode(false);
    }
    private boolean wallWorkCurrent(int ticket){return foreground&&!closed&&revision==ticket;}
    private void wallpaper(boolean force){
        if(closed)return;
        if(!foreground){pending=true;return;}
        ui.removeCallbacks(poll);
        if(busy){revision++;pending=true;return;}
        busy=true;pending=false;int id=++revision;
        String uuid=setting("wallpaper_provider_uuid");
        boolean timed=flag("time_based_wallpaper_enabled",false);
        boolean day=NativeLayout.day(Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
            number("time_based_day_start_hour",6),number("time_based_night_start_hour",18));
        String prefix=day?"day":"night",base=timed?"wallpaper_"+prefix:"wallpaper";
        String photo=setting(timed?prefix+"Photo":"localPhoto");
        String localVideo=setting(timed?prefix+"Video":"localVideo");
        long interval=NativeLayout.clamp(number("album_interval",10),5,60)*60000L;
        String album=timed?"":setting("album");
        if(!album.isEmpty()){
            String[] uris=album.split("\n");photo=uris[(int)((System.currentTimeMillis()/interval)%uris.length)];localVideo="";
        }
        File still=new File(docs,base),movie=new File(docs,base+"_video");
        String image=photo,local=localVideo;
        String configKey=uuid.isEmpty()?base+"|"+image+"|"+local+"|"+still.lastModified()+"|"+movie.lastModified():"provider:"+uuid;
        boolean hasPoster=poster.getDrawable()!=null;
        boolean same=configKey.equals(wallKey);
        String previousUri=same?activeUri:null;
        int target=Math.min(width,1920);
        boolean allowVideo=flag("native_video_enabled",true);
        // Cancel playback immediately when the selected source changes.
        if(!same){stopVideo();activeUri=null;displayedPosterUri=null;providerFallback=0;activeFallback=0;videoWatchdog.clearAssignment();}
        int fallback=providerFallback,previousFallback=activeFallback;
        String knownPoster=same&&hasPoster?displayedPosterUri:null;
        walls.execute(()->{
            Bitmap bitmap=null;String uri=null,decodedPoster=null;boolean success=false,waiting=false,confirmedStill=false,confirmedVideo=false;int actualFallback=previousFallback;
            try{
                if(!wallWorkCurrent(id))throw new java.util.concurrent.CancellationException();
                if(uuid.isEmpty()){
                    if(same&&!force&&(hasPoster||previousUri!=null)){uri=previousUri;success=true;}
                    else if(!local.isEmpty()){uri=local;success=true;}
                    else if(!image.isEmpty()){bitmap=contentBitmap(image,target);success=bitmap!=null;}
                    else {
                        if(movie.isFile()){uri=Uri.fromFile(movie).toString();success=true;}
                        File candidate=still.isFile()?still:new File(docs,"wallpaper");
                        bitmap=decode(null,candidate.getPath(),target);success=success||bitmap!=null;
                    }
                }else{
                    File saved=new File(getFilesDir(),"native-"+Integer.toHexString(uuid.hashCode())+".jpg");
                    File cached=saved.isFile()?saved:new File(docs,"wallpaper_plugin");
                    if(cached.isFile()&&(!hasPoster||!same)){
                        Bitmap previous=decode(null,cached.getPath(),target);
                        ui.post(()->{if(id==revision&&foreground&&previous!=null){poster.setImageBitmap(previous);displayedPosterUri=null;}});
                    }
                    if(force||!cached.exists()||!same){
                        if(!wallWorkCurrent(id))throw new java.util.concurrent.CancellationException();
                        Map<String,Object> result=getPluginWallpaper(uuid,fallback,saved.isFile()?knownPoster:null,id);
                        if(!wallWorkCurrent(id))throw new java.util.concurrent.CancellationException();
                        if(result.get("fallback") instanceof Number n)actualFallback=n.intValue();
                        waiting=Boolean.TRUE.equals(result.get("pending"));
                        if("video".equals(result.get("type"))&&result.get("uri") instanceof String source&&!source.startsWith("file:")){
                            uri=source;success=true;
                            confirmedVideo=!waiting&&result.get("fallback") instanceof Number;
                        }
                        if(result.get("bytes") instanceof byte[] bytes&&bytes.length>0){
                            String returnedPoster=result.get("posterUri") instanceof String p?p:null;
                            // Skip redundant decoding when the same provider image is already displayed.
                            boolean identical=hasPoster&&same&&saved.isFile()
                                && (returnedPoster==null||returnedPoster.equals(knownPoster))&&sameBytes(saved,bytes);
                            if(identical){decodedPoster=returnedPoster;success=true;confirmedStill=!waiting&&"image".equals(result.get("type"));}
                            else{
                                bitmap=decode(bytes,null,target);
                                if(bitmap!=null){
                                    File tmp=new File(saved.getPath()+".tmp");
                                    try(FileOutputStream out=new FileOutputStream(tmp)){out.write(bytes);}
                                    if(!tmp.renameTo(saved))tmp.delete();
                                    decodedPoster=returnedPoster;
                                    success=true;confirmedStill=!waiting&&"image".equals(result.get("type"));
                                }
                            }
                        }
                    }else{uri=previousUri;success=true;}
                    if((!success||waiting)&&uri==null&&same&&previousUri!=null)uri=previousUri;
                }
            }catch(java.util.concurrent.CancellationException ignored){
                // Stale foreground work is discarded by the UI completion below.
            }catch(Exception e){
                Log.w("PowerLauncher","Wallpaper unavailable",e);
                if(POWERBACKDROP_UUID.equals(uuid)){waiting=true;if(uri==null)uri=previousUri;}
            }
            Bitmap result=bitmap;String source=uri,posterToken=decodedPoster;boolean ok=success, retry=waiting,
                stillOnly=confirmedStill,videoConfirmed=confirmedVideo;int deliveredFallback=actualFallback;
            ui.post(()->{
                busy=false;if(closed||!foreground){pending=true;return;}
                if(id==revision){
                    if(stillOnly||(result!=null&&source==null&&!retry)){
                        stopVideo();activeUri=null;displayedPosterUri=null;providerFallback=0;activeFallback=0;videoWatchdog.clearAssignment();
                    }
                    if(result!=null){poster.setImageBitmap(result);displayedPosterUri=posterToken;}
                    else if(posterToken!=null)displayedPosterUri=posterToken;
                    if(source!=null){
                        // Only a successful provider video response acknowledges
                        // a quality request. A pending or reused cache does not.
                        if(videoConfirmed){
                            activeFallback=Math.max(0,Math.min(2,deliveredFallback));
                            providerFallback=activeFallback;
                        }
                        if(allowVideo)play(source);else{stopVideo();activeUri=source;}
                    }
                    providerPending=retry;
                    if(!retry)providerRetry=0;
                    if(ok){
                        wallKey=configKey;
                        if(!retry&&!uuid.isEmpty()&&(force||!same))prefs.edit().putLong("lastFetch",System.currentTimeMillis()).apply();
                    }else if(uuid.isEmpty()&&!same&&image.isEmpty()&&local.isEmpty()&&!still.isFile()&&!movie.isFile()){
                        poster.setImageDrawable(null);wallKey=configKey;
                    }
                }
                if(pending||id!=revision){pending=false;wallpaper(true);}
                else if(!uuid.isEmpty()&&retry){
                    // Keep checking a pending PowerBackdrop request at a slower
                    // cadence after the initial preparation window; never give up.
                    long delay=providerRetry<48?Math.min(30000L,5000L << Math.min(providerRetry,3)):120000L;
                    if(providerRetry<48)providerRetry++;
                    ui.postDelayed(poll,delay);
                }
                else if(!uuid.isEmpty())ui.postDelayed(poll,1800000);
                else if(!album.isEmpty())ui.postDelayed(poll,interval-System.currentTimeMillis()%interval);
                else if(timed)ui.postDelayed(poll,3600000-System.currentTimeMillis()%3600000);
            });
        });
    }
    private boolean sameBytes(File file,byte[] bytes){
        if(file.length()!=bytes.length)return false;
        try(FileInputStream in=new FileInputStream(file)){
            byte[] buffer=new byte[8192];int offset=0,n;
            while((n=in.read(buffer))>0){
                if(offset+n>bytes.length)return false;
                for(int i=0;i<n;i++)if(buffer[i]!=bytes[offset+i])return false;
                offset+=n;
            }
            return offset==bytes.length;
        }catch(IOException e){return false;}
    }
}


