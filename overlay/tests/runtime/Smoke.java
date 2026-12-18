package tr.levo.fermata.testharness;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.net.Uri;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.ListView;
import android.widget.ImageView;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.webkit.WebView;
import android.util.Log;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** Runs against the installed, signed release, never a build with fake players. */
public final class Smoke extends Instrumentation {
    private static final String TAG = "LEVO_RUNTIME";
    private static final String AYAZ = "me.aap.fermata.ayaz.AyazActivity";
    private static final String NAV = "me.aap.fermata.levo.navigation.NavigationActivity";
    private static final String YOUTUBE = "me.aap.fermata.levo.youtube.YouTubeActivity";
    private static final String RADIO = "me.aap.fermata.levo.radio.RadioActivity";
    private static final String COCKPIT = "me.aap.fermata.levo.music.CockpitActivity";
    private final List<String> checks = new ArrayList<>();
    private UiAutomation ui;
    private ActivityMonitor ayazMonitor;

    @Override public void onCreate(Bundle args) { super.onCreate(args); start(); }

    private void check(boolean yes, String name) {
        if (!yes) throw new AssertionError(name);
        checks.add(name);
        Log.i(TAG, "PASS " + name);
    }
    private String describe(AccessibilityNodeInfo n) {
        return String.valueOf(n.getText()) + " | " + n.getContentDescription() + " | " + n.getViewIdResourceName();
    }
    private void dump(AccessibilityNodeInfo n, int depth, StringBuilder out) {
        if (n == null || depth > 20 || out.length() > 12000) return;
        out.append(depth).append(": ").append(describe(n)).append('\n');
        for (int i=0;i<n.getChildCount();i++) dump(n.getChild(i),depth+1,out);
    }
    private boolean matches(AccessibilityNodeInfo n, boolean ayazOnly) {
        String id = String.valueOf(n.getViewIdResourceName()).toLowerCase(Locale.ROOT);
        String label = (String.valueOf(n.getText())+" "+String.valueOf(n.getContentDescription()))
            .replace("null", "").trim().toLowerCase(Locale.ROOT);
        if (label.contains("ayaz eda tv") || id.endsWith(":id/levo_ayaz_tv")) return true;
        return !ayazOnly && (id.endsWith(":id/tv_fragment") || label.equals("tv")
            || label.equals("televizyon") || label.equals("television") || label.equals("fermata tv"));
    }
    private AccessibilityNodeInfo locate(AccessibilityNodeInfo n, boolean ayazOnly) {
        if(n==null)return null;
        if(n.isVisibleToUser() && matches(n,ayazOnly))return n;
        for(int i=0;i<n.getChildCount();i++){
            AccessibilityNodeInfo child=locate(n.getChild(i),ayazOnly);
            if(child!=null)return child;
        }
        return null;
    }
    private boolean click(AccessibilityNodeInfo item) {
        if(item==null)return false;
        Rect bounds=new Rect();item.getBoundsInScreen(bounds);
        for(AccessibilityNodeInfo n=item;n!=null;n=n.getParent()){
            if(n.isClickable() && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
        }
        if(bounds.isEmpty())return false;
        long t=SystemClock.uptimeMillis();
        MotionEvent down=MotionEvent.obtain(t,t,MotionEvent.ACTION_DOWN,bounds.centerX(),bounds.centerY(),0);
        MotionEvent up=MotionEvent.obtain(t,t+80,MotionEvent.ACTION_UP,bounds.centerX(),bounds.centerY(),0);
        down.setSource(InputDevice.SOURCE_TOUCHSCREEN);up.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try {return ui.injectInputEvent(down,true) && ui.injectInputEvent(up,true);}
        finally{down.recycle();up.recycle();}
    }
    private Activity enterTv() throws Exception {
        long end=SystemClock.elapsedRealtime()+90000;
        while(SystemClock.elapsedRealtime()<end) {
            Activity a=ayazMonitor.getLastActivity();
            if(a!=null && !a.isFinishing())return a;
            AccessibilityNodeInfo root=ui.getRootInActiveWindow();
            AccessibilityNodeInfo item=locate(root,true);
            if(item==null)item=locate(root,false);
            if(item!=null) {Log.i(TAG,"Click "+describe(item));click(item);}
            else if(root!=null) {Log.i(TAG,"Waiting for TV UI, active package="+root.getPackageName());}
            SystemClock.sleep(1800);
        }
        StringBuilder tree=new StringBuilder();
        dump(ui.getRootInActiveWindow(),0,tree);
        Log.e(TAG,"TV navigation not observed: "+tree);
        throw new AssertionError("AYAZ entry not reached via actual TV UI");
    }
    private WebView findWeb(View v) {
        if(v instanceof WebView)return (WebView)v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){WebView w=findWeb(g.getChildAt(i));if(w!=null)return w;}}
        return null;
    }
    private WebView findWeb(Activity a) {
        AtomicReference<WebView> ref=new AtomicReference<>();
        runOnMainSync(()->ref.set(findWeb(a.getWindow().getDecorView())));
        return ref.get();
    }
    private String js(WebView w,String body) throws Exception {
        CountDownLatch latch=new CountDownLatch(1);
        AtomicReference<String> out=new AtomicReference<>();
        runOnMainSync(()->w.evaluateJavascript("(function(){try{"+body+"}catch(e){return 'JS ERROR: '+e.message}})()",v->{out.set(v);latch.countDown();}));
        if(!latch.await(10,TimeUnit.SECONDS))throw new AssertionError("WebView JS timeout");
        return out.get();
    }
    private void eventually(WebView w,String condition,int sec,String name) throws Exception {
        long deadline=SystemClock.elapsedRealtime()+sec*1000L;
        String value="";
        while(SystemClock.elapsedRealtime()<deadline){
            value=js(w,"return !!("+condition+");");
            if("true".equals(value)){check(true,name);return;}
            SystemClock.sleep(500);
        }
        Log.e(TAG,"Last JS condition: "+condition+" -> "+value);
        throw new AssertionError(name);
    }
    private AccessibilityNodeInfo locateNav(AccessibilityNodeInfo n,boolean menu) {
        if(n==null)return null;
        String id=String.valueOf(n.getViewIdResourceName()).toLowerCase(Locale.ROOT);
        String label=(String.valueOf(n.getText())+" "+String.valueOf(n.getContentDescription())).replace("null","").trim().toLowerCase(Locale.ROOT);
        if(n.isVisibleToUser()&&(!menu?(id.endsWith(":id/levo_yandex_nav")||label.equals("yandex maps")):
            (id.endsWith(":id/menu")||label.equals("menu")||label.equals("menü")||label.equals("more")||label.equals("daha fazla"))))return n;
        for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo v=locateNav(n.getChild(i),menu);if(v!=null)return v;}
        return null;
    }
    private Activity enterNavigation(ActivityMonitor monitor) {
        long end=SystemClock.elapsedRealtime()+90000;
        while(SystemClock.elapsedRealtime()<end){
            Activity a=monitor.getLastActivity();
            if(a!=null&&!a.isFinishing())return a;
            AccessibilityNodeInfo root=ui.getRootInActiveWindow();
            AccessibilityNodeInfo item=locateNav(root,false);
            if(item==null)item=locateNav(root,true);
            if(item!=null){Log.i(TAG,"Nav click "+describe(item));click(item);}
            SystemClock.sleep(1400);
        }
        StringBuilder tree=new StringBuilder();dump(ui.getRootInActiveWindow(),0,tree);Log.e(TAG,tree.toString());
        throw new AssertionError("Yandex entry not reached via Fermata UI");
    }
    private View view(Activity a,String name){
        int id=a.getResources().getIdentifier(name,"id",a.getPackageName());
        View v=a.findViewById(id);
        if(id==0||v==null)throw new AssertionError("Missing native view: "+name);
        return v;
    }
    private void testNavigation() {
        ActivityMonitor monitor=addMonitor(NAV,null,false);
        Activity nav=enterNavigation(monitor);
        check(NAV.equals(nav.getClass().getName()),"actual_fermata_navigation_opens_yandex");
        AtomicReference<Boolean> ready=new AtomicReference<>(false);
        runOnMainSync(()->ready.set(view(nav,"levo_nav_open")!=null&&view(nav,"levo_nav_search")!=null&&view(nav,"levo_nav_traffic")!=null&&view(nav,"levo_nav_route")!=null));
        check(ready.get(),"native_yandex_controls_present");
        final String query="İstanbul & Üsküdar + #";
        AtomicReference<Intent> captured=new AtomicReference<>();
        ActivityMonitor interceptApp=new ActivityMonitor(){
            @Override public ActivityResult onStartActivity(Intent i){
                Uri uri=i.getData();
                if(Intent.ACTION_VIEW.equals(i.getAction())&&uri!=null&&"yandexmaps".equals(uri.getScheme())){
                    captured.set(new Intent(i));return new ActivityResult(Activity.RESULT_OK,null);
                }
                return null;
            }
        };
        addMonitor(interceptApp);
        AtomicReference<Boolean> invalid=new AtomicReference<>(false);
        runOnMainSync(()->{
            EditText e=(EditText)view(nav,"levo_nav_query");e.setText("");
            view(nav,"levo_nav_search").performClick();invalid.set(e.getError()!=null);
        });
        check(invalid.get()&&captured.get()==null,"empty_yandex_search_rejected");
        runOnMainSync(()->{
            ((EditText)view(nav,"levo_nav_query")).setText(query);view(nav,"levo_nav_search").performClick();
        });
        Intent i=captured.get();Uri uri=i==null?null:i.getData();
        check(i!=null&&"com.yandex.yandexmaps".equals(i.getPackage())&&uri!=null&&"maps.yandex.com".equals(uri.getHost())&&query.equals(uri.getQueryParameter("text"))&&uri.getFragment()==null,"native_yandex_intent_exact_search");
        captured.set(null);
        runOnMainSync(()->view(nav,"levo_nav_traffic").performClick());
        i=captured.get();uri=i==null?null:i.getData();
        check(uri!=null&&"map,trf".equals(uri.getQueryParameter("l")),"native_yandex_traffic_intent");
        removeMonitor(interceptApp);
        // Clean CI emulator has no Yandex Maps app. First real explicit start must
        // fail; observe and intercept the real HTTPS fallback, without requiring a third-party map render.
        captured.set(null);
        ActivityMonitor interceptWeb=new ActivityMonitor(){
            @Override public ActivityResult onStartActivity(Intent intent){
                Uri u=intent.getData();
                if(Intent.ACTION_VIEW.equals(intent.getAction())&&u!=null&&"https".equals(u.getScheme())&&"yandex.ru".equals(u.getHost())){
                    captured.set(new Intent(intent));return new ActivityResult(Activity.RESULT_OK,null);
                }
                return null;
            }
        };
        addMonitor(interceptWeb);
        runOnMainSync(()->view(nav,"levo_nav_search").performClick());
        i=captured.get();uri=i==null?null:i.getData();
        check(uri!=null&&"/maps/".equals(uri.getPath())&&query.equals(uri.getQueryParameter("text")),"yandex_https_fallback_intent");
        removeMonitor(interceptWeb);
        runOnMainSync(()->view(nav,"levo_nav_back").performClick());
        check(nav.isFinishing(),"return_from_yandex_to_fermata");
    }
    private AccessibilityNodeInfo locateYouTube(AccessibilityNodeInfo n){
        if(n==null)return null;
        String id=String.valueOf(n.getViewIdResourceName()).toLowerCase(Locale.ROOT);
        String label=(String.valueOf(n.getText())+" "+String.valueOf(n.getContentDescription())).replace("null","").trim().toLowerCase(Locale.ROOT);
        if(n.isVisibleToUser()&&(id.endsWith(":id/levo_youtube_nav")||label.equals("youtube")))return n;
        for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo v=locateYouTube(n.getChild(i));if(v!=null)return v;}
        return null;
    }
    private Activity enterYouTube(ActivityMonitor monitor){
        long end=SystemClock.elapsedRealtime()+90000;
        while(SystemClock.elapsedRealtime()<end){
            Activity a=monitor.getLastActivity();
            if(a!=null&&!a.isFinishing())return a;
            AccessibilityNodeInfo root=ui.getRootInActiveWindow();
            AccessibilityNodeInfo item=locateYouTube(root);
            if(item==null)item=locateNav(root,true);
            if(item!=null){Log.i(TAG,"YouTube click "+describe(item));click(item);}
            SystemClock.sleep(1400);
        }
        StringBuilder tree=new StringBuilder();dump(ui.getRootInActiveWindow(),0,tree);Log.e(TAG,tree.toString());
        throw new AssertionError("YouTube entry not reached via Fermata UI");
    }
    private boolean tap(float x,float y){
        long t=SystemClock.uptimeMillis();
        MotionEvent d=MotionEvent.obtain(t,t,MotionEvent.ACTION_DOWN,x,y,0);
        MotionEvent u=MotionEvent.obtain(t,t+80,MotionEvent.ACTION_UP,x,y,0);
        d.setSource(InputDevice.SOURCE_TOUCHSCREEN);u.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try{return ui.injectInputEvent(d,true)&&ui.injectInputEvent(u,true);}finally{d.recycle();u.recycle();}
    }
    private void testYouTube() throws Exception{
        ActivityMonitor monitor=addMonitor(YOUTUBE,null,false);
        Activity a=enterYouTube(monitor);
        check(YOUTUBE.equals(a.getClass().getName()),"actual_fermata_youtube_entry");
        AtomicReference<Boolean> ready=new AtomicReference<>(false);
        runOnMainSync(()->ready.set(view(a,"levo_yt_open")!=null&&view(a,"levo_yt_search")!=null&&view(a,"levo_yt_play")!=null));
        check(ready.get(),"native_youtube_controls_present");
        AtomicReference<Boolean> secure=new AtomicReference<>(false);
        runOnMainSync(()->secure.set((a.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0));
        check(secure.get(),"youtube_secure_screen_flag");
        AtomicReference<Boolean> invalid=new AtomicReference<>(false);
        runOnMainSync(()->{
            EditText e=(EditText)view(a,"levo_yt_link");e.setText("https://not-youtube.example/watch?v=M7lc1UVf-VE");
            view(a,"levo_yt_play").performClick();invalid.set(e.getError()!=null);
        });
        check(invalid.get(),"youtube_invalid_url_rejected");
        AtomicReference<Intent> captured=new AtomicReference<>();
        ActivityMonitor app=new ActivityMonitor(){
            @Override public ActivityResult onStartActivity(Intent i){
                Uri u=i.getData();
                if(Intent.ACTION_VIEW.equals(i.getAction())&&u!=null&&"com.google.android.youtube".equals(i.getPackage())){captured.set(new Intent(i));return new ActivityResult(Activity.RESULT_OK,null);}return null;
            }
        };
        addMonitor(app);
        final String q="İstanbul & müzik + #";
        runOnMainSync(()->{((EditText)view(a,"levo_yt_query")).setText(q);view(a,"levo_yt_search").performClick();});
        Intent i=captured.get();Uri u=i==null?null:i.getData();
        check(u!=null&&"https".equals(u.getScheme())&&"www.youtube.com".equals(u.getHost())&&"/results".equals(u.getPath())&&q.equals(u.getQueryParameter("search_query"))&&u.getFragment()==null,"youtube_official_app_search_intent");
        removeMonitor(app);
        captured.set(null);
        ActivityMonitor fallback=new ActivityMonitor(){
            @Override public ActivityResult onStartActivity(Intent intent){
                Uri url=intent.getData();
                if(Intent.ACTION_VIEW.equals(intent.getAction())&&intent.getPackage()==null&&url!=null&&"https".equals(url.getScheme())&&"www.youtube.com".equals(url.getHost())){
                    captured.set(new Intent(intent));return new ActivityResult(Activity.RESULT_OK,null);
                }return null;
            }
        };
        addMonitor(fallback);
        runOnMainSync(()->view(a,"levo_yt_search").performClick());
        i=captured.get();u=i==null?null:i.getData();
        check(u!=null&&q.equals(u.getQueryParameter("search_query")),"youtube_https_fallback_search_intent");
        removeMonitor(fallback);
        // This video ID is the example publicly referenced in Google's IFrame API docs.
        runOnMainSync(()->{((EditText)view(a,"levo_yt_link")).setText("https://www.youtube.com/watch?v=M7lc1UVf-VE");view(a,"levo_yt_play").performClick();});
        AtomicReference<WebView> wr=new AtomicReference<>();
        runOnMainSync(()->wr.set((WebView)view(a,"levo_yt_webview")));
        WebView web=wr.get();check(web!=null,"youtube_real_webview_present");
        eventually(web,"typeof levoPlayerReady!=='undefined' && levoPlayerReady && levoPlayerError===0 && document.querySelector('iframe')!==null && document.querySelector('iframe').getBoundingClientRect().width>=200 && document.querySelector('iframe').getBoundingClientRect().height>=200",60,"youtube_official_iframe_ready");
        // Use a real visible touchscreen tap, not autoplay or a mocked player.
        AtomicReference<float[]> coords=new AtomicReference<>();
        runOnMainSync(()->{int[] xy=new int[2];web.getLocationOnScreen(xy);coords.set(new float[]{xy[0]+web.getWidth()/2f,xy[1]+web.getHeight()/2f});});
        float[] xy=coords.get();if(!tap(xy[0],xy[1]))throw new AssertionError("YouTube play tap failed");
        eventually(web,"levoPlayerState==='playing' && levoPlayerError===0 && levoPlayerTime()>2 && player.getVideoData().video_id==='M7lc1UVf-VE'",120,"youtube_actual_video_playback_progress");
        runOnMainSync(()->view(a,"levo_yt_player_back").performClick());
        AtomicReference<Boolean> released=new AtomicReference<>(false);
        runOnMainSync(()->{int id=a.getResources().getIdentifier("levo_yt_webview","id",a.getPackageName());released.set(a.findViewById(id)==null&&view(a,"levo_yt_play")!=null);});
        check(released.get(),"youtube_player_released_on_return");
        runOnMainSync(()->view(a,"levo_yt_back").performClick());
        check(a.isFinishing(),"return_from_youtube_to_fermata");
    }
    private AccessibilityNodeInfo locateRadio(AccessibilityNodeInfo n){
        if(n==null)return null;
        String id=String.valueOf(n.getViewIdResourceName()).toLowerCase(Locale.ROOT);
        String label=(String.valueOf(n.getText())+" "+String.valueOf(n.getContentDescription())).replace("null","").trim().toLowerCase(Locale.ROOT);
        if(n.isVisibleToUser()&&(id.endsWith(":id/levo_radio_nav")||label.equals("ayaz radyo")))return n;
        for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo v=locateRadio(n.getChild(i));if(v!=null)return v;}
        return null;
    }
    private Activity enterRadio(){
        ActivityMonitor monitor=addMonitor(RADIO,null,false);
        long end=SystemClock.elapsedRealtime()+90000;
        while(SystemClock.elapsedRealtime()<end){
            Activity a=monitor.getLastActivity();if(a!=null&&!a.isFinishing()){removeMonitor(monitor);return a;}
            AccessibilityNodeInfo root=ui.getRootInActiveWindow(),item=locateRadio(root);if(item==null)item=locateNav(root,true);
            if(item!=null){Log.i(TAG,"Radio click "+describe(item));click(item);}
            SystemClock.sleep(1400);
        }
        StringBuilder tree=new StringBuilder();dump(ui.getRootInActiveWindow(),0,tree);Log.e(TAG,tree.toString());
        throw new AssertionError("AYAZ RADYO not reached via Fermata UI");
    }
    private interface RadioCondition{boolean test();}
    private void radioWait(RadioCondition c,int seconds,String name){
        long end=SystemClock.elapsedRealtime()+seconds*1000L;
        while(SystemClock.elapsedRealtime()<end){AtomicReference<Boolean> ok=new AtomicReference<>(false);runOnMainSync(()->ok.set(c.test()));
            if(ok.get()){check(true,name);return;}SystemClock.sleep(500);}
        throw new AssertionError(name);
    }
    private String radioText(Activity a,String id){return ((TextView)view(a,id)).getText().toString();}
    private int radioCount(Activity a){return ((ListView)view(a,"levo_radio_list")).getAdapter().getCount();}
    private int radioSeconds(Activity a){
        String[] p=radioText(a,"levo_radio_elapsed").split(":");
        try{return Integer.parseInt(p[0])*60+Integer.parseInt(p[1]);}catch(Exception e){return 0;}
    }
    private void testRadio(){
        Activity first=enterRadio();
        check(RADIO.equals(first.getClass().getName()),"actual_fermata_radio_entry");
        radioWait(()->view(first,"levo_radio_play").isEnabled()&&view(first,"levo_radio_list")!=null,35,"radio_media_session_connected");
        runOnMainSync(()->view(first,"levo_radio_tr").performClick());
        radioWait(()->radioCount(first)>=10,35,"radio_turkey_catalog");
        runOnMainSync(()->view(first,"levo_radio_world").performClick());
        radioWait(()->radioCount(first)>=50,15,"radio_world_catalog");
        runOnMainSync(()->((EditText)view(first,"levo_radio_query")).setText("SomaFM · Groove Salad"));
        radioWait(()->radioCount(first)>=1,10,"radio_search_reference");
        runOnMainSync(()->{ListView l=(ListView)view(first,"levo_radio_list");View row=l.getChildAt(0);if(row==null)throw new AssertionError("No real radio row");l.performItemClick(row,0,l.getItemIdAtPosition(0));});
        radioWait(()->radioText(first,"levo_radio_current").contains("Groove Salad"),15,"radio_station_selection");
        radioWait(()->{ImageView img=(ImageView)view(first,"levo_radio_logo");return img.getDrawable()!=null&&String.valueOf(img.getTag()).startsWith("loaded:");},45,"radio_real_logo_loaded");
        radioWait(()->radioText(first,"levo_radio_status").contains("Oynatılıyor")&&radioSeconds(first)>=3,120,"radio_real_live_audio_playing");
        runOnMainSync(()->view(first,"levo_radio_favorite").performClick());
        radioWait(()->radioText(first,"levo_radio_favorite").equals("★"),10,"radio_favorite_saved");
        runOnMainSync(()->view(first,"levo_radio_play").performClick());
        radioWait(()->radioText(first,"levo_radio_status").contains("Duraklatıldı"),20,"radio_pause");
        runOnMainSync(()->view(first,"levo_radio_play").performClick());
        radioWait(()->radioText(first,"levo_radio_status").contains("Oynatılıyor"),35,"radio_resume");
        runOnMainSync(()->view(first,"levo_radio_back").performClick());
        check(first.isFinishing(),"radio_return_activity_finished");
        SystemClock.sleep(4500);
        Activity second=enterRadio();
        radioWait(()->radioText(second,"levo_radio_status").contains("Oynatılıyor")&&radioSeconds(second)>=3,35,"radio_background_session_retained");
        radioWait(()->radioText(second,"levo_radio_favorite").equals("★"),15,"radio_favorite_persisted_after_reentry");
        runOnMainSync(()->view(second,"levo_radio_stop").performClick());
        radioWait(()->!radioText(second,"levo_radio_status").contains("Oynatılıyor")&&radioSeconds(second)==0,20,"radio_stop_releases_stream");
        runOnMainSync(()->view(second,"levo_radio_back").performClick());
        check(second.isFinishing(),"return_from_radio_to_fermata");
    }

    private static final String MUSIC = "me.aap.fermata.levo.music.MusicActivity";
    private AccessibilityNodeInfo locateMusic(AccessibilityNodeInfo n){
        if(n==null)return null;
        String id=String.valueOf(n.getViewIdResourceName()).toLowerCase(Locale.ROOT);
        String label=(String.valueOf(n.getText())+" "+String.valueOf(n.getContentDescription())).replace("null","").trim().toLowerCase(Locale.ROOT);
        if(n.isVisibleToUser()&&(id.endsWith(":id/levo_music_nav")||label.equals("levo müzik")))return n;
        for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo v=locateMusic(n.getChild(i));if(v!=null)return v;}return null;
    }
    private Activity enterMusic(){
        ActivityMonitor monitor=addMonitor(MUSIC,null,false);long end=SystemClock.elapsedRealtime()+90000;
        while(SystemClock.elapsedRealtime()<end){Activity a=monitor.getLastActivity();if(a!=null&&!a.isFinishing()){removeMonitor(monitor);return a;}
            AccessibilityNodeInfo root=ui.getRootInActiveWindow(),item=locateMusic(root);if(item==null)item=locateNav(root,true);if(item!=null)click(item);SystemClock.sleep(1400);}
        throw new AssertionError("LEVO music menu not reached");
    }
    private View findDesc(View v,String text){
        if(text.equals(String.valueOf(v.getContentDescription())))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View x=findDesc(g.getChildAt(i),text);if(x!=null)return x;}}
        return null;
    }
    private View findText(View v,String text){
        if(v instanceof TextView&&text.equals(((TextView)v).getText().toString()))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View x=findText(g.getChildAt(i),text);if(x!=null)return x;}}
        return null;
    }
    private long seconds(Activity a){String t=radioText(a,"levo_music_time").split(" / ")[0];String[] p=t.split(":");try{return Long.parseLong(p[0])*60+Long.parseLong(p[1]);}catch(Exception e){return 0;}}
    private long dspChanged(Activity a){try{return Long.parseLong(String.valueOf(view(a,"levo_music_eq_status").getTag()).split(":")[1]);}catch(Exception e){return 0;}}
    private Uri insertFixture() throws Exception {
        android.content.ContentResolver r=getTargetContext().getContentResolver();android.content.ContentValues v=new android.content.ContentValues();
        v.put(android.provider.MediaStore.Audio.Media.DISPLAY_NAME,"LEVO-Test-DSP.mp3");v.put(android.provider.MediaStore.Audio.Media.MIME_TYPE,"audio/mpeg");
        v.put(android.provider.MediaStore.Audio.Media.RELATIVE_PATH,"Music/LevoRuntime");v.put(android.provider.MediaStore.Audio.Media.IS_PENDING,1);
        Uri u=r.insert(android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,v);if(u==null)throw new AssertionError("MediaStore insertion");
        try(java.io.InputStream in=getContext().getAssets().open("tone.mp3");java.io.OutputStream out=r.openOutputStream(u)){
            byte[] buf=new byte[8192];int n;while((n=in.read(buf))>0)out.write(buf,0,n);}
        v.clear();v.put(android.provider.MediaStore.Audio.Media.IS_PENDING,0);r.update(u,v,null,null);return u;
    }
    private void testMusic() throws Exception {
        Activity first=enterMusic();check(MUSIC.equals(first.getClass().getName()),"actual_fermata_music_entry");
        radioWait(()->view(first,"levo_music_play").isEnabled(),35,"music_session_connected");
        Uri u=insertFixture();
        try{
            Intent result=new Intent().setData(u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            android.content.IntentFilter filter=new android.content.IntentFilter(Intent.ACTION_OPEN_DOCUMENT);filter.addDataType("audio/*");
            filter.addCategory(Intent.CATEGORY_OPENABLE);
            ActivityMonitor picker=addMonitor(filter,new ActivityResult(Activity.RESULT_OK,result),true);
            runOnMainSync(()->view(first,"levo_music_import").performClick());
            radioWait(()->findDesc(first.getWindow().getDecorView(),"LEVO-Test-DSP.mp3")!=null,15,"music_actual_file_import");
            check(picker.getHits()>0,"music_native_document_picker_requested");removeMonitor(picker);
            runOnMainSync(()->findDesc(first.getWindow().getDecorView(),"LEVO-Test-DSP.mp3").performClick());
            radioWait(()->radioText(first,"levo_music_state").contains("Oynatılıyor")&&seconds(first)>=2,45,"music_real_audio_progress");
            radioWait(()->radioText(first,"levo_music_title").contains("LEVO DSP Test")&&radioText(first,"levo_music_artist").contains("LEVO Test Artist"),20,"music_embedded_metadata");
            radioWait(()->"loaded".equals(view(first,"levo_music_cover").getTag())&&((ImageView)view(first,"levo_music_cover")).getDrawable()!=null,20,"music_embedded_artwork");
            radioWait(()->((android.widget.ProgressBar)view(first,"levo_music_meter")).getProgress()>0,15,"music_real_pcm_meter");
            runOnMainSync(()->{((android.widget.Spinner)view(first,"levo_music_preset")).setSelection(1);view(first,"levo_music_apply_preset").performClick();});
            radioWait(()->radioText(first,"levo_music_eq_status").contains("DSP etkin")&&dspChanged(first)>1000,15,"music_eq_changes_pcm");
            runOnMainSync(()->view(first,"levo_music_bands").performClick());
            radioWait(()->view(first,"levo_music_band0").isShown()&&view(first,"levo_music_band9").isShown(),10,"music_ten_band_controls");
            runOnMainSync(()->view(first,"levo_music_favorite").performClick());
            radioWait(()->radioText(first,"levo_music_favorite").contains("★"),10,"music_favorite_saved");
            runOnMainSync(()->view(first,"levo_music_play").performClick());
            radioWait(()->radioText(first,"levo_music_state").contains("Duraklatıldı"),10,"music_pause");
            runOnMainSync(()->view(first,"levo_music_play").performClick());
            radioWait(()->radioText(first,"levo_music_state").contains("Oynatılıyor"),10,"music_resume");
            runOnMainSync(()->view(first,"levo_music_back").performClick());
            check(first.isFinishing(),"music_return_to_fermata");
            Activity second=enterMusic();
            radioWait(()->radioText(second,"levo_music_state").contains("Oynatılıyor"),20,"music_background_session");
            radioWait(()->radioText(second,"levo_music_favorite").contains("★")&&radioText(second,"levo_music_eq_toggle").equals("Açık"),15,"music_eq_and_favorite_persistence");
            runOnMainSync(()->view(second,"levo_music_stop").performClick());
            radioWait(()->radioText(second,"levo_music_title").equals("Parça seçin"),10,"music_stop");
            runOnMainSync(()->view(second,"levo_music_apps").performClick());
            radioWait(()->findText(second.getWindow().getDecorView(),"LEVO Test Music Provider")!=null,20,"music_external_source_discovered");
            runOnMainSync(()->{View label=findText(second.getWindow().getDecorView(),"LEVO Test Music Provider");View button=findText((View)label.getParent(),"Bağlan");if(button==null)throw new AssertionError("Fixture connect button missing");button.performClick();});
            radioWait(()->findText(second.getWindow().getDecorView(),"▶ LEVO Fixture Parça")!=null,20,"music_external_browser_children");
            radioWait(()->radioText(second,"levo_music_title").contains("LEVO Fixture Parça")&&"loaded".equals(view(second,"levo_music_cover").getTag()),15,"music_external_metadata_art");
            runOnMainSync(()->findText(second.getWindow().getDecorView(),"▶ LEVO Fixture Parça").performClick());
            radioWait(()->radioText(second,"levo_music_state").contains("Oynatılıyor")&&seconds(second)>=2,20,"music_external_play_protocol");
            runOnMainSync(()->view(second,"levo_music_play").performClick());
            radioWait(()->radioText(second,"levo_music_state").contains("Duraklatıldı"),10,"music_external_pause_protocol");
            check(!view(second,"levo_music_eq_toggle").isShown(),"music_external_eq_not_misrepresented");
            runOnMainSync(()->view(second,"levo_music_back").performClick());check(second.isFinishing(),"return_from_music_to_fermata");
        }finally{getTargetContext().getContentResolver().delete(u,null,null);}
    }

    private void testCockpit() throws Exception {
        Intent launch=new Intent().setClassName(getTargetContext().getPackageName(),COCKPIT)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        Activity cockpit=startActivitySync(launch);
        check(cockpit!=null&&!cockpit.isFinishing(),"cockpit_activity_started");
        AtomicReference<Boolean> controls=new AtomicReference<>(false);
        runOnMainSync(()->controls.set(findText(cockpit.getWindow().getDecorView(),"GPS")!=null
                &&findText(cockpit.getWindow().getDecorView(),"Fermata")!=null));
        check(controls.get(),"cockpit_gps_and_return_controls_visible");
        String pkg=getTargetContext().getPackageName();
        boolean fine=getTargetContext().getPackageManager().checkPermission(
                android.Manifest.permission.ACCESS_FINE_LOCATION,pkg)==android.content.pm.PackageManager.PERMISSION_GRANTED;
        boolean coarse=getTargetContext().getPackageManager().checkPermission(
                android.Manifest.permission.ACCESS_COARSE_LOCATION,pkg)==android.content.pm.PackageManager.PERMISSION_GRANTED;
        check(fine||coarse,"cockpit_location_runtime_permission_granted");
        runOnMainSync(()->findText(cockpit.getWindow().getDecorView(),"Fermata").performClick());
        long deadline=SystemClock.elapsedRealtime()+15000;
        while(!cockpit.isFinishing()&&SystemClock.elapsedRealtime()<deadline)SystemClock.sleep(250);
        check(cockpit.isFinishing(),"cockpit_returns_to_fermata");
    }

    @Override public void onStart() {
        Bundle result=new Bundle();
        try{
            ui=getUiAutomation();
            AccessibilityServiceInfo info=ui.getServiceInfo();
            info.flags|=AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS|AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS;
            ui.setServiceInfo(info);
            String pkg=getTargetContext().getPackageName();
            Intent launcher=getTargetContext().getPackageManager().getLaunchIntentForPackage(pkg);
            check(launcher!=null,"release_launcher_exists");
            ayazMonitor=addMonitor(AYAZ,null,false);
            Activity main=startActivitySync(launcher.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            check(main!=null&&!main.isFinishing(),"release_launcher_started");
            SystemClock.sleep(1500);
            Activity ayaz=enterTv();
            check(AYAZ.equals(ayaz.getClass().getName()),"actual_tv_menu_opens_ayaz");
            AtomicReference<Boolean> secure=new AtomicReference<>(false);
            runOnMainSync(()->secure.set((ayaz.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE)!=0));
            check(secure.get(),"secure_screen_flag_enabled");
            WebView web=findWeb(ayaz);
            check(web!=null,"actual_webview_present");
            eventually(web,"document.readyState==='complete' && typeof NATIVE!=='undefined' && NATIVE && location.origin==='https://appassets.androidplatform.net'",40,"embedded_page_native_bridge_ready");
            eventually(web,"[...document.querySelectorAll('#hero button')].some(x=>x.textContent==='Türkiye') && [...document.querySelectorAll('#hero button')].some(x=>x.textContent==='Dünya')",10,"turkiye_dunya_home_options");
            js(web,"[...document.querySelectorAll('#hero button')].find(x=>x.textContent==='Türkiye').click();return true;");
            eventually(web,"state.scope==='tr' && !$('channels').hidden && visibleList().length>0",20,"turkiye_channel_catalog_nonempty");
            js(web,"$('worldTab').click();return true;");
            eventually(web,"state.scope==='world' && visibleList().length>0",20,"world_channel_catalog_nonempty");
            js(web,"show('sources');$('demo').click();return true;");
            eventually(web,"playbackState==='playing' && nativeFrameGeneration===generation && current.id==='demo-test' && $('stage').classList.contains('nativePlaying')",90,"native_hls_playing_and_first_frame_rendered");
            js(web,"togglePause();return true;");
            eventually(web,"playbackState==='paused'",20,"native_pause_acknowledged");
            js(web,"togglePause();return true;");
            eventually(web,"playbackState==='playing'",20,"native_resume_acknowledged");
            js(web,"$('returnFermata').click();return true;");
            long deadline=SystemClock.elapsedRealtime()+15000;
            while(!ayaz.isFinishing()&&SystemClock.elapsedRealtime()<deadline)SystemClock.sleep(250);
            check(ayaz.isFinishing(),"return_to_fermata_activity_finished");
            check(!main.isFinishing(),"fermata_launcher_still_active");
            SystemClock.sleep(1000);
            testNavigation();
            SystemClock.sleep(1000);
            testYouTube();
            SystemClock.sleep(1000);
            testRadio();
            SystemClock.sleep(1000);
            testMusic();
            SystemClock.sleep(1000);
            testCockpit();
            result.putString("stream","LEVO_RUNTIME_PASS\n"+String.join("\n",checks)+"\n");
            finish(Activity.RESULT_OK,result);
        }catch(Throwable error){
            Log.e(TAG,"Runtime gate failed",error);
            result.putString("stream","LEVO_RUNTIME_FAIL\n"+error+"\n"+String.join("\n",checks)+"\n");
            finish(Activity.RESULT_CANCELED,result);
        }
    }
}
