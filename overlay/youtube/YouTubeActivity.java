package me.aap.fermata.levo.youtube;

import android.app.Activity;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.net.Uri;
import android.os.Bundle;
import android.graphics.Typeface;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.EditorInfo;
import android.content.Context;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.CookieManager;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import me.aap.fermata.R;

/** Standard YouTube iframe, native hub, official app/HTTPS fallback. No extraction or ad modifications. */
public final class YouTubeActivity extends Activity {
    private static final int BG=0xff0c1420,PANEL=0xff1c2a3a,TEXT=0xfff2f5fa,MUTED=0xffacbace,RED=0xffe54b4b;
    private FrameLayout host;
    private LinearLayout pane;
    private EditText query,link;
    private WebView web;
    private View custom;
    private WebChromeClient.CustomViewCallback customCallback;
    private int savedUi;
    private String videoId;

    @Override public void onCreate(Bundle state){
        super.onCreate(state);if(!YouTubeEntry.safeScreen(this)){finish();return;}
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE|WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        host=new FrameLayout(this);host.setBackgroundColor(BG);setContentView(host);home();
    }
    @Override protected void onResume(){super.onResume();if(!YouTubeEntry.safeScreen(this))finish();}
    @Override protected void onPause(){
        // No background playback; leaving even for the official app releases the iframe.
        if(web!=null){releasePlayer();if(!isFinishing())home();}
        super.onPause();
    }
    @Override protected void onDestroy(){releasePlayer();super.onDestroy();}
    @Override public void onBackPressed(){if(custom!=null){exitFullscreen();return;}if(web!=null){home();return;}finish();}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout.LayoutParams lp(){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(9);return p;}
    private GradientDrawable fill(int c){GradientDrawable g=new GradientDrawable();g.setColor(c);g.setCornerRadius(dp(12));return g;}
    private TextView text(String s,int size,int c,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(c);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private Button button(String s,int id,boolean primary,Runnable action){Button b=new Button(this);b.setId(id);b.setText(s);b.setAllCaps(false);b.setTextSize(16);b.setTextColor(TEXT);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setMinHeight(dp(52));b.setBackground(fill(primary?RED:PANEL));b.setOnClickListener(v->action.run());return b;}
    private EditText field(String hint,int id,int max){EditText e=new EditText(this);e.setId(id);e.setSingleLine(true);e.setTextColor(TEXT);e.setHintTextColor(MUTED);e.setHint(hint);e.setTextSize(16);e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});e.setPadding(dp(14),dp(12),dp(14),dp(12));e.setBackground(fill(PANEL));e.setSaveEnabled(false);return e;}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setBackgroundColor(BG);return l;}
    private void home(){
        if(host==null)return;releasePlayer();host.removeAllViews();videoId=null;
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);pane=column();pane.setPadding(dp(18),dp(14),dp(18),dp(22));scroll.addView(pane,new ScrollView.LayoutParams(-1,-2));host.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
        pane.addView(button("← Fermata",R.id.levo_yt_back,false,this::finish),lp());
        pane.addView(text("YouTube",30,TEXT,true),lp());
        pane.addView(button("YouTube'u aç",R.id.levo_yt_open,true,()->openOfficial(YouTubeLinks.HOME)),lp());
        pane.addView(text("YouTube’da ara",18,TEXT,true),lp());
        query=field("Video, sanatçı veya kanal adı",R.id.levo_yt_query,240);query.setImeOptions(EditorInfo.IME_ACTION_SEARCH);query.setOnEditorActionListener((v,id,event)->{if(id==EditorInfo.IME_ACTION_SEARCH){doSearch();return true;}return false;});pane.addView(query,lp());
        pane.addView(button("Sonuçları aç",R.id.levo_yt_search,false,this::doSearch),lp());
        pane.addView(text("Uygulama içinde oynat",18,TEXT,true),lp());
        link=field("YouTube video bağlantısı veya video kimliği",R.id.levo_yt_link,2048);link.setImeOptions(EditorInfo.IME_ACTION_GO);link.setOnEditorActionListener((v,id,event)->{if(id==EditorInfo.IME_ACTION_GO){play();return true;}return false;});pane.addView(link,lp());
        pane.addView(button("Videoyu oynat",R.id.levo_yt_play,true,this::play),lp());
        pane.addView(text("Hesap, kanal, oynatma listesi ve arama sonuçları resmî YouTube’da açılır. Bağlantı ile desteklenen videoları LEVO içinde izleyebilirsiniz.",14,MUTED,false),lp());
        pane.setFocusableInTouchMode(true);pane.requestFocus();
    }
    private void doSearch(){try{openOfficial(YouTubeLinks.search(query.getText().toString()));}catch(IllegalArgumentException e){query.setError(e.getMessage());}}
    private void play(){
        try{String id=YouTubeLinks.videoId(link.getText().toString());InputMethodManager ime=(InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE);if(ime!=null)ime.hideSoftInputFromWindow(link.getWindowToken(),0);showPlayer(id);}
        catch(IllegalArgumentException e){link.setError(e.getMessage());}
    }
    private String page(String id,String origin)throws Exception{
        try(InputStream in=getAssets().open("levo_youtube/player.html");ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){out.write(buf,0,n);if(out.size()>65536)throw new IllegalStateException("Player asset too large");}
            return new String(out.toByteArray(),StandardCharsets.UTF_8).replace("__VIDEO_ID__",id).replace("__ORIGIN__",origin);
        }
    }
    private void showPlayer(String id){
        if(!YouTubeEntry.safeScreen(this)){finish();return;}
        String origin="https://"+getPackageName(),html;
        try{html=page(id,origin);}catch(Exception e){Toast.makeText(this,"Oynatıcı açılamadı.",Toast.LENGTH_LONG).show();return;}
        releasePlayer();host.removeAllViews();videoId=id;pane=column();host.addView(pane,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout controls=new LinearLayout(this);controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.addView(button("← YouTube bölümü",R.id.levo_yt_player_back,false,this::home),new LinearLayout.LayoutParams(0,-2,1));
        controls.addView(button("YouTube’da aç",R.id.levo_yt_external,false,()->openOfficial(YouTubeLinks.watch(id))),new LinearLayout.LayoutParams(0,-2,1));
        pane.addView(controls,new LinearLayout.LayoutParams(-1,-2));
        web=new WebView(this);web.setId(R.id.levo_yt_webview);web.setBackgroundColor(Color.BLACK);web.setKeepScreenOn(true);
        WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setMediaPlaybackRequiresUserGesture(true);s.setJavaScriptCanOpenWindowsAutomatically(false);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web,true);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){
                if(!r.isForMainFrame())return false;
                String u=r.getUrl().toString();
                if(u.equals(origin)||u.equals(origin+"/"))return false;
                // External navigation requires an explicit user action.
                if(r.hasGesture()&&YouTubeLinks.officialHttps(u))openOfficial(u);
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public void onShowCustomView(View v,CustomViewCallback cb){
                if(custom!=null||!YouTubeEntry.safeScreen(YouTubeActivity.this)){cb.onCustomViewHidden();return;}
                custom=v;customCallback=cb;savedUi=getWindow().getDecorView().getSystemUiVisibility();pane.setVisibility(View.GONE);host.addView(v,new FrameLayout.LayoutParams(-1,-1));
                getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
            }
            @Override public void onHideCustomView(){exitFullscreen();}
        });
        pane.addView(web,new LinearLayout.LayoutParams(-1,0,1));
        // Per official YouTube WebView guidance, base URL supplies the app identity / HTTP Referer.
        web.loadDataWithBaseURL(origin+"/",html,"text/html","UTF-8",null);
    }
    private void exitFullscreen(){
        if(custom==null)return;View v=custom;WebChromeClient.CustomViewCallback cb=customCallback;custom=null;customCallback=null;host.removeView(v);if(pane!=null)pane.setVisibility(View.VISIBLE);getWindow().getDecorView().setSystemUiVisibility(savedUi);if(cb!=null)cb.onCustomViewHidden();
    }
    private void releasePlayer(){
        exitFullscreen();if(web!=null){WebView w=web;web=null;w.onPause();w.stopLoading();if(w.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)w.getParent()).removeView(w);w.destroy();}
    }
    private void openOfficial(String url){
        if(!YouTubeEntry.safeScreen(this)){finish();return;}
        if(!YouTubeLinks.officialHttps(url)){Toast.makeText(this,"Geçersiz YouTube bağlantısı.",Toast.LENGTH_SHORT).show();return;}
        Intent i=new Intent(Intent.ACTION_VIEW,Uri.parse(url)).setPackage(YouTubeLinks.APP_PACKAGE);
        try{startActivity(i);return;}catch(ActivityNotFoundException|SecurityException ignore){}
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(ActivityNotFoundException|SecurityException e){Toast.makeText(this,"YouTube veya tarayıcı yükleyin.",Toast.LENGTH_LONG).show();}
    }
}
