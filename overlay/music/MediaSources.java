package me.aap.fermata.levo.music;
import android.content.*;
import android.content.pm.*;
import android.graphics.drawable.Drawable;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import java.util.*;
/** Discovery uses the public media-browsing service intents, not QUERY_ALL_PACKAGES
 * and not a hard-coded app list. Exported service means candidate, not Play/Auto certification. */
final class MediaSources {
    static final class Source{
        final String pkg,label;final ComponentName browser;final Drawable icon;
        Source(String p,String l,ComponentName b,Drawable i){pkg=p;label=l;browser=b;icon=i;}
    }
    static List<MediaController> sessions(Context c){
        try{MediaSessionManager m=(MediaSessionManager)c.getSystemService(Context.MEDIA_SESSION_SERVICE);return m==null?Collections.emptyList():m.getActiveSessions(new ComponentName(c,MusicAccessService.class));}
        catch(RuntimeException e){return Collections.emptyList();}
    }
    static boolean access(Context c){
        try{android.app.NotificationManager n=(android.app.NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);if(android.os.Build.VERSION.SDK_INT>=27)return n!=null&&n.isNotificationListenerAccessGranted(new ComponentName(c,MusicAccessService.class));String enabled=android.provider.Settings.Secure.getString(c.getContentResolver(),"enabled_notification_listeners");if(enabled!=null)for(String name:enabled.split(":"))if(new ComponentName(c,MusicAccessService.class).equals(ComponentName.unflattenFromString(name)))return true;return false;}catch(RuntimeException e){return false;}
    }
    static List<Source> discover(Context c,List<MediaController> active){
        PackageManager pm=c.getPackageManager();LinkedHashMap<String,Source> out=new LinkedHashMap<>();
        for(String action:new String[]{"android.media.browse.MediaBrowserService","androidx.media3.session.MediaLibraryService"}){
            try{for(ResolveInfo r:pm.queryIntentServices(new Intent(action),0)){ServiceInfo s=r.serviceInfo;if(s==null||!s.exported||!s.enabled||c.getPackageName().equals(s.packageName)||out.containsKey(s.packageName))continue;
                out.put(s.packageName,new Source(s.packageName,r.loadLabel(pm).toString(),new ComponentName(s.packageName,s.name),r.loadIcon(pm)));}}
            catch(RuntimeException ignored){}
        }
        for(MediaController m:active){String pkg=m.getPackageName();if(c.getPackageName().equals(pkg)||out.containsKey(pkg))continue;try{ApplicationInfo a=pm.getApplicationInfo(pkg,0);out.put(pkg,new Source(pkg,pm.getApplicationLabel(a).toString(),null,pm.getApplicationIcon(a)));}catch(Exception e){out.put(pkg,new Source(pkg,pkg,null,null));}}
        List<Source> found=new ArrayList<>(out.values());found.sort((a,b)->java.text.Collator.getInstance(new Locale("tr","TR")).compare(a.label,b.label));return found;
    }
    static boolean open(Context c,String pkg){try{Intent i=c.getPackageManager().getLaunchIntentForPackage(pkg);if(i==null){i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg);}c.startActivity(i);return true;}catch(RuntimeException e){return false;}}
}
