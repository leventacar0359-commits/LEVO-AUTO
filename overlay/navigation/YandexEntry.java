package me.aap.fermata.levo.navigation;

import android.app.Activity;
import android.app.UiModeManager;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.view.Display;
import android.widget.Toast;
import me.aap.fermata.FermataApplication;
import me.aap.fermata.ui.activity.MainActivity;

/** Normal Android UI only. Never inject unofficial navigation into Android Auto. */
public final class YandexEntry {
    private YandexEntry() {}
    private static Activity phoneActivity(Context c) {
        for(int i=0;c!=null&&i<16;i++){
            if(c instanceof MainActivity)return ((MainActivity)c).isCarActivity()?null:(Activity)c;
            if(c instanceof Activity||!(c instanceof ContextWrapper))return null;
            Context next=((ContextWrapper)c).getBaseContext();
            if(next==c)return null;
            c=next;
        }
        return null;
    }
    @SuppressWarnings("deprecation")
    static boolean safeScreen(Activity a) {
        if(a==null||a.isFinishing()||FermataApplication.get().isMirroringMode())return false;
        UiModeManager mode=(UiModeManager)a.getSystemService(Context.UI_MODE_SERVICE);
        if(mode!=null&&mode.getCurrentModeType()==Configuration.UI_MODE_TYPE_CAR)return false;
        if(a.getPackageManager().hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE))return false;
        return a.getWindowManager().getDefaultDisplay().getDisplayId()==Display.DEFAULT_DISPLAY;
    }
    public static boolean isAllowed(Context c){return safeScreen(phoneActivity(c));}
    public static boolean open(Context c){
        Activity a=phoneActivity(c);
        if(!safeScreen(a))return false;
        try{a.startActivity(new Intent(a,NavigationActivity.class));return true;}
        catch(RuntimeException e){Toast.makeText(a,"Navigasyon açılamadı.",Toast.LENGTH_SHORT).show();return false;}
    }
}
