package com.omeda.arc;

/** Two consecutive meaningful low-throughput samples are needed to downgrade.
 * A counter reset at a decoder change is not a failure. */
final class PlaybackHealth {
    private int rendered,dropped,poor;
    private long sample;
    boolean observe(int totalRendered,int totalDropped,long elapsed,int sourceFps){
        int frames=totalRendered-rendered,loss=totalDropped-dropped;
        long window=elapsed-sample;
        rendered=totalRendered;dropped=totalDropped;sample=elapsed;
        if(window<20000||frames<0||loss<0||sourceFps<=0){poor=0;return false;}
        long total=(long)frames+loss;
        boolean overloaded=(total>0&&loss*100L>total*5L)||frames*1000.0/window<sourceFps*.85;
        poor=overloaded?poor+1:0;
        return poor>=2;
    }
}
