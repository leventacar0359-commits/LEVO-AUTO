package me.aap.fermata.ayaz;

import android.app.Activity;
import android.app.UiModeManager;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.res.Configuration;
import android.content.pm.PackageManager;
import android.view.Display;
import android.widget.Toast;
import me.aap.fermata.ui.activity.MainActivity;

/** Only the native phone/tablet activity may open AYAZ; no Android Auto projection route. */
public final class AyazEntry {
    private AyazEntry() {}
    private static Activity phoneActivity(Context context) {
        for (int i=0; context!=null && i<16; i++) {
            if (context instanceof MainActivity) return ((MainActivity)context).isCarActivity()?null:(Activity)context;
            if (context instanceof Activity || !(context instanceof ContextWrapper)) return null;
            Context next=((ContextWrapper)context).getBaseContext();
            if (next==context) return null;
            context=next;
        }
        return null;
    }
    @SuppressWarnings("deprecation")
    static boolean safeScreen(Activity activity) {
        if (activity==null || activity.isFinishing() || me.aap.fermata.FermataApplication.get().isMirroringMode()) return false;
        UiModeManager mode=(UiModeManager)activity.getSystemService(Context.UI_MODE_SERVICE);
        if (mode!=null && mode.getCurrentModeType()==Configuration.UI_MODE_TYPE_CAR) return false;
        if (activity.getPackageManager().hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE)) return false;
        return activity.getWindowManager().getDefaultDisplay().getDisplayId()==Display.DEFAULT_DISPLAY;
    }
    public static boolean isAllowed(Context context) { return safeScreen(phoneActivity(context)); }
    public static boolean open(Context context) {
        Activity a=phoneActivity(context);
        if (!safeScreen(a)) return false;
        try { a.startActivity(new Intent(a,AyazActivity.class)); return true; }
        catch (RuntimeException ex) {Toast.makeText(a,"AYAZ EDA TV açılamadı",Toast.LENGTH_SHORT).show();return false;}
    }
}
