"""Integrate standards-compliant YouTube screen after the V1.2 navigation patch."""
from pathlib import Path
import sys,shutil,xml.etree.ElementTree as ET
HERE=Path(__file__).resolve().parent
APP=Path(sys.argv[1]).resolve()/'fermata'
nav=APP/'src/main/java/me/aap/fermata/ui/fragment/NavBarMediator.java'
def once(s,a,b):
    if s.count(a)!=1:raise ValueError("YouTube anchor absent/ambiguous: "+a)
    return s.replace(a,b,1)
s=nav.read_text(); entry='me.aap.fermata.levo.youtube.YouTubeEntry'
s=once(s,'case "levo_yandex":','''case "levo_youtube":
                    if ('''+entry+'''.isAllowed(ctx))
                        items.add(create(ctx, R.id.levo_youtube_nav, R.drawable.levo_youtube_nav, R.string.levo_youtube_nav,
                                items.size() < max));
                    continue;
                case "levo_yandex":''')
# Do not duplicate the stock YouTube icon. The existing GPL source remains intact.
s=once(s,'FermataAddon a = amgr.getAddon(name);','''FermataAddon a = amgr.getAddon(name);
            if (a != null && a.getAddonId() == R.id.youtube_fragment) continue;''')
s=once(s,'public void itemSelected(View item, int id, ActivityDelegate a) {','''public void itemSelected(View item, int id, ActivityDelegate a) {
        if (id == R.id.levo_youtube_nav) { '''+entry+'''.open(item.getContext()); return; }''')
s=once(s,'protected boolean extItemSelected(OverlayMenuItem item) {','''protected boolean extItemSelected(OverlayMenuItem item) {
        if (item.getItemId() == R.id.levo_youtube_nav) return '''+entry+'''.open(item.getContext());''')
s=once(s,'public void itemReselected(View item, int id, ActivityDelegate a) {','''public void itemReselected(View item, int id, ActivityDelegate a) {
        if (id == R.id.levo_youtube_nav) { '''+entry+'''.open(item.getContext()); return; }''')
s=once(s,'b.setSelectionHandler(this);','''b.setSelectionHandler(this);
            if (!a.isCarActivity() && '''+entry+'''.isAllowed(a.getContext()))
                b.addItem(R.id.levo_youtube_nav, R.drawable.levo_youtube_nav, R.string.levo_youtube_nav);''')
s=once(s,'int itemId = item.getItemId();','''int itemId = item.getItemId();
        if (itemId == R.id.levo_youtube_nav) return '''+entry+'''.open(item.getContext());''')
s=once(s,'names.add("folders");','''names.add("folders");
        names.remove("me.aap.fermata.addon.web.yt.YoutubeAddon");
        if ('''+entry+'''.isAllowed(nb.getContext())) names.add("levo_youtube");
        else names.remove("levo_youtube");''')
s=once(s,'if (a instanceof FermataFragmentAddon) names.add(ai.className);','''if (a instanceof FermataFragmentAddon && a.getAddonId() != R.id.youtube_fragment) names.add(ai.className);''')
s=once(s,'else if (id == R.id.levo_yandex_nav) return "levo_yandex";','''else if (id == R.id.levo_youtube_nav) return "levo_youtube";
        else if (id == R.id.levo_yandex_nav) return "levo_yandex";''')
nav.write_text(s)
dst=APP/'src/main/java/me/aap/fermata/levo/youtube';dst.mkdir(parents=True,exist_ok=True)
for n in ('YouTubeLinks.java','YouTubeEntry.java','YouTubeActivity.java'):shutil.copy2(HERE/n,dst/n)
asset=APP/'src/main/assets/levo_youtube';asset.mkdir(parents=True,exist_ok=True);shutil.copy2(HERE/'player.html',asset/'player.html')
res=APP/'src/main/res';shutil.copy2(HERE/'youtube_icon.xml',res/'drawable/levo_youtube_nav.xml')
ids=('levo_youtube_nav','levo_yt_back','levo_yt_open','levo_yt_query','levo_yt_search','levo_yt_link','levo_yt_play','levo_yt_player_back','levo_yt_external','levo_yt_webview')
(res/'values/levo_youtube.xml').write_text('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'+''.join(f' <item type="id" name="{i}"/>\n' for i in ids)+' <string name="levo_youtube_nav" translatable="false">YouTube</string>\n</resources>\n')
m=APP/'src/main/AndroidManifest.xml'
t=once(m.read_text(),'</application>','''    <activity android:name="me.aap.fermata.levo.youtube.YouTubeActivity"
                android:exported="false" android:launchMode="singleTop" android:label="@string/levo_youtube_nav"
                android:theme="@android:style/Theme.Material.NoActionBar" android:excludeFromRecents="true"
                android:configChanges="orientation|screenSize|keyboardHidden"/>
    </application>''')
ET.fromstring(t);m.write_text(t)
print('YouTube official player integrated in main navigation and overflow; legacy icon replaced, car/mirror guard intact.')
