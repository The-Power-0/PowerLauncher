package com.omeda.arc;

public final class HomeIdlePolicyTest {
    private static void check(boolean success,String message){
        if(!success)throw new AssertionError(message);
    }
    public static void main(String[] args){
        check(HomeIdlePolicy.delayMillis(30)==30000,"default");
        check(HomeIdlePolicy.delayMillis(0)==0,"off");
        check(HomeIdlePolicy.delayMillis(-1)==30000,"invalid setting");
        check(HomeIdlePolicy.labels().length==8,"choices");
        for(int i=0;i<HomeIdlePolicy.labels().length;i++)
            check(HomeIdlePolicy.selected(HomeIdlePolicy.seconds(i))==i,"timeout round trip");
        check(HomeIdlePolicy.canArm(true,true,false,30),"active Home");
        check(!HomeIdlePolicy.canArm(false,true,false,30),"background");
        check(!HomeIdlePolicy.canArm(true,false,false,30),"dialog or system overlay");
        check(!HomeIdlePolicy.canArm(true,true,true,30),"already hidden");
        check(!HomeIdlePolicy.canArm(true,true,false,0),"manual mode");
        HomeIdlePolicy.WakeKeys keys=new HomeIdlePolicy.WakeKeys();
        check(keys.consume(23,true,false,0,true),"first select wakes");
        check(keys.consume(23,true,false,1,false),"repeat swallowed");
        check(keys.consume(23,false,true,0,false),"release swallowed");
        check(!keys.consume(23,true,false,0,false),"next select works");
        check(keys.consume(4,true,false,0,true),"back wakes");
        check(!keys.consume(4,true,false,0,false),"missing UP does not block next press");
        check(keys.consume(22,true,false,0,true),"direction wakes");
        keys.clear();
        check(!keys.consume(22,false,true,0,false),"pause clears held keys");
        System.out.println("HomeIdlePolicy checks passed");
    }
}
