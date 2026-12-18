package me.aap.fermata.levo.navigation;

import java.net.URLEncoder;
import java.io.UnsupportedEncodingException;
import java.util.Locale;

/** No API key: official Yandex Maps launch URLs; no network or location collection. */
public final class YandexLinks {
    private YandexLinks() {}
    private static final String APP = "yandexmaps://maps.yandex.com/";
    private static final String WEB = "https://yandex.ru/maps/";
    public static final String PACKAGE = "com.yandex.yandexmaps";
    public static final class Link {
        public final String app, web;
        private Link(String query) { app=APP+query; web=WEB+query; }
    }
    public static String clean(String value) {
        if (value==null) return "";
        String s=value.trim();
        if (s.length()>240) throw new IllegalArgumentException("En fazla 240 karakter.");
        for (int i=0;i<s.length();i++) if (Character.isISOControl(s.charAt(i)))
            throw new IllegalArgumentException("Adres tek satır olmalı.");
        return s;
    }
    private static String encode(String s) {
        try { return URLEncoder.encode(s,"UTF-8").replace("+","%20"); }
        catch (UnsupportedEncodingException impossible) { throw new AssertionError(impossible); }
    }
    public static Link map() { return new Link(""); }
    public static Link traffic() { return new Link("?l=map,trf"); }
    public static Link search(String text) {
        String q=clean(text);
        if(q.isEmpty()) throw new IllegalArgumentException("Adres veya yer adı yazın.");
        return new Link("?text="+encode(q));
    }
    /** A pair is latitude,longitude. Never confuse route order with ll (longitude,latitude). */
    public static String coordinates(String text) {
        String[] p=clean(text).split(",",-1);
        if(p.length!=2) throw new IllegalArgumentException("Enlem,boylam biçimini kullanın.");
        double lat,lon;
        try {
            if(!p[0].trim().matches("[+-]?[0-9]+(?:\\.[0-9]+)?")||!p[1].trim().matches("[+-]?[0-9]+(?:\\.[0-9]+)?"))
                throw new NumberFormatException();
            lat=Double.parseDouble(p[0]);lon=Double.parseDouble(p[1]);
        } catch(NumberFormatException e) { throw new IllegalArgumentException("Ondalık sayı kullanın (ör. 41.01,28.98)."); }
        if(!Double.isFinite(lat)||!Double.isFinite(lon)||Math.abs(lat)>90||Math.abs(lon)>180)
            throw new IllegalArgumentException("Enlem ±90, boylam ±180 aralığında olmalı.");
        return String.format(Locale.ROOT,"%.6f,%.6f",lat,lon);
    }
    public static Link drivingRoute(String origin,String destination) {
        return new Link("?rtext="+coordinates(origin)+"~"+coordinates(destination)+"&rtt=auto");
    }
}
