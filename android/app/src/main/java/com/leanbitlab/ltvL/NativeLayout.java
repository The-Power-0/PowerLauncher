package com.omeda.arc;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.Log;
import org.json.JSONArray;
import java.io.File;
import java.util.*;

/** Reads the legacy Drift layout without changing it. Native edits are stored in overlays. */
final class NativeLayout {
    static final class Group {
        final String id;
        String title;
        int columns=6, height=110, sort=0, order=0, spacer=0;
        boolean horizontal=false, dock=false, protectedAll=false;
        List<String> apps=new ArrayList<>();
        Group(String id,String title) {this.id=id;this.title=title;}
        @Override public String toString() {
            return Arrays.asList(id,title,columns,height,sort,order,spacer,horizontal,dock,apps).toString();
        }
    }
    record Snapshot(Map<String,String> names, Set<String> hidden, List<Group> groups) {}
    private final Context context;
    private final SharedPreferences prefs;
    private final File db;
    NativeLayout(Context context,SharedPreferences prefs,File docs) {
        this.context=context;this.prefs=prefs;db=new File(docs,"db.sqlite");
    }
    Snapshot load() {
        Map<String,String> names=new LinkedHashMap<>();
        PackageManager pm=context.getPackageManager();
        for(String category:new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER,Intent.CATEGORY_LAUNCHER}){
            for(ResolveInfo r:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(category),0)){
                String pkg=r.activityInfo.packageName;
                if(pkg.equals(context.getPackageName())||names.containsKey(pkg))continue;
                try {names.put(pkg,r.loadLabel(pm).toString());}catch(RuntimeException e){names.put(pkg,pkg);}
            }
        }
        Set<String> hidden=new HashSet<>();
        Map<String,Long> used=new HashMap<>();
        List<Group> groups=new ArrayList<>();
        if(db.isFile())try(SQLiteDatabase sql=SQLiteDatabase.openDatabase(db.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
            try(Cursor c=sql.rawQuery("SELECT package_name,hidden,last_launched_at FROM apps",null)){
                while(c.moveToNext()){
                    String pkg=c.getString(0);
                    if(c.getInt(1)!=0)hidden.add(pkg);
                    if(!c.isNull(2))used.put(pkg,c.getLong(2)*1000L);
                }
            }
            try(Cursor c=sql.rawQuery("SELECT id,name,columns_count,type,sort,row_height,[order] FROM categories ORDER BY [order]",null)){
                while(c.moveToNext()){
                    Group g=new Group(c.getString(0),c.getString(1));
                    g.columns=c.getInt(2);g.horizontal=c.getInt(3)==0;g.sort=c.getInt(4);
                    g.height=c.getInt(5);g.order=c.getInt(6);
                    g.dock="Favorites".equalsIgnoreCase(g.title);
                    if(g.dock)g.horizontal=true;
                    try(Cursor links=sql.rawQuery("SELECT app_package_name FROM apps_categories WHERE category_id=? ORDER BY [order]",new String[]{g.id})){
                        while(links.moveToNext())g.apps.add(links.getString(0));
                    }
                    groups.add(g);
                }
            }
            try(Cursor c=sql.rawQuery("SELECT id,height,[order] FROM launcher_spacers",null)){
                while(c.moveToNext()){
                    Group g=new Group("spacer."+c.getString(0),"Spacer");
                    g.spacer=Math.max(1,c.getInt(1));g.order=c.getInt(2);groups.add(g);
                }
            }
        }catch(RuntimeException e){Log.w("PowerLauncher","Could not read complete Classic layout",e);}
        for(String pkg:names.keySet()){
            if(prefs.contains("hidden."+pkg)){
                if(prefs.getBoolean("hidden."+pkg,false))hidden.add(pkg);else hidden.remove(pkg);
            }
        }
        Group all=null;
        for(Group g:groups)if("All Apps".equalsIgnoreCase(g.title))all=g;
        if(all==null){all=new Group("other","All Apps");all.order=100000;groups.add(all);}
        for(String title:new TreeSet<>(prefs.getStringSet("groups",Collections.emptySet()))){
            Group custom=new Group("group."+title,title);custom.order=-100;groups.add(custom);
        }
        all.protectedAll=true;
        Group pins=new Group("pins","Pinned");
        pins.dock=true;pins.horizontal=true;pins.order=-200;
        pins.apps.addAll(new TreeSet<>(prefs.getStringSet("pins",Collections.emptySet())));groups.add(pins);
        for(String id:new TreeSet<>(prefs.getStringSet("spacers",Collections.emptySet()))){
            Group g=new Group(id,"Spacer");g.spacer=24;g.order=100001;groups.add(g);
        }

        Set<String> remaining=new TreeSet<>(names.keySet());
        remaining.removeAll(hidden);
        // Automatic additions go to All Apps. Imported memberships and native overlays stay intact.
        for(Group g:groups){
            if(g.spacer>0)continue;
            if(g.id.startsWith("group."))g.apps.addAll(prefs.getStringSet(g.id,Collections.emptySet()));
            Set<String> additions=prefs.getStringSet("add."+g.id,Collections.emptySet());
            Set<String> removals=prefs.getStringSet("remove."+g.id,Collections.emptySet());
            LinkedHashSet<String> members=new LinkedHashSet<>(g.apps);
            members.addAll(additions);if(!g.protectedAll)members.removeAll(removals);
            members.removeIf(p->!names.containsKey(p)||hidden.contains(p));
            g.apps=new ArrayList<>(members);
            if(!g.id.equals("pins")&&!prefs.getBoolean("deleted."+g.id,false))remaining.removeAll(members);
        }
        
        all.apps.addAll(remaining);
        final String allId=all.id;
        groups.removeIf(g->!g.id.equals(allId)&&prefs.getBoolean("deleted."+g.id,false));
        for(Group g:groups){
            if(g.spacer>0){g.spacer=clamp(prefs.getInt("height."+g.id,g.spacer),8,160);continue;}
            g.title=prefs.getString("title."+g.id,g.title);
            g.columns=clamp(prefs.getInt("columns."+g.id,prefs.getInt("columns",g.columns)),3,10);
            g.height=clamp(prefs.getInt("height."+g.id,g.height),58,160);
            g.horizontal=prefs.getBoolean("row."+g.id,g.horizontal);
            g.dock=prefs.getBoolean("dock."+g.id,g.dock);
            g.sort=prefs.getInt("sort."+g.id,g.sort);
            if(g.sort==1)g.apps.sort(Comparator.comparing(names::get,String.CASE_INSENSITIVE_ORDER));
            else if(g.sort==2)g.apps.sort(Comparator.comparingLong(pkg->-prefs.getLong("used."+pkg,used.getOrDefault(pkg,0L))));
            else {
                List<String> manual=Arrays.asList(prefs.getString("order."+g.id,"").split(","));
                g.apps.sort(Comparator.comparingInt(pkg->manual.contains(pkg)?manual.indexOf(pkg):Integer.MAX_VALUE));
            }
        }
        List<String> order=order(prefs.getString("section_order",""));
        groups.sort(Comparator.<Group>comparingInt(g->g.dock?0:1)
            .thenComparingInt(g->order.contains(g.id)?order.indexOf(g.id):Integer.MAX_VALUE)
            .thenComparingInt(g->g.order));
        return new Snapshot(names,hidden,groups);
    }
    // Alias changes do not change the package-based layout. Avoid rebuilding the
    // grid (and losing its visible images or focus) for artwork-only updates.
    static boolean samePresentation(Snapshot a, Snapshot b){
        if(a==null||b==null||!a.names().equals(b.names())||!a.hidden().equals(b.hidden())||a.groups().size()!=b.groups().size())return false;
        for(int i=0;i<a.groups().size();i++){
            Group x=a.groups().get(i),y=b.groups().get(i);
            if(!x.id.equals(y.id)||!x.title.equals(y.title)||x.columns!=y.columns||x.height!=y.height||
                x.sort!=y.sort||x.order!=y.order||x.spacer!=y.spacer||x.horizontal!=y.horizontal||
                x.dock!=y.dock||x.protectedAll!=y.protectedAll||!x.apps.equals(y.apps))return false;
        }
        return true;
    }
    static List<String> order(String raw){
        List<String> out=new ArrayList<>();
        try{JSONArray array=new JSONArray(raw);for(int i=0;i<array.length();i++)out.add(array.getString(i));}
        catch(Exception ignored){}
        return out;
    }
    static int clamp(int n,int min,int max){return Math.max(min,Math.min(max,n));}
    static boolean day(int hour,int start,int end){return start<=end?hour>=start&&hour<end:hour>=start||hour<end;}
}
