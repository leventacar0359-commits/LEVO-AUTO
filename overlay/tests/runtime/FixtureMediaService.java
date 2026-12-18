package tr.levo.fermata.testharness;
import android.media.browse.MediaBrowser;
import android.service.media.MediaBrowserService;
import android.media.MediaDescription;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.content.res.AssetFileDescriptor;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import java.util.*;
/** Separate test-only app service. Real platform browser/session, generated tone and cover.
 * Never included in the distribution APK; not evidence of Spotify etc compatibility. */
public final class FixtureMediaService extends MediaBrowserService {
    private MediaSession session;private MediaPlayer player;
    @Override public void onCreate(){super.onCreate();session=new MediaSession(this,"LEVO Fixture");setSessionToken(session.getSessionToken());
        try{player=new MediaPlayer();try(AssetFileDescriptor fd=getAssets().openFd("tone.mp3")){player.setDataSource(fd.getFileDescriptor(),fd.getStartOffset(),fd.getLength());}player.prepare();
            android.graphics.Bitmap bitmap;try(java.io.InputStream in=getAssets().open("cover.png")){bitmap=BitmapFactory.decodeStream(in);}
            session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,"LEVO Fixture Parça").putString(MediaMetadata.METADATA_KEY_ARTIST,"LEVO Fixture Artist").putString(MediaMetadata.METADATA_KEY_ALBUM,"LEVO Fixture Album").putLong(MediaMetadata.METADATA_KEY_DURATION,player.getDuration()).putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART,bitmap).build());
            session.setCallback(new MediaSession.Callback(){
                @Override public void onPlay(){player.start();state(PlaybackState.STATE_PLAYING);}
                @Override public void onPlayFromMediaId(String id,Bundle extras){if("tone".equals(id)){player.seekTo(0);onPlay();}}
                @Override public void onPause(){if(player.isPlaying())player.pause();state(PlaybackState.STATE_PAUSED);}
                @Override public void onStop(){if(player.isPlaying())player.pause();player.seekTo(0);state(PlaybackState.STATE_STOPPED);}
                @Override public void onSeekTo(long pos){player.seekTo((int)Math.min(player.getDuration(),Math.max(0,pos)));state(player.isPlaying()?PlaybackState.STATE_PLAYING:PlaybackState.STATE_PAUSED);}
            });session.setActive(true);state(PlaybackState.STATE_PAUSED);
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    private void state(int s){session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_STOP|PlaybackState.ACTION_SEEK_TO|PlaybackState.ACTION_PLAY_FROM_MEDIA_ID).setState(s,player.getCurrentPosition(),s==PlaybackState.STATE_PLAYING?1:0).build());}
    @Override public BrowserRoot onGetRoot(String pkg,int uid,Bundle hints){return new BrowserRoot("root",null);}
    @Override public void onLoadChildren(String parent,Result<List<MediaBrowser.MediaItem>> result){if("root".equals(parent))result.sendResult(Collections.singletonList(new MediaBrowser.MediaItem(new MediaDescription.Builder().setMediaId("tone").setTitle("LEVO Fixture Parça").build(),MediaBrowser.MediaItem.FLAG_PLAYABLE)));else result.sendResult(Collections.emptyList());}
    @Override public void onDestroy(){session.release();if(player!=null)player.release();super.onDestroy();}
}
