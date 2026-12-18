package me.aap.fermata.levo.music;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.browse.MediaBrowser;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import com.google.common.util.concurrent.ListenableFuture;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;

@androidx.annotation.OptIn(markerClass=UnstableApi.class)
public final class MusicActivity extends Activity {
    private static final int BG=0xff10101b,CARD=0xff222339,ACCENT=0xffbaacff,FG=0xfff6f4ff,MUTED=0xffb6b5c8,TEAL=0xff65dbc9;
    private static final int PICK=815, PICK_FOLDER=816;
    private final Handler h=new Handler(Looper.getMainLooper());
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private LinearLayout playing,sources,library,eqPanel,bands,externalList;
    private TextView title,artist,state,time,eqStatus,sourceStatus,coverFallback,browseStatus,modeLabel;
    private ImageView cover;private ProgressBar meter;private SeekBar seek;
    private Button play,prev,next,stop,shuffle,repeat,favorite,eqToggle,externalOpen,access,localTab,appsTab;
    private Spinner preset;private SeekBar[] sliders=new SeekBar[10];private TextView[] values=new TextView[10];
    private boolean started,dead,dragging,adjusting,importing,local=true,favoritesOnly,eqExpanded=false;
    private String selectedPackage="",shownArtKey="",fallbackAttempt="";private Object shownArtObject;private String browseParent;
    private List<MusicLibrary.Track> tracks=new ArrayList<>();
    private List<MediaSources.Source> apps=new ArrayList<>();private Set<String> favorites=new HashSet<>();
    private List<android.media.session.MediaController> sessions=Collections.emptyList();
    private android.media.session.MediaController external;
    private MediaBrowser browser;
    private ListenableFuture<MediaController> future;private MediaController controller;
    private EqProfile eq;
    private final Player.Listener listener=new Player.Listener(){@Override public void onEvents(Player p,Player.Events e){if(local&&started)sync();}};
    private final Runnable tick=new Runnable(){int t=0;public void run(){if(!started||dead)return;if(!local&&++t%5==0){refreshSessions();}sync();h.postDelayed(this,500);}};
    @Override public void onCreate(Bundle saved){super.onCreate(saved);if(!MusicEntry.safe(this)){finish();return;}
        prefs=getSharedPreferences(MusicLibrary.PREFS,MODE_PRIVATE);eq=EqProfile.decode(prefs.getBoolean("eq_on",false),prefs.getString("eq_bands","0,0,0,0,0,0,0,0,0,0"));
        favorites=new HashSet<>(prefs.getStringSet("favorites",Collections.emptySet()));tracks=MusicLibrary.read(this);
        if(saved!=null){local=saved.getBoolean("local",true);selectedPackage=saved.getString("source","");eqExpanded=saved.getBoolean("eq_expanded",false);}
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);build();}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putBoolean("local",local);b.putString("source",selectedPackage);b.putBoolean("eq_expanded",eqExpanded);}
    @Override protected void onStart(){super.onStart();if(prefs==null||!MusicEntry.safe(this)){finish();return;}started=true;
        ListenableFuture<MediaController> f=new MediaController.Builder(this,new SessionToken(this,new ComponentName(this,MusicService.class))).buildAsync();future=f;
        f.addListener(()->{if(!started||dead||future!=f)return;try{controller=f.get();controller.addListener(listener);sync();}catch(Exception e){state.setText("Yerel oynatıcı bağlanamadı");}},command->h.post(command));
        refreshSources();if(!local&&!selectedPackage.isEmpty())for(MediaSources.Source s:apps)if(s.pkg.equals(selectedPackage)){connect(s);break;}
        h.post(tick);}
    @Override protected void onResume(){super.onResume();if(!MusicEntry.safe(this)){finish();return;}if(prefs!=null){refreshSources();sync();}}
    @Override protected void onStop(){started=false;h.removeCallbacks(tick);disconnect();if(controller!=null){controller.removeListener(listener);controller=null;}if(future!=null){MediaController.releaseFuture(future);future=null;}super.onStop();}
    @Override protected void onDestroy(){dead=true;h.removeCallbacksAndMessages(null);disconnect();io.shutdownNow();super.onDestroy();}
    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private TextView text(String s,int sz,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(sz);v.setTextColor(color);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;}
    private LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private LinearLayout.LayoutParams fill(){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(7);return p;}
    private LinearLayout.LayoutParams wt(){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(2),0,dp(2),0);return p;}
    private Button button(String s,int id,Runnable r){Button b=new Button(this);if(id!=0)b.setId(id);b.setText(s);b.setAllCaps(false);b.setTextSize(13);b.setTextColor(FG);b.setMinHeight(dp(46));b.setBackground(bg(CARD,10));b.setOnClickListener(v->r.run());return b;}
    private void accent(Button b,boolean yes){b.setBackground(bg(yes?ACCENT:CARD,10));b.setTextColor(yes?BG:FG);}
    private int id(String n){switch(n){case "nav":return me.aap.fermata.R.id.levo_music_nav;case "back":return me.aap.fermata.R.id.levo_music_back;case "refresh":return me.aap.fermata.R.id.levo_music_refresh;case "local":return me.aap.fermata.R.id.levo_music_local;case "apps":return me.aap.fermata.R.id.levo_music_apps;case "cover":return me.aap.fermata.R.id.levo_music_cover;case "title":return me.aap.fermata.R.id.levo_music_title;case "artist":return me.aap.fermata.R.id.levo_music_artist;case "state":return me.aap.fermata.R.id.levo_music_state;case "seek":return me.aap.fermata.R.id.levo_music_seek;case "time":return me.aap.fermata.R.id.levo_music_time;case "prev":return me.aap.fermata.R.id.levo_music_prev;case "play":return me.aap.fermata.R.id.levo_music_play;case "next":return me.aap.fermata.R.id.levo_music_next;case "stop":return me.aap.fermata.R.id.levo_music_stop;case "shuffle":return me.aap.fermata.R.id.levo_music_shuffle;case "repeat":return me.aap.fermata.R.id.levo_music_repeat;case "favorite":return me.aap.fermata.R.id.levo_music_favorite;case "eq_toggle":return me.aap.fermata.R.id.levo_music_eq_toggle;case "eq_status":return me.aap.fermata.R.id.levo_music_eq_status;case "preset":return me.aap.fermata.R.id.levo_music_preset;case "apply_preset":return me.aap.fermata.R.id.levo_music_apply_preset;case "bands":return me.aap.fermata.R.id.levo_music_bands;case "meter":return me.aap.fermata.R.id.levo_music_meter;case "import":return me.aap.fermata.R.id.levo_music_import;case "filter":return me.aap.fermata.R.id.levo_music_filter;case "access":return me.aap.fermata.R.id.levo_music_access;case "external_open":return me.aap.fermata.R.id.levo_music_external_open;case "browse_status":return me.aap.fermata.R.id.levo_music_browse_status;case "band0":return me.aap.fermata.R.id.levo_music_band0;case "band1":return me.aap.fermata.R.id.levo_music_band1;case "band2":return me.aap.fermata.R.id.levo_music_band2;case "band3":return me.aap.fermata.R.id.levo_music_band3;case "band4":return me.aap.fermata.R.id.levo_music_band4;case "band5":return me.aap.fermata.R.id.levo_music_band5;case "band6":return me.aap.fermata.R.id.levo_music_band6;case "band7":return me.aap.fermata.R.id.levo_music_band7;case "band8":return me.aap.fermata.R.id.levo_music_band8;case "band9":return me.aap.fermata.R.id.levo_music_band9;default:throw new IllegalArgumentException(n);}}
    private void label(LinearLayout l,String s){l.addView(text(s,16,ACCENT,true),fill());}
    private void build(){
        LinearLayout root=col();root.setPadding(dp(12),dp(8),dp(12),dp(8));root.setBackgroundColor(BG);setContentView(root);
        LinearLayout head=row();head.addView(button("‹ Fermata",id("back"),this::finish));TextView heading=text("  LEVO MÜZİK",22,FG,true);head.addView(heading,new LinearLayout.LayoutParams(0,-2,1));head.addView(button("Yenile",id("refresh"),this::refreshSources));root.addView(head,fill());
        LinearLayout tabs=row();localTab=button("Müziğim",id("local"),()->switchMode(true));appsTab=button("Müzik uygulamaları",id("apps"),()->switchMode(false));tabs.addView(localTab,wt());tabs.addView(appsTab,wt());root.addView(tabs,fill());
        boolean landscape=getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout host=landscape?row():col();host.setGravity(Gravity.TOP);root.addView(host,new LinearLayout.LayoutParams(-1,0,1));
        ScrollView primary=new ScrollView(this);primary.setFillViewport(true);playing=col();primary.addView(playing);
        ScrollView secondary=new ScrollView(this);secondary.setFillViewport(true);LinearLayout detail=col();
        if(landscape){secondary.addView(detail);host.addView(primary,new LinearLayout.LayoutParams(0,-1,1));host.addView(secondary,new LinearLayout.LayoutParams(0,-1,1));detail.setPadding(dp(10),0,0,0);}
        else{host.addView(primary,new LinearLayout.LayoutParams(-1,-1));playing.addView(detail);}
        LinearLayout stage=row();stage.setPadding(dp(8),dp(8),dp(8),dp(8));stage.setBackground(bg(CARD,16));
        FrameLayout art=new FrameLayout(this);art.setBackground(bg(0xff383752,12));cover=new ImageView(this);cover.setId(id("cover"));cover.setScaleType(ImageView.ScaleType.CENTER_CROP);art.addView(cover,new FrameLayout.LayoutParams(-1,-1));
        coverFallback=text("♫",38,ACCENT,true);coverFallback.setGravity(Gravity.CENTER);art.addView(coverFallback,new FrameLayout.LayoutParams(-1,-1));stage.addView(art,new LinearLayout.LayoutParams(dp(104),dp(104)));
        LinearLayout meta=col();meta.setPadding(dp(10),0,0,0);modeLabel=text("YEREL MÜZİK",11,TEAL,true);meta.addView(modeLabel);
        title=text("Parça seçin",21,FG,true);title.setId(id("title"));title.setMaxLines(2);meta.addView(title);
        artist=text("Albüm ve sanatçı",13,MUTED,false);artist.setId(id("artist"));artist.setMaxLines(3);meta.addView(artist);
        state=text("Bağlanıyor…",13,TEAL,true);state.setId(id("state"));meta.addView(state);stage.addView(meta,new LinearLayout.LayoutParams(0,-2,1));
        playing.addView(stage,0,fill());
        seek=new SeekBar(this);seek.setId(id("seek"));seek.setMax(1000);seek.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));seek.setThumbTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){dragging=true;}public void onProgressChanged(SeekBar s,int p,boolean user){}public void onStopTrackingTouch(SeekBar s){long d=duration();if(d>0)seekTo(d*s.getProgress()/1000L);dragging=false;}});
        playing.addView(seek,1,fill());time=text("00:00 / --:--",12,MUTED,false);time.setId(id("time"));playing.addView(time,2,fill());
        LinearLayout controls=row();prev=button("⏮",id("prev"),()->skip(-1));play=button("▶",id("play"),this::toggle);next=button("⏭",id("next"),()->skip(1));stop=button("■",id("stop"),this::stop);controls.addView(prev,wt());controls.addView(play,wt());controls.addView(next,wt());controls.addView(stop,wt());accent(play,true);playing.addView(controls,3,fill());
        LinearLayout options=row();shuffle=button("Karışık",id("shuffle"),this::shuffle);repeat=button("Tekrar",id("repeat"),this::repeat);favorite=button("☆ Favori",id("favorite"),this::favorite);options.addView(shuffle,wt());options.addView(repeat,wt());options.addView(favorite,wt());playing.addView(options,4,fill());
        eqPanel=col();eqPanel.setPadding(dp(10),dp(10),dp(10),dp(10));eqPanel.setBackground(bg(CARD,15));playing.addView(eqPanel,5,fill());
        LinearLayout eqHeader=row();TextView e=text("10 BANT EKOLAYZIR",14,ACCENT,true);eqHeader.addView(e,new LinearLayout.LayoutParams(0,-2,1));eqToggle=button("Kapalı",id("eq_toggle"),()->{eq=new EqProfile(!eq.enabled,eq.bands());saveEq();updateEqUi();});eqHeader.addView(eqToggle);eqPanel.addView(eqHeader,fill());
        eqStatus=text("LEVO yerel ses işlemcisi",12,MUTED,false);eqStatus.setId(id("eq_status"));eqPanel.addView(eqStatus,fill());
        LinearLayout presetRow=row();preset=new Spinner(this);ArrayAdapter<String> pa=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,EqProfile.NAMES);pa.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);preset.setAdapter(pa);preset.setId(id("preset"));presetRow.addView(preset,new LinearLayout.LayoutParams(0,-2,1));
        presetRow.addView(button("Uygula",id("apply_preset"),()->{eq=EqProfile.preset(preset.getSelectedItemPosition());saveEq();updateEqUi();}));presetRow.addView(button("Bantlar",id("bands"),()->{eqExpanded=!eqExpanded;updateEqUi();}));eqPanel.addView(presetRow,fill());
        meter=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);meter.setMax(1000);meter.setId(id("meter"));meter.setProgressTintList(android.content.res.ColorStateList.valueOf(TEAL));eqPanel.addView(text("Ses seviyesi · gerçek PCM RMS",11,MUTED,false));eqPanel.addView(meter,fill());
        bands=col();eqPanel.addView(bands,fill());
        for(int i=0;i<10;i++){final int k=i;LinearLayout r=row();TextView name=text(EqProfile.HZ[i]>=1000?(EqProfile.HZ[i]/1000)+" kHz":EqProfile.HZ[i]+" Hz",12,FG,true);r.addView(name,new LinearLayout.LayoutParams(dp(61),-2));SeekBar s=new SeekBar(this);s.setMax(15);s.setId(id("band"+i));sliders[i]=s;r.addView(s,new LinearLayout.LayoutParams(0,dp(39),1));TextView value=text("0 dB",12,MUTED,false);values[i]=value;r.addView(value,new LinearLayout.LayoutParams(dp(49),-2));bands.addView(r);s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar x){}public void onStopTrackingTouch(SeekBar x){}public void onProgressChanged(SeekBar x,int pos,boolean user){if(!user||adjusting)return;int[] a=eq.bands();a[k]=pos-9;eq=new EqProfile(true,a);saveEq();values[k].setText(db(a[k]));eqToggle.setText("Açık");accent(eqToggle,true);}});}
        library=col();detail.addView(library,fill());sources=col();detail.addView(sources,fill());
        updateEqUi();renderLibrary();renderSources();updateMode();
    }
    private static String db(int x){return (x>0?"+":"")+x+" dB";}
    private void saveEq(){prefs.edit().putBoolean("eq_on",eq.enabled).putString("eq_bands",eq.encode()).apply();}
    private void updateEqUi(){adjusting=true;eqToggle.setText(eq.enabled?"Açık":"Kapalı");accent(eqToggle,eq.enabled);bands.setVisibility(eqExpanded?View.VISIBLE:View.GONE);for(int i=0;i<10;i++){sliders[i].setProgress(eq.band(i)+9);values[i].setText(db(eq.band(i)));}adjusting=false;}
    private void updateMode(){accent(localTab,local);accent(appsTab,!local);library.setVisibility(local?View.VISIBLE:View.GONE);sources.setVisibility(local?View.GONE:View.VISIBLE);eqPanel.setVisibility(local?View.VISIBLE:View.GONE);favorite.setVisibility(local?View.VISIBLE:View.GONE);shuffle.setEnabled(local);repeat.setEnabled(local);modeLabel.setText(local?"YEREL MÜZİK":"UYGULAMA OTURUMU");shownArtKey="";shownArtObject=null;fallbackAttempt="";sync();}
    private void switchMode(boolean toLocal){if(local==toLocal)return;local=toLocal;if(local){disconnect();selectedPackage="";}else{refreshSources();}updateMode();}
    private void renderLibrary(){if(library==null)return;library.removeAllViews();label(library,"Müzik kitaplığım");
        LinearLayout actions=row();actions.addView(button("+ Dosya ekle",id("import"),this::pick),wt());actions.addView(button(favoritesOnly?"Tümü":"Favoriler",id("filter"),()->{favoritesOnly=!favoritesOnly;renderLibrary();}),wt());library.addView(actions,fill());library.addView(button("+ Klasör ekle",0,this::pickFolder),fill());
        if(tracks.isEmpty())library.addView(text("Telefondan MP3, FLAC, AAC veya WAV seçin. Dosyalarınız kopyalanmaz.",13,MUTED,false),fill());
        int n=0;for(MusicLibrary.Track t:tracks){if(favoritesOnly&&!favorites.contains(t.uri.toString()))continue;
            LinearLayout r=row();r.setBackground(bg(CARD,10));TextView ti=text((++n)+".  "+t.name,14,FG,false);ti.setMaxLines(2);ti.setPadding(dp(9),dp(10),dp(5),dp(10));r.addView(ti,new LinearLayout.LayoutParams(0,-2,1));r.setContentDescription(t.name);r.setClickable(true);r.setOnClickListener(v->startTrack(t));
            r.addView(button("×",0,()->new AlertDialog.Builder(this).setTitle("Listeden çıkarılsın mı?").setMessage("Dosya telefondan silinmez.").setNegativeButton("Vazgeç",null).setPositiveButton("Çıkar",(d,w)->{if(controller!=null&&controller.getCurrentMediaItem()!=null&&controller.getCurrentMediaItem().mediaId.equals(t.uri.toString()))controller.stop();MusicLibrary.remove(this,t);favorites.remove(t.uri.toString());saveFavorites();tracks=MusicLibrary.read(this);renderLibrary();}).show()));
            library.addView(r,fill());}
        if(favoritesOnly&&n==0)library.addView(text("Henüz favori parça yok.",13,MUTED,false),fill());
    }
    private void pickFolder(){if(importing)return;try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION),PICK_FOLDER);}catch(RuntimeException e){message("Klasör seçici açılamadı.");}}
    private void pick(){if(importing)return;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);try{startActivityForResult(i,PICK);}catch(RuntimeException e){message("Dosya seçici açılamadı.");}}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==PICK_FOLDER&&result==RESULT_OK&&data!=null&&data.getData()!=null&&!importing){Uri tree=data.getData();importing=true;io.execute(()->{int n=MusicLibrary.addFolder(this,tree);List<MusicLibrary.Track> read=MusicLibrary.read(this);h.post(()->{if(dead)return;importing=false;tracks=read;renderLibrary();message(n+" parça eklendi");});});return;}if(req!=PICK||result!=RESULT_OK||data==null||importing)return;ArrayList<Uri> uris=new ArrayList<>();ClipData cd=data.getClipData();if(cd!=null)for(int i=0;i<cd.getItemCount()&&i<MusicLibrary.MAX;i++)uris.add(cd.getItemAt(i).getUri());else if(data.getData()!=null)uris.add(data.getData());importing=true;io.execute(()->{int n=MusicLibrary.add(this,uris);List<MusicLibrary.Track> read=MusicLibrary.read(this);h.post(()->{if(dead)return;importing=false;tracks=read;renderLibrary();message(n+" parça eklendi");});});}
    private void startTrack(MusicLibrary.Track selected){if(controller==null){message("Oynatıcı bağlanıyor");return;}
        ArrayList<MediaItem> items=new ArrayList<>();int index=-1;for(MusicLibrary.Track t:tracks){if(favoritesOnly&&!favorites.contains(t.uri.toString()))continue;if(t.uri.equals(selected.uri))index=items.size();
            items.add(new MediaItem.Builder().setMediaId(t.uri.toString()).setUri(t.uri).setRequestMetadata(new MediaItem.RequestMetadata.Builder().setMediaUri(t.uri).build()).build());}
        if(index<0)return;try{controller.setMediaItems(items,index,0);controller.prepare();controller.play();}catch(RuntimeException e){message("Parça açılamadı");}
    }
    private void refreshSessions(){sessions=MediaSources.sessions(this);if(!local&&(browser==null||!browser.isConnected())){external=null;if(!selectedPackage.isEmpty())for(android.media.session.MediaController c:sessions)if(c.getPackageName().equals(selectedPackage)){external=c;break;}}}
    private void refreshSources(){if(sources==null)return;refreshSessions();apps=MediaSources.discover(this,sessions);renderSources();sync();}
    private void renderSources(){if(sources==null)return;sources.removeAllViews();label(sources,"Telefondaki medya kaynakları");sourceStatus=text(apps.size()+" medya kaynağı · Android Auto onayı ayrıca gerekir. Bu uygulamaların ses ekolayzırı kendi ayarlarına bağlıdır.",12,MUTED,false);sources.addView(sourceStatus,fill());
        access=button(MediaSources.access(this)?"Medya erişimi açık · Ayarlar":"Aktif oturumlar için erişim ver",id("access"),this::askAccess);sources.addView(access,fill());
        if(!MediaSources.access(this))sources.addView(text("İsteğe bağlı bildirim erişimi; LEVO bildirimleri okumaz, sadece Android medya oturumlarını sorgular.",12,MUTED,false),fill());
        if(apps.isEmpty())sources.addView(text("Görünür medya servisi veya aktif oturum yok. Müzik uygulamasını açıp tekrar yenileyin.",13,MUTED,false),fill());
        for(MediaSources.Source s:apps){LinearLayout r=row();r.setBackground(bg(CARD,10));ImageView icon=new ImageView(this);icon.setImageDrawable(s.icon);if(s.icon==null)icon.setImageResource(android.R.drawable.ic_media_play);r.addView(icon,new LinearLayout.LayoutParams(dp(44),dp(44)));
            TextView n=text(s.label,14,FG,true);n.setMaxLines(2);n.setPadding(dp(9),0,0,0);r.addView(n,new LinearLayout.LayoutParams(0,-2,1));
            Button select=button(selectedPackage.equals(s.pkg)?"Seçili":"Bağlan",0,()->connect(s));r.addView(select);r.addView(button("Aç",0,()->{selectedPackage=s.pkg;if(!MediaSources.open(this,s.pkg))message("Uygulama açılamadı");}));sources.addView(r,fill());}
        externalOpen=button("Seçili uygulamayı aç",id("external_open"),()->{if(!selectedPackage.isEmpty()&&!MediaSources.open(this,selectedPackage))message("Uygulama açılamadı");});externalOpen.setEnabled(!selectedPackage.isEmpty());sources.addView(externalOpen,fill());
        browseStatus=text("Bir medya kaynağı seçin. Paylaşılan kitaplık varsa burada görünür.",12,MUTED,false);browseStatus.setId(id("browse_status"));sources.addView(browseStatus,fill());externalList=col();sources.addView(externalList,fill());
        if(browser!=null&&browser.isConnected()&&browseParent!=null)subscribe(browseParent);
    }
    private void askAccess(){new AlertDialog.Builder(this).setTitle("İsteğe bağlı medya erişimi").setMessage("Android, diğer uygulamaların aktif medya oturumlarını listelemek için geniş bildirim erişimi izni ister. LEVO bildirim metinlerini okumaz, kaydetmez veya göndermez. İzin vermeden de yerel müzik ve uygulama açma çalışır. İstediğiniz zaman geri alabilirsiniz.").setNegativeButton("Vazgeç",null).setPositiveButton("Android Ayarları",(d,w)->{try{startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}catch(RuntimeException e){message("Ayarlar açılamadı.");}}).show();}
    private void disconnect(){if(browser!=null){try{browser.disconnect();}catch(RuntimeException ignored){}browser=null;}external=null;browseParent=null;}
    private void connect(MediaSources.Source s){if(!started)return;disconnect();selectedPackage=s.pkg;refreshSessions();
        for(android.media.session.MediaController c:sessions)if(c.getPackageName().equals(s.pkg)){external=c;break;}
        renderSources();browseStatus.setText("Bağlanıyor…");if(s.browser==null){browseStatus.setText(external!=null?"Aktif oturum bağlandı.":"Önce uygulamada müzik başlatın.");sync();return;}
        try{final MediaBrowser[] holder=new MediaBrowser[1];MediaBrowser b=new MediaBrowser(this,s.browser,new MediaBrowser.ConnectionCallback(){
            @Override public void onConnected(){if(browser!=holder[0]||!started)return;try{external=new android.media.session.MediaController(MusicActivity.this,browser.getSessionToken());browseStatus.setText("Paylaşılan müzik kitaplığı");subscribe(browser.getRoot());sync();}catch(RuntimeException e){browseStatus.setText("Kitaplık erişimi sınırlı.");}}
            @Override public void onConnectionFailed(){if(browser!=holder[0])return;browseStatus.setText("Uygulama kitaplığa erişim vermedi. Uygulamayı açın.");}
            @Override public void onConnectionSuspended(){if(browser!=holder[0])return;browseStatus.setText("Bağlantı kesildi. Yeniden bağlanın.");external=null;}
        },null);holder[0]=b;browser=b;b.connect();h.postDelayed(()->{if(browser==b&&!b.isConnected()&&browseStatus!=null)browseStatus.setText("Kitaplık bağlantısı yok. Uygulamada oynatmayı başlatın.");},10000);}
        catch(RuntimeException e){browseStatus.setText("Kitaplığa bağlanılamadı; uygulamayı açın.");}
        sync();}
    private void subscribe(String parent){if(browser==null||!browser.isConnected()||externalList==null)return;
        try{if(browseParent!=null)browser.unsubscribe(browseParent);}catch(RuntimeException ignored){}browseParent=parent;externalList.removeAllViews();MediaBrowser b=browser;
        if(!parent.equals(b.getRoot()))externalList.addView(button("‹ Kitaplık başı",0,()->subscribe(b.getRoot())),fill());
        b.subscribe(parent,new MediaBrowser.SubscriptionCallback(){
            @Override public void onChildrenLoaded(String id,List<MediaBrowser.MediaItem> children){if(browser!=b||!parent.equals(browseParent)||externalList==null)return;externalList.removeAllViews();
                if(!parent.equals(b.getRoot()))externalList.addView(button("‹ Kitaplık başı",0,()->subscribe(b.getRoot())),fill());
                if(children.isEmpty())externalList.addView(text("Paylaşılan öğe yok.",13,MUTED,false),fill());
                int count=0;for(MediaBrowser.MediaItem item:children){if(++count>150)break;CharSequence label=item.getDescription().getTitle();String name=label==null?"Öğe":label.toString();Button entry=button((item.isBrowsable()?"▸ ":"▶ ")+name,0,()->{if(item.isBrowsable())subscribe(item.getMediaId());else if(item.isPlayable()&&external!=null)try{external.getTransportControls().playFromMediaId(item.getMediaId(),null);}catch(RuntimeException e){message("Bu kaynak oynatmaya izin vermedi.");}});externalList.addView(entry,fill());}
                if(children.size()>150)externalList.addView(text("İlk 150 öğe gösteriliyor; tüm kitaplık için uygulamayı açın.",12,MUTED,false),fill());
            }
            @Override public void onError(String id){if(browser==b&&parent.equals(browseParent))browseStatus.setText("Paylaşım hatası; uygulamayı açın.");}
        });
    }
    private void message(String s){if(!dead)Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private void saveFavorites(){prefs.edit().putStringSet("favorites",new HashSet<>(favorites)).apply();}
    private void favorite(){if(!local||controller==null||controller.getCurrentMediaItem()==null)return;String s=controller.getCurrentMediaItem().mediaId;if(!favorites.add(s))favorites.remove(s);saveFavorites();renderLibrary();sync();}
    private PlaybackState externalState(){try{return external==null?null:external.getPlaybackState();}catch(RuntimeException e){return null;}}
    private boolean supports(PlaybackState p,long flags){return p!=null&&(p.getActions()&flags)!=0;}
    private void toggle(){try{if(local){if(controller==null)return;if(controller.isPlaying())controller.pause();else{if(controller.getMediaItemCount()==0){message("Önce parça seçin.");return;}if(controller.getPlaybackState()==Player.STATE_IDLE)controller.prepare();controller.play();}}else if(external!=null){PlaybackState p=externalState();if(p==null)return;if(p.getState()==PlaybackState.STATE_PLAYING&&supports(p,PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE))external.getTransportControls().pause();else if(supports(p,PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PLAY_PAUSE))external.getTransportControls().play();}}catch(RuntimeException e){message("Oynatma komutu desteklenmiyor.");}}
    private void skip(int dir){try{if(local&&controller!=null){if(dir<0)controller.seekToPrevious();else controller.seekToNext();}else if(external!=null){PlaybackState p=externalState();if(dir<0&&supports(p,PlaybackState.ACTION_SKIP_TO_PREVIOUS))external.getTransportControls().skipToPrevious();if(dir>0&&supports(p,PlaybackState.ACTION_SKIP_TO_NEXT))external.getTransportControls().skipToNext();}}catch(RuntimeException e){message("Geçiş desteklenmiyor.");}}
    private void stop(){try{if(local&&controller!=null){controller.stop();controller.clearMediaItems();}else if(external!=null&&supports(externalState(),PlaybackState.ACTION_STOP))external.getTransportControls().stop();}catch(RuntimeException ignored){}}
    private void shuffle(){if(local&&controller!=null)controller.setShuffleModeEnabled(!controller.getShuffleModeEnabled());}
    private void repeat(){if(local&&controller!=null)controller.setRepeatMode((controller.getRepeatMode()+1)%3);}
    private long duration(){if(local)return controller==null?0:Math.max(0,controller.getDuration());try{android.media.MediaMetadata m=external==null?null:external.getMetadata();return m==null?0:Math.max(0,m.getLong(android.media.MediaMetadata.METADATA_KEY_DURATION));}catch(RuntimeException e){return 0;}}
    private void seekTo(long ms){try{if(local&&controller!=null&&controller.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM))controller.seekTo(ms);else if(external!=null&&supports(externalState(),PlaybackState.ACTION_SEEK_TO))external.getTransportControls().seekTo(ms);}catch(RuntimeException ignored){}}
    private static String clock(long ms){if(ms<0)return "--:--";long sec=ms/1000;return String.format(Locale.ROOT,"%02d:%02d",sec/60,sec%60);}
    private void position(long pos,long dur,boolean canSeek){if(!dragging){seek.setEnabled(canSeek&&dur>0);seek.setProgress(dur>0?(int)Math.max(0,Math.min(1000,1000.0*pos/dur)):0);}time.setText(clock(Math.max(0,pos))+" / "+(dur>0?clock(dur):"--:--"));}
    private static String string(CharSequence s){return s==null?"":s.toString();}
    private String fallbackName(String mediaId){for(MusicLibrary.Track t:tracks)if(t.uri.toString().equals(mediaId))return t.name;return "Parça";}
    private void artwork(String key,byte[] bytes,Bitmap bitmap){if(key.equals(shownArtKey)&&shownArtObject!=null&&(bytes==shownArtObject||bitmap==shownArtObject||(bytes!=null&&shownArtObject instanceof byte[]&&java.util.Arrays.equals(bytes,(byte[])shownArtObject))))return;
        if(key.equals(shownArtKey)&&bytes==null&&bitmap==null&&shownArtObject==null)return;shownArtKey=key;shownArtObject=bytes!=null?bytes:bitmap;cover.setImageDrawable(null);coverFallback.setVisibility(View.VISIBLE);
        if(bitmap!=null){cover.setImageBitmap(bitmap);coverFallback.setVisibility(View.GONE);cover.setTag("loaded");return;}
        cover.setTag(null);if(bytes==null||bytes.length==0||bytes.length>12_000_000)return;
        final byte[] data=bytes;io.execute(()->{try{BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(data,0,data.length,o);int sample=1;while(o.outWidth/sample>512||o.outHeight/sample>512)sample*=2;o.inSampleSize=sample;o.inJustDecodeBounds=false;Bitmap b=BitmapFactory.decodeByteArray(data,0,data.length,o);h.post(()->{if(!dead&&key.equals(shownArtKey)&&shownArtObject==data&&b!=null){cover.setImageBitmap(b);coverFallback.setVisibility(View.GONE);cover.setTag("loaded");}});}catch(RuntimeException ignored){}});
    }
    private void localEmbeddedFallback(String key,Uri uri){
        if(key.equals(fallbackAttempt))return;fallbackAttempt=key;
        io.execute(()->{android.media.MediaMetadataRetriever r=new android.media.MediaMetadataRetriever();
            try{r.setDataSource(this,uri);byte[] bytes=r.getEmbeddedPicture();if(bytes==null||bytes.length>12_000_000)return;h.post(()->{if(!dead&&local&&key.equals(shownArtKey)&&shownArtObject==null)artwork(key,bytes,null);});}
            catch(RuntimeException ignored){}finally{try{r.release();}catch(Exception ignored){}}
        });
    }
    private void externalUriArtwork(String key,String value){
        if(value==null||value.isEmpty())return;Uri uri=Uri.parse(value);
        if(!"content".equals(uri.getScheme())||key.equals(fallbackAttempt))return;fallbackAttempt=key;
        io.execute(()->{try(java.io.InputStream in=getContentResolver().openInputStream(uri)){if(in==null)return;
            java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();byte[] b=new byte[8192];int n,total=0;while((n=in.read(b))>0){total+=n;if(total>8_000_000)return;bytes.write(b,0,n);}
            byte[] data=bytes.toByteArray();h.post(()->{if(!dead&&!local&&key.equals(shownArtKey)&&shownArtObject==null)artwork(key,data,null);});
        }catch(Exception ignored){}});
    }
    private void sync(){if(title==null||dead)return;
        if(local){boolean ready=controller!=null;MediaItem current=ready?controller.getCurrentMediaItem():null;MediaMetadata meta=ready?controller.getMediaMetadata():MediaMetadata.EMPTY;boolean playingNow=ready&&controller.isPlaying();
            String t=string(meta.title);title.setText(current==null?"Parça seçin":t.isEmpty()?fallbackName(current.mediaId):t);artist.setText(current==null?"Telefon müzik kitaplığı":(string(meta.artist)+"  ·  "+string(meta.albumTitle)).replaceAll("^  ·  |  ·  $",""));
            state.setText(!ready?"Bağlanıyor…":controller.getPlayerError()!=null?"Parça açılamadı":playingNow?"Oynatılıyor":current==null?"Hazır":controller.getPlaybackState()==Player.STATE_BUFFERING?"Yükleniyor":controller.getPlaybackState()==Player.STATE_ENDED?"Bitti":"Duraklatıldı");
            play.setEnabled(ready);play.setText(playingNow?"Ⅱ":"▶");prev.setEnabled(ready&&current!=null);next.setEnabled(ready&&current!=null);stop.setEnabled(ready&&current!=null);
            shuffle.setEnabled(ready);repeat.setEnabled(ready);favorite.setEnabled(current!=null);accent(shuffle,ready&&controller.getShuffleModeEnabled());repeat.setText(!ready||controller.getRepeatMode()==0?"Tekrar":controller.getRepeatMode()==1?"Tek parça":"Tümü");favorite.setText(current!=null&&favorites.contains(current.mediaId)?"★ Favori":"☆ Favori");
            position(ready?controller.getCurrentPosition():0,duration(),ready&&controller.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM));if(current==null)artwork("none",null,null);else{if(meta.artworkData!=null||!current.mediaId.equals(shownArtKey))artwork(current.mediaId,meta.artworkData,null);if(meta.artworkData==null&&shownArtObject==null)localEmbeddedFallback(current.mediaId,Uri.parse(current.mediaId));}
            EqProcessor p=MusicService.activeProcessor;boolean pcm=playingNow&&p!=null&&p.ready();
            meter.setProgress(pcm?(int)(p.meter()*1000):0);eqStatus.setText(pcm?(eq.enabled?"DSP etkin":"DSP geçişte (EQ kapalı)")+" · "+p.rate()+" Hz":playingNow?"PCM DSP yolu doğrulanmadı; EQ uygulanıyor denemez.":"LEVO yerel ses işlemcisi · oynatma bekliyor");
            eqStatus.setTag(pcm?p.frames()+":"+p.affected():"0:0");
        }else{PlaybackState p=externalState();android.media.MediaMetadata m=null;try{if(external!=null)m=external.getMetadata();}catch(RuntimeException ignored){}
            boolean on=p!=null&&p.getState()==PlaybackState.STATE_PLAYING;String t=m==null?"":m.getString(android.media.MediaMetadata.METADATA_KEY_TITLE);title.setText(t==null||t.isEmpty()?(selectedPackage.isEmpty()?"Uygulama seçin":"Parça bilgisi paylaşılmadı"):t);
            String a=m==null?"":m.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST);String b=m==null?"":m.getString(android.media.MediaMetadata.METADATA_KEY_ALBUM);artist.setText((a==null?"":a)+(b==null?"":" · "+b));
            state.setText(external==null?"Aktif oturum yok":p==null?"Oturum bilgisi sınırlı":on?"Oynatılıyor":p.getState()==PlaybackState.STATE_BUFFERING?"Yükleniyor":"Duraklatıldı / hazır");
            play.setText(on?"Ⅱ":"▶");play.setEnabled(supports(p,on?PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE:PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PLAY_PAUSE));prev.setEnabled(supports(p,PlaybackState.ACTION_SKIP_TO_PREVIOUS));next.setEnabled(supports(p,PlaybackState.ACTION_SKIP_TO_NEXT));stop.setEnabled(supports(p,PlaybackState.ACTION_STOP));
            long pos=p==null?0:p.getPosition(),dur=duration();if(on&&p.getLastPositionUpdateTime()>0)pos+=Math.max(0,SystemClock.elapsedRealtime()-p.getLastPositionUpdateTime())*p.getPlaybackSpeed();position(dur>0?Math.min(pos,dur):pos,dur,supports(p,PlaybackState.ACTION_SEEK_TO));
            Bitmap art=m==null?null:m.getBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART);if(art==null&&m!=null)art=m.getBitmap(android.media.MediaMetadata.METADATA_KEY_ART);if(art==null&&m!=null)art=m.getBitmap(android.media.MediaMetadata.METADATA_KEY_DISPLAY_ICON);String key=selectedPackage+":"+t;if(art!=null||!key.equals(shownArtKey))artwork(key,null,art);
            if(art==null&&m!=null&&shownArtObject==null){String uri=m.getString(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART_URI);if(uri==null)uri=m.getString(android.media.MediaMetadata.METADATA_KEY_ART_URI);if(uri==null)uri=m.getString(android.media.MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI);externalUriArtwork(key,uri);}
        }
    }
}
