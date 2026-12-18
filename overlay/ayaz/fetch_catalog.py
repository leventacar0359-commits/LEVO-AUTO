from pathlib import Path
import urllib.request,concurrent.futures,json,datetime,time
from playlist_catalog import PLAYLISTS,FILES
p=Path(__file__).parent
def read(url,limit):
 for i in range(3):
  try:
   with urllib.request.urlopen(url,timeout=75) as r:raw=r.read(limit+1)
   if len(raw)>limit:raise ValueError('Boyut siniri')
   return raw
  except Exception:
   if i==2:raise
   time.sleep(2**i)
def get(k):
 raw=read('https://iptv-org.github.io/api/'+k+'.json',30_000_000)
 d=json.loads(raw)
 if not isinstance(d,list) or not d:raise ValueError('Bos katalog '+k)
 (p/(k+'.json')).write_bytes(raw);print(k,len(d),flush=True)
def get_playlist(k):
 raw=read(PLAYLISTS[k],12_000_000)
 if not raw.lstrip(b'\xef\xbb\xbf \r\n').startswith(b'#EXTM3U'):raise ValueError('Gecersiz M3U '+k)
 (p/FILES[k]).write_bytes(raw);print('M3U',k,len(raw),flush=True)
with concurrent.futures.ThreadPoolExecutor(max_workers=6) as ex:
 futures=[ex.submit(get,k) for k in ['channels','feeds','logos']]+[ex.submit(get_playlist,k) for k in PLAYLISTS]
 for f in futures:f.result()
(p/'snapshot-date.txt').write_text(datetime.date.today().isoformat())
