package me.aap.fermata.levo.youtube;
import java.net.URI;
import java.net.URLDecoder;
public class TestYouTubeLinks {
 static int n=0;
 static final String ID="M7lc1UVf-VE";
 static void check(boolean b){if(!b)throw new AssertionError("check "+n);n++;}
 static void invalid(Runnable r){try{r.run();throw new AssertionError("invalid input accepted");}catch(IllegalArgumentException e){n++;}}
 public static void main(String[] args)throws Exception{
   for(String x:new String[]{ID," "+ID+" ","https://www.youtube.com/watch?v="+ID,"https://m.youtube.com/watch?list=abc&v="+ID+"&t=12","https://youtube.com/shorts/"+ID,"https://www.youtube.com/live/"+ID,"https://youtube.com/embed/"+ID,"https://youtu.be/"+ID+"?si=abc","https://music.youtube.com/watch?v="+ID})check(ID.equals(YouTubeLinks.videoId(x)));
   for(String x:new String[]{null,"","x","javascript:alert(1)","http://youtube.com/watch?v="+ID,"https://youtube.com.evil.example/watch?v="+ID,"https://youtube.com@evil.example/watch?v="+ID,"https://foo@youtube.com/watch?v="+ID,"https://youtube.com:8443/watch?v="+ID,"https://youtu.be/"+ID+"/extra","https://youtube.com/watch?v="+ID+"&v="+ID,"https://youtube.com/watch?list=PLabc","https://youtube.com/watch?v=abc","https://youtube.com/shorts/"+ID+"%3Cscript%3E","https://youtu.be/"+ID+"\n","https://youtube.com/%2Fwatch?v="+ID})invalid(()->YouTubeLinks.videoId(x));
   check(YouTubeLinks.watch(ID).equals("https://www.youtube.com/watch?v="+ID));
   URI u=URI.create(YouTubeLinks.search("İstanbul & müzik + #"));
   check("www.youtube.com".equals(u.getHost()));check(u.getFragment()==null);check(!u.getRawQuery().contains("&"));
   check(URLDecoder.decode(u.getRawQuery(),"UTF-8").equals("search_query=İstanbul & müzik + #"));
   invalid(()->YouTubeLinks.search(" "));invalid(()->YouTubeLinks.search("x".repeat(241)));invalid(()->YouTubeLinks.search("abc\nxyz"));
   check(YouTubeLinks.officialHttps("https://www.youtube.com/results?search_query=x"));
   check(!YouTubeLinks.officialHttps("https://youtube.com.evil.example/"));
   check(!YouTubeLinks.officialHttps("https://foo@youtube.com/"));
   check(!YouTubeLinks.officialHttps("file:///sdcard/test"));
   System.out.println("PASS: "+n+" YouTube link / search / URL security tests.");
 }
}
