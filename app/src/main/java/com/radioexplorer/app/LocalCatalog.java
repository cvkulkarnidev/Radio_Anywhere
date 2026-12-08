package com.radioexplorer.app;
import android.content.Context;
import org.json.*;
import java.io.*;
import java.util.*;
final class LocalCatalog {
    static ArrayList<Station> load(Context context,String city,boolean independentOnly) {
        ArrayList<Station> out=new ArrayList<>();
        read(context,"independent.json",city,out,true);
        if(!independentOnly)read(context,"stations.json",city,out,false);
        return out;
    }
    private static void read(Context context,String file,String city,ArrayList<Station> out,boolean independent){
        try(InputStream in=context.getAssets().open(file);ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
            byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)bytes.write(b,0,n);
            JSONArray list=new JSONArray(bytes.toString("UTF-8"));
            for(int i=0;i<list.length();i++){
                JSONObject j=list.getJSONObject(i);String region=j.optString("city");
                if(city.equals("All")||city.equals(region)||(independent&&city.equals("Maharashtra")&&!region.equals("India")))out.add(Station.from(j));
            }
        }catch(Exception e){android.util.Log.e("RadioAnywhere","Cannot read "+file,e);}
    }
}
