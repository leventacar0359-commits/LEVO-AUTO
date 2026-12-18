package me.aap.fermata.levo.music;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import androidx.media3.common.C;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.common.audio.BaseAudioProcessor;
import androidx.media3.common.util.UnstableApi;

/** This processor is inserted into LEVO's actual PCM audio sink. */
@androidx.annotation.OptIn(markerClass=UnstableApi.class)
public final class EqProcessor extends BaseAudioProcessor {
    private volatile EqProfile requested=new EqProfile(false,new int[10]);
    private volatile int formatRate,formatChannels;
    private volatile long processedFrames,changedFrames;
    private volatile float rms;
    private EqEngine current,previous;
    private EqProfile applied;
    private int remaining,total;
    public void settings(EqProfile profile){requested=profile;}
    public boolean ready(){return formatRate>0&&formatChannels>0;}
    public int rate(){return formatRate;}
    public long frames(){return processedFrames;}
    public long affected(){return changedFrames;}
    public float meter(){return rms;}
    @Override protected AudioFormat onConfigure(AudioFormat f) throws AudioProcessor.UnhandledAudioFormatException {
        if(f.encoding!=C.ENCODING_PCM_16BIT||f.sampleRate<8000||f.sampleRate>384000||f.channelCount<1||f.channelCount>32)return AudioFormat.NOT_SET;
        return f; // keep processor active even in bypass, so settings change immediately
    }
    @Override protected void onFlush(){formatRate=inputAudioFormat.encoding==C.ENCODING_PCM_16BIT?inputAudioFormat.sampleRate:0;formatChannels=formatRate>0?inputAudioFormat.channelCount:0;current=null;previous=null;applied=null;remaining=0;rms=0;}
    @Override protected void onReset(){formatRate=0;formatChannels=0;processedFrames=0;changedFrames=0;rms=0;current=null;previous=null;applied=null;}
    @Override public void queueInput(ByteBuffer input){
        if(!input.hasRemaining())return;
        int channels=inputAudioFormat.channelCount,rate=inputAudioFormat.sampleRate,bytes=input.remaining();
        EqProfile latest=requested;
        if(current==null||!latest.equals(applied)){
            previous=current;current=new EqEngine(latest,rate,channels);applied=latest;total=Math.max(1,rate/25);remaining=previous==null?0:total;
        }
        ByteBuffer out=replaceOutputBuffer(bytes).order(ByteOrder.nativeOrder());
        input.order(ByteOrder.nativeOrder());
        double squares=0;int samples=0;long changed=0;int ch=0;boolean altered=false;
        while(input.remaining()>=2){
            short in=input.getShort();double v=current.process(in,ch);
            if(remaining>0&&previous!=null){double f=1-(double)remaining/total;v=previous.process(in,ch)*(1-f)+v*f;}
            short result=EqEngine.pcm(v);out.putShort(result);squares+=(double)result*result;samples++;
            altered|=result!=in;
            if(++ch==channels){ch=0;if(altered)changed++;altered=false;if(remaining>0&&--remaining==0)previous=null;}
        }
        // Decoder buffers are frame aligned. Preserve any trailing byte defensively.
        while(input.hasRemaining())out.put(input.get());
        out.flip();processedFrames+=samples/channels;changedFrames+=changed;
        if(samples>0)rms=(float)Math.min(1,Math.sqrt(squares/samples)/32768.0);
    }
}
