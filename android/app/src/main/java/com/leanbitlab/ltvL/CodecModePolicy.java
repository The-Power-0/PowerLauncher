package com.omeda.arc;

/** Media3 already enables asynchronous queueing by default from API 31.
 * On older Android builds, expose an opt-in experiment and fall back to the
 * library default for the rest of this Home session on a decoding failure. */
final class CodecModePolicy {
    private boolean rejected;
    boolean forceAsync(boolean optedIn,int sdk){return optedIn&&sdk>=24&&sdk<31&&!rejected;}
    boolean reject(boolean forced){
        if(!forced)return false;
        rejected=true;return true;
    }
    void reset(){rejected=false;}
}
