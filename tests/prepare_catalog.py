"""Resolve named public-directory stations, probe audio, and package passing entries."""
import concurrent.futures, json, re, subprocess, urllib.parse, urllib.request
from pathlib import Path
base=Path("app/src/main/assets")
seeds=json.loads((base/"independent-seeds.json").read_text())
queries=[
("Mumbai","Mirchi Mumbai Marathi"),("Mumbai","Radio Madhoshi"),("Mumbai","Mohammed Rafi Radio"),("Mumbai","Radio Mirchi Mumbai"),
("Pune","Puneri Awaz"),("Pune","RadioSense"),("Pune","Radio Jaymala"),("Pune","RadioSay"),("Pune","Sangeet Samvaad"),("Pune","ShripadRadio"),("Pune","Bhaktisudha"),
("Sambhajinagar","Radio Active 90.4"),("Sambhajinagar","Radio City Aurangabad"),("Sambhajinagar","Red FM Aurangabad"),("Sambhajinagar","Radio Mirchi Aurangabad"),("Sambhajinagar","Radio Active Kannad"),
("Maharashtra","Marathi Tarang"),("Maharashtra","Maayboli Marathi"),("Maharashtra","Radio Mangal Dhwani"),("Maharashtra","Nagar 90.4"),("Maharashtra","Radio Shivneri"),
("India","Mirchi Top 20"),("India","Mirchi Love"),("India","Mirchi 90"),("India","Meethi Mirchi"),("India","Radio City Hindi"),("India","Radio City Kishore Kumar"),("India","Radio City Ghazal"),("India","Red FM"),("India","Big FM"),("India","Fever FM"),("India","Ishq FM"),("India","Radio Nasha"),("India","Hits Of Lata Mangeshkar"),("India","Hits Of Mohammed Rafi"),("India","Radio Retro Bollywood"),("India","Hungama Bollywood"),("India","Hindi Gold Radio")]
def normalize(v): return re.sub(r'[^a-z0-9]+',' ',v.lower()).strip()
def resolve(pair):
    city,name=pair
    params=urllib.parse.urlencode({"name":name,"countrycode":"IN","hidebroken":"true","limit":8,"order":"clickcount","reverse":"true"})
    for host in ("de1","nl1"):
        try:
            req=urllib.request.Request(f"https://{host}.api.radio-browser.info/json/stations/search?{params}",headers={"User-Agent":"RadioAnywhere/2.1"})
            with urllib.request.urlopen(req,timeout=8) as r: items=json.load(r)
            result=[]
            for item in items:
                n=item.get("name","").strip()
                if not n or any(x in normalize(n) for x in ("akashvani","all india radio","vancouver","canada","dubai","usa","united states")):continue
                if normalize(name) not in normalize(n):continue
                url=item.get("url_resolved") or item.get("url","")
                u=urllib.parse.urlparse(url)
                if u.scheme not in ("http","https") or not u.hostname or u.username:continue
                state=item.get("state","").strip()
                # City labels reflect named community sources; national feeds never imply local simulcast.
                detail=("Kannad · Sambhajinagar district · directory listing" if city=="Sambhajinagar" and "active" in normalize(n) else city+" · directory listing")
                if city=="India":detail="India · online listing; city feed unverified"
                result.append(dict(id="rb:"+item["stationuuid"],name=n,city=city,url=url,detail=detail,source="https://www.radio-browser.info/",type="independent"))
                if len(result)>=2:break
            return result
        except Exception as e: print("Directory",name,host,str(e))
    return []
def probe(station):
    try:
        p=subprocess.run(["ffprobe","-v","error","-rw_timeout","8000000","-analyzeduration","2000000","-probesize","128000","-select_streams","a:0","-show_entries","stream=codec_name","-of","json",station["url"]],capture_output=True,text=True,timeout=18)
        ok=p.returncode==0 and bool(json.loads(p.stdout).get("streams"))
        return station,ok,p.stderr[-250:] if not ok else ""
    except Exception as e:return station,False,str(e)
with concurrent.futures.ThreadPoolExecutor(max_workers=10) as pool:
    discovered=[s for group in pool.map(resolve,queries) for s in group]
unique={}
for s in seeds+discovered:unique.setdefault(s["url"],s)
with concurrent.futures.ThreadPoolExecutor(max_workers=12) as pool: results=list(pool.map(probe,unique.values()))
passed=[];names=set()
for s,ok,error in results:
    if ok and (s["city"],normalize(s["name"])) not in names:
        passed.append(s);names.add((s["city"],normalize(s["name"])))
report=[dict(name=s["name"],city=s["city"],url=s["url"],audio_detected=ok,error=error) for s,ok,error in results]
Path("independent-probe.json").write_text(json.dumps(report,indent=2,ensure_ascii=False))
(base/"independent.json").write_text(json.dumps(passed,indent=2,ensure_ascii=False))
print("Verified audio:",len(passed),"unique stations,",sum(ok for _,ok,_ in results),"passing URLs out of",len(results))
for s in passed:print(s["city"],"|",s["name"])
