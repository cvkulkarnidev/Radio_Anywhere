package com.radioexplorer.app;
import android.content.Context;
import org.json.*;
import java.io.*;
import java.util.*;
final class LocalCatalog {
    static ArrayList<Station> load(Context context,String city) {
        ArrayList<Station> out=new ArrayList<>();
        try(InputStream in=context.getAssets().open("stations.json");ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
            byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)bytes.write(b,0,n);
            JSONArray list=new JSONArray(bytes.toString("UTF-8"));
            for(int i=0;i<list.length();i++){JSONObject j=list.getJSONObject(i);if(city.equals("All")||city.equals(j.optString("city")))out.add(Station.from(j));}
        }catch(Exception e){android.util.Log.e("RadioAnywhere","Cannot read bundled catalog",e);}
        return out;
    }
}
