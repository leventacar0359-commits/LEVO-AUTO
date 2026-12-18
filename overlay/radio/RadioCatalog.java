package me.aap.fermata.levo.radio;
import android.content.Context;
import android.util.AtomicFile;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class RadioCatalog {
    private static final int LIMIT=12_000_000;
    static final String REFERENCE_ID="levo-reference-somafm-groovesalad";
    private static final String QUERY="order=votes&reverse=true&hidebroken=true&is_https=true";
    static final class Data{
        final List<RadioStation> stations;final long updated;
        Data(List<RadioStation> s,long t){stations=s;updated=t;}
    }
    private final Context ctx;private final AtomicFile cache;
    RadioCatalog(Context c){ctx=c.getApplicationContext();cache=new AtomicFile(new File(ctx.getFilesDir(),"levo_radio_catalog.json"));}
    static byte[] read(InputStream in,int max)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;
        while((n=in.read(b))!=-1){if(out.size()+n>max)throw new IOException("Response too large");out.write(b,0,n);}return out.toByteArray();
    }
    static RadioStation from(JSONObject o){return new RadioStation(o.optString("id"),o.optString("name"),o.optString("country"),o.optString("tags"),o.optString("url"),o.optString("logo"),o.optString("codec"),o.optInt("bitrate"),o.optBoolean("hls"),o.optString("alternate"));}
    static JSONObject to(RadioStation s)throws JSONException{return new JSONObject().put("id",s.id).put("name",s.name).put("country",s.country).put("tags",s.tags).put("url",s.url).put("logo",s.logo).put("codec",s.codec).put("bitrate",s.bitrate).put("hls",s.hls).put("alternate",s.alternate);}
    static Data parse(byte[] bytes)throws Exception{
        JSONObject root=new JSONObject(new String(bytes,StandardCharsets.UTF_8));JSONArray a=root.getJSONArray("stations");
        List<RadioStation> list=new ArrayList<>();Set<String> ids=new HashSet<>(),urls=new HashSet<>();
        for(int i=0;i<a.length()&&i<6000;i++)try{RadioStation r=from(a.getJSONObject(i));if(ids.add(r.id)&&urls.add(r.url))list.add(r);}catch(RuntimeException|JSONException ignored){}
        if(list.isEmpty())throw new IOException("Empty catalogue");return new Data(list,root.optLong("updated",0));
    }
    Data load()throws Exception{
        try(FileInputStream in=cache.openRead()){return parse(read(in,LIMIT));}catch(Exception ignore){}
        try(InputStream in=ctx.getAssets().open("levo_radio/stations.json")){return parse(read(in,LIMIT));}
    }
    private static RadioStation reference(){return new RadioStation(REFERENCE_ID,"SomaFM · Groove Salad","US","ambient, downtempo","https://ice5.somafm.com/groovesalad-128-mp3","https://somafm.com/img3/groovesalad-400.jpg","MP3",128,false,"https://ice4.somafm.com/groovesalad-128-mp3");}
    private static JSONObject normalize(JSONObject o)throws Exception{
        if(o.optInt("lastcheckok",0)!=1)throw new IllegalArgumentException();
        String id=o.optString("stationuuid"),name=o.optString("name").trim().replaceAll("\\s+"," "),country=o.optString("countrycode").toUpperCase(Locale.ROOT);
        if(name.length()>180)name=name.substring(0,180);
        String url=RadioStation.https(o.optString("url_resolved"));if(url.isEmpty())url=RadioStation.https(o.optString("url"));
        String codec=o.optString("codec").toUpperCase(Locale.ROOT),path=URI.create(url).getPath();if(path==null)path="";
        path=path.toLowerCase(Locale.ROOT);boolean hls=o.optInt("hls",0)==1||path.endsWith(".m3u8");
        if(!hls&&!Arrays.asList("MP3","AAC","AAC+","AAC-HE","HE-AAC","OGG","VORBIS","OPUS","FLAC","MPEG").contains(codec))throw new IllegalArgumentException();
        if(!hls&&(path.endsWith(".m3u")||path.endsWith(".pls")||path.endsWith(".asx")||path.endsWith(".xspf")))throw new IllegalArgumentException();
        String tags=o.optString("tags");if(tags.length()>350)tags=tags.substring(0,350);
        return to(new RadioStation(id,name,country,tags,url,o.optString("favicon"),codec,o.optInt("bitrate"),hls,""));
    }
    private static List<String> mirrors(){
        LinkedHashSet<String> hosts=new LinkedHashSet<>();
        try{for(InetAddress ip:InetAddress.getAllByName("all.api.radio-browser.info")){
            String h=ip.getCanonicalHostName();if(h.matches("[a-z0-9-]+\\.api\\.radio-browser\\.info"))hosts.add(h);
        }}catch(Exception ignore){}
        hosts.add("de1.api.radio-browser.info");hosts.add("nl1.api.radio-browser.info");List<String> list=new ArrayList<>(hosts);return list.subList(0,Math.min(6,list.size()));
    }
    private static JSONArray request(String host,String query)throws Exception{
        HttpURLConnection conn=(HttpURLConnection)new URL("https://"+host+"/json/stations/search?"+query).openConnection();
        conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(12000);conn.setReadTimeout(18000);conn.setRequestProperty("User-Agent","LEVO-Fermata-Radio/1.4");conn.setRequestProperty("Accept","application/json");
        try{if(conn.getResponseCode()!=200)throw new IOException("HTTP "+conn.getResponseCode());
            try(InputStream in=conn.getInputStream()){return new JSONArray(new String(read(in,LIMIT),StandardCharsets.UTF_8));}
        }finally{conn.disconnect();}
    }
    Data refresh()throws Exception{
        Exception last=null;
        for(String host:mirrors())try{
            JSONArray tr=request(host,QUERY+"&countrycode=TR&limit=1200"),world=request(host,QUERY+"&limit=3000");
            JSONArray out=new JSONArray();RadioStation ref=reference();out.put(to(ref));Set<String> ids=new HashSet<>(),urls=new HashSet<>();ids.add(ref.id);urls.add(ref.url);urls.add(ref.alternate);
            int turkey=0,global=1,logos=1;
            for(JSONArray a:new JSONArray[]{tr,world})for(int i=0;i<a.length();i++)try{
                JSONObject obj=normalize(a.getJSONObject(i));RadioStation r=from(obj);
                if(ids.add(r.id)&&urls.add(r.url)){out.put(obj);if("TR".equals(r.country))turkey++;else global++;if(!r.logo.isEmpty())logos++;}
            }catch(Exception ignore){}
            if(turkey<10||global<50||logos<20)throw new IOException("Incomplete catalogue");
            byte[] bytes=new JSONObject().put("updated",System.currentTimeMillis()).put("stations",out).toString().getBytes(StandardCharsets.UTF_8);
            Data data=parse(bytes);FileOutputStream os=cache.startWrite();
            try{os.write(bytes);cache.finishWrite(os);}catch(IOException e){cache.failWrite(os);throw e;}return data;
        }catch(Exception e){last=e;}
        throw new IOException("Katalog sunucuları erişilemiyor",last);
    }
}
