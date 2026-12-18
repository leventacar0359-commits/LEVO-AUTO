package me.aap.fermata.levo.music;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import org.json.*;
import java.util.*;
/** SAF-selected files only. No filesystem scan or all-files permission. */
final class MusicLibrary {
    static final String PREFS="levo_music";
    static final int MAX=5000;
    static final class Track {
        final Uri uri;final String name;
        Track(Uri uri,String name){this.uri=uri;this.name=name;}
    }
    static boolean content(Uri uri){return uri!=null&&"content".equals(uri.getScheme())&&uri.getAuthority()!=null;}
    static List<Track> read(Context ctx){
        ArrayList<Track> out=new ArrayList<>();HashSet<String> seen=new HashSet<>();
        try{JSONArray a=new JSONArray(ctx.getSharedPreferences(PREFS,0).getString("library","[]"));for(int i=0;i<a.length()&&out.size()<MAX;i++){JSONObject o=a.getJSONObject(i);Uri u=Uri.parse(o.getString("uri"));if(content(u)&&seen.add(u.toString()))out.add(new Track(u,o.optString("name","Müzik")));}}catch(Exception ignored){}
        return out;
    }
    static void save(Context ctx,List<Track> tracks){JSONArray a=new JSONArray();for(Track t:tracks){try{a.put(new JSONObject().put("uri",t.uri.toString()).put("name",t.name));}catch(JSONException ignored){}}
        ctx.getSharedPreferences(PREFS,0).edit().putString("library",a.toString()).apply();}
    static boolean allowed(Context ctx,Uri uri){if(!content(uri))return false;for(Track t:read(ctx))if(uri.equals(t.uri))return true;return false;}
    static String name(Context context,Uri uri){
        try(Cursor c=context.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(c!=null&&c.moveToFirst()){String n=c.getString(0);if(n!=null&&!n.trim().isEmpty())return n.substring(0,Math.min(180,n.length()));}
        }catch(RuntimeException ignored){}
        return "Ses dosyası";
    }
    static boolean readable(Context ctx,Uri uri){try(android.content.res.AssetFileDescriptor a=ctx.getContentResolver().openAssetFileDescriptor(uri,"r")){return a!=null;}catch(Exception e){return false;}}
    static int add(Context context,Collection<Uri> uris){
        List<Track> tracks=read(context);HashSet<String> known=new HashSet<>();for(Track t:tracks)known.add(t.uri.toString());int added=0;
        for(Uri uri:uris){if(tracks.size()>=MAX)break;if(!content(uri)||known.contains(uri.toString()))continue;
            // A picker grant may be temporary; retain it across restarts when provider permits.
            try{context.getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(SecurityException|IllegalArgumentException ignored){}
            String type=null;try{type=context.getContentResolver().getType(uri);}catch(RuntimeException ignored){}
            if(type!=null&&!type.startsWith("audio/")&&!type.equals("application/octet-stream"))continue;
            if(!readable(context,uri))continue;
            tracks.add(new Track(uri,name(context,uri)));known.add(uri.toString());added++;
        }save(context,tracks);return added;
    }
    static int addFolder(Context ctx,Uri tree){
        try{ctx.getContentResolver().takePersistableUriPermission(tree,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(RuntimeException e){return 0;}
        ArrayList<Uri> found=new ArrayList<>();ArrayDeque<String> dirs=new ArrayDeque<>();HashSet<String> seen=new HashSet<>();
        try{dirs.add(android.provider.DocumentsContract.getTreeDocumentId(tree));while(!dirs.isEmpty()&&found.size()<MAX&&seen.size()<10000){String dir=dirs.removeFirst();if(!seen.add(dir))continue;
            Uri children=android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(tree,dir);
            try(Cursor c=ctx.getContentResolver().query(children,new String[]{"document_id","mime_type"},null,null,null)){if(c==null)continue;while(c.moveToNext()&&found.size()<MAX){String id=c.getString(0),type=c.getString(1);if(id==null)continue;if("vnd.android.document/directory".equals(type))dirs.add(id);else if(type!=null&&type.startsWith("audio/"))found.add(android.provider.DocumentsContract.buildDocumentUriUsingTree(tree,id));}}
        }}catch(RuntimeException ignored){}return add(ctx,found);
    }
    static void remove(Context context,Track track){List<Track> tracks=read(context);tracks.removeIf(t->t.uri.equals(track.uri));save(context,tracks);
        try{context.getContentResolver().releasePersistableUriPermission(track.uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(RuntimeException ignored){}}
}
