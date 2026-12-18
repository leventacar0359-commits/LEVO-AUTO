"""Integrate separate AYAZ RADYO module after V1.3, preserving every earlier hook."""
from pathlib import Path
import json,sys,shutil,re,os,xml.etree.ElementTree as ET
HERE=Path(__file__).resolve().parent
APP=Path(sys.argv[1]).resolve()/'fermata'
nav=APP/'src/main/java/me/aap/fermata/ui/fragment/NavBarMediator.java'
def once(s,a,b):
    if s.count(a)!=1:raise ValueError("Radio anchor absent/ambiguous: "+a)
    return s.replace(a,b,1)
s=nav.read_text();entry='me.aap.fermata.levo.radio.RadioEntry'
s=once(s,'case "levo_youtube":','''case "levo_radio":
                    if ('''+entry+'''.isAllowed(ctx))
                        items.add(create(ctx, R.id.levo_radio_nav, R.drawable.levo_radio_nav, R.string.levo_radio_nav,
                                items.size() < max));
                    continue;
                case "levo_youtube":''')
s=once(s,'public void itemSelected(View item, int id, ActivityDelegate a) {','''public void itemSelected(View item, int id, ActivityDelegate a) {
        if (id == R.id.levo_radio_nav) { '''+entry+'''.open(item.getContext()); return; }''')
s=once(s,'protected boolean extItemSelected(OverlayMenuItem item) {','''protected boolean extItemSelected(OverlayMenuItem item) {
        if (item.getItemId() == R.id.levo_radio_nav) return '''+entry+'''.open(item.getContext());''')
s=once(s,'public void itemReselected(View item, int id, ActivityDelegate a) {','''public void itemReselected(View item, int id, ActivityDelegate a) {
        if (id == R.id.levo_radio_nav) { '''+entry+'''.open(item.getContext()); return; }''')
s=once(s,'b.setSelectionHandler(this);','''b.setSelectionHandler(this);
            if (!a.isCarActivity() && '''+entry+'''.isAllowed(a.getContext()))
                b.addItem(R.id.levo_radio_nav, R.drawable.levo_radio_nav, R.string.levo_radio_nav);''')
s=once(s,'int itemId = item.getItemId();','''int itemId = item.getItemId();
        if (itemId == R.id.levo_radio_nav) return '''+entry+'''.open(item.getContext());''')
s=once(s,'names.add("folders");','''names.add("folders");
        if ('''+entry+'''.isAllowed(nb.getContext())) names.add("levo_radio");
        else names.remove("levo_radio");''')
s=once(s,'else if (id == R.id.levo_youtube_nav) return "levo_youtube";','''else if (id == R.id.levo_radio_nav) return "levo_radio";
        else if (id == R.id.levo_youtube_nav) return "levo_youtube";''')
nav.write_text(s)
dst=APP/'src/main/java/me/aap/fermata/levo/radio';dst.mkdir(parents=True,exist_ok=True)
for n in ('RadioActivity.java','RadioEntry.java','RadioService.java','RadioStation.java','RadioCatalog.java','LogoLoader.java'):shutil.copy2(HERE/n,dst/n)
asset=APP/'src/main/assets/levo_radio';asset.mkdir(parents=True,exist_ok=True)
catalog=HERE.parent/'generated/RadioStations.json'
data=json.loads(catalog.read_text())
if data.get('fixture') and os.environ.get('LEVO_FIXTURE_TEST')!='1':raise ValueError('Synthetic catalogue is forbidden in release APK')
assert sum(s['country']=='TR' for s in data['stations'])>=10 and len(data['stations'])>=60
assert any(s['id']=='levo-reference-somafm-groovesalad' for s in data['stations'])
shutil.copy2(catalog,asset/'stations.json')
res=APP/'src/main/res';shutil.copy2(HERE/'radio_icon.xml',res/'drawable/levo_radio_nav.xml')
ids=('levo_radio_nav','levo_radio_back','levo_radio_refresh','levo_radio_logo','levo_radio_current','levo_radio_status','levo_radio_elapsed','levo_radio_prev','levo_radio_play','levo_radio_next','levo_radio_stop','levo_radio_favorite','levo_radio_tr','levo_radio_world','levo_radio_fav','levo_radio_query','levo_radio_edit','levo_radio_reset','levo_radio_hide','levo_radio_catalog_status','levo_radio_list')
(res/'values/levo_radio.xml').write_text('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'+''.join(f' <item type="id" name="{i}"/>\n' for i in ids)+' <string name="levo_radio_nav" translatable="false">AYAZ RADYO</string>\n</resources>\n')
m=APP/'src/main/AndroidManifest.xml'
t=once(m.read_text(),'</application>','''    <activity android:name="me.aap.fermata.levo.radio.RadioActivity"
                android:exported="false" android:label="@string/levo_radio_nav"
                android:theme="@android:style/Theme.Material.NoActionBar"
                android:configChanges="orientation|screenSize|keyboardHidden"/>
        <service android:name="me.aap.fermata.levo.radio.RadioService" android:exported="false"
                android:foregroundServiceType="mediaPlayback">
            <intent-filter><action android:name="androidx.media3.session.MediaSessionService"/></intent-filter>
        </service>
    </application>''')
for permission in ('android.permission.FOREGROUND_SERVICE','android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK'):
    if not re.search(r'android:name\s*=\s*["\']'+re.escape(permission)+r'["\']',t):
        t=once(t,'</manifest>',f'    <uses-permission android:name="{permission}"/>\n</manifest>')
ET.fromstring(t);m.write_text(t)
print('AYAZ RADYO added: native radio menu, catalogue, private activity and Media3 playback service.')
