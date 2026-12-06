package com.radioexplorer.app;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
final class Directory {
    private static final String[] HOSTS={"https://de1.api.radio-browser.info","https://nl1.api.radio-browser.info","https://at1.api.radio-browser.info"};
    static boolean validUrl(String s){try{URI u=new URI(s);return ("https".equalsIgnoreCase(u.getScheme())||"http".equalsIgnoreCase(u.getScheme()))&&u.getHost()!=null&&u.getUserInfo()==null;}catch(Exception e){return false;}}
    private static String enc(String s)throws Exception{return URLEncoder.encode(s,"UTF-8");}
    static ArrayList<Station> search(String country,String name,String state,String language,String tag,int offset)throws Exception{
        String path="/json/stations/search?hidebroken=true&order=clickcount&reverse=true&limit=60&offset="+offset+"&countrycode="+enc(country)+"&name="+enc(name)+"&state="+enc(state)+"&language="+enc(language)+"&tag="+enc(tag);
        Exception failure=null;for(String h:HOSTS){HttpURLConnection c=null;try{c=(HttpURLConnection)new URL(h+path).openConnection();c.setConnectTimeout(4500);c.setReadTimeout(6500);c.setRequestProperty("User-Agent","RadioExplorer/1.0");if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());
                ByteArrayOutputStream b=new ByteArrayOutputStream();try(InputStream in=c.getInputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){b.write(buf,0,n);if(b.size()>4_000_000)throw new IOException("Oversize directory response");}}
                JSONArray a=new JSONArray(b.toString("UTF-8"));ArrayList<Station> result=new ArrayList<>();Set<String> seen=new HashSet<>();for(int i=0;i<a.length();i++){JSONObject j=a.getJSONObject(i);String url=j.optString("url_resolved");if(!validUrl(url))url=j.optString("url");if(!validUrl(url)||!seen.add(url))continue;String id=j.optString("stationuuid",url);String label=j.optString("name").trim();if(label.isEmpty())label=url;String detail=(j.optString("state")+" · "+j.optString("country")+" · "+j.optString("language")+" · "+j.optString("codec")+" "+j.optInt("bitrate")+" kbps").replaceAll("^ · ","");result.add(new Station(id,label,url,detail,0));}return result;
            }catch(Exception e){failure=e;}finally{if(c!=null)c.disconnect();}}
        throw new IOException("Directory unavailable",failure);
    }
}
