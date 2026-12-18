package me.aap.fermata.levo.radio;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;
import android.widget.TextView;
import android.view.View;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;

final class LogoLoader {
    private final ThreadPoolExecutor executor=new ThreadPoolExecutor(4,4,10,TimeUnit.SECONDS,new ArrayBlockingQueue<>(120),new ThreadPoolExecutor.DiscardPolicy());
    private final Handler main=new Handler(Looper.getMainLooper());
    private final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>(12*1024*1024){@Override protected int sizeOf(String k,Bitmap b){return b.getByteCount();}};
    private volatile boolean closed;
    void load(RadioStation r,ImageView img,TextView fallback){
        String key=r.id+"|"+r.logo;img.setTag(key);img.setImageDrawable(null);img.setVisibility(View.INVISIBLE);fallback.setVisibility(View.VISIBLE);
        fallback.setText(r.name.substring(0,Math.min(2,r.name.length())).toUpperCase(java.util.Locale.forLanguageTag("tr-TR")));
        if(r.logo.isEmpty()||closed)return;
        Bitmap old=cache.get(r.logo);if(old!=null){apply(key,old,img,fallback);return;}
        executor.execute(()->{try{
            Bitmap bmp=fetch(r.logo);if(bmp==null||closed)return;cache.put(r.logo,bmp);main.post(()->apply(key,bmp,img,fallback));
        }catch(Exception ignore){}});
    }
    private void apply(String key,Bitmap bmp,ImageView img,TextView fallback){
        if(!closed&&key.equals(img.getTag())){img.setImageBitmap(bmp);img.setVisibility(View.VISIBLE);fallback.setVisibility(View.INVISIBLE);img.setTag("loaded:"+key);}
    }
    private Bitmap fetch(String raw)throws Exception{
        String url=raw;
        for(int hop=0;hop<4;hop++){
            if(RadioStation.https(url).isEmpty())return null;
            URL u=new URL(url);
            for(InetAddress ip:InetAddress.getAllByName(u.getHost()))if(ip.isAnyLocalAddress()||ip.isLoopbackAddress()||ip.isLinkLocalAddress()||ip.isSiteLocalAddress()||ip.isMulticastAddress())return null;
            HttpURLConnection c=(HttpURLConnection)u.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(6500);c.setReadTimeout(8500);c.setRequestProperty("User-Agent","LEVO-Fermata-Radio/1.4");
            try{
                int code=c.getResponseCode();if(code>=300&&code<400){String loc=c.getHeaderField("Location");if(loc==null)return null;url=new URL(u,loc).toString();continue;}
                if(code!=200)return null;String type=c.getContentType();if(type==null||!type.toLowerCase(java.util.Locale.ROOT).startsWith("image/"))return null;
                try(InputStream in=c.getInputStream()){
                    byte[] bytes=RadioCatalog.read(in,1_500_000);BitmapFactory.Options b=new BitmapFactory.Options();b.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,b);
                    if(b.outWidth<=0||b.outHeight<=0||b.outWidth>8000||b.outHeight>8000)return null;
                    b.inJustDecodeBounds=false;b.inSampleSize=1;while(Math.max(b.outWidth,b.outHeight)/b.inSampleSize>256)b.inSampleSize*=2;
                    return BitmapFactory.decodeByteArray(bytes,0,bytes.length,b);
                }
            }finally{c.disconnect();}
        }return null;
    }
    void close(){closed=true;executor.shutdownNow();cache.evictAll();}
}
