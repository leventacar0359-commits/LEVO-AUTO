from html.parser import HTMLParser
from pathlib import Path
import json,sys,subprocess,tempfile
class Check(HTMLParser):
    def __init__(self):super().__init__();self.ids=set();self.scripts=[];self.current=None
    def handle_starttag(self,tag,attrs):
        a=dict(attrs)
        if 'id' in a:
            assert a['id'] not in self.ids, a['id']
            self.ids.add(a['id'])
        if tag=='script':self.current=''
    def handle_data(self,t):
        if self.current is not None:self.current+=t
    def handle_endtag(self,tag):
        if tag=='script' and self.current is not None:
            self.scripts.append(self.current);self.current=None
p=Check();p.feed(Path(sys.argv[1]).read_text())
assert len(p.scripts)==3
assert {'catalog-data','multi','multiGrid','rail','gesture','returnFermata','trTab','worldTab'}<=p.ids
data=json.loads(p.scripts[0]); ids={r[0] for r in data['channels']}
assert len(ids)==len(data['channels']) and len(ids)>100 and any(r[4] for r in data['channels'])
assert len(data['streams'])>100 and set(data['streams'])<=ids
assert not data.get('youtube') and all(0<len(rows)<=5 and all(x[0].startswith('https://') for x in rows) for rows in data['streams'].values())
assert 'c.youtube=null;' in p.scripts[2] and "d.youtubeOnly=false;" in p.scripts[2]
for s in p.scripts[1:]:
    with tempfile.NamedTemporaryFile(suffix='.js',mode='w') as f:
        f.write(s);f.flush();subprocess.run(['node','--check',f.name],check=True)
print('PASS:',len(ids),'catalogue channels;',len(data['streams']),'IPTV candidate groups; HTML IDs, JSON and JS syntax; no YouTube source mappings.')
