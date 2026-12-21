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

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.content.FileProvider;
import androidx.annotation.RequiresApi;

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
    private Map<String, Object> getPluginWallpaper(String uuid) {
        ResolveInfo provider = findWallpaperProvider(uuid);
        if (provider == null || provider.serviceInfo == null) {
            return new HashMap<>();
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

        if (!bindService(serviceIntent, connection, Context.BIND_AUTO_CREATE)) {
            return new HashMap<>();
        }

        try {
            IWallpaperProviderService service = serviceFuture.get(10, TimeUnit.SECONDS);
            // WallpaperType.IMAGE / WallpaperType.VIDEO
            List<Wallpaper> usable = new ArrayList<>();
            for (Wallpaper wallpaper : service.getWallpapers(Event.TimeElapsed.INSTANCE)) {
                if (wallpaper != null && !wallpaper.getUri().isEmpty()
                        && (wallpaper.getType() == 0 || wallpaper.getType() == 4)) {
                    usable.add(wallpaper);
                }
            }
            if (usable.isEmpty()) {
                return new HashMap<>();
            }
            Wallpaper chosen = usable.get(new Random().nextInt(usable.size()));
            Map<String, Object> result = new HashMap<>();
            if (chosen.getType() == 4) {
                // Video: hand the uri to the player, no download.
                result.put("type", "video");
                result.put("uri", chosen.getUri());
            } else {
                String uri = chosen.getUri();
                result.put("type", "image");
                result.put("bytes", uri.startsWith("content://") ? loadContentUriImage(uri) : downloadImage(uri));
            }
            return result;
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Error fetching plugin wallpaper", e);
            return new HashMap<>();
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
        ActivityCompat.requestPermissions(
                this,
                new String[]{PERMISSION_READ_TV_LISTINGS},
                REQUEST_CODE_READ_TV_LISTINGS);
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
                TvContract.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS,
                TvContract.WatchNextPrograms.COLUMN_INTENT_URI,
                TvContract.WatchNextPrograms.COLUMN_WATCH_NEXT_TYPE
            };

            String sortOrder = TvContract.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS + " DESC";

            try (Cursor cursor = getContentResolver().query(
                    TvContract.WatchNextPrograms.CONTENT_URI,
                    projection,
                    null,
                    null,
                    sortOrder)) {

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

                            item.put("progressPercent", 0);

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
        android.util.Log.d("MainActivity", "Loading content URI image: " + contentUri);
        try {
            android.net.Uri uri = android.net.Uri.parse(contentUri);
            android.util.Log.d("MainActivity", "Parsed URI: " + uri);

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

        private final ExecutorService data = Executors.newSingleThreadExecutor();
    private final ExecutorService images = Executors.newFixedThreadPool(2);
    private final ExecutorService walls = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final LruCache<String,Bitmap> cache = new LruCache<String,Bitmap>(10*1024*1024) {
        protected int sizeOf(String k,Bitmap b){return b.getAllocationByteCount();}
    };
    private SharedPreferences legacy, prefs;
    private LinearLayout home;
    private FrameLayout root;
    private ImageView poster;
    private VideoView video;
    private File docs;
    private boolean foreground, busy, pending, dirty=true;
    private final BroadcastReceiver packages=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            cache.evictAll();dirty=true;
            if(foreground)reload();
        }
    };
    private volatile int generation;
    private int revision, width, accent;
    private void visibleArt(View v){
        if(v instanceof ImageView img && img.getTag(R.id.native_pkg) instanceof String pkg && img.getTag()==null && img.getGlobalVisibleRect(new Rect()))art(img,pkg,generation);
        if(v instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++)visibleArt(group.getChildAt(i));
    }
    private String focused;
    private volatile String activeUri;
    private final Runnable poll = () -> wallpaper(true);
    private final Map<String,String> labels = new HashMap<>();
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private boolean flag(String k,boolean d){return prefs.getBoolean(k,legacy.getBoolean("flutter."+k,d));}
    private String setting(String k){return prefs.getString(k,legacy.getString("flutter."+k,""));}
    private void toast(String t){Toast.makeText(this,t,Toast.LENGTH_SHORT).show();}
    private LinearLayout line(boolean horizontal){
        LinearLayout v=new LinearLayout(this);
        v.setOrientation(horizontal?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }
    private TextView text(String s,int size){
        TextView v=new TextView(this);
        v.setText(s);v.setTextSize(size);v.setTextColor(Color.WHITE);
        v.setSingleLine();v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        v.setShadowLayer(5,0,2,Color.BLACK);
        v.setPadding(dp(9),dp(6),dp(9),dp(6));return v;
    }
    private void decorate(View v,boolean on){
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(on?0xe42b405e:0xc4151c2a);bg.setCornerRadius(dp(9));
        if(on)bg.setStroke(dp(2),accent);
        v.setBackground(bg);
    }
    private void interactive(View v,String key,Runnable click){
        v.setFocusable(true);v.setClickable(true);decorate(v,false);
        v.setOnClickListener(x->click.run());
        v.setOnFocusChangeListener((x,on)->{
            if(on)focused=key;
            decorate(x,on);
            float scale=on&&flag("app_highlight_animation_enabled",true)?1.045f:1;
            x.animate().scaleX(scale).scaleY(scale).setDuration(95).start();
        });
    }
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        prefs=getSharedPreferences("native_home",0);
        legacy=getSharedPreferences("FlutterSharedPreferences",0);
        docs=getDir("flutter",0);
        width=getResources().getDisplayMetrics().widthPixels;
        try{accent=Color.parseColor("#"+setting("accent_color"));}catch(Exception e){accent=0xff51dfff;}
        root=new FrameLayout(this);root.setBackgroundColor(0xff101828);
        poster=new ImageView(this);poster.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(poster,-1,-1);
        View shade=new View(this);shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0x77051020,0x11051020,0xb5051020}));root.addView(shade,-1,-1);
        LinearLayout body=line(false);body.setGravity(Gravity.TOP);
        body.setPadding(dp(30),dp(15),dp(30),0);
        LinearLayout bar=line(true);
        bar.addView(text("PowerLauncher",20),new LinearLayout.LayoutParams(0,-2,1));
        TextView network=text("",14);bar.addView(network);
        if(flag("show_network_indicator_in_status_bar",true)){
            try{
                ConnectivityManager cm=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
                NetworkCapabilities caps=cm.getNetworkCapabilities(cm.getActiveNetwork());
                network.setText(caps==null?"Offline":caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)?"Wi-Fi":"Connected");
            }catch(RuntimeException ignored){}
        }
        TextClock clock=new TextClock(this);
        String time=setting("time_format");
        if(time.isEmpty())time=android.text.format.DateFormat.is24HourFormat(this)?"HH:mm":"h:mm a";
        if(flag("show_date_in_status_bar",false))time="EEE, MMM d   "+time;
        clock.setFormat12Hour(time);clock.setFormat24Hour(time);clock.setTextSize(18);clock.setTextColor(Color.WHITE);
        clock.setPadding(0,0,dp(22),0);bar.addView(clock);
        clock.setVisibility(flag("show_time_in_status_bar",true)?View.VISIBLE:View.GONE);
        TextView menu=text("Settings",15);interactive(menu,"menu",this::settings);bar.addView(menu);
        body.addView(bar,-1,-2);
        ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);
        home=line(false);home.setGravity(Gravity.TOP);home.setPadding(0,dp(14),0,dp(36));
        scroll.addView(home,-1,-2);body.addView(scroll,-1,-1);
        root.addView(body,-1,-1);setContentView(root);
        home.getViewTreeObserver().addOnScrollChangedListener(()->visibleArt(home));
        IntentFilter changes=new IntentFilter();
        changes.addAction(Intent.ACTION_PACKAGE_ADDED);
        changes.addAction(Intent.ACTION_PACKAGE_REMOVED);
        changes.addAction(Intent.ACTION_PACKAGE_CHANGED);
        changes.addDataScheme("package");
        registerReceiver(packages,changes);
        boolean online=flag("reddit_wallpaper_enabled",false)||flag("openverse_slideshow_enabled",false)||flag("unsplash_slideshow_enabled",false);
        if(prefs.getBoolean("classic",online))classic();
    }
    private void classic(){
        startActivity(new Intent(this,ClassicActivity.class));finish();
    }
    @Override protected void onResume(){
        super.onResume();if(isFinishing())return;
        foreground=true;WallpaperRefreshReceiver.setListener(()->{
            if(foreground&&WallpaperRefreshReceiver.consumePending(this)) wallpaper(true);
        });
        boolean refresh=WallpaperRefreshReceiver.consumePending(this);
        wallpaper(refresh||poster.getDrawable()==null||System.currentTimeMillis()-prefs.getLong("lastFetch",0)>1800000);
        if(dirty||home.getChildCount()==0||flag("show_watch_next_section",false))reload();
        else visibleArt(home);
    }
    @Override protected void onPause(){
        foreground=false;revision++;ui.removeCallbacks(poll);
        WallpaperRefreshReceiver.setListener(null);stopVideo();super.onPause();
    }
    @Override protected void onDestroy(){
        unregisterReceiver(packages);generation++;
        data.shutdownNow();images.shutdownNow();walls.shutdownNow();cache.evictAll();super.onDestroy();
    }
    @Override public void onTrimMemory(int level){super.onTrimMemory(level);if(level>=20)cache.evictAll();}
    @Override public void onBackPressed(){if(home.getChildCount()>0)home.requestFocus(View.FOCUS_FORWARD);}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);onBackPressed();}
    @Override public boolean onKeyDown(int key,KeyEvent e){
        if(key==KeyEvent.KEYCODE_MENU){if(e.getRepeatCount()==0)settings();return true;}
        return super.onKeyDown(key,e);
    }
    private int number(String key,int fallback){
        Object value=legacy.getAll().get("flutter."+key);
        return value instanceof Number n?n.intValue():fallback;
    }
    private void chooseImage(String key,boolean movie){
        prefs.edit().putString("picker",key).apply();
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE);
        if("album".equals(key))i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);
        i.setType(movie?"video/*":"image/*");
        try{startActivityForResult(i,52);}catch(ActivityNotFoundException e){toast("Install a document picker or select PowerBackdrop");}
    }
    @Override protected void onActivityResult(int code,int result,Intent intent){
        super.onActivityResult(code,result,intent);
        if(code!=52||result!=RESULT_OK||intent==null )return;
        String key=prefs.getString("picker","");
        if(key.isEmpty())return;
        if(key.equals("album")){
            android.content.ClipData clip=intent.getClipData();
            List<String> items=new ArrayList<>();
            try{
                for(int n=0;n<(clip==null?1:Math.min(50,clip.getItemCount()));n++){
                    Uri u=clip==null?intent.getData():clip.getItemAt(n).getUri();
                    if(u==null||!"content".equals(u.getScheme()))continue;
                    getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    items.add(u.toString());
                }
                if(!items.isEmpty())prefs.edit().remove("picker").remove("localVideo").remove("localPhoto").putString("wallpaper_provider_uuid","").putString("album",android.text.TextUtils.join("\n",items)).apply();
            }catch(SecurityException e){toast("Slideshow access denied");}
            return;
        }
        Uri uri=intent.getData();if(uri==null)return;
        if(!"content".equals(uri.getScheme()))return;
        try{
            getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
            var edit=prefs.edit().putString(key,uri.toString()).remove("picker");
            if(key.equals("localPhoto")||key.equals("localVideo")){
                edit.remove("album").putString("wallpaper_provider_uuid","").remove(key.equals("localPhoto")?"localVideo":"localPhoto");
            }
            edit.apply();dirty=true;cache.evictAll();
        }catch(SecurityException e){toast("This file provider cannot grant persistent access");}
    }
    private Bitmap contentBitmap(String uri,int target){
        byte[] bytes=loadContentUriImage(uri);
        return bytes.length==0?null:decode(bytes,null,target);
    }
    private void category(String pkg){
        ArrayList<String> titles=new ArrayList<>(prefs.getStringSet("groups",Collections.emptySet()));
        Collections.sort(titles);titles.add("Create category…");
        new AlertDialog.Builder(this).setTitle("Add or remove from category").setItems(titles.toArray(new String[0]),(d,n)->{
            if(n<titles.size()-1){toggleGroup(titles.get(n),pkg);return;}
            EditText input=new EditText(this);input.setSingleLine();
            new AlertDialog.Builder(this).setTitle("Category name").setView(input)
                .setPositiveButton("Create",(dialog,k)->{
                    String name=input.getText().toString().trim();
                    if(!name.isEmpty()&&name.length()<=48)toggleGroup(name,pkg);
                }).setNegativeButton("Cancel",null).show();
        }).show();
    }
    private void toggleGroup(String name,String pkg){
        Set<String> groups=new HashSet<>(prefs.getStringSet("groups",Collections.emptySet()));
        String key="group."+name;
        Set<String> members=new HashSet<>(prefs.getStringSet(key,Collections.emptySet()));
        if(!members.remove(pkg))members.add(pkg);
        if(members.isEmpty())groups.remove(name);else groups.add(name);
        prefs.edit().putStringSet("groups",groups).putStringSet(key,members).apply();reload();
    }
    private void settings(){
        String[] options={"Wallpaper source","Refresh wallpaper","Columns","Watch Next","Focus animation","System settings","Classic mode · Menu to return","Choose wallpaper image","Choose looping video","Show or hide category titles","Screensaver settings","Choose slideshow images · 10 minutes"};
        new AlertDialog.Builder(this).setTitle("PowerLauncher   0.9.0 Beta").setItems(options,(d,i)->{
            switch(i){
                case 0 -> sources();
                case 1 -> wallpaper(true);
                case 2 -> new AlertDialog.Builder(this).setTitle("Apps per row").setItems(new String[]{"4","5","6","7","8"},(x,n)->{
                    prefs.edit().putInt("columns",n+4).apply();reload();
                }).show();
                case 3 -> {
                    boolean next=!flag("show_watch_next_section",false);
                    prefs.edit().putBoolean("show_watch_next_section",next).apply();
                    if(next&&!checkWatchNextPermission())requestWatchNextPermission();
                    else reload();
                }
                case 4 -> {boolean on=!flag("app_highlight_animation_enabled",true);prefs.edit().putBoolean("app_highlight_animation_enabled",on).apply();toast(on?"Animation on":"Animation off");}
                case 5 -> open(new Intent(Settings.ACTION_SETTINGS));
                case 7 -> chooseImage("localPhoto",false);
                case 8 -> chooseImage("localVideo",true);
                case 9 -> {prefs.edit().putBoolean("show_category_titles",!flag("show_category_titles",true)).apply();reload();}
                case 11 -> chooseImage("album",false);
                case 10 -> open(new Intent("android.settings.DREAM_SETTINGS"));
                case 6 -> {prefs.edit().putBoolean("classic",true).apply();classic();}
            }
        }).show();
    }
    private void open(Intent intent){
        try{if(intent==null)throw new ActivityNotFoundException();startActivity(intent);}
        catch(Exception e){toast("Unavailable on this TV");}
    }
    private void sources(){
        List<Map<String,Serializable>> list=getWallpaperProviders();
        List<String> names=new ArrayList<>();names.add("Use Classic selection");names.add("Local wallpaper");
        for(var row:list)names.add((String)row.get("name"));
        new AlertDialog.Builder(this).setTitle("Wallpaper source").setItems(names.toArray(new String[0]),(d,i)->{
            var edit=prefs.edit();
            if(i==0)edit.remove("wallpaper_provider_uuid");
            else edit.putString("wallpaper_provider_uuid",i==1?"":(String)list.get(i-2).get("uuid"));
            edit.remove("album").remove("localPhoto").remove("localVideo").apply();activeUri=null;stopVideo();poster.setImageDrawable(null);wallpaper(true);
        }).show();
    }
    private void launch(String pkg){
        PackageManager pm=getPackageManager();
        Intent i=pm.getLeanbackLaunchIntentForPackage(pkg);
        if(i==null)i=pm.getLaunchIntentForPackage(pkg);
        if(i!=null)prefs.edit().putLong("used."+pkg,System.currentTimeMillis()).apply();
        open(i);
    }
    private void edit(String group,String pkg,List<String> entries){
        String key="order."+group;
        Set<String> pins=new HashSet<>(prefs.getStringSet("pins",Collections.emptySet()));
        new AlertDialog.Builder(this).setTitle(labels.get(pkg)).setItems(new String[]{
            pins.contains(pkg)?"Unpin":"Pin to top","Move earlier","Move later","App info","Restore category order","Categories","Choose banner","Restore banner"
        },(d,n)->{
            if(n==0){if(!pins.remove(pkg))pins.add(pkg);prefs.edit().putStringSet("pins",pins).apply();}
            if(n==1||n==2){
                int from=entries.indexOf(pkg),to=from+(n==1?-1:1);
                if(to<0||to>=entries.size())return;
                List<String> copy=new ArrayList<>(entries);Collections.swap(copy,from,to);
                prefs.edit().putString(key,android.text.TextUtils.join(",",copy)).apply();
            }
            if(n==3){open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+pkg)));return;}
            if(n==5){category(pkg);return;}
            if(n==6){chooseImage("custom_banner_"+pkg,false);return;}
            if(n==7){prefs.edit().remove("custom_banner_"+pkg).apply();cache.remove(pkg);}
            if(n==4)prefs.edit().remove(key).apply();
            reload();
        }).show();
    }
    static class Group {
        String id,title;
        int columns=6;
        boolean horizontal;
        List<String> apps=new ArrayList<>();
        Group(String i,String t){id=i;title=t;}
    }
    private void reload(){
        dirty=true;
        int token=++generation;
        data.execute(()->{
            Map<String,String> names=new HashMap<>();
            PackageManager pm=getPackageManager();
            for(String category:new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER,Intent.CATEGORY_LAUNCHER}){
                for(ResolveInfo r:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(category),0)){
                    String pkg=r.activityInfo.packageName;
                    if(!pkg.equals(getPackageName())&&!names.containsKey(pkg))
                        names.put(pkg,r.loadLabel(pm).toString());
                }
            }
            List<Group> groups=new ArrayList<>();
            Set<String> remaining=new HashSet<>(names.keySet());
            File dbFile=new File(docs,"db.sqlite");
            if(dbFile.isFile())try(SQLiteDatabase db=SQLiteDatabase.openDatabase(dbFile.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                try(Cursor c=db.rawQuery("SELECT package_name FROM apps WHERE hidden=1",null)){
                    while(c.moveToNext()){names.remove(c.getString(0));remaining.remove(c.getString(0));}
                }
                try(Cursor c=db.rawQuery("SELECT id,name,columns_count,type,sort FROM categories ORDER BY [order]",null)){
                    while(c.moveToNext()){
                        Group g=new Group(c.getString(0),c.getString(1));
                        g.columns=c.getInt(2);g.horizontal=c.getInt(3)==0;
                        try(Cursor links=db.rawQuery("SELECT app_package_name FROM apps_categories WHERE category_id=? ORDER BY [order]",new String[]{g.id})){
                            while(links.moveToNext()){
                                String pkg=links.getString(0);
                                if(names.containsKey(pkg)){g.apps.add(pkg);remaining.remove(pkg);}
                            }
                        }
                        if(c.getInt(4)==1)g.apps.sort(Comparator.comparing(names::get,String.CASE_INSENSITIVE_ORDER));
                        if(c.getInt(4)==2)g.apps.sort(Comparator.comparingLong(p->-prefs.getLong("used."+p,0)));
                        groups.add(g);
                    }
                }
            }catch(Exception e){Log.w("PowerLauncher","Layout unavailable",e);groups.clear();remaining=new HashSet<>(names.keySet());}
            Group all=new Group("other","All Apps");
            for(Group g:groups)if("All Apps".equals(g.title))all=g;
            if(!groups.contains(all))groups.add(all);
            List<String> extras=new ArrayList<>(remaining);
            extras.sort(Comparator.comparing(names::get,String.CASE_INSENSITIVE_ORDER));all.apps.addAll(extras);
                        for(String title:new TreeSet<>(prefs.getStringSet("groups",Collections.emptySet()))){
                Group custom=new Group("group."+title,title);
                for(String p:prefs.getStringSet(custom.id,Collections.emptySet()))if(names.containsKey(p))custom.apps.add(p);
                groups.add(0,custom);
            }
            Group pins=new Group("pins","Pinned");pins.horizontal=true;
            for(String pkg:prefs.getStringSet("pins",Collections.emptySet()))if(names.containsKey(pkg))pins.apps.add(pkg);
            groups.add(0,pins);
            for(Group g:groups){
                List<String> order=Arrays.asList(prefs.getString("order."+g.id,"").split(","));
                g.apps.sort(Comparator.comparingInt(p->order.contains(p)?order.indexOf(p):Integer.MAX_VALUE));
            }
            List<Map<String,Object>> next=flag("show_watch_next_section",false)&&Build.VERSION.SDK_INT>=26?getWatchNextItems(12):Collections.emptyList();
            ui.post(()->{
                if(!foreground||generation!=token)return;
                dirty=false;String previous=focused;home.removeAllViews();labels.clear();labels.putAll(names);
                if(!next.isEmpty()){
                    home.addView(text("Watch Next",16));
                    LinearLayout row=strip();
                    for(var item:next){
                        String pkg=(String)item.get("packageName");
                        if(pkg==null||pkg.equals(getPackageName()))continue;
                        LinearLayout v=line(false);
                        ImageView art=new ImageView(this);art.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        v.addView(art,-1,dp(83));v.addView(text((String)item.get("title"),14),-1,-2);
                        String path=(String)item.get("posterUri");
                        if(path!=null)images.execute(()->{
                            if(generation!=token)return;
                            Bitmap b=cache.get(path);
                            if(b==null){
                                if(path.startsWith("content://"))b=contentBitmap(path,360);
                                else if(path.startsWith("https://"))b=decode(downloadImage(path),null,360);
                            }
                            if(b!=null){cache.put(path,b);Bitmap result=b;ui.post(()->{if(token==generation)art.setImageBitmap(result);});}
                        });
                        interactive(v,"watch."+item.get("id"),()->{
                            String action=(String)item.get("intentUri");
                            if(action==null){launch(pkg);return;}
                            try{
                                Intent parsed=Intent.parseUri(action,Intent.URI_INTENT_SCHEME);
                                if(parsed.getData()==null){launch(pkg);return;}
                                Intent play=new Intent(Intent.ACTION_VIEW,parsed.getData()).setPackage(pkg);
                                if(play.resolveActivity(pm)==null)launch(pkg);else open(play);
                            }catch(Exception e){launch(pkg);}
                        });
                        row.addView(v,box(dp(180),-2));
                    }
                }
                View first=null,restore=null;
                for(Group g:groups){
                    if(g.apps.isEmpty())continue;
                    if(flag("show_category_titles",true))home.addView(text(g.title,16));
                    int count=Math.max(3,Math.min(10,prefs.getInt("columns",g.columns)));
                    int w=(width-dp(60))/count-dp(12);
                    LinearLayout row=g.horizontal?strip():null;
                    for(int i=0;i<g.apps.size();i++){
                        if(!g.horizontal&&i%count==0){row=line(true);home.addView(row,-1,-2);}
                        String pkg=g.apps.get(i),key=g.id+"."+pkg;
                        LinearLayout tile=line(false);tile.setPadding(dp(3),dp(3),dp(3),dp(3));
                        ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                        tile.addView(image,-1,w*9/16);tile.addView(text(names.get(pkg),12),-1,-2);
                        interactive(tile,key,()->launch(pkg));
                        tile.setOnLongClickListener(v->{edit(g.id,pkg,g.apps);return true;});
                        row.addView(tile,box(w,-2));
                        if(first==null)first=tile;
                        if(key.equals(previous))restore=tile;
                        image.setTag(R.id.native_pkg,pkg);
                        image.post(()->{if(image.getGlobalVisibleRect(new Rect()))art(image,pkg,token);});
                    }
                }
                if(restore!=null)restore.requestFocus();else if(first!=null&&!"menu".equals(previous))first.requestFocus();
                reportFullyDrawn();
            });
        });
    }
    private LinearLayout strip(){
        HorizontalScrollView scroller=new HorizontalScrollView(this);scroller.setHorizontalScrollBarEnabled(false);
        LinearLayout line=line(true);scroller.addView(line,-2,-2);home.addView(scroller,-1,-2);return line;
    }
    private LinearLayout.LayoutParams box(int w,int h){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w,h);
        int margin=dp(5);p.setMargins(margin,margin,margin,margin);return p;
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
    private void art(ImageView v,String pkg,int token){
        if(token!=generation||!foreground||v.getTag()!=null||images.isShutdown())return;
        v.setTag(pkg);
        Bitmap hit=cache.get(pkg);if(hit!=null){v.setImageBitmap(hit);return;}
        images.execute(()->{
            if(generation!=token)return;
            try{
                PackageManager pm=getPackageManager();
                String path=setting("custom_banner_"+pkg);
                Bitmap b=path.isEmpty()?null:path.startsWith("content://")?contentBitmap(path,360):decode(null,path,360);
                if(b==null){
                    Intent i=pm.getLeanbackLaunchIntentForPackage(pkg);
                    Drawable icon=i==null?null:pm.getActivityBanner(i);
                    if(icon==null)icon=pm.getApplicationBanner(pkg);
                    if(icon==null)icon=pm.getApplicationIcon(pkg);
                    int h=144,w=Math.max(1,Math.min(320,h*Math.max(1,icon.getIntrinsicWidth())/Math.max(1,icon.getIntrinsicHeight())));
                    b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
                    icon.setBounds(0,0,w,h);icon.draw(new Canvas(b));
                }
                Bitmap result=b;cache.put(pkg,result);
                ui.post(()->{if(generation==token)v.setImageBitmap(result);else v.setTag(null);});
            }catch(Exception ignored){/* The label remains usable. */}
        });
    }
    private void stopVideo(){
        if(video!=null){VideoView old=video;video=null;old.stopPlayback();root.removeView(old);}
        poster.setVisibility(View.VISIBLE);
    }
    private void play(String uri){
        if(video!=null&&uri.equals(activeUri))return;
        stopVideo();activeUri=uri;
        Uri source=Uri.parse(uri);
        if(!Arrays.asList("content","https","http","file").contains(source.getScheme()))return;
        VideoView v=new VideoView(this);video=v;
        if(Build.VERSION.SDK_INT>=26)v.setAudioFocusRequest(AudioManager.AUDIOFOCUS_NONE);
        root.addView(v,0,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        v.setOnPreparedListener(player->{
            if(video!=v||!foreground)return;
            player.setLooping(true);player.setVolume(0,0);v.start();
        });
        v.setOnInfoListener((p,what,extra)->{
            if(video==v&&what==MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START)poster.setVisibility(View.INVISIBLE);
            return false;
        });
        v.setOnErrorListener((p,what,extra)->{if(video==v)stopVideo();return true;});
        v.setVideoURI(source);
    }
    private void wallpaper(boolean force){
        if(!foreground)return;
        ui.removeCallbacks(poll);
        if(busy){revision++;pending=true;return;}
        busy=true;int id=++revision;
        String uuid=setting("wallpaper_provider_uuid");
        String suffix="";
        if(flag("time_based_wallpaper_enabled",false)){
            int hour=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            int start=number("time_based_day_start_hour",6);
            int end=number("time_based_night_start_hour",18);
            boolean day=start<=end?hour>=start&&hour<end:hour>=start||hour<end;
            suffix=day?"_day":"_night";
        }
        String base="wallpaper"+suffix;
        File still=new File(docs,uuid.isEmpty()?base:"wallpaper_plugin");
        File movie=new File(docs,base+"_video");
        int target=Math.min(width,1920);
        walls.execute(()->{
            Bitmap bitmap=null;String uri=null;
            try{
                if(uuid.isEmpty()){
                    if(prefs.contains("album")){
                        String[] uris=setting("album").split("\\n");
                        int index=(int)((System.currentTimeMillis()/600000L)%uris.length);
                        bitmap=contentBitmap(uris[index],target);
                    }else if(prefs.contains("localVideo"))uri=setting("localVideo");
                    else if(prefs.contains("localPhoto"))bitmap=contentBitmap(setting("localPhoto"),target);
                    else {
                        if(movie.isFile())uri=Uri.fromFile(movie).toString();
                        if(!still.exists())stillFallback(id,target);
                        else bitmap=decode(null,still.getPath(),target);
                    }
                }else{
                    File saved=new File(getFilesDir(),"native-"+Integer.toHexString(uuid.hashCode())+".jpg");
                    File cached=saved.isFile()?saved:still;
                    if(cached.isFile()&&poster.getDrawable()==null){
                        Bitmap previous=decode(null,cached.getPath(),target);
                        ui.post(()->{if(id==revision&&foreground&&previous!=null)poster.setImageBitmap(previous);});
                    }
                    if(force||!cached.exists()){
                        Map<String,Object> result=getPluginWallpaper(uuid);
                        if("video".equals(result.get("type"))){
                            String value=(String)result.get("uri");
                            if(value!=null&&!value.startsWith("file:"))uri=value;
                        }
                        if(result.get("bytes") instanceof byte[] bytes){
                            bitmap=decode(bytes,null,target);
                            if(bitmap!=null){
                                File tmp=new File(saved.getPath()+".tmp");
                                try(FileOutputStream out=new FileOutputStream(tmp)){out.write(bytes);}
                                if(!tmp.renameTo(saved))tmp.delete();
                            }
                        }
                        if(bitmap!=null||uri!=null)prefs.edit().putLong("lastFetch",System.currentTimeMillis()).apply();
                    }else if(activeUri!=null&&!activeUri.startsWith("file:"))uri=activeUri;
                }
            }catch(Exception e){Log.w("PowerLauncher","Wallpaper unavailable",e);}
            Bitmap result=bitmap;String source=uri;
            ui.post(()->{
                busy=false;if(!foreground)return;
                if(id==revision){
                    if(result!=null){stopVideo();activeUri=null;poster.setImageBitmap(result);}
                    if(source!=null)play(source);
                }
                if(pending){pending=false;wallpaper(true);}
                else if(!uuid.isEmpty())ui.postDelayed(poll,1800000);else if(prefs.contains("album"))ui.postDelayed(poll,600000-System.currentTimeMillis()%600000);else if(flag("time_based_wallpaper_enabled",false))ui.postDelayed(poll,3600000-System.currentTimeMillis()%3600000);
            });
        });
    }
    private void stillFallback(int id,int target){
        Bitmap b=decode(null,new File(docs,"wallpaper").getPath(),target);
        ui.post(()->{if(id==revision&&foreground&&b!=null)poster.setImageBitmap(b);});
    }
}
