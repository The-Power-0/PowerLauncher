package com.omeda.arc;

/** Playback-position watchdog. No frame sampling, networking or Android dependencies. */
final class VideoWatchdog {
    private static final int MAX_RECOVERIES=2;
    private static final int STALLED_SAMPLES=3;
    private static final int STABLE_SAMPLES=12;
    // Vary the interval so short looping clips do not repeatedly line up with a poll.
    private static final long[] DELAYS={4703,5381,4919};
    private String source;
    private int lastPosition=-1,unchanged,advancing,recoveries,delayIndex;

    void begin(String uri){
        if(!uri.equals(source)){source=uri;recoveries=0;delayIndex=0;}
        lastPosition=-1;unchanged=0;advancing=0;
    }
    void resetBudget(){recoveries=0;}
    long nextDelay(){long delay=DELAYS[delayIndex];delayIndex=(delayIndex+1)%DELAYS.length;return delay;}
    boolean stalled(int position){
        if(position<0)return false;
        if(lastPosition>=0){
            // A backwards jump is normal at a looping boundary.
            if(position==lastPosition){unchanged++;advancing=0;}
            else{unchanged=0;if(++advancing>=STABLE_SAMPLES){recoveries=0;advancing=STABLE_SAMPLES;}}
        }
        lastPosition=position;
        return unchanged>=STALLED_SAMPLES;
    }
    boolean tryRecovery(){
        if(recoveries>=MAX_RECOVERIES)return false;
        recoveries++;return true;
    }
}
