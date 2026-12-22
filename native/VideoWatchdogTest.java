package com.omeda.arc;

public final class VideoWatchdogTest {
    private static void check(boolean value,String message){
        if(!value)throw new AssertionError(message);
    }
    private static VideoWatchdog started(){
        VideoWatchdog w=new VideoWatchdog();
        w.begin("A",0);w.firstFrame(10,100,0);
        return w;
    }
    public static void main(String[] args){
        VideoWatchdog w=started();
        check(w.observe(130,2100,true,true,false,2000)==null,"normal rendering");
        check(w.progressed(),"rendered counter progresses");
        check(w.observe(250,10,true,true,false,4000)==null,"loop wrap is not a stall");
        check(w.observe(250,2010,true,true,false,6000)==null,"brief stall tolerated");
        check(w.observe(250,4010,true,true,false,8000)!=null,"moving clock cannot hide frozen frames");
        w=started();
        check(w.observe(10,100,false,false,false,2000)==null,"brief lost surface tolerated");
        check("video surface unavailable".equals(w.observe(10,100,false,false,false,4000)),"lost surface recovery");
        w=started();
        w.observe(10,100,true,false,true,2000);
        check("video buffering stalled".equals(w.observe(10,100,true,false,true,4000)),"buffering stall recovery");
        w=started();
        check(w.observe(10,100,true,true,false,20000)==null,"delayed UI callback rebases");
        check(w.observe(0,0,true,true,false,22000)==null,"decoder counter reset rebases");
        check(w.observe(120,2000,true,true,false,24000)==null,"decoding after counter reset");
        w=started();
        w.pressure(0,30000);
        check(w.failureDelay(0,true)==750,"first recovery");
        check(w.failureDelay(1000,false)==2000,"same source backoff");
        w.begin("A",1500);
        for(int i=0;i<100;i++)check(w.failureDelay(2000+i,true)<=60000,"memory recovery has no terminal state");
        check(!w.canDowngrade(31000),"memory and grace never count toward downgrade");
        for(int i=0;i<2;i++){
            check(w.failureDelay(32000+i*60000,false)<=60000,"retry after grace");
            check(!w.canDowngrade(32000+i*60000),"requires three meaningful failures");
        }
        check(w.failureDelay(152000,false)==60000,"bounded exponential backoff");
        check(w.canDowngrade(152000),"repeated real failure permits fallback");
        for(int i=0;i<100;i++)check(w.failureDelay(200000+i*60000,false)==60000,"indefinite terminal-tier recovery");
        w.begin("A",10000000);w.firstFrame(0,0,10000000);
        for(int i=1;i<=30;i++)check(w.observe(i*120,i*2000,true,true,false,10000000+i*2000)==null,"continuous rendering");
        w.healthySample(10060000);
        check(!w.canDowngrade(10060000),"healthy playback resets failure count");
        check(w.failureDelay(10060000,false)==750,"healthy playback resets backoff");
        w.begin("B",11000000);w.firstFrame(0,0,11000000);
        w.fallbackRequested(11000000);
        for(int i=1;i<=150;i++)w.observe(i*120,i*2000,true,true,false,11000000+i*2000);
        check(!w.canRestore(11299000),"no early upgrade");
        check(w.canRestore(11300000),"five minutes stable permits preferred quality");
        w.restorationAttempted(11300000);
        check(!w.canRestore(11300000),"restoration cooldown");
        for(int i=151;i<=600;i++)w.observe(i*120,i*2000,true,true,false,11000000+i*2000);
        check(w.canRestore(12200000),"preferred retry after cooldown");
        w.begin("C",13000000);
        check(w.failureDelay(13000000,false)==750,"new URI clears failures");
        w.resetBudget();check(w.failureDelay(13000000,false)==750,"home session resets budget");
        w.clearAssignment();check(w.failureDelay(13000000,false)==750,"new assignment resets budget");
        check(w.nextDelay()!=w.nextDelay(),"staggered sampling");
        System.out.println("Video watchdog policy tests passed");
    }
}
