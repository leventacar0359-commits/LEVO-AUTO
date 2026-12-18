"""Patch the exact pinned v2.0.3 NavBarMediator and base-module resources."""
from pathlib import Path
import re,shutil,sys,xml.etree.ElementTree as ET
BASE=Path(__file__).resolve().parent
F=Path(sys.argv[1]).resolve()
APP=F/'fermata'; nav=APP/'src/main/java/me/aap/fermata/ui/fragment/NavBarMediator.java'
def once(t,old,new):
    if t.count(old)!=1: raise ValueError("Navigation anchor absent or ambiguous: "+old)
    return t.replace(old,new,1)
t=nav.read_text()
entry='me.aap.fermata.levo.navigation.YandexEntry'
t=once(t,'case "menu":','''case "levo_yandex":
                    if ('''+entry+'''.isAllowed(ctx))
                        items.add(create(ctx, R.id.levo_yandex_nav, R.drawable.levo_yandex_nav, R.string.levo_yandex_nav,
                                items.size() < max));
                    continue;
                case "menu":''')
t=once(t,'public void itemSelected(View item, int id, ActivityDelegate a) {','''public void itemSelected(View item, int id, ActivityDelegate a) {
        if (id == R.id.levo_yandex_nav) { '''+entry+'''.open(item.getContext()); return; }''')
t=once(t,'protected boolean extItemSelected(OverlayMenuItem item) {','''protected boolean extItemSelected(OverlayMenuItem item) {
        if (item.getItemId() == R.id.levo_yandex_nav) return '''+entry+'''.open(item.getContext());''')
t=once(t,'public void itemReselected(View item, int id, ActivityDelegate a) {','''public void itemReselected(View item, int id, ActivityDelegate a) {
        if (id == R.id.levo_yandex_nav) { '''+entry+'''.open(item.getContext()); return; }''')
t=once(t,'b.setSelectionHandler(this);','''b.setSelectionHandler(this);
            if (!a.isCarActivity() && '''+entry+'''.isAllowed(a.getContext()))
                b.addItem(R.id.levo_yandex_nav, R.drawable.levo_yandex_nav, R.string.levo_yandex_nav);''')
t=once(t,'int itemId = item.getItemId();','''int itemId = item.getItemId();
        if (itemId == R.id.levo_yandex_nav) return '''+entry+'''.open(item.getContext());''')
t=once(t,'names.add("folders");','''names.add("folders");
        if ('''+entry+'''.isAllowed(nb.getContext())) names.add("levo_yandex");
        else names.remove("levo_yandex");''')
t=once(t,'else if (id == R.id.menu) return "menu";','''else if (id == R.id.levo_yandex_nav) return "levo_yandex";
        else if (id == R.id.menu) return "menu";''')
nav.write_text(t)
src=APP/'src/main/java/me/aap/fermata/levo/navigation';src.mkdir(parents=True,exist_ok=True)
for name in ('YandexEntry.java','YandexLinks.java','NavigationActivity.java'):
    shutil.copy2(BASE/name,src/name)
res=APP/'src/main/res'
shutil.copy2(BASE/'yandex_nav_icon.xml',res/'drawable/levo_yandex_nav.xml')
ids=('levo_yandex_nav','levo_nav_back','levo_nav_open','levo_nav_traffic','levo_nav_query','levo_nav_search','levo_nav_home','levo_nav_work','levo_nav_edit','levo_nav_route','levo_nav_from','levo_nav_to')
(res/'values/levo_navigation.xml').write_text('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'+''.join(f' <item type="id" name="{i}"/>\n' for i in ids)+' <string name="levo_yandex_nav" translatable="false">Yandex Maps</string>\n</resources>\n')
m=APP/'src/main/AndroidManifest.xml';t=m.read_text()
t=once(t,'</application>','''    <activity android:name="me.aap.fermata.levo.navigation.NavigationActivity"
                android:exported="false" android:label="@string/levo_yandex_nav"
                android:theme="@android:style/Theme.Material.NoActionBar" android:excludeFromRecents="true"/>
    </application>''')
ET.fromstring(t);m.write_text(t)
print('Yandex Maps integrated in the pinned main navigation bar and overflow menu.')
