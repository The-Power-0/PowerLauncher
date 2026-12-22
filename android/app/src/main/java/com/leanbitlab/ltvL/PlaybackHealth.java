package com.omeda.arc;

/** Two consecutive meaningful low-throughput samples are needed to downgrade.
 * A counter reset at a decoder change is not a failure. */
final class PlaybackHealth {
    private int rendered,dropped,poor;
    private long sample;
    private boolean healthy;
    boolean observe(int totalRendered,int totalDropped,long elapsed,int sourceFps){
        return observe(totalRendered,totalDropped,elapsed,sourceFps,true);
    }
    boolean observe(int totalRendered,int totalDropped,long elapsed,int sourceFps,boolean eligible){
        int frames=totalRendered-rendered,loss=totalDropped-dropped;
        long window=sample<0?0:elapsed-sample;
        rendered=totalRendered;dropped=totalDropped;sample=elapsed;
        healthy=false;
        if(!eligible||window<20000||window>60000||frames<0||loss<0||sourceFps<=0){poor=0;return false;}
        long total=(long)frames+loss;
        boolean overloaded=(total>0&&loss*100L>total*5L)||frames*1000.0/window<sourceFps*.85;
        healthy=!overloaded;
        poor=overloaded?poor+1:0;
        return poor>=2;
    }
    void reset(){sample=-1;poor=0;healthy=false;}
    boolean healthy(){return healthy;}
}
