"""Create original synthetic tone and artwork ONLY for instrumentation APK."""
import pathlib,sys,struct,zlib,subprocess,wave,math
d=pathlib.Path(sys.argv[1]);d.mkdir(parents=True,exist_ok=True)
def chunk(t,b):return struct.pack('>I',len(b))+t+b+struct.pack('>I',zlib.crc32(t+b)&0xffffffff)
n=96
rows=b''.join(b'\0'+b''.join(bytes((35+int(x*120/n),50+int(y*140/n),180)) for x in range(n)) for y in range(n))
png=b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',n,n,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(rows))+chunk(b'IEND',b'')
(d/'cover.png').write_bytes(png)
wav=d.parent/'tone.wav'
with wave.open(str(wav),'wb') as w:
    rate=44100;w.setnchannels(1);w.setsampwidth(2);w.setframerate(rate)
    buf=bytearray()
    for i in range(rate*90):
        t=i/rate;v=int(7000*math.sin(2*math.pi*125*t)+3000*math.sin(2*math.pi*1000*t));buf+=struct.pack('<h',v)
    w.writeframes(buf)
subprocess.run(['ffmpeg','-hide_banner','-loglevel','error','-y','-i',str(wav),'-i',str(d/'cover.png'),'-map','0:a','-map','1:v','-c:a','libmp3lame','-b:a','128k','-c:v','png','-id3v2_version','3','-metadata','title=LEVO DSP Test','-metadata','artist=LEVO Test Artist','-metadata','album=LEVO Test Album','-metadata:s:v','title=Album cover','-metadata:s:v','comment=Cover (front)',str(d/'tone.mp3')],check=True)
wav.unlink()
assert (d/'tone.mp3').stat().st_size>100000
