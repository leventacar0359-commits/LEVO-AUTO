from pathlib import Path
import json,urllib.parse,datetime
from playlist_catalog import FILES,combine
p=Path(__file__).parent;out=p.parent/'generated';out.mkdir(parents=True,exist_ok=True)
def j(n): return json.loads((p/(n+'.json')).read_text())
def https(s):
 try:
  u=urllib.parse.urlparse(s or '')
  if u.scheme=='https' and u.hostname and not u.username and not u.password:return s
 except:pass
 return ''
ch,feeds,logos=j('channels'),j('feeds'),j('logos')
tur={x['channel'] for x in feeds if 'tur' in x.get('languages',[])}
lm={}
for l in logos:
 u=https(l.get('url'))
 if not u or l.get('in_use') is False:continue
 v=(0 if l.get('feed') else 10)+(10 if l.get('in_use') else 0)+(3 if 'horizontal' in l.get('tags',[]) else 0)
 if l['channel'] not in lm or v>lm[l['channel']][0]:lm[l['channel']]=(v,u)
live={
 'KanalD.tr':'https://www.kanald.com.tr/canli-yayin/',
 'ShowTV.tr':'https://www.showtv.com.tr/canli-yayin/',
 'ATV.tr':'https://www.atv.com.tr/canli-yayin',
 'TRTHaber.tr':'https://www.trthaber.com/canli-yayin-izle/trt-haber/',
 'IlkeTV.tr':'https://ilketv.com.tr/canli-yayin/',
}
approved=json.loads((p/'approved.json').read_text()) if (p/'approved.json').exists() else []
for a in approved:live[a['id']]=a['source']
rows=[[c['id'],c['name'],c['country'],c.get('categories') or ['other'],int(c['country']=='TR' or c['id'] in tur),lm.get(c['id'],(0,''))[1],live.get(c['id']) or https(c.get('website'))] for c in ch if c.get('id') and c.get('name') and not c.get('is_nsfw') and not c.get('closed')]
data={'date':(p/'snapshot-date.txt').read_text().strip() if (p/'snapshot-date.txt').exists() else datetime.date.today().isoformat(),'channels':rows,'approved':approved}
data['streams']=combine([(p/FILES[k]).read_text() for k in ('tr','tur','world')],{r[0] for r in rows})
data['youtube']={}
data['playlistDate']=data['date']
data['playlistSources']=['https://iptv-org.github.io/iptv/countries/tr.m3u','https://iptv-org.github.io/iptv/languages/tur.m3u','https://iptv-org.github.io/iptv/index.m3u']
assert len(data['streams'])>100
live_ids=set(data['streams'])|{a['id'] for a in approved}
print('IPTV candidate channels',sum(r[0] in live_ids for r in rows),'TR/Turkish',sum(r[4] and r[0] in live_ids for r in rows),'public M3U addresses',sum(map(len,data['streams'].values())))
t=(p/'index.template.html').read_text()
license_text=(p/'Apache-2.0.txt').read_text()+'\n'+(p/'hls-license').read_text() if (p/'Apache-2.0.txt').exists() else (p/'hls-license').read_text()
hls='/*\n'+license_text.replace('*/','* /')+'\n*/\n'+(p/'hls.min.js').read_text().replace('//# sourceMappingURL=hls.min.js.map','')
t=t.replace('__CATALOG__',json.dumps(data,ensure_ascii=False,separators=(',',':')).replace('<','\\u003c')).replace('__HLS__',hls)
if (p/'IPTV-ORG-LICENSE.txt').exists():t+='\n<!-- iptv-org database license:\n'+(p/'IPTV-ORG-LICENSE.txt').read_text().replace('--','- -')+'\n-->\n'
(out/'AyazEda-TV.html').write_text(t)
print('records',len(rows),'TR/Turkish',sum(a[4] for a in rows),'countries',len({a[2] for a in rows}),'logo URLs',sum(bool(a[5]) for a in rows),'official candidates',len(approved))
(p/'stats.json').write_text(json.dumps({'catalog':len(rows),'tr':sum(a[4] for a in rows),'countries':len({a[2] for a in rows}),'logos':sum(bool(a[5]) for a in rows),'approved':approved,'iptv_candidate_channels':sum(r[0] in live_ids for r in rows),'iptv_tr_candidate_channels':sum(r[4] and r[0] in live_ids for r in rows),'iptv_addresses':sum(map(len,data['streams'].values()))},ensure_ascii=False,indent=2))
