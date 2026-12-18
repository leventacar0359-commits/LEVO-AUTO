package me.aap.fermata.levo.navigation;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
public class TestYandexLinks {
 static int n=0;
 static void check(boolean b){if(!b)throw new AssertionError("check "+n);n++;}
 static void invalid(Runnable r){try{r.run();throw new AssertionError("invalid input accepted");}catch(IllegalArgumentException expected){n++;}}
 public static void main(String[] args)throws Exception{
   YandexLinks.Link l=YandexLinks.search("  İstanbul & Üsküdar + #  ");
   URI app=URI.create(l.app),web=URI.create(l.web);
   check("yandexmaps".equals(app.getScheme())); check("maps.yandex.com".equals(app.getHost()));
   check("https".equals(web.getScheme()));check("yandex.ru".equals(web.getHost()));
   check(app.getRawQuery().equals(web.getRawQuery()));
   check(URLDecoder.decode(app.getRawQuery(),StandardCharsets.UTF_8.name()).equals("text=İstanbul & Üsküdar + #"));
   check(!app.getRawQuery().contains("&"));check(app.getFragment()==null);
   check(YandexLinks.traffic().app.endsWith("?l=map,trf"));check(YandexLinks.map().web.equals("https://yandex.ru/maps/"));
   check(YandexLinks.drivingRoute("41.01,28.98","39.92,32.85").app.endsWith("rtext=41.010000,28.980000~39.920000,32.850000&rtt=auto"));
   check(YandexLinks.coordinates("-90,180").equals("-90.000000,180.000000"));
   check(YandexLinks.clean(null).equals(""));
   invalid(()->YandexLinks.search(" "));invalid(()->YandexLinks.search("foo\nbar"));
   invalid(()->YandexLinks.search("x".repeat(241)));invalid(()->YandexLinks.coordinates("91,1"));
   invalid(()->YandexLinks.coordinates("1,181"));invalid(()->YandexLinks.coordinates("NaN,0"));
   invalid(()->YandexLinks.coordinates("1,2,3"));invalid(()->YandexLinks.coordinates("1e2,0"));
   invalid(()->YandexLinks.coordinates("1,Infinity"));invalid(()->YandexLinks.coordinates("1,2&x=3"));
   System.out.println("PASS: "+n+" Yandex URI and coordinate tests; no live map API calls.");
 }
}
