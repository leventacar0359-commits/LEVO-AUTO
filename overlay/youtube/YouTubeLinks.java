package me.aap.fermata.levo.youtube;
import java.net.URI;
import java.net.URLEncoder;
import java.net.URLDecoder;
import java.io.UnsupportedEncodingException;
import java.util.Locale;

/** Allow only public YouTube URL formats and a strict 11-character ID. */
public final class YouTubeLinks {
    private YouTubeLinks(){}
    public static final String APP_PACKAGE="com.google.android.youtube";
    public static final String HOME="https://www.youtube.com/";
    private static final String ID="[A-Za-z0-9_-]{11}";
    private static String clean(String s,int length){
        if(s==null)throw new IllegalArgumentException("Boş giriş.");
        for(int i=0;i<s.length();i++)if(Character.isISOControl(s.charAt(i)))throw new IllegalArgumentException("Tek satır kullanın.");
        String t=s.trim();if(t.isEmpty()||t.length()>length)throw new IllegalArgumentException("Geçerli bir giriş yazın.");return t;
    }
    private static String id(String s){
        if(s==null||!s.matches(ID))throw new IllegalArgumentException("Geçerli bir YouTube video bağlantısı veya video kimliği yazın.");
        return s;
    }
    public static String videoId(String raw){
        String s=clean(raw,2048);if(s.matches(ID))return s;
        URI u;
        try{u=URI.create(s);}catch(IllegalArgumentException e){throw new IllegalArgumentException("Geçersiz YouTube bağlantısı.");}
        if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443))
            throw new IllegalArgumentException("Yalnız resmî HTTPS YouTube bağlantıları.");
        String h=u.getHost().toLowerCase(Locale.ROOT),path=u.getPath();
        if(path==null)throw new IllegalArgumentException("Video bağlantısı gerekli.");
        if("youtu.be".equals(h)||"www.youtu.be".equals(h))return id(path.startsWith("/")?path.substring(1):null);
        if(!("youtube.com".equals(h)||"www.youtube.com".equals(h)||"m.youtube.com".equals(h)||"music.youtube.com".equals(h)))
            throw new IllegalArgumentException("Yalnız YouTube veya youtu.be bağlantısı.");
        if("/watch".equals(path)){
            String found=null;if(u.getRawQuery()!=null)for(String part:u.getRawQuery().split("&")){
                int p=part.indexOf('=');if(p<0)continue;
                if("v".equals(decode(part.substring(0,p)))){
                    if(found!=null)throw new IllegalArgumentException("Tek video kimliği gerekli.");
                    found=decode(part.substring(p+1));
                }
            }return id(found);
        }
        for(String prefix:new String[]{"/shorts/","/live/","/embed/"})if(path.startsWith(prefix))return id(path.substring(prefix.length()));
        throw new IllegalArgumentException("Yalnız video bağlantısı desteklenir; kanal ve oynatma listeleri için YouTube'u açın.");
    }
    private static String decode(String s){try{return URLDecoder.decode(s,"UTF-8");}catch(UnsupportedEncodingException e){throw new AssertionError(e);}}
    public static String watch(String videoId){return HOME+"watch?v="+id(videoId);}
    public static String search(String raw){
        try{return HOME+"results?search_query="+URLEncoder.encode(clean(raw,240),"UTF-8").replace("+","%20");}
        catch(UnsupportedEncodingException e){throw new AssertionError(e);}
    }
    public static boolean officialHttps(String raw){
        try {
            URI u=URI.create(raw);String h=u.getHost();if(h==null||u.getUserInfo()!=null||!"https".equalsIgnoreCase(u.getScheme())||(u.getPort()!=-1&&u.getPort()!=443))return false;
            h=h.toLowerCase(Locale.ROOT);return h.equals("youtube.com")||h.equals("www.youtube.com")||h.equals("m.youtube.com")||h.equals("youtu.be")||h.equals("music.youtube.com");
        }catch(RuntimeException e){return false;}
    }
}
