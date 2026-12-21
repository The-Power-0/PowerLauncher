package com.omeda.arc;

public final class VideoWatchdogTest {
    private static void check(boolean value,String message){
        if(!value)throw new AssertionError(message);
    }
    public static void main(String[] args){
        VideoWatchdog w=new VideoWatchdog();
        w.begin("A");
        check(!w.stalled(0),"first sample");
        check(!w.stalled(4500),"normal progression");
        check(!w.stalled(210),"loop wrapping");
        check(!w.stalled(210),"first repeated sample");
        check(!w.stalled(210),"second repeated sample");
        check(w.stalled(210),"third repeated sample");
        check(w.tryRecovery(),"first recovery");
        w.begin("A");
        check(!w.stalled(210),"baseline reset after restart");
        check(w.tryRecovery(),"second recovery");
        w.begin("A");
        check(!w.tryRecovery(),"retry limit survives same-source restart");
        w.stalled(0);
        for(int i=1;i<=12;i++)check(!w.stalled(i*100),"stable playback");
        check(w.tryRecovery(),"stable playback resets budget");
        check(w.tryRecovery(),"second retry after stability");
        check(!w.tryRecovery(),"new bound");
        w.begin("B");
        check(w.tryRecovery(),"new URI resets budget");
        w.resetBudget();
        check(w.tryRecovery(),"new home session resets budget");
        check(w.nextDelay()!=w.nextDelay(),"staggered sampling");
        System.out.println("Video watchdog policy tests passed");
    }
}
