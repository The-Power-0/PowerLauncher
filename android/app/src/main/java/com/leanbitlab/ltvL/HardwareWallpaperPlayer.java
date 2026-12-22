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
import androidx.media3.datasource.ContentDataSource;
import androidx.media3.exoplayer.source.ProgressiveMediaSource;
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
    private final Context context;
    private final boolean experimentalAsync;
    private int videoWidth,videoHeight;
    private float pixelRatio=1f;
    private final android.view.View.OnLayoutChangeListener rootSizeChanged=(view,l,t,r,b,ol,ot,or_,ob)->{
        if(r-l!=or_-ol||b-t!=ob-ot)layoutSurface();
    };
    private final long start=SystemClock.elapsedRealtime(),cpuStart=android.os.Process.getElapsedCpuTime();
    private long firstFrameMs=-1,bufferingSince=-1,lastLoopLog=-15000;
    private String decoder="";
    private int fixedWidth, fixedHeight;
    private boolean released;
    private final PlaybackHealth health=new PlaybackHealth();
    private int inputCount,inputMax;
    private long inputTotal;

    HardwareWallpaperPlayer(Context context, FrameLayout root, ResourcePolicy.Profile profile, boolean experimentalAsync, Callbacks callbacks){
        this.root=root;this.context=context.getApplicationContext();this.experimentalAsync=experimentalAsync;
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
        if(experimentalAsync)renderers.forceEnableMediaCodecAsynchronousQueueing();
        DefaultLoadControl buffers=new DefaultLoadControl.Builder()
            .setBufferDurationsMs(profile.minBufferMs(),profile.maxBufferMs(),profile.startupBufferMs(),profile.rebufferMs())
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
            @Override public void onPlaybackStateChanged(int state){
                if(released)return;
                long now=SystemClock.elapsedRealtime();
                if(state==Player.STATE_BUFFERING&&bufferingSince<0){
                    bufferingSince=now;
                    android.util.Log.i("PowerLauncher","Wallpaper buffering began: position_ms="+player.getCurrentPosition()
                        +" buffered_ahead_ms="+player.getTotalBufferedDuration()+" startup="+(firstFrameMs<0));
                }else if(state!=Player.STATE_BUFFERING&&bufferingSince>=0){
                    android.util.Log.i("PowerLauncher","Wallpaper buffering ended: duration_ms="+(now-bufferingSince)
                        +" state="+state+" position_ms="+player.getCurrentPosition());
                    bufferingSince=-1;
                }
            }
            @Override public void onPositionDiscontinuity(Player.PositionInfo oldPosition,Player.PositionInfo newPosition,int reason){
                long now=SystemClock.elapsedRealtime();
                if(!released&&reason==Player.DISCONTINUITY_REASON_AUTO_TRANSITION&&now-lastLoopLog>=15000){
                    lastLoopLog=now;
                    android.util.Log.i("PowerLauncher","Wallpaper loop/transition: from_ms="+oldPosition.positionMs
                        +" to_ms="+newPosition.positionMs);
                }
            }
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
        root.addOnLayoutChangeListener(rootSizeChanged);
        player.setVideoSurfaceView(surface);
        // Only a verified PowerBackdrop content URI reaches this engine.
        // ContentDataSource reads a provider-backed file descriptor; it never
        // copies the entire MP4 into the launcher or opens a network socket.
        player.setMediaSource(new ProgressiveMediaSource.Factory(()->new ContentDataSource(context))
            .createMediaSource(MediaItem.fromUri(uri)));
        player.prepare();
        player.play();
    }

    private void resize(int width,int height,float ratio){
        if(released||width<=0||height<=0||width>4096||height>4096)return;
        videoWidth=width;videoHeight=height;pixelRatio=ratio;
        layoutSurface();
        if(fixedWidth!=width||fixedHeight!=height){
            fixedWidth=width;fixedHeight=height;
            surface.getHolder().setFixedSize(width,height);
        }
    }
    private void layoutSurface(){
        if(released||videoWidth<=0||videoHeight<=0)return;
        int rw=root.getWidth(),rh=root.getHeight();
        if(rw<=0||rh<=0)return;
        double aspect=(double)videoWidth*Math.max(.1f,pixelRatio)/videoHeight;
        int vw=rw,vh=rh;
        if((double)rw/rh>aspect)vh=(int)Math.ceil(rw/aspect);
        else vw=(int)Math.ceil(rh*aspect);
        android.view.ViewGroup.LayoutParams existing=surface.getLayoutParams();
        if(existing!=null&&existing.width==vw&&existing.height==vh)return;
        surface.setLayoutParams(new FrameLayout.LayoutParams(vw,vh,Gravity.CENTER));
    }
    boolean experimentalAsync(){return experimentalAsync;}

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
        boolean poor=health.observe(counters.renderedOutputBufferCount,counters.droppedBufferCount,
            SystemClock.elapsedRealtime()-firstFrameMs,Math.round(format.frameRate),eligible);
        if(health.valid())android.util.Log.i("PowerLauncher","Wallpaper interval: "+intervalSummary()
            +" source_fps="+format.frameRate+" buffered_ahead_ms="+player.getTotalBufferedDuration());
        return poor;
    }

    boolean healthySample(){return health.healthy();}
    String intervalSummary(){return String.format(java.util.Locale.ROOT,"%.1f rendered FPS, %.1f%% dropped",
        health.intervalFps(),health.dropPercent());}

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
        released=true;root.removeOnLayoutChangeListener(rootSizeChanged);
        try{try{player.clearVideoSurfaceView(surface);}finally{player.release();}}
        finally{root.removeView(surface);}
    }
}
