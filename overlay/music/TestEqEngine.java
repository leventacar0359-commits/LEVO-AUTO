package me.aap.fermata.levo.music;
import java.util.*;
public final class TestEqEngine {
    private static int n;
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);n++;}
    private static double rms(EqEngine e,int hz){double sum=0;int rate=e.rate();for(int i=0;i<rate;i++){double x=10000*Math.sin(2*Math.PI*hz*i/rate);double y=e.process(x,0);if(i>=rate/2)sum+=y*y;}return Math.sqrt(sum/(rate/2));}
    public static void main(String[] args){
        EqProfile off=new EqProfile(false,new int[]{6,6,6,6,6,6,6,6,6,6});EqEngine bypass=new EqEngine(off,48000,2);
        for(int x:new int[]{-32768,-10000,0,123,32767})check(EqEngine.pcm(bypass.process(x,0))==x,"bypass");
        check(new EqEngine(EqProfile.preset(0),44100,2).bypass(),"flat");
        for(int i=0;i<EqProfile.NAMES.length;i++){EqProfile p=EqProfile.preset(i);check(p.equals(EqProfile.decode(true,p.encode())),"preset roundtrip");}
        check(!EqProfile.decode(true,"broken").enabled,"bad prefs");
        int[] g=new int[10];g[2]=100;g[7]=-50;EqProfile clamped=new EqProfile(true,g);check(clamped.band(2)==6&&clamped.band(7)==-9,"clamp");g[2]=0;check(clamped.band(2)==6,"immutable");int[] returned=clamped.bands();returned[2]=0;check(clamped.band(2)==6,"clone");
        int[] boost=new int[10];boost[2]=6;EqProfile p=new EqProfile(true,boost);
        double low=rms(new EqEngine(p,48000,1),125),high=rms(new EqEngine(p,48000,1),4000);
        check(low/high>1.7&&low/high<2.2,"125 Hz emphasis");
        int[] cut=new int[10];cut[5]=-9;EqProfile q=new EqProfile(true,cut);
        check(rms(new EqEngine(q,44100,1),1000)/rms(new EqEngine(q,44100,1),100)<0.5,"mid cut");
        EqEngine two=new EqEngine(p,48000,2);for(int i=0;i<10000;i++){two.process(i==0?32000:0,0);if(two.process(0,1)!=0)throw new AssertionError("channel bleed");}check(true,"independent channels");
        for(int rate:new int[]{8000,16000,44100,48000,96000,192000}){EqEngine e=new EqEngine(EqProfile.preset(1),rate,2);check(e.headroom()>0&&e.headroom()<=1,"headroom");double v=0;for(int i=0;i<rate/20;i++){v=e.process(i%2==0?32767:-32768,0);if(!Double.isFinite(v))throw new AssertionError("unstable");}check(Double.isFinite(v),"stable at "+rate);}
        check(EqEngine.pcm(99999)==32767&&EqEngine.pcm(-99999)==-32768&&EqEngine.pcm(Double.NaN)==0,"saturation");
        System.out.println("PASS "+n+" EQ DSP checks (real PCM math, no Android runtime claim)");
    }
}
