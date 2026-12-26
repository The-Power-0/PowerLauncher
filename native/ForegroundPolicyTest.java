package com.omeda.arc;

public final class ForegroundPolicyTest {
    public static void main(String[] args){
        ForegroundPolicy p=new ForegroundPolicy();
        if(p.allowsWork())throw new AssertionError("cold start");
        p.resumed=true;
        if(p.allowsWork())throw new AssertionError("resumed without focus");
        p.focused=true;
        if(!p.allowsWork())throw new AssertionError("visible Home");
        p.focused=false;
        if(p.allowsWork())throw new AssertionError("covered by overlay");
        p.top=false;p.focused=true;
        if(p.allowsWork())throw new AssertionError("focus regained before top");
        p.top=true;p.interactive=false;
        if(p.allowsWork())throw new AssertionError("screen off");
        p.interactive=true;p.resumed=false;
        if(p.allowsWork())throw new AssertionError("screen on while paused");
        p.resumed=true;
        if(!p.allowsWork())throw new AssertionError("back Home");
        p.top=false;
        if(p.allowsWork())throw new AssertionError("top-resumed revoked");
        System.out.println("ForegroundPolicy PASS");
    }
}
