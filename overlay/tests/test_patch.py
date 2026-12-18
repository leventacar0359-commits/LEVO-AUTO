"""Fixture of exact two upstream hooks; checks manifest, sources and patch drift."""
import pathlib,tempfile,subprocess,sys,os,xml.etree.ElementTree as ET
P=pathlib.Path(__file__).resolve().parents[1]
with tempfile.TemporaryDirectory() as d:
    f=pathlib.Path(d)
    tv=f/'modules/tv/src/main/java/me/aap/fermata/addon/tv/TvFragment.java';tv.parent.mkdir(parents=True)
    tv.write_text('''package me.aap.fermata.addon.tv;
public class TvFragment extends MediaLibFragment {
  public void navBarItemReselected(int itemId) {
      getAdapter().setParent(getRootItem());
  }
  public void contributeToNavBarMenu(OverlayMenu.Builder builder) {
      super.contributeToNavBarMenu(builder);
      if (isRootItem()) return;
  }
}''')
    nav=f/'fermata/src/main/java/me/aap/fermata/ui/fragment/NavBarMediator.java'
    nav.parent.mkdir(parents=True)
    nav.write_text('''package me.aap.fermata.ui.fragment;
class NavBarMediator {
void getItems() { for (String name : names) {switch(name) {case "menu": break;} FermataAddon a = amgr.getAddon(name);} }
public void itemSelected(View item, int id, ActivityDelegate a) {}
protected boolean extItemSelected(OverlayMenuItem item) {return false;}
public void itemReselected(View item, int id, ActivityDelegate a) {}
void showMenu() {b.setSelectionHandler(this);}
boolean menuItemSelected(OverlayMenuItem item) {int itemId = item.getItemId();return false;}
void getLayout() {names.add("folders"); if (a instanceof FermataFragmentAddon) names.add(ai.className);}
String idToName(int id) {if(id==0)return "";else if (id == R.id.menu) return "menu";return "";}
}
''')
    app=f/'fermata';(app/'src/main/res/values').mkdir(parents=True);(app/'src/main/res/drawable').mkdir()
    (app/'build.gradle').write_text('android {}\ndependencies {}\n')
    (app/'src/main/AndroidManifest.xml').write_text('<manifest xmlns:android="http://schemas.android.com/apk/res/android"><application><activity android:name=".MainActivity" /></application></manifest>')
    (app/'src/main/res/values/strings.xml').write_text('<resources><string name="app_name_auto_release" translatable="false">Fermata Auto</string></resources>')
    subprocess.run([sys.executable,str(P/'prepare.py'),str(f)],check=True,env={**os.environ,'LEVO_FIXTURE_TEST':'1'})
    s=tv.read_text()
    assert s.count('AyazEntry.open(getContext())')==2 and 'AyazEntry.isAllowed(getContext())' in s
    assert 'getAdapter().setParent(getRootItem())' in s and 'if (isRootItem()) return;' in s
    m=ET.parse(app/'src/main/AndroidManifest.xml'); ns='{http://schemas.android.com/apk/res/android}'
    a=m.find('./application/activity[@'+ns+'name="me.aap.fermata.ayaz.AyazActivity"]')
    assert a is not None and a.get(ns+'exported')=='false'
    assert m.find('./application/activity[@'+ns+'name=".MainActivity"]') is not None
    assert (app/'src/main/assets/levo_ayaz/index.html').is_file()
    assert nav.read_text().count('YandexEntry.open(')==4
    assert 'YandexEntry.isAllowed(nb.getContext())' in nav.read_text()
    n=m.find('./application/activity[@'+ns+'name="me.aap.fermata.levo.navigation.NavigationActivity"]')
    assert n is not None and n.get(ns+'exported')=='false'
    assert (app/'src/main/java/me/aap/fermata/levo/navigation/YandexLinks.java').is_file()
    assert ET.parse(app/'src/main/res/values/levo_navigation.xml').getroot().tag=='resources'
    assert nav.read_text().count('YouTubeEntry.open(')==4
    assert 'YouTubeEntry.isAllowed(nb.getContext())' in nav.read_text()
    y=m.find('./application/activity[@'+ns+'name="me.aap.fermata.levo.youtube.YouTubeActivity"]')
    assert y is not None and y.get(ns+'exported')=='false'
    assert (app/'src/main/assets/levo_youtube/player.html').is_file()
    assert (app/'src/main/java/me/aap/fermata/levo/youtube/YouTubeLinks.java').is_file()
    assert ET.parse(app/'src/main/res/values/levo_youtube.xml').getroot().tag=='resources'
    assert 'a.getAddonId() == R.id.youtube_fragment' in nav.read_text()
    assert nav.read_text().count('RadioEntry.open(')==4
    assert 'RadioEntry.isAllowed(nb.getContext())' in nav.read_text()
    r=m.find('./application/activity[@'+ns+'name="me.aap.fermata.levo.radio.RadioActivity"]')
    assert r is not None and r.get(ns+'exported')=='false'
    service=m.find('./application/service[@'+ns+'name="me.aap.fermata.levo.radio.RadioService"]')
    assert service is not None and service.get(ns+'exported')=='false' and service.get(ns+'foregroundServiceType')=='mediaPlayback'
    assert (app/'src/main/assets/levo_radio/stations.json').is_file()
    assert 'androidx.media3:media3-session:' in (app/'build.gradle').read_text()
    assert ET.parse(app/'src/main/res/values/levo_radio.xml').getroot().tag=='resources'
    assert 'androidx.media3:media3-exoplayer-hls:' in (app/'build.gradle').read_text()
    assert ET.parse(app/'src/main/res/values/levo_ayaz.xml').getroot().tag=='resources'
    assert nav.read_text().count('MusicEntry.open(')==4
    assert 'MusicEntry.isAllowed(nb.getContext())' in nav.read_text()
    a=m.find('./application/activity[@'+ns+'name="me.aap.fermata.levo.music.MusicActivity"]')
    assert a is not None and a.get(ns+'exported')=='false'
    a=m.find('./application/service[@'+ns+'name="me.aap.fermata.levo.music.MusicService"]')
    assert a is not None and a.get(ns+'exported')=='false' and a.get(ns+'foregroundServiceType')=='mediaPlayback'
    a=m.find('./application/service[@'+ns+'name="me.aap.fermata.levo.music.MusicAccessService"]')
    assert a is not None and a.get(ns+'permission')=='android.permission.BIND_NOTIFICATION_LISTENER_SERVICE'
    cockpit=m.find('./application/activity[@'+ns+'name="me.aap.fermata.levo.music.CockpitActivity"]')
    assert cockpit is not None and cockpit.get(ns+'exported')=='true'
    categories={node.get(ns+'name') for node in cockpit.findall('./intent-filter/category')}
    actions={node.get(ns+'name') for node in cockpit.findall('./intent-filter/action')}
    assert 'android.intent.category.LAUNCHER' in categories
    assert 'android.intent.action.MAIN' in actions
    permissions={node.get(ns+'name') for node in m.findall('./uses-permission')}
    assert 'android.permission.ACCESS_FINE_LOCATION' in permissions
    assert 'android.permission.ACCESS_COARSE_LOCATION' in permissions
    assert (app/'src/main/java/me/aap/fermata/levo/music/CockpitActivity.java').is_file()
    cockpit_source=(app/'src/main/java/me/aap/fermata/levo/music/CockpitActivity.java').read_text()
    assert 'ContextCompat.checkSelfPermission' in cockpit_source
    assert '@SuppressLint("MissingPermission")' not in cockpit_source
    assert m.find('./queries/intent/action[@'+ns+'name="android.media.browse.MediaBrowserService"]') is not None
    assert m.find('./uses-permission[@'+ns+'name="android.permission.QUERY_ALL_PACKAGES"]') is None
    assert ET.parse(app/'src/main/res/values/levo_music.xml').getroot().tag=='resources'
    assert (app/'src/main/java/me/aap/fermata/levo/music/EqProcessor.java').is_file()
    assert subprocess.run([sys.executable,str(P/'prepare.py'),str(f)],capture_output=True).returncode!=0
    print('PASS: exact TV anchor fixture, private activity, menu, resource, HTML, dependency, permission and reapplication checks.')
