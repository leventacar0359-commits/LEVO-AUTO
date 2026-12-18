"""Synthetic catalogue fixtures only, not a live Radio Browser availability test."""
import importlib.util,pathlib,sys,json,time
P=pathlib.Path(__file__).parent
spec=importlib.util.spec_from_file_location('radio_fetch',P/'fetch_catalog.py')
m=importlib.util.module_from_spec(spec);spec.loader.exec_module(m)
def make(i,cc):
    return {'stationuuid':f'fixture-{cc}-{i}','name':f'Fixture {cc} Radio {i}','countrycode':cc,'lastcheckok':1,'url_resolved':f'https://radio.example.org/{cc}/{i}','favicon':f'https://radio.example.org/{cc}/{i}.png','codec':'MP3','bitrate':128,'hls':0,'tags':'music'}
tr=[make(i,'TR') for i in range(15)];world=[make(i,'GB') for i in range(60)]
assert m.normalize(tr[0])['country']=='TR'
assert m.normalize(dict(tr[0],lastcheckok=0)) is None
assert m.normalize(dict(tr[0],url_resolved='http://bad.example.org/')) is None
assert m.normalize(dict(tr[0],url_resolved='https://user:pass@radio.example.org/')) is None
assert m.normalize(dict(tr[0],codec='UNKNOWN')) is None
assert m.normalize(dict(tr[0],url_resolved='https://radio.example.org/list.pls')) is None
assert m.normalize(dict(tr[0],url_resolved='https://radio.example.org/live.m3u8',codec='UNKNOWN'))['hls']
assert m.normalize(dict(tr[0],favicon='http://insecure.example.org/logo'))['logo']==''
assert m.normalize(dict(tr[0],url_resolved='https://127.0.0.1/a')) is None
assert m.normalize(dict(tr[0],stationuuid='x y')) is None
assert m.normalize(dict(tr[0],countrycode='')) is None
data=m.combine(tr,world,tr)
assert len(data)==76 and data[0]['id']==m.REFERENCE['id']
try:m.combine([],[]);raise AssertionError('incomplete catalog accepted')
except ValueError:pass
print('PASS: 13 Radio Browser catalogue filter/dedup/minimum-data fixture tests.')
if len(sys.argv)>1:
    p=pathlib.Path(sys.argv[1]);p.parent.mkdir(parents=True,exist_ok=True)
    p.write_text(json.dumps({'updated':int(time.time()*1000),'stations':data,'fixture':True}))
