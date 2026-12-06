package com.radioexplorer.app;
import android.content.*;
import org.json.*;
import java.util.*;
final class Store {
    final SharedPreferences p;
    Store(Context c){p=c.getSharedPreferences("radio",0);}
    ArrayList<Station> get(String key){ArrayList<Station> result=new ArrayList<>();try{JSONArray a=new JSONArray(p.getString(key,"[]"));for(int i=0;i<a.length();i++)result.add(Station.from(a.getJSONObject(i)));}catch(JSONException ignored){}return result;}
    void save(String key,List<Station> list){JSONArray a=new JSONArray();for(Station s:list)a.put(s.json());p.edit().putString(key,a.toString()).apply();}
    boolean favorite(Station s){for(Station x:get("favorites"))if(x.id.equals(s.id))return true;return false;}
    void toggle(Station s){ArrayList<Station> l=get("favorites");if(l.removeIf(x->x.id.equals(s.id))){}else l.add(0,s);save("favorites",l);}
    void history(Station s){ArrayList<Station> l=get("history");l.removeIf(x->x.id.equals(s.id));l.add(0,s);if(l.size()>50)l.subList(50,l.size()).clear();save("history",l);}
}
