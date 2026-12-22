package com.omeda.arc;
public final class ResourcePolicyTest {
    private static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        var lite=ResourcePolicy.profile("aftss",false);
        check(lite.artworkMb()==4&&lite.artworkWorkers()==1&&lite.videoMb()==4);
        var plus=ResourcePolicy.profile("AFTMA08C15",false);
        check(plus.artworkMb()==8&&plus.videoMb()==12&&plus.artworkWorkers()==2);
        check(plus.minBufferMs()==3000&&plus.maxBufferMs()==8000&&plus.startupBufferMs()==500&&plus.rebufferMs()==1000);
        check(lite.minBufferMs()==1000&&lite.maxBufferMs()==5000);
        check(ResourcePolicy.profile("unknown",false).artworkMb()==12);
        check(ResourcePolicy.profile("unknown",true).artworkMb()==4);
        check(ResourcePolicy.profile(null,false).videoMb()==8);
        ResourcePolicy p=new ResourcePolicy();
        check(p.remaining(100)==0);
        p.hold(100,7000);p.hold(200,30000);p.hold(300,7000);
        check(p.remaining(300)==29900&&p.remaining(30200)==0);
        System.out.println("Resource profile and quiet-period tests passed");
    }
}
