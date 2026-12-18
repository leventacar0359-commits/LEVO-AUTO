package me.aap.fermata.levo.navigation;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import me.aap.fermata.R;

/** Native navigation hub; map rendering/routing stays with the official Yandex Maps app. */
public final class NavigationActivity extends Activity {
    private static final int BG=0xff0c1420, PANEL=0xff1c2a3a, TEXT=0xfff2f5fa, MUTED=0xffb4c2d2, ACCENT=0xfffed34f;
    private LinearLayout root;
    private EditText search;
    private SharedPreferences prefs;

    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        if(!YandexEntry.safeScreen(this)){finish();return;}
        prefs=getSharedPreferences("levo_navigation",MODE_PRIVATE);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(18),dp(14),dp(18),dp(22));
        root.setGravity(Gravity.TOP);scroll.addView(root,new ScrollView.LayoutParams(-1,-2));setContentView(scroll);
        Button back=button("← Fermata",R.id.levo_nav_back,false,this::finish);root.addView(back,lp());
        TextView title=text("Yandex Maps",30,TEXT,true);root.addView(title,lp());
        root.addView(text("Adres ara, haritayı aç veya rotanı Yandex Maps’e gönder.",16,MUTED,false),lp());
        root.addView(button("Haritayı aç",R.id.levo_nav_open,true,()->launch(YandexLinks.map())),lp());
        root.addView(button("Canlı trafik haritası",R.id.levo_nav_traffic,false,()->launch(YandexLinks.traffic())),lp());
        heading("Hedef");
        search=field("Örn. Ankara Garı",R.id.levo_nav_query);
        search.setSaveEnabled(false); // no implicit history / state persistence
        root.addView(search,lp());
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setOnEditorActionListener((v,id,event)->{if(id==EditorInfo.IME_ACTION_SEARCH){search();return true;}return false;});
        root.addView(button("Yandex'te ara",R.id.levo_nav_search,true,this::search),lp());
        heading("Kayıtlı adresler");
        LinearLayout places=row();
        places.addView(button("Ev",R.id.levo_nav_home,false,()->savedPlace("home","Ev")),weight());
        places.addView(button("İş",R.id.levo_nav_work,false,()->savedPlace("work","İş")),weight());
        root.addView(places,lp());
        root.addView(button("Ev / iş adreslerini düzenle",R.id.levo_nav_edit,false,this::editSaved),lp());
        heading("Hızlı arama");
        LinearLayout first=row();
        first.addView(button("Akaryakıt",0,false,()->quick("Akaryakıt istasyonu")),weight());
        first.addView(button("Otopark",0,false,()->quick("Otopark")),weight());
        root.addView(first,lp());
        LinearLayout second=row();
        second.addView(button("Şarj noktası",0,false,()->quick("Elektrikli araç şarj istasyonu")),weight());
        second.addView(button("Hastane",0,false,()->quick("Hastane")),weight());
        root.addView(second,lp());
        root.addView(button("Koordinatlarla araç rotası",R.id.levo_nav_route,false,this::route),lp());
        root.addView(text("Arama ve rota Yandex'in uygulamasına iletilir; uygulama yoksa resmî web sayfası açılır. Adresler yalnızca Kaydet'e basarsanız bu cihazda saklanır.",13,MUTED,false),lp());
        root.setFocusableInTouchMode(true);root.requestFocus();
    }
    @Override protected void onResume(){super.onResume();if(!YandexEntry.safeScreen(this))finish();}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout.LayoutParams lp(){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(8);return p;}
    private LinearLayout.LayoutParams weight(){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(3),0,dp(3),0);return p;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);return l;}
    private GradientDrawable bg(int c){GradientDrawable g=new GradientDrawable();g.setColor(c);g.setCornerRadius(dp(12));return g;}
    private TextView text(String value,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private void heading(String label){TextView t=text(label,18,TEXT,true);t.setPadding(0,dp(7),0,0);root.addView(t,lp());}
    private Button button(String label,int id,boolean primary,Runnable action){
        Button b=new Button(this);if(id!=0)b.setId(id);b.setText(label);b.setAllCaps(false);
        b.setTextSize(16);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setTextColor(primary?BG:TEXT);b.setMinHeight(dp(54));
        b.setBackground(bg(primary?ACCENT:PANEL));b.setOnClickListener(v->action.run());return b;
    }
    private EditText field(String hint,int id){
        EditText e=new EditText(this);if(id!=0)e.setId(id);e.setSingleLine(true);
        e.setHint(hint);e.setTextColor(TEXT);e.setHintTextColor(MUTED);e.setTextSize(17);
        e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(240)});e.setPadding(dp(14),dp(12),dp(14),dp(12));e.setBackground(bg(PANEL));return e;
    }
    private void search(){try{launch(YandexLinks.search(search.getText().toString()));}catch(IllegalArgumentException e){search.setError(e.getMessage());}}
    private void quick(String value){launch(YandexLinks.search(value));}
    private void savedPlace(String key,String label){String value=prefs.getString(key,"");if(value.isEmpty()){editSaved();return;}quick(value);}
    private LinearLayout dialogBody(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(20),dp(8),dp(20),dp(8));return l;}
    private void editSaved(){
        LinearLayout l=dialogBody();EditText home=field("Ev adresi",0),work=field("İş adresi",0);home.setText(prefs.getString("home",""));work.setText(prefs.getString("work",""));l.addView(home,lp());l.addView(work,lp());
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Kayıtlı adresler").setView(l).setNegativeButton("Vazgeç",null).setPositiveButton("Kaydet",null).setNeutralButton("Temizle",null).create();
        d.setOnShowListener(x->{
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{try{
                String h=YandexLinks.clean(home.getText().toString()),w=YandexLinks.clean(work.getText().toString());
                prefs.edit().putString("home",h).putString("work",w).apply();d.dismiss();Toast.makeText(this,"Kaydedildi",Toast.LENGTH_SHORT).show();
            }catch(IllegalArgumentException e){home.setError(e.getMessage());}});
            d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{prefs.edit().remove("home").remove("work").apply();d.dismiss();});
        });d.show();
    }
    private void route(){
        LinearLayout l=dialogBody();l.addView(text("Enlem,boylam — nokta ile ondalık, virgül ile ayrım.",14,TEXT,false),lp());
        EditText from=field("Başlangıç enlem,boylam",R.id.levo_nav_from),to=field("Hedef enlem,boylam",R.id.levo_nav_to);
        l.addView(from,lp());l.addView(to,lp());
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Araç rotası").setView(l).setNegativeButton("Vazgeç",null).setPositiveButton("Rotayı aç",null).create();
        d.setOnShowListener(x->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{YandexLinks.coordinates(from.getText().toString());}catch(IllegalArgumentException e){from.setError(e.getMessage());return;}
            try{YandexLinks.Link link=YandexLinks.drivingRoute(from.getText().toString(),to.getText().toString());d.dismiss();launch(link);}catch(IllegalArgumentException e){to.setError(e.getMessage());}
        }));d.show();
    }
    private void launch(YandexLinks.Link link){
        if(!YandexEntry.safeScreen(this)){finish();return;}
        Intent app=new Intent(Intent.ACTION_VIEW,Uri.parse(link.app)).setPackage(YandexLinks.PACKAGE);
        try{startActivity(app);return;}catch(ActivityNotFoundException|SecurityException ignored){}
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(link.web)));}
        catch(ActivityNotFoundException|SecurityException e){Toast.makeText(this,"Yandex Maps veya bir web tarayıcısı yükleyin.",Toast.LENGTH_LONG).show();}
    }
}
