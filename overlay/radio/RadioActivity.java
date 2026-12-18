package me.aap.fermata.levo.radio;

import android.app.Activity;
import me.aap.fermata.R;
import android.content.ComponentName;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.net.Uri;
import android.text.*;
import android.view.*;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import com.google.common.util.concurrent.ListenableFuture;
import org.json.JSONArray;
import java.util.*;
import java.util.concurrent.*;

@androidx.annotation.OptIn(markerClass = UnstableApi.class)
public final class RadioActivity extends Activity{
    private static final int BG=0xff08111c,PANEL=0xff172839,TEXT=0xffeef4fa,MUTED=0xffa9bfd0,TEAL=0xff61ded6;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final LogoLoader logos=new LogoLoader();
    private RadioCatalog catalog;
    private SharedPreferences prefs;
    private List<RadioStation> all=new ArrayList<>(),visible=new ArrayList<>();
    private Set<String> favorites=new HashSet<>(),broken=new HashSet<>();
    private List<String> picked=new ArrayList<>();
    private String scope="tr",shownLogo="";
    private boolean editing,hideBroken=true,refreshing,destroyed,started;
    private long updated;
    private RadioStation current,pendingSelection;
    private LinearLayout root;
    private TextView nowName,nowStatus,nowInfo,elapsed,catalogStatus,logoFallback;
    private ImageView nowLogo;
    private Button tr,world,favTab,edit,reset,hide,play,favorite;
    private EditText query;
    private ListView list;
    private Stations adapter;
    private ListenableFuture<MediaController> future;
    private MediaController controller;
    private final Player.Listener listener=new Player.Listener(){
        @Override public void onEvents(Player p,Player.Events events){syncPlayer();}
        @Override public void onPlayerError(PlaybackException error){if(current!=null){broken.add(current.id);render();}syncPlayer();}
    };
    private final Runnable ticker=new Runnable(){public void run(){if(!started||destroyed)return;syncStatus();main.postDelayed(this,1000);}};
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        if(!RadioEntry.safe(this)){finish();return;}
        prefs=getSharedPreferences("levo_radio",MODE_PRIVATE);favorites=new HashSet<>(prefs.getStringSet("favorites",Collections.emptySet()));
        scope=prefs.getString("scope","tr");if(!Arrays.asList("tr","world","fav").contains(scope))scope="tr";
        hideBroken=prefs.getBoolean("hide_broken",true);catalog=new RadioCatalog(this);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        build();
        worker.execute(()->{
            try{RadioCatalog.Data d=catalog.load();main.post(()->{if(destroyed)return;accept(d);if(System.currentTimeMillis()-updated>86400000L)refresh();});}
            catch(Exception e){main.post(()->{if(!destroyed){catalogStatus.setText("Katalog alınamadı. Yenile seçeneğini kullanın.");refresh();}});}
        });
    }
    @Override protected void onStart(){
        super.onStart();if(!RadioEntry.safe(this)||catalog==null){finish();return;}started=true;
        SessionToken token=new SessionToken(this,new ComponentName(this,RadioService.class));
        ListenableFuture<MediaController> f=new MediaController.Builder(this,token).buildAsync();future=f;
        f.addListener(()->{
            if(!started||destroyed||future!=f)return;
            try{controller=f.get();controller.addListener(listener);play.setEnabled(true);syncPlayer();if(pendingSelection!=null){RadioStation r=pendingSelection;pendingSelection=null;select(r);}}
            catch(Exception e){nowStatus.setText("Radyo oynatıcı bağlanamadı");}
        },command->main.post(command));
        main.removeCallbacks(ticker);main.post(ticker);
    }
    @Override protected void onStop(){
        started=false;main.removeCallbacks(ticker);
        if(play!=null)play.setEnabled(false);
        if(controller!=null){controller.removeListener(listener);controller=null;}
        if(future!=null){MediaController.releaseFuture(future);future=null;}super.onStop();
    }
    @Override protected void onResume(){super.onResume();if(!RadioEntry.safe(this))finish();}
    @Override protected void onDestroy(){destroyed=true;main.removeCallbacksAndMessages(null);worker.shutdownNow();logos.close();super.onDestroy();}
    @Override public void onConfigurationChanged(Configuration config){
        super.onConfigurationChanged(config);
        if(root==null||destroyed)return;
        String searchText=query.getText().toString();shownLogo="";adapter=null;build();query.setText(searchText);query.setEnabled(!editing);
        play.setEnabled(controller!=null);syncPlayer();render();
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private LinearLayout.LayoutParams lp(int h){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,h);p.bottomMargin=dp(4);return p;}
    private LinearLayout.LayoutParams weight(){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(2),0,dp(2),0);return p;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private TextView text(String label,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(label);t.setTextColor(color);t.setTextSize(size);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private Button button(String label,int id,Runnable cb){
        Button b=new Button(this);b.setId(id);b.setText(label);b.setAllCaps(false);b.setTextSize(14);b.setMinHeight(dp(47));b.setTextColor(TEXT);b.setBackground(bg(PANEL,10));b.setOnClickListener(v->cb.run());return b;
    }
    private void accent(Button b,boolean on){b.setBackground(bg(on?TEAL:PANEL,10));b.setTextColor(on?BG:TEXT);}
    private void build(){
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(10),dp(8),dp(10),dp(8));root.setBackgroundColor(BG);setContentView(root);
        LinearLayout header=row();header.addView(button("← Fermata",R.id.levo_radio_back,this::finish),new LinearLayout.LayoutParams(-2,-2));
        TextView title=text("  AYAZ RADYO",22,TEXT,true);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        header.addView(button("Yenile",R.id.levo_radio_refresh,this::refresh),new LinearLayout.LayoutParams(-2,-2));root.addView(header,lp(-2));
        boolean landscape=getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout body=new LinearLayout(this);body.setOrientation(landscape?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout left=new LinearLayout(this),right=new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);right.setOrientation(LinearLayout.VERTICAL);
        if(landscape){left.setPadding(0,0,dp(8),0);body.addView(left,new LinearLayout.LayoutParams(0,-1,1));body.addView(right,new LinearLayout.LayoutParams(0,-1,1.3f));}
        else{body.addView(left,new LinearLayout.LayoutParams(-1,-2));body.addView(right,new LinearLayout.LayoutParams(-1,0,1));}
        LinearLayout stage=row();stage.setBackground(bg(PANEL,14));stage.setPadding(dp(8),dp(8),dp(8),dp(8));
        FrameLayout mark=new FrameLayout(this);mark.setBackground(bg(0xff243a4c,10));
        nowLogo=new ImageView(this);nowLogo.setId(R.id.levo_radio_logo);nowLogo.setScaleType(ImageView.ScaleType.FIT_CENTER);mark.addView(nowLogo,new FrameLayout.LayoutParams(-1,-1));
        logoFallback=text("RADYO",12,TEAL,true);logoFallback.setGravity(Gravity.CENTER);mark.addView(logoFallback,new FrameLayout.LayoutParams(-1,-1));
        stage.addView(mark,new LinearLayout.LayoutParams(dp(88),dp(88)));
        LinearLayout details=new LinearLayout(this);details.setOrientation(LinearLayout.VERTICAL);details.setPadding(dp(10),0,0,0);
        nowName=text("İstasyon seçin",19,TEXT,true);nowName.setId(R.id.levo_radio_current);details.addView(nowName);
        nowInfo=text("Türkiye veya Dünya",13,MUTED,false);details.addView(nowInfo);
        nowStatus=text("Hazır",14,TEAL,true);nowStatus.setId(R.id.levo_radio_status);details.addView(nowStatus);
        elapsed=text("00:00",13,MUTED,false);elapsed.setId(R.id.levo_radio_elapsed);details.addView(elapsed);stage.addView(details,new LinearLayout.LayoutParams(0,-2,1));left.addView(stage,lp(-2));
        stage.setOnTouchListener(new View.OnTouchListener(){float x,y;public boolean onTouch(View v,MotionEvent e){
            if(e.getAction()==MotionEvent.ACTION_DOWN){x=e.getX();y=e.getY();return true;}
            if(e.getAction()==MotionEvent.ACTION_UP){float dx=e.getX()-x,dy=e.getY()-y;if(Math.abs(dx)>dp(65)&&Math.abs(dx)>Math.abs(dy)){change(dx>0?1:-1);}else if(dy<-dp(45)){list.requestFocus();list.smoothScrollToPosition(0);}return true;}return true;
        }});
        LinearLayout controls=row();
        controls.addView(button("⏮",R.id.levo_radio_prev,()->change(-1)),weight());
        play=button("▶",R.id.levo_radio_play,this::togglePlay);play.setEnabled(false);accent(play,true);controls.addView(play,weight());
        controls.addView(button("⏭",R.id.levo_radio_next,()->change(1)),weight());
        controls.addView(button("■",R.id.levo_radio_stop,this::stop),weight());
        favorite=button("☆",R.id.levo_radio_favorite,this::favorite);controls.addView(favorite,weight());left.addView(controls,lp(-2));
        LinearLayout scopes=row();tr=button("Türkiye",R.id.levo_radio_tr,()->scope("tr"));world=button("Dünya",R.id.levo_radio_world,()->scope("world"));favTab=button("Favoriler",R.id.levo_radio_fav,()->scope("fav"));scopes.addView(tr,weight());scopes.addView(world,weight());scopes.addView(favTab,weight());right.addView(scopes,lp(-2));
        query=new EditText(this);query.setId(R.id.levo_radio_query);query.setSingleLine(true);query.setTextSize(15);query.setHint("İstasyon, kategori veya ülke ara");query.setHintTextColor(MUTED);query.setTextColor(TEXT);query.setPadding(dp(9),dp(6),dp(9),dp(6));query.setBackground(bg(PANEL,8));query.setFilters(new InputFilter[]{new InputFilter.LengthFilter(150)});query.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){if(!editing)render();}public void afterTextChanged(Editable e){}});right.addView(query,lp(dp(43)));
        LinearLayout options=row();edit=button("Düzenle",R.id.levo_radio_edit,this::edit);reset=button("A–Z",R.id.levo_radio_reset,this::reset);hide=button("Hatalılar: gizli",R.id.levo_radio_hide,this::toggleHidden);options.addView(edit,weight());options.addView(reset,weight());options.addView(hide,weight());right.addView(options,lp(-2));
        catalogStatus=text("Katalog yükleniyor…",12,MUTED,false);catalogStatus.setId(R.id.levo_radio_catalog_status);right.addView(catalogStatus,lp(-2));
        list=new ListView(this);list.setId(R.id.levo_radio_list);list.setDividerHeight(dp(3));list.setBackgroundColor(BG);list.setClipToPadding(false);
        adapter=new Stations();list.setAdapter(adapter);list.setOnItemClickListener((parent,v,pos,id)->{
            if(pos<0||pos>=visible.size())return;RadioStation r=visible.get(pos);
            if(editing){if(!picked.contains(r.id))picked.add(r.id);render();}else select(r);
        });list.setOnItemLongClickListener((parent,v,pos,id)->{
            if(pos<0||pos>=visible.size())return false;toggleFavorite(visible.get(pos));return true;
        });
        right.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        root.setFocusableInTouchMode(true);root.requestFocus();
        render();
    }
    private void accept(RadioCatalog.Data data){
        String old=current==null?prefs.getString("last",""):current.id;all=data.stations;updated=data.updated;RadioStation found=find(old);
        if(found!=null)current=found;syncPlayer();render();
    }
    private RadioStation find(String id){for(RadioStation r:all)if(r.id.equals(id))return r;return null;}
    private void refresh(){
        if(refreshing||destroyed||catalog==null)return;refreshing=true;catalogStatus.setText("Güncelleniyor…");
        worker.execute(()->{try{RadioCatalog.Data d=catalog.refresh();main.post(()->{
            if(destroyed)return;refreshing=false;broken.clear();accept(d);Toast.makeText(this,"Radyo listesi güncellendi",Toast.LENGTH_SHORT).show();
        });}catch(Exception e){main.post(()->{if(destroyed)return;refreshing=false;render();Toast.makeText(this,"Güncelleme başarısız; mevcut katalog korundu.",Toast.LENGTH_LONG).show();});}});
    }
    private List<String> order(){
        List<String> ids=new ArrayList<>();try{JSONArray a=new JSONArray(prefs.getString("order_"+scope,"[]"));for(int i=0;i<a.length();i++)ids.add(a.getString(i));}catch(Exception ignore){}return ids;
    }
    private void scope(String name){
        scope=name;prefs.edit().putString("scope",scope).apply();editing=false;picked.clear();query.setEnabled(true);query.setText("");render();
    }
    private void edit(){
        if(!editing){query.setText("");query.setEnabled(false);picked.clear();editing=true;}
        else{List<String> ids=RadioStation.ordered(picked,visible);prefs.edit().putString("order_"+scope,new JSONArray(ids).toString()).apply();editing=false;picked.clear();query.setEnabled(true);}
        render();
    }
    private void reset(){prefs.edit().remove("order_"+scope).apply();editing=false;picked.clear();query.setEnabled(true);render();}
    private void toggleHidden(){hideBroken=!hideBroken;prefs.edit().putBoolean("hide_broken",hideBroken).apply();render();}
    private void favorite(){if(current!=null)toggleFavorite(current);}
    private void toggleFavorite(RadioStation r){if(!favorites.add(r.id))favorites.remove(r.id);prefs.edit().putStringSet("favorites",new HashSet<>(favorites)).apply();render();renderSelected();}
    private void render(){
        if(adapter==null||prefs==null)return;
        List<String> ord=order();if(editing){List<String> next=new ArrayList<>(picked);next.addAll(ord);ord=next;}
        visible=RadioStation.select(all,scope,query.getText().toString(),ord,favorites,broken,hideBroken);
        accent(tr,"tr".equals(scope));accent(world,"world".equals(scope));accent(favTab,"fav".equals(scope));
        edit.setText(editing?"Tamamla":"Düzenle");hide.setText(hideBroken?"Hatalılar: gizli":"Hatalılar: açık");
        String count=visible.size()+" istasyon · "+(editing?"Sırayla dokunun":ord.isEmpty()?"A–Z":"Özel sıra");
        if(refreshing)count+=" · Yenileniyor";else if(updated>0)count+=" · "+new java.text.SimpleDateFormat("dd.MM.yyyy",Locale.ROOT).format(new Date(updated));
        catalogStatus.setText(count);adapter.notifyDataSetChanged();renderSelected();
    }
    private void renderSelected(){
        if(current==null){favorite.setText("☆");return;}
        nowName.setText(current.name);nowInfo.setText(current.country+" · "+current.codec+(current.bitrate>0?" · "+current.bitrate+" kbps":""));
        favorite.setText(favorites.contains(current.id)?"★":"☆");
        String key=current.id+"|"+current.logo;if(!key.equals(shownLogo)){shownLogo=key;logos.load(current,nowLogo,logoFallback);}
    }
    private void select(RadioStation r){
        if(!RadioEntry.safe(this)){finish();return;}
        current=r;prefs.edit().putString("last",r.id).apply();broken.remove(r.id);renderSelected();
        if(controller==null){pendingSelection=r;nowStatus.setText("Oynatıcı hazırlanıyor…");return;}
        Bundle extra=new Bundle();extra.putString("levo_alt",r.alternate);extra.putBoolean("levo_hls",r.hls);
        MediaMetadata.Builder meta=new MediaMetadata.Builder().setTitle(r.name).setArtist("AYAZ RADYO").setExtras(extra);
        if(!r.logo.isEmpty())meta.setArtworkUri(Uri.parse(r.logo));
        Uri uri=Uri.parse(r.url);MediaItem.Builder b=new MediaItem.Builder().setMediaId(r.id).setUri(uri).setMediaMetadata(meta.build()).setRequestMetadata(new MediaItem.RequestMetadata.Builder().setMediaUri(uri).build());
        if(r.hls)b.setMimeType(MimeTypes.APPLICATION_M3U8);
        nowStatus.setText("Bağlanıyor…");controller.setMediaItem(b.build());controller.prepare();controller.play();
    }
    private void change(int delta){int n=RadioStation.advance(visible,current==null?"":current.id,delta);if(n>=0){select(visible.get(n));list.smoothScrollToPosition(n);}}
    private void togglePlay(){
        if(controller==null){nowStatus.setText("Radyo oynatıcı bağlanıyor");return;}
        if(controller.getPlayWhenReady()){controller.pause();return;}
        if(controller.getCurrentMediaItem()==null){if(current!=null)select(current);else if(!visible.isEmpty())select(visible.get(0));return;}
        if(controller.getPlayerError()!=null||controller.getPlaybackState()==Player.STATE_IDLE){if(current!=null)select(current);return;}controller.play();
    }
    private void stop(){pendingSelection=null;if(controller!=null){controller.pause();controller.stop();controller.clearMediaItems();}nowStatus.setText("Durduruldu");elapsed.setText("00:00");}
    private void syncPlayer(){
        if(controller==null)return;MediaItem item=controller.getCurrentMediaItem();
        if(item!=null){RadioStation s=find(item.mediaId);if(s!=null){current=s;renderSelected();}}
        if(controller.isPlaying()&&current!=null&&broken.remove(current.id))render();
        syncStatus();
    }
    private void syncStatus(){
        if(controller==null)return;boolean playing=controller.isPlaying();play.setText(controller.getPlayWhenReady()?"Ⅱ":"▶");
        if(controller.getPlayerError()!=null)nowStatus.setText("Yayın açılamadı — yeniden deneyin");
        else if(playing)nowStatus.setText("Canlı · Oynatılıyor");
        else if(controller.getPlaybackState()==Player.STATE_BUFFERING)nowStatus.setText("Tamponlanıyor…");
        else if(controller.getCurrentMediaItem()==null)nowStatus.setText("Hazır");
        else if(!controller.getPlayWhenReady())nowStatus.setText("Duraklatıldı");
        else nowStatus.setText("Bağlanıyor…");
        long sec=Math.max(0,controller.getCurrentPosition()/1000L);
        elapsed.setText(String.format(Locale.ROOT,"%02d:%02d",sec/60,sec%60));
    }
    private final class Stations extends BaseAdapter{
        public int getCount(){return visible.size();}public Object getItem(int p){return visible.get(p);}public long getItemId(int p){return p;}
        public View getView(int pos,View old,ViewGroup parent){
            RadioStation r=visible.get(pos);LinearLayout line=row();line.setPadding(dp(7),dp(5),dp(7),dp(5));line.setMinimumHeight(dp(60));line.setBackground(bg(current!=null&&current.id.equals(r.id)?0xff23484f:PANEL,8));
            TextView number=text(String.valueOf(pos+1),14,MUTED,true);number.setGravity(Gravity.CENTER);line.addView(number,new LinearLayout.LayoutParams(dp(33),-2));
            FrameLayout frame=new FrameLayout(RadioActivity.this);frame.setBackground(bg(0xff263b50,6));ImageView iv=new ImageView(RadioActivity.this);iv.setScaleType(ImageView.ScaleType.FIT_CENTER);frame.addView(iv,new FrameLayout.LayoutParams(-1,-1));
            TextView fb=text("",13,TEAL,true);fb.setGravity(Gravity.CENTER);frame.addView(fb,new FrameLayout.LayoutParams(-1,-1));logos.load(r,iv,fb);line.addView(frame,new LinearLayout.LayoutParams(dp(48),dp(48)));
            LinearLayout texts=new LinearLayout(RadioActivity.this);texts.setOrientation(LinearLayout.VERTICAL);texts.setPadding(dp(8),0,0,0);
            TextView name=text(r.name,15,TEXT,true);name.setSingleLine(true);name.setEllipsize(TextUtils.TruncateAt.END);texts.addView(name);
            TextView desc=text(r.country+" · "+r.codec+(r.bitrate>0?" · "+r.bitrate+" kbps":"")+(broken.contains(r.id)?" · Yayın hatası":""),12,MUTED,false);desc.setSingleLine(true);texts.addView(desc);line.addView(texts,new LinearLayout.LayoutParams(0,-2,1));
            TextView star=text(editing?(picked.contains(r.id)?"✓":"＋"):(favorites.contains(r.id)?"★":"☆"),18,TEAL,true);line.addView(star,new LinearLayout.LayoutParams(dp(30),-2));return line;
        }
    }
}
