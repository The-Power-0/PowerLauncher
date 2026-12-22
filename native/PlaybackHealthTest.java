package com.omeda.arc;
public final class PlaybackHealthTest {
    private static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        PlaybackHealth good=new PlaybackHealth();
        check(!good.observe(1800,0,30000,60));
        check(!good.observe(3600,1,60000,60));
        PlaybackHealth bad=new PlaybackHealth();
        check(!bad.observe(1000,800,30000,60));
        check(!bad.observe(2000,1600,60000,60));
        check(bad.observe(3000,2400,90000,60));
        check(bad.valid()&&Math.abs(bad.intervalFps()-1000.0/30)<.01&&Math.abs(bad.dropPercent()-800.0/18)<.01);
        PlaybackHealth reset=new PlaybackHealth();
        check(!reset.observe(1000,800,30000,60));
        check(!reset.observe(20,0,60000,60));
        check(!reset.observe(1820,0,90000,60));
        PlaybackHealth grace=new PlaybackHealth();
        check(!grace.observe(1000,800,30000,60,false));
        check(grace.valid()&&!grace.healthy());
        check(!grace.observe(2000,1600,60000,60,true));
        check(!grace.observe(3000,2400,90000,60,true));
        check(grace.observe(4000,3200,120000,60,true));
        check(!grace.observe(5000,4000,210000,60,true));
        check(!grace.observe(6000,4800,240000,60,true));
        grace.reset();check(!grace.healthy());
        check(!grace.observe(7000,5600,270000,60,true));
        check(!grace.observe(8800,5600,300000,60,true));
        check(grace.healthy());
        check(grace.valid()&&grace.intervalFps()==60&&grace.dropPercent()==0);
        PlaybackHealth intermittent=new PlaybackHealth();
        check(!intermittent.observe(1000,800,30000,60));
        check(!intermittent.observe(2000,1600,60000,60));
        check(!intermittent.observe(3800,1600,90000,60)); // healthy resets poor streak
        check(!intermittent.observe(4800,2400,120000,60));
        check(!intermittent.observe(5800,3200,150000,60));
        check(intermittent.observe(6800,4000,180000,60));
        PlaybackHealth shortSample=new PlaybackHealth();
        check(!shortSample.observe(20,50,500,60));
    }
}
