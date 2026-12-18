package me.aap.fermata.levo.music;
/** RBJ peaking biquads, one independent state per channel. PCM 16-bit,
 * conservative headroom derived from sampled cascade magnitude; hard saturation as final guard.
 * The playback thread owns this object. No audio capture, network or session-0 effects. */
public final class EqEngine {
    private static final double Q=1.35;
    private final int channels,rate;
    private final EqProfile profile;
    private final Filter[][] filters;
    private final double headroom;
    private static final class Filter {
        final double b0,b1,b2,a1,a2;double z1,z2;
        Filter(int hz,int db,int rate){
            double w=2*Math.PI*hz/rate,a=Math.pow(10,db/40.0),alpha=Math.sin(w)/(2*Q),a0=1+alpha/a;
            b0=(1+alpha*a)/a0;b1=-2*Math.cos(w)/a0;b2=(1-alpha*a)/a0;a1=b1;a2=(1-alpha/a)/a0;
        }
        double process(double x){double y=b0*x+z1;z1=b1*x-a1*y+z2;z2=b2*x-a2*y;return y;}
        double magnitude(double w){
            double c=Math.cos(w),s=Math.sin(w),c2=Math.cos(2*w),s2=Math.sin(2*w);
            double nr=b0+b1*c+b2*c2,ni=-b1*s-b2*s2,dr=1+a1*c+a2*c2,di=-a1*s-a2*s2;
            return Math.sqrt((nr*nr+ni*ni)/(dr*dr+di*di));
        }
    }
    public EqEngine(EqProfile p,int rate,int channels){
        if(rate<8000||rate>384000||channels<1||channels>32)throw new IllegalArgumentException("PCM format");
        this.rate=rate;this.channels=channels;profile=p;filters=new Filter[channels][EqProfile.HZ.length];
        if(p.enabled)for(int i=0;i<EqProfile.HZ.length;i++)if(p.band(i)!=0&&EqProfile.HZ[i]<rate*0.46)for(int ch=0;ch<channels;ch++)filters[ch][i]=new Filter(EqProfile.HZ[i],p.band(i),rate);
        double max=1;
        for(int i=0;i<=240;i++){double hz=20*Math.pow(rate*0.49/20.0,i/240.0),m=1;for(Filter f:filters[0])if(f!=null)m*=f.magnitude(2*Math.PI*hz/rate);max=Math.max(max,m);}
        headroom=1/max;
    }
    public int channels(){return channels;}
    public int rate(){return rate;}
    public double headroom(){return headroom;}
    public boolean bypass(){return !profile.enabled||profile.flat();}
    public double process(double x,int channel){if(bypass())return x;for(Filter f:filters[channel])if(f!=null)x=f.process(x);return x*headroom;}
    public static short pcm(double x){if(!Double.isFinite(x))return 0;return (short)Math.max(-32768,Math.min(32767,Math.round(x)));}
}
