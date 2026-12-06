package com.radioexplorer.app;
import org.json.*;
final class Station {
    final String id,name,url,detail; final int hz;
    Station(String id,String name,String url,String detail,int hz){this.id=id;this.name=name;this.url=url;this.detail=detail;this.hz=hz;}
    static Station rf(int hz,String detail){return new Station("rf:"+hz,String.format(java.util.Locale.US,hz%100000==0?"%.1f MHz":"%.3f MHz",hz/1e6),"",detail,hz);}
    static Station from(JSONObject j){return new Station(j.optString("id"),j.optString("name"),j.optString("url"),j.optString("detail"),j.optInt("hz"));}
    JSONObject json(){JSONObject j=new JSONObject();try{j.put("id",id).put("name",name).put("url",url).put("detail",detail).put("hz",hz);}catch(JSONException ignored){}return j;}
}
