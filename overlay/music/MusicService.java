package me.aap.fermata.levo.music;

import android.app.PendingIntent;
import android.content.*;
import android.net.Uri;
import androidx.annotation.Nullable;
import androidx.media3.common.*;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.audio.AudioSink;
import androidx.media3.exoplayer.audio.DefaultAudioSink;
import androidx.media3.session.*;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.*;

@androidx.annotation.OptIn(markerClass=UnstableApi.class)
public final class MusicService extends MediaSessionService {
    private ExoPlayer player;private MediaSession session;private android.content.SharedPreferences prefs;
    private EqProcessor processor;
    static volatile EqProcessor activeProcessor;
    private final SharedPreferences.OnSharedPreferenceChangeListener updates=(p,key)->{if(key==null||key.startsWith("eq_"))applyEq();};
    private void applyEq(){if(processor!=null&&prefs!=null)processor.settings(EqProfile.decode(prefs.getBoolean("eq_on",false),prefs.getString("eq_bands","0,0,0,0,0,0,0,0,0,0")));}
    @Override public void onCreate(){
        super.onCreate();prefs=getSharedPreferences(MusicLibrary.PREFS,MODE_PRIVATE);processor=new EqProcessor();activeProcessor=processor;applyEq();prefs.registerOnSharedPreferenceChangeListener(updates);
        DefaultRenderersFactory renderer=new DefaultRenderersFactory(this){
            @Override protected AudioSink buildAudioSink(Context ctx,boolean enableFloatOutput,boolean enableAudioTrackPlaybackParams){
                return new DefaultAudioSink.Builder(ctx).setEnableFloatOutput(false).setAudioProcessors(new AudioProcessor[]{processor}).build();
            }
        };
        player=new ExoPlayer.Builder(this,renderer).build();
        player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),true);
        player.setHandleAudioBecomingNoisy(true);
        PendingIntent pi=PendingIntent.getActivity(this,315,new Intent(this,MusicActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        session=new MediaSession.Builder(this,player).setSessionActivity(pi).setCallback(new MediaSession.Callback(){
            @Override public ListenableFuture<List<MediaItem>> onAddMediaItems(MediaSession s,MediaSession.ControllerInfo controller,List<MediaItem> items){
                if(!getPackageName().equals(controller.getPackageName()))return Futures.immediateFailedFuture(new SecurityException("Files are private to LEVO"));
                try{if(items.size()>MusicLibrary.MAX)throw new IllegalArgumentException("Queue too large");ArrayList<MediaItem> list=new ArrayList<>();
                    for(MediaItem item:items){Uri u=item.requestMetadata.mediaUri;if(u==null&&item.localConfiguration!=null)u=item.localConfiguration.uri;
                        if(!MusicLibrary.allowed(MusicService.this,u))throw new SecurityException("Select audio with the document picker first");
                        list.add(item.buildUpon().setUri(u).build());}
                    return Futures.immediateFuture(list);
                }catch(RuntimeException e){return Futures.immediateFailedFuture(e);}
            }
        }).build();
    }
    @Nullable @Override public MediaSession onGetSession(MediaSession.ControllerInfo info){return session;}
    @Override public void onDestroy(){if(prefs!=null)prefs.unregisterOnSharedPreferenceChangeListener(updates);if(session!=null){session.release();session=null;}if(player!=null){player.release();player=null;}if(activeProcessor==processor)activeProcessor=null;processor=null;super.onDestroy();}
}
