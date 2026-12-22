package com.omeda.arc;

import android.content.Context;
import android.net.Uri;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.SurfaceView;
import android.widget.FrameLayout;
import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.VideoSize;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.DecoderCounters;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.analytics.AnalyticsListener;
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector;
import java.util.ArrayList;
import org.json.JSONObject;

/** Finite local PowerBackdrop videos only. No texture copies, audio, software
 * codec fallback, network buffering, or display refresh-rate switching. All
 * player calls are on Home's UI looper; ExoPlayer decodes on its own thread. */
@UnstableApi
final class HardwareWallpaperPlayer {
    interface Callbacks {
        void firstFrame();
        void failure(String reason);
    }
    final SurfaceView surface;
    private final ExoPlayer player;
    private final FrameLayout root;
    private final long start=SystemClock.elapsedRealtime(),cpuStart=android.os.Process.getElapsedCpuTime();
    private long firstFrameMs=-1;
    private String decoder="";
    private int fixedWidth, fixedHeight;
    private boolean released;
    private final PlaybackHealth health=new PlaybackHealth();
    private int inputCount,inputMax;
    private long inputTotal;

    HardwareWallpaperPlayer(Context context, FrameLayout root, ResourcePolicy.Profile profile, Callbacks callbacks){
        this.root=root;
        surface=new SurfaceView(context);
        surface.setFocusable(false);surface.setClickable(false);
        surface.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        DefaultRenderersFactory renderers=new DefaultRenderersFactory(context)
            .setMediaCodecSelector((mime,secure,tunneled)->{
                var candidates=MediaCodecSelector.DEFAULT.getDecoderInfos(mime,secure,tunneled);
                if(!mime.startsWith("video/"))return candidates;
                var hardware=new ArrayList<androidx.media3.exoplayer.mediacodec.MediaCodecInfo>();
                for(var info:candidates)if(info.hardwareAccelerated)hardware.add(info);
                return hardware;
            }).setEnableDecoderFallback(true);
        DefaultLoadControl buffers=new DefaultLoadControl.Builder()
            .setBufferDurationsMs(1000,5000,250,500)
            .setTargetBufferBytes(profile.videoMb()*1024*1024).build();
        player=new ExoPlayer.Builder(context,renderers).setLoadControl(buffers).build();
        try{
        player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO,true)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT,true).build());
        player.setVolume(0);
        player.setRepeatMode(Player.REPEAT_MODE_ONE);
        player.setVideoChangeFrameRateStrategy(C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF);
        player.addAnalyticsListener(new AnalyticsListener(){
            @Override public void onVideoDecoderInitialized(EventTime event,String name,long timestamp,long duration){
                decoder=name;
            }
        });
        player.addListener(new Player.Listener(){
            @Override public void onRenderedFirstFrame(){
                if(released)return;
                if(firstFrameMs<0){firstFrameMs=SystemClock.elapsedRealtime();callbacks.firstFrame();}
            }
            @Override public void onVideoSizeChanged(VideoSize size){resize(size.width,size.height,size.pixelWidthHeightRatio);}
            @Override public void onPlayerError(PlaybackException error){
                if(!released)callbacks.failure(error.getErrorCodeName());
            }
        });
        }catch(RuntimeException e){
            try{player.release();}catch(RuntimeException releaseError){e.addSuppressed(releaseError);}
            throw e;
        }
    }

    void start(Uri uri){
        root.addView(surface,0,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        player.setVideoSurfaceView(surface);
        player.setMediaItem(MediaItem.fromUri(uri));
        player.prepare();
        player.play();
    }

    private void resize(int width,int height,float pixelRatio){
        if(released||width<=0||height<=0||width>4096||height>4096||fixedWidth==width&&fixedHeight==height)return;
        fixedWidth=width;fixedHeight=height;
        int rw=root.getWidth(),rh=root.getHeight();
        if(rw>0&&rh>0){
            // Centre-crop to match the poster; physical video buffer remains at
            // the decoded resolution even if Fire OS renders UI at 1080p.
            double aspect=(double)width*Math.max(.1f,pixelRatio)/height;
            int vw=rw,vh=rh;
            if((double)rw/rh>aspect)vh=(int)Math.ceil(rw/aspect);
            else vw=(int)Math.ceil(rh*aspect);
            surface.setLayoutParams(new FrameLayout.LayoutParams(vw,vh,Gravity.CENTER));
        }
        surface.getHolder().setFixedSize(width,height);
    }

    int renderedFrames(){
        DecoderCounters counters=player.getVideoDecoderCounters();
        if(counters==null)return -1;
        counters.ensureUpdated();return counters.renderedOutputBufferCount;
    }

    record Progress(int frames,long position,boolean surfaceReady,boolean playing,boolean buffering) {}
    Progress progress(){
        return new Progress(renderedFrames(),player.getCurrentPosition(),
            surface.getHolder().getSurface().isValid(),player.isPlaying(),player.getPlaybackState()==Player.STATE_BUFFERING);
    }
    void resumeIfPaused(){
        if(!released&&player.getPlaybackState()==Player.STATE_READY&&!player.getPlayWhenReady())player.play();
    }

    void navigation(long delay){
        if(delay<0||delay>10000||inputCount>=1000000)return;
        inputCount++;inputTotal+=delay;inputMax=Math.max(inputMax,(int)delay);
    }
    boolean underperforming(boolean eligible){
        DecoderCounters counters=player.getVideoDecoderCounters();
        Format format=player.getVideoFormat();
        if(counters==null||format==null||firstFrameMs<0){health.reset();return false;}
        counters.ensureUpdated();
        return health.observe(counters.renderedOutputBufferCount,counters.droppedBufferCount,
            SystemClock.elapsedRealtime()-firstFrameMs,Math.round(format.frameRate),eligible);
    }

    boolean healthySample(){return health.healthy();}

    JSONObject snapshot(String revision,String state,String reason){
        JSONObject data=new JSONObject();
        try{
            DecoderCounters counters=player.getVideoDecoderCounters();
            if(counters!=null)counters.ensureUpdated();
            Format format=player.getVideoFormat();
            long now=SystemClock.elapsedRealtime();
            data.put("revision",revision).put("state",state)
                .put("decoder",decoder).put("reason",reason)
                .put("width",format==null?0:Math.max(0,format.width))
                .put("height",format==null?0:Math.max(0,format.height))
                .put("fps",format==null?0:Math.max(0,Math.round(format.frameRate)))
                .put("rendered",counters==null?0:Math.max(0,counters.renderedOutputBufferCount))
                .put("dropped",counters==null?0:Math.max(0,counters.droppedBufferCount))
                .put("startup_ms",firstFrameMs<0?0:Math.min(120000,firstFrameMs-start))
                .put("sample_ms",firstFrameMs<0?0:Math.min(86400000,now-firstFrameMs))
                .put("cpu_ms",Math.min(86400000,Math.max(0,android.os.Process.getElapsedCpuTime()-cpuStart)))
                .put("memory_kb",0).put("input_count",inputCount)
                .put("input_avg_ms",inputCount==0?0:inputTotal/inputCount).put("input_max_ms",inputMax);
        }catch(org.json.JSONException ignored){}
        return data;
    }

    void release(){
        if(released)return;
        released=true;
        try{try{player.clearVideoSurfaceView(surface);}finally{player.release();}}
        finally{root.removeView(surface);}
    }
}
