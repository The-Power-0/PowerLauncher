package com.omeda.arc;

/** Foreground-only local playback policy. All times use the monotonic clock.
 * A moving playback position alone is not proof of rendered video. */
final class VideoWatchdog {
    private static final long STALL_MS=4000, MAX_SAMPLE_GAP_MS=10000;
    private static final long STABLE_RETRY_MS=60000, STABLE_RESTORE_MS=300000;
    private static final long RESTORE_COOLDOWN_MS=900000;
    private static final long[] DELAYS={1800,2100,1900};
    private static final long[] RETRIES={750,2000,4000,8000,15000,30000,60000};
    private String source;
    private int lastFrames=-1,failures,decoderFailures,delayIndex;
    private long lastSample=-1,lastProgress=-1,stableSince=-1,lastPosition=-1;
    private long pressureUntil,restoreAfter;
    private boolean progressed;

    void begin(String uri,long now){
        if(!uri.equals(source)){source=uri;failures=0;decoderFailures=0;delayIndex=0;}
        baseline(-1,-1,now);stableSince=-1;
    }

    void clearAssignment(){
        source=null;failures=0;decoderFailures=0;delayIndex=0;restoreAfter=0;
        lastFrames=-1;lastProgress=-1;lastSample=-1;stableSince=-1;progressed=false;
    }

    void resetBudget(){failures=0;decoderFailures=0;stableSince=-1;}
    long nextDelay(){long delay=DELAYS[delayIndex];delayIndex=(delayIndex+1)%DELAYS.length;return delay;}

    void firstFrame(int frames,long position,long now){
        baseline(frames,position,now);
        stableSince=now;
    }

    private void baseline(int frames,long position,long now){
        lastFrames=frames;lastPosition=position;lastSample=now;lastProgress=now;progressed=false;
    }

    /** Returns a reason only after an uninterrupted stall window. A delayed UI
     * callback or a decoder counter reset gets a fresh baseline. */
    String observe(int frames,long position,boolean surfaceReady,boolean playing,boolean buffering,long now){
        progressed=false;
        if(lastSample<0||now<lastSample||now-lastSample>MAX_SAMPLE_GAP_MS){
            baseline(frames,position,now);stableSince=-1;return null;
        }
        boolean positionMoved=position>=0&&lastPosition>=0&&position!=lastPosition;
        lastPosition=position;lastSample=now;
        if(surfaceReady&&frames>=0&&(lastFrames<0||frames<lastFrames)){
            baseline(frames,position,now);stableSince=-1;
            return null; // new decoder or counters freshly initialized
        }
        if(surfaceReady&&frames>=0&&frames>lastFrames){
            progressed=true;lastFrames=frames;lastProgress=now;
            if(playing&&stableSince<0)stableSince=now;
            if(!playing)stableSince=-1;
            return null;
        }
        // Invalid surfaces, buffering and clocks advancing without rendered
        // frames are all treated as interruptions, not successful playback.
        stableSince=-1;
        if(now-lastProgress<STALL_MS)return null;
        if(!surfaceReady)return "video surface unavailable";
        if(frames<0)return "decoder counters unavailable";
        if(buffering)return "video buffering stalled";
        if(!playing)return "video playback paused or suppressed";
        return positionMoved?"rendered frames stalled while clock advanced":"rendered frames stalled";
    }

    boolean progressed(){return progressed;}
    boolean inGrace(long now){return now<pressureUntil;}
    void pressure(long now,long duration){
        pressureUntil=Math.max(pressureUntil,now+duration);
        stableSince=-1;
    }
    /** No terminal retry state. Attempt count saturates with the backoff. */
    long failureDelay(long now,boolean memoryPressure){
        int index=Math.min(failures,RETRIES.length-1);
        failures=Math.min(failures+1,RETRIES.length);
        if(!memoryPressure&&!inGrace(now))decoderFailures=Math.min(decoderFailures+1,3);
        stableSince=-1;
        return RETRIES[index];
    }
    boolean canDowngrade(long now){return decoderFailures>=3&&!inGrace(now);}
    void interruptStability(){stableSince=-1;}
    void healthySample(long now){
        if(stableFor(now,STABLE_RETRY_MS)){failures=0;decoderFailures=0;}
    }
    private boolean stableFor(long now,long duration){
        return !inGrace(now)&&stableSince>=0&&now-stableSince>=duration
            &&lastSample>=0&&now-lastSample<=MAX_SAMPLE_GAP_MS;
    }
    void fallbackRequested(long now){restoreAfter=Math.max(restoreAfter,now+STABLE_RESTORE_MS);}
    boolean canRestore(long now){return now>=restoreAfter&&stableFor(now,STABLE_RESTORE_MS);}
    void restorationAttempted(long now){restoreAfter=now+RESTORE_COOLDOWN_MS;}
}
