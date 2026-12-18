"""Integrate separate LEVO MÜZİK module after V1.4, preserving every earlier hook."""
from pathlib import Path
import json,sys,shutil,re,os,xml.etree.ElementTree as ET
HERE=Path(__file__).resolve().parent
APP=Path(sys.argv[1]).resolve()/'fermata'
nav=APP/'src/main/java/me/aap/fermata/ui/fragment/NavBarMediator.java'
def once(s,a,b):
    if s.count(a)!=1:raise ValueError("Music anchor absent/ambiguous: "+a)
    return s.replace(a,b,1)
s=nav.read_text();entry='me.aap.fermata.levo.music.MusicEntry'
s=once(s,'case "levo_radio":','''case "levo_music":
                    if ('''+entry+'''.isAllowed(ctx))
                        items.add(create(ctx, R.id.levo_music_nav, R.drawable.levo_music_nav, R.string.levo_music_nav,
                                items.size() < max));
                    continue;
                case "levo_radio":''')
s=once(s,'public void itemSelected(View item, int id, ActivityDelegate a) {','''public void itemSelected(View item, int id, ActivityDelegate a) {
        if (id == R.id.levo_music_nav) { '''+entry+'''.open(item.getContext()); return; }''')
s=once(s,'protected boolean extItemSelected(OverlayMenuItem item) {','''protected boolean extItemSelected(OverlayMenuItem item) {
        if (item.getItemId() == R.id.levo_music_nav) return '''+entry+'''.open(item.getContext());''')
s=once(s,'public void itemReselected(View item, int id, ActivityDelegate a) {','''public void itemReselected(View item, int id, ActivityDelegate a) {
        if (id == R.id.levo_music_nav) { '''+entry+'''.open(item.getContext()); return; }''')
s=once(s,'b.setSelectionHandler(this);','''b.setSelectionHandler(this);
            if (!a.isCarActivity() && '''+entry+'''.isAllowed(a.getContext()))
                b.addItem(R.id.levo_music_nav, R.drawable.levo_music_nav, R.string.levo_music_nav);''')
s=once(s,'int itemId = item.getItemId();','''int itemId = item.getItemId();
        if (itemId == R.id.levo_music_nav) return '''+entry+'''.open(item.getContext());''')
s=once(s,'names.add("folders");','''names.add("folders");
        if ('''+entry+'''.isAllowed(nb.getContext())) names.add("levo_music");
        else names.remove("levo_music");''')
s=once(s,'else if (id == R.id.levo_radio_nav) return "levo_radio";','''else if (id == R.id.levo_music_nav) return "levo_music";
        else if (id == R.id.levo_radio_nav) return "levo_radio";''')
nav.write_text(s)
dst=APP/'src/main/java/me/aap/fermata/levo/music';dst.mkdir(parents=True,exist_ok=True)
for n in ('MusicActivity.java','MusicEntry.java','MusicService.java','MusicLibrary.java','MediaSources.java','MusicAccessService.java','EqProfile.java','EqEngine.java','EqProcessor.java','CockpitActivity.java'):shutil.copy2(HERE/n,dst/n)
res=APP/'src/main/res';shutil.copy2(HERE/'music_icon.xml',res/'drawable/levo_music_nav.xml')
ids=('nav','back','refresh','local','apps','cover','title','artist','state','seek','time','prev','play','next','stop','shuffle','repeat','favorite','eq_toggle','eq_status','preset','apply_preset','bands','meter','import','filter','access','external_open','browse_status')+tuple('band'+str(i) for i in range(10))
(res/'values/levo_music.xml').write_text('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'+''.join(f' <item type="id" name="levo_music_{i}"/>\n' for i in ids)+' <string name="levo_music_nav" translatable="false">LEVO MÜZİK</string>\n <string name="levo_music_access" translatable="false">LEVO medya oturumları</string>\n</resources>\n')
m=APP/'src/main/AndroidManifest.xml'
t=once(m.read_text(),'</application>','''    <activity android:name="me.aap.fermata.levo.music.MusicActivity"
                android:exported="false" android:label="@string/levo_music_nav"
                android:theme="@android:style/Theme.Material.NoActionBar" />
        <service android:name="me.aap.fermata.levo.music.MusicService" android:exported="false"
                 android:foregroundServiceType="mediaPlayback">
            <intent-filter><action android:name="androidx.media3.session.MediaSessionService"/></intent-filter>
        </service>
        <service android:name="me.aap.fermata.levo.music.MusicAccessService"
                 android:label="@string/levo_music_access" android:exported="true"
                 android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE">
            <intent-filter><action android:name="android.service.notification.NotificationListenerService"/></intent-filter>
        </service>
    </application>''')
queries=''.join('<intent><action android:name="'+action+'"/></intent>' for action in ('android.media.browse.MediaBrowserService','androidx.media3.session.MediaLibraryService') if 'android:name="'+action+'"' not in t)
if queries:
    if '</queries>' in t:t=once(t,'</queries>',queries+'</queries>')
    else:t=once(t,'</manifest>','<queries>'+queries+'</queries>\n</manifest>')
for permission in ('android.permission.ACCESS_FINE_LOCATION','android.permission.ACCESS_COARSE_LOCATION'):
    if 'android:name="'+permission+'"' not in t:
        t=once(t,'</manifest>','    <uses-permission android:name="'+permission+'"/>\n</manifest>')
t=once(t,'</application>','''    <activity android:name="me.aap.fermata.levo.music.CockpitActivity"
                android:exported="true" android:label="LEVO Ocean Cockpit"
                android:theme="@android:style/Theme.Material.NoActionBar">
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
        </activity>
    </application>''')
ET.fromstring(t);m.write_text(t)
print('LEVO MÜZİK integrated: local PCM DSP, private media session, external source discovery and opt-in media session access.')
