import re, urllib.parse
PLAYLISTS={'world':'https://iptv-org.github.io/iptv/index.m3u','tr':'https://iptv-org.github.io/iptv/countries/tr.m3u','tur':'https://iptv-org.github.io/iptv/languages/tur.m3u'}
FILES={'world':'index.m3u','tr':'tr.m3u','tur':'tur.m3u'}
def public_url(u):
    try:
        a=urllib.parse.urlsplit(u)
        if a.scheme!='https' or not a.hostname or a.username or a.password or not a.path.lower().endswith(('.m3u8','.mp4')):return ''
        if any(k.lower() in {'token','auth','signature','sig','password','key','access_token'} for k,v in urllib.parse.parse_qsl(a.query)):return ''
        return u
    except ValueError:return ''
def parse_public_m3u(text,allowed):
    if len(text)>12_000_000 or not text.lstrip('\ufeff \r\n').startswith('#EXTM3U'):raise ValueError('Invalid M3U')
    result={}; pending=None
    for raw in text.splitlines():
        l=raw.strip()
        if l.startswith('#EXTINF:'):
            match=re.search(r'tvg-id="([^"]+)"',l,re.I)
            cid=match.group(1).split('@')[0] if match else ''
            quality=re.search(r'\((\d{3,4}p)\)',l,re.I)
            pending=(cid,quality.group(1) if quality else '',not bool(re.search(r'geo.block|\bdrm\b|paywall|subscription|\bpaid\b',l,re.I)))
        elif l.startswith(('#EXTVLCOPT:','#KODIPROP:','#EXTHTTP:')) and pending:
            pending=(pending[0],pending[1],False)
        elif l and not l.startswith('#'):
            if pending and pending[2] and pending[0] in allowed:
                u=public_url(l)
                if u:
                    rows=result.setdefault(pending[0],[])
                    if not any(a[0]==u for a in rows) and len(rows)<5:rows.append([u,pending[1]])
            pending=None
    return result
def combine(sources,allowed):
    result={}
    for text in sources:
        for cid,rows in parse_public_m3u(text,allowed).items():
            out=result.setdefault(cid,[])
            for r in rows:
                if len(out)<5 and not any(x[0]==r[0] for x in out):out.append(r)
    return result
