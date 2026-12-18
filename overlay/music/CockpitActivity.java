package me.aap.fermata.levo.music;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.location.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
public final class CockpitActivity extends Activity implements LocationListener {
 static final String[] N={"AMG GOLD PERFORMANCE","BMW M POWER","PORSCHE SPORT","VIRTUAL NAVI","CLASSIC LUXURY","TITANIUM PRO","HYPER RED","ELEGANCE","CYBER NEON","RETRO ROYAL","AMOLED NIGHT","ECO GREEN","MUSIC STUDIO","EXPLORER","AVIATION HUD","CRYSTAL GLASS"};
 static final int[] C={0xffffbd55,0xff459aff,0xfff5d44d,0xff55ddff,0xffe5d5ae,0xffb8c6d4,0xffff3344,0xffe5b8dd,0xffaa66ff,0xfff0cc77,0xffeeeeee,0xff66dd88,0xffee88cc,0xff77bb99,0xffaaff77,0xff88ddee};
 int theme,gauge; float speed,max; double distance; long start; Location last; boolean fix; LocationManager lm; Dial dial; LinearLayout root; final Handler h=new Handler(); final Runnable tick=new Runnable(){public void run(){if(last!=null&&SystemClock.elapsedRealtimeNanos()-last.getElapsedRealtimeNanos()>10000000000L)fix=false;dial.invalidate();h.postDelayed(this,1000);}};
 @Override public void onCreate(Bundle b){super.onCreate(b);if(!MusicEntry.safe(this)){finish();return;}theme=getPreferences(0).getInt("theme",0)%N.length;gauge=getPreferences(0).getInt("gauge",0)%12;start=SystemClock.elapsedRealtime();root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(Color.BLACK);dial=new Dial();root.addView(dial,new LinearLayout.LayoutParams(-1,0,1));LinearLayout bar=new LinearLayout(this);root.addView(bar);addApps();button(bar,"Tema",()->choose(true));button(bar,"Gosterge",()->choose(false));button(bar,"GPS",()->permission());button(bar,"Fermata",()->finish());setContentView(root);permission();}
 LinearLayout apps;
 void addApps(){HorizontalScrollView scroll=new HorizontalScrollView(this);scroll.setHorizontalScrollBarEnabled(true);apps=new LinearLayout(this);scroll.addView(apps);root.addView(scroll);tile("YouTube",0xffff0033,"me.aap.fermata.levo.youtube.YouTubeActivity","youtube_icon");tile("Yandex",0xffffcc00,"me.aap.fermata.levo.navigation.NavigationActivity","yandex_nav_icon");tile("AYAZ TV",0xff40bfff,"me.aap.fermata.ayaz.AyazActivity","ayaz_tv_logo");tile("Radyo",0xffff9944,"me.aap.fermata.levo.radio.RadioActivity","radio_icon");tile("Muzik",0xffb98aff,"me.aap.fermata.levo.music.MusicActivity","music_icon");}
 int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 void tile(String label,int color,String cls,String drawable){LinearLayout tile=new LinearLayout(this);tile.setOrientation(LinearLayout.VERTICAL);tile.setGravity(Gravity.CENTER);tile.setPadding(dp(8),dp(5),dp(8),dp(5));android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{0xff39414d,0xff101319,0xff222a34});bg.setCornerRadius(dp(14));bg.setStroke(dp(2),color);tile.setBackground(bg);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(100),dp(84));lp.setMargins(dp(4),dp(4),dp(4),dp(4));apps.addView(tile,lp);ImageView icon=new ImageView(this);int id=getResources().getIdentifier(drawable,"drawable",getPackageName());if(id!=0)icon.setImageResource(id);tile.addView(icon,new LinearLayout.LayoutParams(dp(46),dp(46)));TextView text=new TextView(this);text.setText(label);text.setTextColor(Color.WHITE);text.setGravity(Gravity.CENTER);tile.addView(text);tile.setContentDescription(label);tile.setOnClickListener(v->{if(!MusicEntry.safe(this))return;try{startActivity(new Intent().setClassName(this,cls));}catch(RuntimeException e){Toast.makeText(this,label+" acilamadi",Toast.LENGTH_SHORT).show();}});}
 void button(LinearLayout row,String name,Runnable r){Button b=new Button(this);b.setText(name);row.addView(b,new LinearLayout.LayoutParams(0,-2,1));b.setOnClickListener(v->r.run());}
 void choose(boolean t){if(fix&&speed>5){if(t)apply(true,(theme+1)%16);return;}String[] a=t?N:new String[]{"Gold","Sport","Blue","Digital","Chrome","Titanium","Red","Elegant","Neon","Retro","Minimal","Eco"};new AlertDialog.Builder(this).setTitle(t?"Tema":"Gosterge").setSingleChoiceItems(a,t?theme:gauge,(d,i)->{apply(t,i);d.dismiss();}).setNegativeButton("Kapat",null).show();}
 void apply(boolean t,int i){if(t)theme=i;else gauge=i;getPreferences(0).edit().putInt("theme",theme).putInt("gauge",gauge).apply();dial.invalidate();}
 private boolean hasLocationPermission(){
  return ContextCompat.checkSelfPermission(this,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
      ||ContextCompat.checkSelfPermission(this,Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED;
 }
 void permission(){
  if(hasLocationPermission()){listen();return;}
  ActivityCompat.requestPermissions(this,new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
      Manifest.permission.ACCESS_COARSE_LOCATION},1);
 }
 void listen(){
  boolean fineGranted=ContextCompat.checkSelfPermission(this,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;
  boolean coarseGranted=ContextCompat.checkSelfPermission(this,Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED;
  if(!fineGranted&&!coarseGranted){fix=false;return;}
  try{
   lm=(LocationManager)getSystemService(LOCATION_SERVICE);
   if(lm==null){fix=false;return;}
   stopLocationUpdates();
   if(fineGranted){
    if(lm.isProviderEnabled(LocationManager.GPS_PROVIDER))lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000,0,this);
   }else if(coarseGranted&&lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)){
    lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER,1000,0,this);
   }
  }catch(SecurityException e){fix=false;}
 }
 private void stopLocationUpdates(){
  if(lm==null)return;
  if(ContextCompat.checkSelfPermission(this,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED){
   lm.removeUpdates(this);
  }else if(ContextCompat.checkSelfPermission(this,Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED){
   lm.removeUpdates(this);
  }
 }
 @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){
  super.onRequestPermissionsResult(requestCode,permissions,grantResults);
  if(requestCode!=1)return;
  if(hasLocationPermission())listen();
  else{fix=false;Toast.makeText(this,"Konum izni olmadan hız göstergesi kullanılamaz.",Toast.LENGTH_LONG).show();}
 }
 @Override protected void onResume(){super.onResume();if(!MusicEntry.safe(this)){finish();return;}if(hasLocationPermission())listen();h.post(tick);}
 @Override protected void onPause(){h.removeCallbacks(tick);try{stopLocationUpdates();}catch(SecurityException e){android.util.Log.w("LevoCockpit","Location permission was revoked while stopping updates",e);}fix=false;last=null;super.onPause();}
 public void onLocationChanged(Location l){if(l.hasAccuracy()&&l.getAccuracy()>50)return;if(last!=null)distance+=last.distanceTo(l)/1000.0;last=l;fix=l.hasSpeed();speed=fix?Math.max(0,l.getSpeed()*3.6f):0;if(fix)max=Math.max(max,speed);dial.invalidate();}public void onProviderDisabled(String p){fix=false;}public void onProviderEnabled(String p){}public void onStatusChanged(String p,int s,Bundle b){}
 final class Dial extends View{Paint p=new Paint(3);Dial(){super(CockpitActivity.this);}void text(Canvas c,String s,float x,float y,float size,int color){p.setStyle(Paint.Style.FILL);p.setColor(color);p.setTextSize(size);p.setTextAlign(Paint.Align.CENTER);c.drawText(s,x,y,p);}protected void onDraw(Canvas c){float w=getWidth(),hh=getHeight(),x=w/2,y=hh*.51f,r=Math.min(w*.28f,hh*.36f);int a=C[theme];c.drawColor(theme==10?Color.BLACK:0xff10141b);text(c,N[theme],x,hh*.09f,hh*.055f,a);text(c,new java.text.SimpleDateFormat("HH:mm",java.util.Locale.getDefault()).format(new java.util.Date()),x,hh*.17f,hh*.045f,Color.WHITE);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3+gauge%4);p.setColor(a);if(theme==1){p.setStrokeWidth(8);c.drawArc(x-r,y-r,x+r,y+r,145,110,false,p);p.setColor(0xffff3344);c.drawArc(x-r,y-r,x+r,y+r,285,110,false,p);}else if(theme==2){c.drawCircle(x,y,r,p);c.drawCircle(x,y,r*.93f,p);c.drawCircle(w*.13f,y,r*.33f,p);c.drawCircle(w*.87f,y,r*.33f,p);}else{c.drawCircle(x,y,r,p);p.setStrokeWidth(2);c.drawCircle(x,y,r*.94f,p);}if(gauge!=3&&gauge!=10){for(int i=0;i<=24;i++){double ang=Math.toRadians(135+i*270.0/24);float co=(float)Math.cos(ang),si=(float)Math.sin(ang);p.setColor(i>=20?0xffff5555:a);c.drawLine(x+co*r*.87f,y+si*r*.87f,x+co*r*.98f,y+si*r*.98f,p);if(i%4==0)text(c,""+(i*10),x+co*r*.73f,y+si*r*.73f,r*.10f,Color.WHITE);p.setStyle(Paint.Style.STROKE);}if(fix){double ang=Math.toRadians(135+Math.min(speed,240)*270/240);p.setStrokeWidth(5);p.setColor(a);c.drawLine(x,y,x+(float)Math.cos(ang)*r*.82f,y+(float)Math.sin(ang)*r*.82f,p);}}text(c,fix?String.format(java.util.Locale.US,"%.0f",speed):"--",x,y+r*.32f,r*.36f,Color.WHITE);text(c,"km/h",x,y+r*.53f,r*.13f,a);text(c,fix?"GPS":"GPS bekleniyor",x,hh*.94f,hh*.04f,a);text(c,String.format(java.util.Locale.US,"%.2f km",distance),w*.13f,hh*.48f,hh*.045f,Color.WHITE);text(c,"Mesafe",w*.13f,hh*.39f,hh*.035f,a);text(c,String.format(java.util.Locale.US,"%.0f km/h",max),w*.87f,hh*.48f,hh*.045f,Color.WHITE);text(c,"Maksimum",w*.87f,hh*.39f,hh*.035f,a);}}
}
