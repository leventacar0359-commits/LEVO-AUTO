"""Apply the AYAZ EDA TV integration to the pinned Fermata tree, fail closed on drift."""
from pathlib import Path
import sys, shutil, re, xml.etree.ElementTree as ET
from xml.sax.saxutils import escape

BASE=Path(__file__).resolve().parent
AYAZ=BASE/'ayaz'
F=Path(sys.argv[1]).resolve()
APP=F/'fermata'
TV=F/'modules/tv/src/main/java/me/aap/fermata/addon/tv/TvFragment.java'
if not TV.is_file(): raise SystemExit("Expected Fermata TV module not found")
def once(text, old, new):
    if text.count(old)!=1:raise ValueError("Upstream anchor missing or ambiguous: "+old[:100])
    return text.replace(old,new,1)

# Same-package private activity on the normal Android UI; never addressed from car UI.
src=APP/'src/main/java/me/aap/fermata/ayaz'
src.mkdir(parents=True,exist_ok=True)
for name in ('AyazActivity.java','AyazEntry.java'):
    shutil.copy2(AYAZ/name,src/name)
assets=APP/'src/main/assets/levo_ayaz';assets.mkdir(parents=True,exist_ok=True)
html=BASE/'generated/AyazEda-TV.html'
if not html.is_file() or html.stat().st_size<10000:raise ValueError("Missing generated TV assets")
shutil.copy2(html,assets/'index.html')
for lic in ('Apache-2.0.txt','IPTV-ORG-LICENSE.txt','hls-license'):
    shutil.copy2(AYAZ/lic,assets/lic)
res=APP/'src/main/res'
shutil.copy2(AYAZ/'ayaz_logo.xml',res/'drawable/ayaz_tv_logo.xml')
(res/'values/levo_ayaz.xml').write_text('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n <item type="id" name="levo_ayaz_tv"/>\n <string name="levo_ayaz_tv" translatable="false">AYAZ EDA TV</string>\n</resources>\n')
# TV menu item + reselection opens the actual native activity; untouched in projection.
s=TV.read_text()
s=once(s,'public void navBarItemReselected(int itemId) {','''public void navBarItemReselected(int itemId) {
        // LEVO: reselect TV at its root to open the integrated AYAZ EDA activity.
        if (isRootItem() && me.aap.fermata.ayaz.AyazEntry.open(getContext())) return;''')
s=once(s,'super.contributeToNavBarMenu(builder);','''super.contributeToNavBarMenu(builder);
        if (me.aap.fermata.ayaz.AyazEntry.isAllowed(getContext())) {
            builder.addItem(me.aap.fermata.R.id.levo_ayaz_tv,
                    me.aap.fermata.R.drawable.ayaz_tv_logo,
                    me.aap.fermata.R.string.levo_ayaz_tv)
                    .setHandler(item -> me.aap.fermata.ayaz.AyazEntry.open(getContext()));
        }''')
TV.write_text(s)

# Add a private activity and minimal permissions without reserializing upstream manifests.
m=APP/'src/main/AndroidManifest.xml'; t=m.read_text()
assert '</application>' in t and '<manifest' in t
t=once(t,'</application>','''    <activity android:name="me.aap.fermata.ayaz.AyazActivity"
                android:exported="false"
                android:label="@string/levo_ayaz_tv"
                android:theme="@android:style/Theme.Material.NoActionBar"
                android:configChanges="orientation|screenSize|keyboardHidden"
                android:excludeFromRecents="true" />
    </application>''')
for permission in ('android.permission.INTERNET','android.permission.MODIFY_AUDIO_SETTINGS','android.permission.RECORD_AUDIO'):
    if not re.search(r'android:name\s*=\s*["\']'+re.escape(permission)+r'["\']',t):
        t=once(t,'</manifest>',f'    <uses-permission android:name="{permission}"/>\n</manifest>')
if 'android.speech.RecognitionService' not in t:
    q='<intent><action android:name="android.speech.RecognitionService"/></intent>'
    if '</queries>' in t:t=once(t,'</queries>',q+'</queries>')
    else:t=once(t,'</manifest>','<queries>'+q+'</queries>\n</manifest>')
ET.fromstring(t);m.write_text(t)
g=APP/'build.gradle';t=g.read_text()
if 'LEVO AYAZ' in t:raise RuntimeError('Already patched')
# Base module owns the private activity. Match Fermata's own Media3 version if declared.
catalog=next(iter((F/'gradle').rglob('*.toml')),None)
media='1.6.1'
if catalog:
    import tomllib
    versions=tomllib.loads(catalog.read_text()).get('versions',{})
    for key in ('media3','androidxMedia3','androidxMedia3Version','exoPlayer','exoplayer'):
        value=versions.get(key)
        if isinstance(value,str) and re.fullmatch(r'1\.\d+\.\d+(?:[-.][\w.]+)?',value):
            media=value;break
t+=f'''
// LEVO AYAZ EDA TV native engine + safe origin bridge
dependencies {{
    implementation 'androidx.webkit:webkit:1.12.1'
    implementation 'androidx.media3:media3-exoplayer:{media}'
    implementation 'androidx.media3:media3-exoplayer-hls:{media}'
    implementation 'androidx.media3:media3-ui:{media}'
    implementation 'androidx.media3:media3-session:{media}'
}}
'''
g.write_text(t)

# Distinguish upstream installer labels (localized TV labels retain original wording).
for file in (res/'values').glob('strings.xml'):
    t=file.read_text()
    for name,value in [('app_name_auto_release','LEVO Fermata'),('app_name_mobile_release','LEVO Fermata'),
                       ('media_service_name_auto_release','LEVO Media'),('mirror_service_name_release','LEVO Mirror')]:
        t=re.sub(r'(<string\s+name="'+name+r'"[^>]*>).*?(</string>)',lambda m:m[1]+escape(value)+m[2],t,flags=re.S)
    file.write_text(t)
print("AYAZ integrated in",TV,"with Media3",media)

# Separate, versioned navigation overlay.
import subprocess
subprocess.run([sys.executable,str(BASE/"navigation/patch_navigation.py"),str(F)],check=True)

# Separate official YouTube player overlay; no upstream signed APK replacement.
subprocess.run([sys.executable,str(BASE/"youtube/patch_youtube.py"),str(F)],check=True)

# Independent internet-radio module.
subprocess.run([sys.executable,str(BASE/"radio/patch_radio.py"),str(F)],check=True)

# Local music centre, independent from internet radio and other media modules.
subprocess.run([sys.executable,str(BASE/"music/patch_music.py"),str(F)],check=True)
