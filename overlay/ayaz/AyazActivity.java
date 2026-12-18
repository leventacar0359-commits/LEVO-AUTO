package me.aap.fermata.ayaz;

import android.app.Activity;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.graphics.Color;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.content.res.Configuration;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.View;
import android.view.Gravity;
import android.view.WindowManager;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.ValueCallback;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Button;
import android.view.MotionEvent;
import java.util.HashMap;
import java.util.Map;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.webkit.WebViewAssetLoader;
import androidx.webkit.WebViewClientCompat;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import org.json.JSONObject;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
public final class AyazActivity extends Activity {
    private static final String ORIGIN="https://appassets.androidplatform.net";
    private static final String ENTRY=ORIGIN+"/assets/levo_ayaz/index.html";
    private static final int PICK=601, SAVE=602;
    private WebView web;
    private FrameLayout rootView,ytOverlay;
    private WebView ytWeb;
    private View ytFullView;
    private WebChromeClient.CustomViewCallback ytFullCallback;
    private String ytWatchUrl="";
    private ExoPlayer player;
    private PlayerView pv;
    private ValueCallback<Uri[]> fileCallback;
    private String exportText;
    private long token=-1;
    private boolean fullscreen=true;
    private boolean foreground=false;
    private float panelFraction=0f;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if(!AyazEntry.safeScreen(this)){Toast.makeText(this,"TV yalnız telefon/tablet ekranında, park halinde veya yolcu kullanımında açılır.",Toast.LENGTH_LONG).show();finish();return;}
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        FrameLayout root=new FrameLayout(this);rootView=root;root.setBackgroundColor(Color.BLACK);
        pv=new PlayerView(this);pv.setUseController(false);pv.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);pv.setKeepScreenOn(true);
        player=new ExoPlayer.Builder(this).build();pv.setPlayer(player);
        player.setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT,true);
        root.addView(pv,new FrameLayout.LayoutParams(-1,-1));
        player.addListener(new Player.Listener(){
            @Override public void onPlaybackStateChanged(int s){
                if(token<0)return;
                if(s==Player.STATE_BUFFERING)send("loading");
                else if(s==Player.STATE_ENDED)send("paused");
                else if(s==Player.STATE_READY&&!player.getPlayWhenReady())send("paused");
            }
            @Override public void onIsPlayingChanged(boolean playing){
                if(token<0)return;
                if(playing)send("playing");else if(player.getPlaybackState()==Player.STATE_READY&&!player.getPlayWhenReady())send("paused");
            }
            @Override public void onRenderedFirstFrame(){send("frame");}
            @Override public void onPlayerError(@NonNull PlaybackException error){send("error");}
        });
        final WebViewAssetLoader loader=new WebViewAssetLoader.Builder().addPathHandler("/assets/",new WebViewAssetLoader.AssetsPathHandler(this)).build();
        web=new WebView(this);web.setBackgroundColor(Color.TRANSPARENT);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setMediaPlaybackRequiresUserGesture(false);
        web.setWebViewClient(new WebViewClientCompat(){
            @Override public WebResourceResponse shouldInterceptRequest(WebView view,WebResourceRequest request){return loader.shouldInterceptRequest(request.getUrl());}
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){return !ENTRY.equals(request.getUrl().toString());}
            @Override public boolean shouldOverrideUrlLoading(WebView view,String url){return !ENTRY.equals(url);}
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public boolean onShowFileChooser(WebView view,ValueCallback<Uri[]> callback,FileChooserParams params){
                if(fileCallback!=null)fileCallback.onReceiveValue(null);
                fileCallback=callback;
                Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
                try{startActivityForResult(i,PICK);return true;}catch(ActivityNotFoundException e){fileCallback=null;callback.onReceiveValue(null);return true;}
            }
        });
        if(WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)){
            WebViewCompat.addWebMessageListener(web,"AyazHost",Collections.singleton(ORIGIN),(view,message,sourceOrigin,mainFrame,reply)->{
                if(!mainFrame||!"https".equals(sourceOrigin.getScheme())||!"appassets.androidplatform.net".equals(sourceOrigin.getHost())||(sourceOrigin.getPort()!=-1&&sourceOrigin.getPort()!=443))return;
                String data=message.getData();if(data==null||data.length()>9_000_000)return;
                runOnUiThread(()->handle(data));
            });
        }
        root.addView(web,new FrameLayout.LayoutParams(-1,-1));
        setContentView(root);immersive();web.loadUrl(ENTRY);
    }
    private static Uri secureUri(String text){
        try{Uri u=Uri.parse(text);return "https".equalsIgnoreCase(u.getScheme())&&u.getHost()!=null&&u.getUserInfo()==null?u:null;}catch(Exception e){return null;}
    }
    private void handle(String data){
        try{
            JSONObject o=new JSONObject(data);String type=o.optString("type");
            if (!foreground && !("stop".equals(type)||"multiStop".equals(type)||"voiceStop".equals(type))) return;
            if ("youtube".equals(type)||"youtubeClose".equals(type)) return;
            switch(type){
                case "play":{
                    Uri u=mediaUri(o.optString("url"));if(u==null)return;
                    stopMulti();closeYoutube(false,false);token=-1;player.stop();player.clearMediaItems();token=o.optLong("token",-1);
                    MediaItem.Builder item=new MediaItem.Builder().setUri(u);
                    if(!"mp4".equals(o.optString("kind")))item.setMimeType(MimeTypes.APPLICATION_M3U8);
                    player.setMediaItem(item.build());player.prepare();player.play();send("loading");break;
                }
                case "returnFermata": finish(); break;
                case "stop": token=-1;player.stop();player.clearMediaItems();break;
                case "pause": if(player.getPlayWhenReady())player.pause();else player.play();break;
                case "volume":{
                    AudioManager a=(AudioManager)getSystemService(AUDIO_SERVICE);
                    if(a!=null){int max=a.getStreamMaxVolume(AudioManager.STREAM_MUSIC);int v=Math.max(0,Math.min(100,o.optInt("value",65)));a.setStreamVolume(AudioManager.STREAM_MUSIC,Math.round(max*v/100f),0);}break;
                }
                case "brightness":{
                    int v=Math.max(10,Math.min(100,o.optInt("value",100)));
                    WindowManager.LayoutParams w=getWindow().getAttributes();w.screenBrightness=v/100f;getWindow().setAttributes(w);break;
                }
                case "open":{
                    Uri u=secureUri(o.optString("url"));if(u!=null)try{startActivity(new Intent(Intent.ACTION_VIEW,u));}catch(ActivityNotFoundException e){Toast.makeText(this,"Tarayıcı bulunamadı",Toast.LENGTH_SHORT).show();}break;
                }
                case "multiStart":closeYoutube(false,false);startMulti(o);break;
                case "multiStop":stopMulti();break;
                case "multiLayout":layoutMulti(o);break;
                case "multiAudio":setMultiAudio(o.optLong("token",-2),o.optInt("slot",-1),o.optLong("revision",-1));break;
                case "voiceStart":startVoice();break;
                case "voiceStop":stopVoice();break;
                case "youtube":break;
                case "panel":panelFraction=(float)Math.max(0.0,Math.min(0.7,o.optDouble("fraction",0.0)));layoutPlayer();break;
                case "resize":{
                    String mode=o.optString("mode","fit");
                    pv.setResizeMode("zoom".equals(mode)?AspectRatioFrameLayout.RESIZE_MODE_ZOOM:"fill".equals(mode)?AspectRatioFrameLayout.RESIZE_MODE_FILL:AspectRatioFrameLayout.RESIZE_MODE_FIT);
                    break;
                }
                case "fullscreen":fullscreen=!fullscreen;immersive();break;
                case "export":{
                    exportText=o.optString("text");
                    Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE,"AyazEda-yedek.json");
                    try{startActivityForResult(i,SAVE);}catch(ActivityNotFoundException e){exportText=null;Toast.makeText(this,"Dosya kaydetme desteklenmiyor",Toast.LENGTH_SHORT).show();}break;
                }
                default:break;
            }
        }catch(Exception e){Toast.makeText(this,"İşlem tamamlanamadı",Toast.LENGTH_SHORT).show();}
    }
    private void send(String state){
        if(web==null||token<0)return;
        try{String json=new JSONObject().put("token",token).put("state",state).toString();
            web.evaluateJavascript("window.nativeStatus&&window.nativeStatus("+json+");",null);
        }catch(Exception ignored){ }
    }
    @SuppressWarnings("deprecation") private void immersive(){
        if(Build.VERSION.SDK_INT>=30){
            getWindow().setDecorFitsSystemWindows(!fullscreen);
            WindowInsetsController c=getWindow().getInsetsController();
            if(c!=null){c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);if(fullscreen)c.hide(WindowInsets.Type.systemBars());else c.show(WindowInsets.Type.systemBars());}
            return;
        }
        int flags=fullscreen?(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION):0;
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private final android.os.Handler ui=new android.os.Handler(android.os.Looper.getMainLooper());
    private final java.util.ArrayList<TilePlayer> previews=new java.util.ArrayList<>();
    private FrameLayout multiLayer;
    private long multiToken=-1;
    private final class TilePlayer {
        final int slot; final PlayerView view; final ExoPlayer player; final org.json.JSONArray urls; int index=0; boolean released=false,advancing=false,audioEnabled=false; Runnable timeout;
        TilePlayer(int n,org.json.JSONArray sources){
            slot=n;urls=sources;view=new PlayerView(AyazActivity.this);view.setUseController(false);view.setResizeMode(AspectRatioFrameLayout.RESIZE_MODE_FIT);
            player=new ExoPlayer.Builder(AyazActivity.this).build();
            player.setVolume(0f);
            player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setMaxVideoSize(640,360).setMaxVideoBitrate(800000).setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO,true).build());
            view.setPlayer(player);multiLayer.addView(view,new FrameLayout.LayoutParams(1,1));
            player.addListener(new Player.Listener(){
                @Override public void onIsPlayingChanged(boolean b){if(released||advancing)return;if(b){cancelTimeout();multiStatus(slot,"playing");}}
                @Override public void onPlaybackStateChanged(int state){if(released||advancing)return;if(state==Player.STATE_BUFFERING){multiStatus(slot,"loading");arm();}else if(state==Player.STATE_ENDED)fallback();}
                @Override public void onPlayerError(@NonNull PlaybackException error){if(!released)fallback();}
            });
        }
        void setAudioEnabled(boolean enabled){
            if(released)return;
            // Silence immediately before changing track selection; enable only the chosen decoder.
            if(!enabled){player.setVolume(0f);player.setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT,false);}
            if(audioEnabled!=enabled){
                player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon()
                    .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO,!enabled).build());
                audioEnabled=enabled;
            }
            if(enabled){player.setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT,true);player.setVolume(1f);}
        }
        void cancelTimeout(){if(timeout!=null)ui.removeCallbacks(timeout);timeout=null;}
        void arm(){cancelTimeout();timeout=()->{if(!released)fallback();};ui.postDelayed(timeout,18000);}
        void play(){if(released)return;advancing=false;cancelTimeout();JSONObject source=urls.optJSONObject(index);Uri u=source==null?null:mediaUri(source.optString("url"));if(u==null){fallback();return;}try{
            MediaItem.Builder b=new MediaItem.Builder().setUri(u);if(!"mp4".equals(source.optString("kind")))b.setMimeType(MimeTypes.APPLICATION_M3U8);
            player.setMediaItem(b.build());player.prepare();player.play();multiStatus(slot,"loading");arm();
        }catch(RuntimeException ex){fallback();}}
        void fallback(){if(released||advancing)return;advancing=true;cancelTimeout();if(++index<Math.min(3,urls.length())){ui.post(()->{if(!released)play();});}else{player.stop();multiStatus(slot,"error");}}
        void release(){released=true;cancelTimeout();view.setPlayer(null);player.release();}
    }
    private void setMultiAudio(long requestedToken,int requested,long revision){
        if(multiLayer==null||requestedToken!=multiToken||requested< -1||requested>7)return;
        int applied=-1;TilePlayer chosen=null;
        // First pass: silence all players, avoiding simultaneous playback during rapid switching.
        for(TilePlayer t:previews){if(t.slot==requested&&!t.released)chosen=t;else t.setAudioEnabled(false);}
        // Second pass: restore audio on exactly one valid tile.
        if(chosen!=null){try{chosen.setAudioEnabled(true);applied=chosen.slot;}catch(RuntimeException ex){chosen.setAudioEnabled(false);}}
        if(web!=null)try{
            String json=new JSONObject().put("token",multiToken).put("requested",requested).put("revision",revision).put("slot",applied).toString();
            web.evaluateJavascript("window.nativeMultiAudioStatus&&window.nativeMultiAudioStatus("+json+");",null);
        }catch(Exception ignored){}
    }
    private void stopMulti(){
        multiToken=-1;for(TilePlayer t:previews)t.release();previews.clear();if(multiLayer!=null){multiLayer.removeAllViews();rootView.removeView(multiLayer);multiLayer=null;}if(pv!=null)pv.setVisibility(View.VISIBLE);
    }
    private void startMulti(JSONObject o){
        stopMulti();org.json.JSONArray items=o.optJSONArray("items");if(items==null||items.length()==0||items.length()>8)return;
        token=-1;player.stop();player.clearMediaItems();pv.setVisibility(View.INVISIBLE);
        multiToken=o.optLong("token",-1);multiLayer=new FrameLayout(this);multiLayer.setBackgroundColor(Color.BLACK);
        rootView.addView(multiLayer,1,new FrameLayout.LayoutParams(-1,-1));
        for(int i=0;i<items.length();i++){JSONObject item=items.optJSONObject(i);if(item==null)continue;org.json.JSONArray urls=item.optJSONArray("urls");if(urls==null||urls.length()==0)continue;try{TilePlayer t=new TilePlayer(i,urls);previews.add(t);t.play();}catch(RuntimeException e){multiStatus(i,"error");}}
        layoutMulti(o);
        setMultiAudio(multiToken,o.optInt("audioSlot",-1),o.optLong("audioRevision",-1));
    }
    private void layoutMulti(JSONObject o){
        if(multiLayer==null||o.optLong("token",-2)!=multiToken)return;org.json.JSONArray rects=o.optJSONArray("rects");double width=o.optDouble("width"),height=o.optDouble("height");if(rects==null||!(width>0)||!(height>0))return;
        FrameLayout layer=multiLayer;
        layer.post(()->{if(layer!=multiLayer)return;double sx=layer.getWidth()/width,sy=layer.getHeight()/height;if(!(sx>0)||!(sy>0))return;for(TilePlayer t:previews){
            JSONObject r=rects.optJSONObject(t.slot);if(r==null)continue;
            int w=Math.max(1,(int)Math.round(r.optDouble("w",1)*sx)),h=Math.max(1,(int)Math.round(r.optDouble("h",1)*sy));FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(w,h,Gravity.TOP|Gravity.LEFT);lp.leftMargin=(int)Math.round(r.optDouble("x",0)*sx);lp.topMargin=(int)Math.round(r.optDouble("y",0)*sy);t.view.setLayoutParams(lp);
        }});
    }
    private void multiStatus(int slot,String state){if(web==null||multiToken<0)return;try{String json=new JSONObject().put("token",multiToken).put("slot",slot).put("state",state).toString();web.evaluateJavascript("window.nativeMultiStatus&&window.nativeMultiStatus("+json+");",null);}catch(Exception ignored){}}
    private static final int MIC=603;
    private android.speech.SpeechRecognizer recognizer;
    private boolean voiceEnabled=false;
    private int voiceErrors=0;
    private final Runnable voiceRestart=()->listenVoice();
    private void voiceMessage(String status,boolean stopped,String text){if(web==null)return;try{JSONObject v=new JSONObject().put("status",status).put("stopped",stopped).put("text",text);web.evaluateJavascript("window.nativeVoice&&window.nativeVoice("+v.toString()+");",null);}catch(Exception ignored){}}
    private void startVoice(){
        if(!android.speech.SpeechRecognizer.isRecognitionAvailable(this)){voiceMessage("Türkçe ses tanıma servisi yok; yazılı komut kullanın.",true,"");return;}
        voiceEnabled=true;voiceErrors=0;
        if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},MIC);return;}
        listenVoice();
    }
    private void listenVoice(){
        if(!foreground||!voiceEnabled||isFinishing())return;
        if(recognizer!=null){recognizer.destroy();recognizer=null;}
        try{
            recognizer=android.speech.SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new android.speech.RecognitionListener(){
                public void onReadyForSpeech(Bundle b){voiceMessage("🎙 Türkçe dinleniyor…",false,"");}
                public void onBeginningOfSpeech(){} public void onRmsChanged(float f){} public void onBufferReceived(byte[] b){} public void onEndOfSpeech(){}
                public void onError(int error){if(!voiceEnabled)return;if(error==android.speech.SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS||++voiceErrors>=4){stopVoice();voiceMessage("Ses tanıma durdu; izin, servis veya bağlantıyı kontrol edin.",true,"");}else{ui.removeCallbacks(voiceRestart);ui.postDelayed(voiceRestart,1000);}}
                public void onResults(Bundle b){if(!voiceEnabled)return;voiceErrors=0;java.util.ArrayList<String> result=b.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION);if(result!=null&&!result.isEmpty())voiceMessage("",false,result.get(0));ui.removeCallbacks(voiceRestart);ui.postDelayed(voiceRestart,400);}
                public void onPartialResults(Bundle b){} public void onEvent(int i,Bundle b){}
            });
            Intent i=new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE,"tr-TR").putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS,3);
            recognizer.startListening(i);
        }catch(RuntimeException e){stopVoice();voiceMessage("Ses tanıma başlatılamadı.",true,"");}
    }
    private void stopVoice(){voiceEnabled=false;ui.removeCallbacks(voiceRestart);if(recognizer!=null){recognizer.cancel();recognizer.destroy();recognizer=null;}}
    @Override public void onRequestPermissionsResult(int requestCode,@NonNull String[] permissions,@NonNull int[] grantResults){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults);
        if(requestCode==MIC){if(grantResults.length>0&&grantResults[0]==android.content.pm.PackageManager.PERMISSION_GRANTED){if(voiceEnabled)listenVoice();}else{stopVoice();voiceMessage("Mikrofon izni verilmedi; yazılı komut kullanın.",true,"");}}
    }
    private static Uri mediaUri(String text){
        Uri u=secureUri(text);
        if(u==null||u.getHost().toLowerCase(java.util.Locale.ROOT).matches("(^|.*\\.)(youtube(-nocookie)?\\.com|youtu\\.be|googlevideo\\.com|ytimg\\.com)$"))return null;
        return u;
    }
    private void openOutside(String url){
        Uri u=secureUri(url);
        if(u!=null)try{startActivity(new Intent(Intent.ACTION_VIEW,u));}catch(ActivityNotFoundException e){Toast.makeText(this,"YouTube bağlantısı açılamadı",Toast.LENGTH_SHORT).show();}
    }
    private Button ytButton(String title){Button b=new Button(this);b.setText(title);b.setTextSize(13);b.setAllCaps(false);return b;}
    private void showYoutube(String id){
        if(!id.matches("[A-Za-z0-9_-]{11}")||rootView==null)return;
        closeYoutube(false,false);
        token=-1;if(player!=null){player.stop();player.clearMediaItems();}
        fullscreen=true;immersive();
        ytWatchUrl="https://www.youtube.com/watch?v="+id;
        if(rootView.getWidth()>0&&(rootView.getWidth()<dp(200)||rootView.getHeight()<dp(248))){
            Toast.makeText(this,"YouTube için ekran alanı yetersiz; resmi uygulama açılıyor.",Toast.LENGTH_SHORT).show();openOutside(ytWatchUrl);return;
        }
        ytOverlay=new FrameLayout(this);ytOverlay.setBackgroundColor(Color.BLACK);
        LinearLayout column=new LinearLayout(this);column.setOrientation(LinearLayout.VERTICAL);
        ytWeb=new WebView(this);ytWeb.setBackgroundColor(Color.BLACK);
        ytWeb.getSettings().setJavaScriptEnabled(true);
        ytWeb.getSettings().setDomStorageEnabled(true);
        ytWeb.getSettings().setAllowFileAccess(false);
        ytWeb.getSettings().setAllowContentAccess(false);
        ytWeb.getSettings().setMediaPlaybackRequiresUserGesture(false);
        ytWeb.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){
                if(!r.isForMainFrame())return false;
                Uri u=r.getUrl();
                if("https".equals(u.getScheme())&&"www.youtube.com".equals(u.getHost())&&u.getPath()!=null&&u.getPath().startsWith("/embed/"))return false;
                if("https".equals(u.getScheme()))openOutside(u.toString());
                return true;
            }
        });
        ytWeb.setWebChromeClient(new WebChromeClient(){
            @Override public void onShowCustomView(View v,CustomViewCallback c){
                if(ytFullView!=null){c.onCustomViewHidden();return;}
                ytFullView=v;ytFullCallback=c;ytOverlay.setVisibility(View.GONE);
                rootView.addView(v,new FrameLayout.LayoutParams(-1,-1));fullscreen=true;immersive();
            }
            @Override public void onHideCustomView(){hideYoutubeFullscreen();}
        });
        // The app dock is outside the official player; no app gestures, controls, or ads overlay video.
        column.addView(ytWeb,new LinearLayout.LayoutParams(-1,0,1f));
        LinearLayout dock=new LinearLayout(this);dock.setOrientation(LinearLayout.HORIZONTAL);dock.setBackgroundColor(0xff172331);
        Button channels=ytButton("Kanallar"),eight=ytButton("▦ 8 kanal"),iptv=ytButton("IPTV'ye dön"),official=ytButton("YouTube'da aç");
        for(Button b:new Button[]{channels,eight,iptv,official})dock.addView(b,new LinearLayout.LayoutParams(0,dp(48),1f));
        channels.setOnClickListener(v->closeYoutube(true,true));
        eight.setOnClickListener(v->{closeYoutube(false,false);if(web!=null)web.evaluateJavascript("startMulti();",null);});
        channels.setOnTouchListener((v,e)->{if(e.getActionMasked()==MotionEvent.ACTION_DOWN){return true;}if(e.getActionMasked()==MotionEvent.ACTION_UP){v.performClick();return true;}return true;});
        iptv.setOnClickListener(v->{closeYoutube(false,false);if(web!=null)web.evaluateJavascript("if(current&&current.stream)playCurrent(true);else window.youtubeClosed(false);",null);});
        official.setOnClickListener(v->{String u=ytWatchUrl;closeYoutube(false,true);openOutside(u);});
        column.addView(dock,new LinearLayout.LayoutParams(-1,dp(48)));
        ytOverlay.addView(column,new FrameLayout.LayoutParams(-1,-1));
        rootView.addView(ytOverlay,new FrameLayout.LayoutParams(-1,-1));
        Map<String,String> headers=new HashMap<>();
        headers.put("Referer","https://"+getPackageName()+"/");
        ytWeb.loadUrl("https://www.youtube.com/embed/"+id+"?autoplay=1&playsinline=1&controls=1",headers);
    }
    private void hideYoutubeFullscreen(){
        if(ytFullView==null)return;
        if(rootView!=null)rootView.removeView(ytFullView);
        ytFullView=null;
        WebChromeClient.CustomViewCallback cb=ytFullCallback;ytFullCallback=null;
        if(ytOverlay!=null)ytOverlay.setVisibility(View.VISIBLE);
        if(cb!=null)cb.onCustomViewHidden();
        immersive();
    }
    private void closeYoutube(boolean showList,boolean notify){
        hideYoutubeFullscreen();
        if(ytWeb==null&&ytOverlay==null)return;
        if(ytWeb!=null){ytWeb.stopLoading();if(ytWeb.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)ytWeb.getParent()).removeView(ytWeb);ytWeb.loadUrl("about:blank");ytWeb.destroy();ytWeb=null;}
        if(ytOverlay!=null&&rootView!=null)rootView.removeView(ytOverlay);
        ytOverlay=null;
        if(notify&&web!=null)web.evaluateJavascript("window.youtubeClosed&&window.youtubeClosed("+showList+");",null);
    }
    private void layoutPlayer(){if(pv==null||!(pv.getParent() instanceof FrameLayout))return;FrameLayout f=(FrameLayout)pv.getParent();f.post(()->{if(pv==null)return;int w=panelFraction>0&&f.getWidth()>0?Math.max(1,Math.round(f.getWidth()*(1f-panelFraction))):-1;pv.setLayoutParams(new FrameLayout.LayoutParams(w,-1,Gravity.RIGHT));});}
    @Override public void onConfigurationChanged(@NonNull Configuration config){super.onConfigurationChanged(config);if(config.orientation==Configuration.ORIENTATION_LANDSCAPE)fullscreen=true;immersive();layoutPlayer();}
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus)immersive();}
    @Override protected void onActivityResult(int req,int res,Intent data){
        super.onActivityResult(req,res,data);
        if(req==PICK&&fileCallback!=null){Uri[] urls=res==RESULT_OK&&data!=null&&data.getData()!=null?new Uri[]{data.getData()}:null;fileCallback.onReceiveValue(urls);fileCallback=null;}
        if(req==SAVE){String value=exportText;exportText=null;if(res==RESULT_OK&&data!=null&&data.getData()!=null&&value!=null){
            try(OutputStream out=getContentResolver().openOutputStream(data.getData())){if(out==null)throw new IllegalStateException("no stream");out.write(value.getBytes(StandardCharsets.UTF_8));Toast.makeText(this,"Yedek kaydedildi",Toast.LENGTH_SHORT).show();}catch(Exception e){Toast.makeText(this,"Yedek kaydedilemedi",Toast.LENGTH_SHORT).show();}
        }}
    }
    @Override protected void onPause(){foreground=false;super.onPause();stopMulti();stopVoice();closeYoutube(false,true);if(player!=null)player.pause();if(web!=null)web.onPause();}
    @Override protected void onStop(){super.onStop();stopMulti();stopVoice();if(web!=null)web.evaluateJavascript("if(window.nativeVoice)window.nativeVoice({status:'Dinleme kapatıldı',stopped:true});if(typeof exitMulti==='function')exitMulti(false);",null);}
    @Override protected void onResume(){super.onResume();if(!AyazEntry.safeScreen(this)){finish();return;}foreground=true;if(web!=null)web.onResume();}
    @Override public void onBackPressed(){finish();}
    @Override protected void onDestroy(){
        stopMulti();stopVoice();closeYoutube(false,false);
        if(fileCallback!=null)fileCallback.onReceiveValue(null);
        if(player!=null){pv.setPlayer(null);player.release();}
        if(web!=null){web.stopLoading();web.destroy();web=null;}super.onDestroy();
    }
}
