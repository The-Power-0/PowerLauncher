package com.omeda.arc;

import java.util.Arrays;

public final class AppArtworkPolicyTest {
    private static void require(boolean condition,String message) {
        if(!condition)throw new AssertionError(message);
    }
    private static void order(AppArtworkPolicy.Stamp stamp,int... ids){
        require(Arrays.equals(AppArtworkPolicy.resources(stamp),ids),
            "Wrong resource order: "+Arrays.toString(AppArtworkPolicy.resources(stamp)));
    }
    public static void main(String[] args){
        var standard=new AppArtworkPolicy.Stamp("pkg/.Default",1,10,20,10,20,true);
        var christmas=new AppArtworkPolicy.Stamp("pkg/.Christmas",1,11,21,10,20,true);
        var inherited=new AppArtworkPolicy.Stamp("pkg/.Christmas",1,10,21,10,20,true);
        var absent=new AppArtworkPolicy.Stamp("pkg/.Christmas",1,0,21,10,20,true);
        var ordinary=new AppArtworkPolicy.Stamp("pkg/.Main",1,0,21,10,20,false);
        order(standard,10,20);
        order(christmas,11,21,10,20);
        order(inherited,21,10,20);
        order(absent,21,10,20);
        order(ordinary,10,21,20);
        order(new AppArtworkPolicy.Stamp("pkg/.Mobile",1,0,21,0,20,false),21,20);
        require(!AppArtworkPolicy.changed(standard,standard),"Unchanged artwork must stay cached");
        require(AppArtworkPolicy.changed(standard,christmas),"Holiday switch must invalidate");
        require(AppArtworkPolicy.changed(christmas,standard),"Restore must invalidate");
        require(AppArtworkPolicy.changed(standard,new AppArtworkPolicy.Stamp("pkg/.Other",1,10,20,10,20,true)),"Same resource IDs, different alias");
        require(AppArtworkPolicy.changed(standard,new AppArtworkPolicy.Stamp("pkg/.Default",2,10,20,10,20,true)),"APK replacement must invalidate");
        require(AppArtworkPolicy.changed(christmas,inherited),"Changed banner must invalidate");
        require(!AppArtworkPolicy.changed(standard,null),"Transient lookup failure must not reset");
        require(!AppArtworkPolicy.changed(standard,new AppArtworkPolicy.Stamp("",1,0,0,10,20,false)),"Transient no alias must not reset");
        System.out.println("Dynamic artwork policy PASS");
    }
}
