package me.aap.fermata.levo.radio;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Bundle;
import android.net.Uri;
import java.util.*;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import android.os.Handler;
import android.os.Looper;
import androidx.annotation.Nullable;
import androidx.media3.common.*;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;

@androidx.annotation.OptIn(markerClass = UnstableApi.class)
public final class RadioService extends MediaSessionService{
    private ExoPlayer player;
    private MediaSession session;
    private final Handler h=new Handler(Looper.getMainLooper());
    private String last="";
    private int retries;
    @Override public void onCreate(){
        super.onCreate();
        DefaultHttpDataSource.Factory http=new DefaultHttpDataSource.Factory().setUserAgent("LEVO-Fermata-Radio/1.4").setConnectTimeoutMs(12000).setReadTimeoutMs(16000).setAllowCrossProtocolRedirects(false);
        player=new ExoPlayer.Builder(this).setMediaSourceFactory(new DefaultMediaSourceFactory(new DefaultDataSource.Factory(this,http))).build();
        player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),true);
        player.setHandleAudioBecomingNoisy(true);
        player.addListener(new Player.Listener(){
            @Override public void onMediaItemTransition(@Nullable MediaItem item,int reason){h.removeCallbacksAndMessages(null);String id=item==null?"":item.mediaId;if(!id.equals(last)){last=id;retries=0;}}
            @Override public void onPlayerError(PlaybackException error){
                MediaItem item=player.getCurrentMediaItem();if(item==null||!player.getPlayWhenReady()||retries>=2)return;
                final int attempt=++retries;final String id=item.mediaId;
                h.postDelayed(()->{
                    if(player==null||!player.getPlayWhenReady()||player.getCurrentMediaItem()==null||!id.equals(player.getCurrentMediaItem().mediaId)||player.getPlaybackState()!=Player.STATE_IDLE)return;
                    Bundle extras=item.mediaMetadata.extras;String alt=extras==null?"":RadioStation.https(extras.getString("levo_alt",""));
                    if(attempt==1&&!alt.isEmpty())player.setMediaItem(item.buildUpon().setUri(alt).build());
                    player.prepare();player.play();
                },attempt==1?1500:4500);
            }
        });
        Intent open=new Intent(this,RadioActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi=PendingIntent.getActivity(this,314,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        session=new MediaSession.Builder(this,player).setSessionActivity(pi).setCallback(new MediaSession.Callback(){
            @Override public ListenableFuture<List<MediaItem>> onAddMediaItems(MediaSession session,MediaSession.ControllerInfo controller,List<MediaItem> items){
                if(!getPackageName().equals(controller.getPackageName()))return Futures.immediateFailedFuture(new SecurityException("Radio catalogue is local to LEVO"));
                try{
                    List<MediaItem> resolved=new ArrayList<>();
                    for(MediaItem item:items){
                        Uri u=item.requestMetadata.mediaUri;
                        if(u==null&&item.localConfiguration!=null)u=item.localConfiguration.uri;
                        String url=RadioStation.https(u==null?"":u.toString());if(url.isEmpty())throw new IllegalArgumentException("HTTPS stream required");
                        Bundle extras=item.mediaMetadata.extras;MediaItem.Builder b=item.buildUpon().setUri(url);
                        if(extras!=null&&extras.getBoolean("levo_hls",false))b.setMimeType(MimeTypes.APPLICATION_M3U8);
                        resolved.add(b.build());
                    }return Futures.immediateFuture(resolved);
                }catch(RuntimeException e){return Futures.immediateFailedFuture(e);}
            }
        }).build();
    }
    @Nullable @Override public MediaSession onGetSession(MediaSession.ControllerInfo controllerInfo){return session;}
    @Override public void onDestroy(){
        h.removeCallbacksAndMessages(null);
        if(session!=null){session.release();session=null;}
        if(player!=null){player.release();player=null;}super.onDestroy();
    }
}
