"""Fetch open Radio Browser catalogue over TLS; no audio is copied or redistributed."""
import json, time, socket, urllib.request, urllib.parse, pathlib, sys, re, ipaddress
MIRRORS=['de1.api.radio-browser.info','nl1.api.radio-browser.info']
API_QUERY='order=votes&reverse=true&hidebroken=true&is_https=true'
REFERENCE={
 'id':'levo-reference-somafm-groovesalad','name':'SomaFM · Groove Salad',
 'country':'US','tags':'ambient, downtempo','url':'https://ice5.somafm.com/groovesalad-128-mp3',
 'logo':'https://somafm.com/img3/groovesalad-400.jpg','codec':'MP3','bitrate':128,'hls':False,
 'alternate':'https://ice4.somafm.com/groovesalad-128-mp3',
}
def https(value):
    if not isinstance(value,str) or len(value)>2048 or any(ord(c)<32 for c in value): return ''
    try:
        u=urllib.parse.urlsplit(value.strip());h=(u.hostname or '').lower().rstrip('.')
        if u.scheme.lower()!='https' or not h or '.' not in h or u.username or u.password or h.endswith(('.local','.localhost','.internal','.lan')):return ''
        try:
            ipaddress.ip_address(h);return ''
        except ValueError:pass
        return value.strip()
    except ValueError:return ''
def normalize(x):
    try:
        ident=str(x.get('stationuuid',''));name=' '.join(str(x.get('name','')).split())[:180]
        country=str(x.get('countrycode','')).upper()
        if not re.fullmatch(r'[a-zA-Z0-9_-]{1,96}',ident) or not name or not re.fullmatch('[A-Z]{2}',country) or int(x.get('lastcheckok',0))!=1:return None
        url=https(x.get('url_resolved')) or https(x.get('url'))
        if not url:return None
        codec=str(x.get('codec','')).upper()[:30];hls=int(x.get('hls',0))==1 or urllib.parse.urlsplit(url).path.lower().endswith('.m3u8')
        if not hls and codec not in ('MP3','AAC','AAC+','AAC-HE','HE-AAC','OGG','VORBIS','OPUS','FLAC','MPEG'):return None
        if not hls and urllib.parse.urlsplit(url).path.lower().endswith(('.pls','.m3u','.asx','.xspf')):return None
        return dict(id=ident,name=name,country=country,tags=str(x.get('tags',''))[:350],url=url,logo=https(x.get('favicon')),codec=codec,bitrate=max(0,min(2000,int(x.get('bitrate',0)))),hls=hls,alternate='')
    except (TypeError,ValueError):return None
def combine(*groups):
    result=[REFERENCE];ids={REFERENCE['id']};urls={REFERENCE['url'],REFERENCE['alternate']}
    for group in groups:
        for item in group:
            r=normalize(item)
            if r and r['id'] not in ids and r['url'] not in urls:
                ids.add(r['id']);urls.add(r['url']);result.append(r)
    # Require meaningful radio data and actual logo candidates, not a silent fake fallback.
    tr=sum(x['country']=='TR' for x in result);world=len(result)-tr;logos=sum(bool(x['logo']) for x in result)
    if tr<10 or world<50 or logos<20:raise ValueError(f'Insufficient catalogue: TR={tr}, world={world}, logos={logos}')
    return result
def mirrors():
    names=[]
    try:
        for x in socket.getaddrinfo('all.api.radio-browser.info',443,type=socket.SOCK_STREAM):
            try:
                h=socket.gethostbyaddr(x[4][0])[0].rstrip('.')
                if re.fullmatch(r'[a-z0-9-]+\.api\.radio-browser\.info',h) and h not in names:names.append(h)
            except OSError:pass
    except OSError:pass
    return list(dict.fromkeys(names+MIRRORS))[:8]
def fetch(host,query):
    url='https://'+host+'/json/stations/search?'+query
    req=urllib.request.Request(url,headers={'User-Agent':'LEVO-Fermata-Radio/1.4 (personal radio directory)','Accept':'application/json'})
    with urllib.request.urlopen(req,timeout=25) as r:
        if not https(r.url) or not urllib.parse.urlsplit(r.url).hostname.endswith('.api.radio-browser.info'):raise ValueError('Unexpected redirect')
        raw=r.read(12_000_001)
        if len(raw)>12_000_000:raise ValueError('Response too large')
    data=json.loads(raw)
    if not isinstance(data,list):raise ValueError('Expected list')
    return data
def main():
    out=pathlib.Path(sys.argv[1])
    for server in mirrors():
        try:
            tr=fetch(server,API_QUERY+'&countrycode=TR&limit=1200')
            world=fetch(server,API_QUERY+'&limit=3000')
            data=combine(tr,world)
            out.parent.mkdir(parents=True,exist_ok=True)
            out.write_text(json.dumps({'updated':int(time.time()*1000),'stations':data},ensure_ascii=False,separators=(',',':')))
            print('Radio catalogue',server,'TR',sum(x['country']=='TR' for x in data),'world',sum(x['country']!='TR' for x in data),'logos',sum(bool(x['logo']) for x in data),'total',len(data))
            return
        except Exception as e:print(server,'catalogue unavailable:',type(e).__name__,str(e)[:160],file=sys.stderr)
    raise SystemExit('All Radio Browser mirrors failed; release build stopped instead of using fake channels.')
if __name__=='__main__':main()
