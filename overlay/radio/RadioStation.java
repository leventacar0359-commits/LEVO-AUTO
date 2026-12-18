package me.aap.fermata.levo.radio;
import java.net.URI;
import java.text.Collator;
import java.text.Normalizer;
import java.util.*;
/** Main directory logic kept independent of Android for executable JVM tests. */
public final class RadioStation {
    public final String id,name,country,tags,url,logo,codec,alternate;
    public final int bitrate;
    public final boolean hls;
    public RadioStation(String id,String name,String country,String tags,String url,String logo,String codec,int bitrate,boolean hls,String alternate){
        this.id=id==null?"":id.trim();this.name=name==null?"":name.trim();this.country=country==null?"":country.toUpperCase(Locale.ROOT);
        this.tags=tags==null?"":tags;this.url=https(url);this.logo=https(logo);this.codec=codec==null?"":codec;
        this.bitrate=Math.max(0,Math.min(2000,bitrate));this.hls=hls;this.alternate=https(alternate);
        if(!this.id.matches("[a-zA-Z0-9_-]{1,96}")||this.name.isEmpty()||this.name.length()>180||!this.country.matches("[A-Z]{2}")||this.url.isEmpty())throw new IllegalArgumentException("Invalid station");
    }
    public static String https(String raw){
        if(raw==null||raw.length()>2048)return "";
        try{
            for(int i=0;i<raw.length();i++)if(Character.isISOControl(raw.charAt(i)))return "";
            String v=raw.trim();URI u=URI.create(v);String h=u.getHost();if(!"https".equalsIgnoreCase(u.getScheme())||h==null||u.getUserInfo()!=null)return "";
            h=h.toLowerCase(Locale.ROOT);if(!h.contains(".")||h.endsWith(".local")||h.endsWith(".localhost")||h.endsWith(".internal")||h.endsWith(".lan"))return "";
            if(h.matches("[0-9.]+")||h.contains(":"))return ""; // domain names only, no direct private or public IP literals
            return v;
        }catch(RuntimeException e){return "";}
    }
    public static String normalize(String s){
        if(s==null)return "";
        String v=s.toLowerCase(Locale.forLanguageTag("tr-TR")).replace('ı','i');
        return Normalizer.normalize(v,Normalizer.Form.NFD).replaceAll("\\p{M}+","").trim();
    }
    public static List<RadioStation> select(List<RadioStation> items,String scope,String text,List<String> order,Set<String> favorites,Set<String> broken,boolean hideBroken){
        String q=normalize(text);List<RadioStation> list=new ArrayList<>();Set<String> used=new HashSet<>();
        for(RadioStation r:items){
            if(("tr".equals(scope)&&!"TR".equals(r.country))||("world".equals(scope)&&"TR".equals(r.country))||("fav".equals(scope)&&!favorites.contains(r.id))||(hideBroken&&broken.contains(r.id)))continue;
            if(!q.isEmpty()&&!normalize(r.name+" "+r.tags+" "+r.country).contains(q))continue;
            if(used.add(r.id))list.add(r);
        }
        Map<String,Integer> ranks=new HashMap<>();for(String id:order)if(!ranks.containsKey(id))ranks.put(id,ranks.size());
        Collator c=Collator.getInstance(Locale.forLanguageTag("tr-TR"));c.setStrength(Collator.PRIMARY);
        list.sort((a,b)->{int z=Integer.compare(ranks.getOrDefault(a.id,Integer.MAX_VALUE),ranks.getOrDefault(b.id,Integer.MAX_VALUE));if(z!=0)return z;z=c.compare(a.name,b.name);return z!=0?z:a.id.compareTo(b.id);});
        return list;
    }
    public static List<String> ordered(List<String> picked,List<RadioStation> existing){
        LinkedHashSet<String> ids=new LinkedHashSet<>();Set<String> actual=new HashSet<>();for(RadioStation s:existing)actual.add(s.id);
        for(String id:picked)if(actual.contains(id))ids.add(id);for(RadioStation s:existing)ids.add(s.id);return new ArrayList<>(ids);
    }
    public static int advance(List<RadioStation> list,String current,int delta){
        if(list.isEmpty())return -1;int index=-1;for(int i=0;i<list.size();i++)if(list.get(i).id.equals(current)){index=i;break;}
        if(index<0)return delta<0?list.size()-1:0;return Math.floorMod(index+(delta<0?-1:1),list.size());
    }
}
