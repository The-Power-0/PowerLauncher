package com.omeda.arc;

/** Three consecutive meaningful windows justify preparing a lower quality.
 * A renderer that is still moving must not be torn down for poor throughput.
 * Decoder errors and complete stalls are handled by the separate watchdog. */
final class PlaybackHealth {
    private int rendered,dropped,poor;
    private long sample;
    private boolean healthy,valid;
    private double intervalFps,dropPercent;
    boolean observe(int totalRendered,int totalDropped,long elapsed,int sourceFps){
        return observe(totalRendered,totalDropped,elapsed,sourceFps,true);
    }
    boolean observe(int totalRendered,int totalDropped,long elapsed,int sourceFps,boolean eligible){
        int frames=totalRendered-rendered,loss=totalDropped-dropped;
        long window=sample<0?0:elapsed-sample;
        rendered=totalRendered;dropped=totalDropped;sample=elapsed;
        healthy=false;valid=false;
        if(window<20000||window>60000||frames<0||loss<0||sourceFps<=0){poor=0;return false;}
        long total=(long)frames+loss;
        intervalFps=frames*1000.0/window;
        dropPercent=total>0?loss*100.0/total:0;
        valid=true;
        if(!eligible){poor=0;return false;}
        boolean overloaded=dropPercent>5.0||intervalFps<sourceFps*.85;
        healthy=!overloaded;
        poor=overloaded?Math.min(3,poor+1):0;
        return poor>=3;
    }
    void reset(){sample=-1;poor=0;healthy=false;valid=false;}
    boolean valid(){return valid;}
    double intervalFps(){return intervalFps;}
    double dropPercent(){return dropPercent;}
    boolean healthy(){return healthy;}
}
