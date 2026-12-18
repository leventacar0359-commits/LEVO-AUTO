package me.aap.fermata.levo.radio;
import java.util.*;
public class TestRadioStation {
 static int n=0;
 static void check(boolean b){if(!b)throw new AssertionError("test "+n);n++;}
 static RadioStation s(String id,String name,String country,String tags){return new RadioStation(id,name,country,tags,"https://radio.example.org/"+id,"https://radio.example.org/logo.png","MP3",128,false,"");}
 public static void main(String[] args){
     List<RadioStation> a=Arrays.asList(s("c","Ülke Radyo","TR","haber"),s("b","İstanbul FM","TR","pop"),s("a","Alpha","GB","rock"),s("d","Çınar Radyo","TR","türkü"));
     Set<String> fav=new HashSet<>(Arrays.asList("b","a"));Set<String> bad=new HashSet<>(Arrays.asList("c"));
     List<RadioStation> tr=RadioStation.select(a,"tr","",Collections.emptyList(),fav,bad,false);
     check(tr.size()==3);check(tr.get(0).id.equals("d"));check(RadioStation.select(a,"world","",Collections.emptyList(),fav,bad,false).size()==1);
     check(RadioStation.select(a,"fav","",Collections.emptyList(),fav,bad,false).size()==2);
     check(RadioStation.select(a,"tr","istanbul",Collections.emptyList(),fav,bad,false).get(0).id.equals("b"));
     check(RadioStation.select(a,"tr","turku",Collections.emptyList(),fav,bad,false).get(0).id.equals("d"));
     check(RadioStation.select(a,"tr","",Arrays.asList("c","c","b"),fav,bad,false).get(0).id.equals("c"));
     check(RadioStation.select(a,"tr","",Collections.emptyList(),fav,bad,true).size()==2);
     check(RadioStation.ordered(Arrays.asList("b","unknown","b"),tr).get(0).equals("b"));
     check(RadioStation.ordered(Arrays.asList("b","unknown"),tr).size()==3);
     check(RadioStation.advance(tr,tr.get(tr.size()-1).id,1)==0);check(RadioStation.advance(tr,tr.get(0).id,-1)==tr.size()-1);
     check(RadioStation.advance(Collections.emptyList(),"",1)==-1);check(RadioStation.advance(tr,"missing",1)==0);
     for(String u:new String[]{null,"http://r.example.org/live","file:///a","https://user:pass@a.org/","https://127.0.0.1/a","https://foo.local/","https://radio.example.org/a\n"})check(RadioStation.https(u).isEmpty());
     check(!RadioStation.https("https://radio.example.org:8443/live").isEmpty());
     System.out.println("PASS: "+n+" radio list, Turkish search, favorites, ordering, wrap-around and URL tests");
 }
}
