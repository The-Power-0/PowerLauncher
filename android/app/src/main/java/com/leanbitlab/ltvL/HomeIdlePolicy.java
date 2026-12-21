package com.omeda.arc;

import java.util.HashSet;
import java.util.Set;

/** Pure policy for the one-shot Home idle timer and swallowed wake gestures. */
final class HomeIdlePolicy {
    private static final int[] TIMEOUTS={0,10,15,30,45,60,120,300};
    static int seconds(int index){return TIMEOUTS[index];}
    static int selected(int seconds){
        for(int i=0;i<TIMEOUTS.length;i++)if(TIMEOUTS[i]==seconds)return i;
        return 3;
    }
    static String label(int seconds){
        int value=TIMEOUTS[selected(seconds)];
        return value==0?"Off":value<60?value+" seconds":(value/60)+(value==60?" minute":" minutes");
    }
    static String[] labels(){
        String[] labels=new String[TIMEOUTS.length];
        for(int i=0;i<labels.length;i++)labels[i]=label(TIMEOUTS[i]);
        return labels;
    }
    static long delayMillis(int seconds){return TIMEOUTS[selected(seconds)]*1000L;}
    static boolean canArm(boolean foreground,boolean focused,boolean hidden,int seconds){
        return foreground&&focused&&!hidden&&delayMillis(seconds)>0;
    }
    static final class WakeKeys {
        private final Set<Integer> held=new HashSet<>();
        boolean consume(int key,boolean down,boolean up,int repeat,boolean wake){
            if(up)return held.remove(key);
            if(!down)return false;
            // Recover from a missing UP event without swallowing the next independent press.
            if(repeat==0)held.remove(key);
            if(held.contains(key))return true;
            if(!wake)return false;
            held.add(key);return true;
        }
        void clear(){held.clear();}
    }
}
