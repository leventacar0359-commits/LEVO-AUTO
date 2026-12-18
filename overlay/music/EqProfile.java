package me.aap.fermata.levo.music;

import java.util.Arrays;
/** Immutable settings. Explicit bypass preserves unprocessed PCM exactly. */
public final class EqProfile {
    public static final int[] HZ={31,62,125,250,500,1000,2000,4000,8000,16000};
    public static final String[] NAMES={"Düz","Mutlu / Canlı","Sıcak","Bas","Vokal","Rock","Caz","Gece"};
    private static final int[][] PRESETS={
        {0,0,0,0,0,0,0,0,0,0},
        {3,4,2,0,-1,0,2,3,3,2},
        {2,3,3,2,0,0,-1,-1,-2,-2},
        {5,6,4,2,0,-1,-1,0,0,0},
        {-2,-2,-1,0,1,3,4,3,1,0},
        {4,3,1,-1,-1,0,2,3,4,2},
        {2,2,1,1,0,0,1,2,2,1},
        {-3,-3,-2,0,1,1,0,-1,-2,-3}};
    public final boolean enabled;
    private final int[] gain;
    public EqProfile(boolean enabled,int[] levels){if(levels==null||levels.length!=HZ.length)throw new IllegalArgumentException("ten bands required");this.enabled=enabled;gain=levels.clone();for(int i=0;i<gain.length;i++)gain[i]=Math.max(-9,Math.min(6,gain[i]));}
    public static EqProfile preset(int i){return new EqProfile(true,PRESETS[Math.max(0,Math.min(PRESETS.length-1,i))]);}
    public int band(int i){return gain[i];}
    public int[] bands(){return gain.clone();}
    public boolean flat(){for(int v:gain)if(v!=0)return false;return true;}
    public String encode(){StringBuilder s=new StringBuilder();for(int v:gain){if(s.length()>0)s.append(',');s.append(v);}return s.toString();}
    public static EqProfile decode(boolean enabled,String s){try{String[] a=s.split(",",-1);if(a.length!=HZ.length)throw new IllegalArgumentException();int[] g=new int[a.length];for(int i=0;i<g.length;i++)g[i]=Integer.parseInt(a[i]);return new EqProfile(enabled,g);}catch(RuntimeException e){return new EqProfile(false,new int[HZ.length]);}}
    @Override public boolean equals(Object o){return o instanceof EqProfile&&enabled==((EqProfile)o).enabled&&Arrays.equals(gain,((EqProfile)o).gain);}
    @Override public int hashCode(){return 31*Boolean.hashCode(enabled)+Arrays.hashCode(gain);}
}
