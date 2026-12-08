import json, subprocess, concurrent.futures
from pathlib import Path
catalog=json.loads(Path("app/src/main/assets/stations.json").read_text())
assert len({x["id"] for x in catalog})==len(catalog)
assert {"Mumbai","Pune","Sambhajinagar"} <= {x["city"] for x in catalog}
assert all(x["url"].startswith("https://") and x["url"].endswith(".m3u8") for x in catalog)
def probe(station):
    try:
        result=subprocess.run(["ffprobe","-v","error","-rw_timeout","12000000","-analyzeduration","3000000","-probesize","256000","-select_streams","a:0","-show_entries","stream=codec_name","-of","json",station["url"]],capture_output=True,text=True,timeout=25)
        ok=result.returncode==0 and bool(json.loads(result.stdout).get("streams"))
        return {"name":station["name"],"city":station["city"],"audio_detected":ok,"error":result.stderr[-500:] if not ok else ""}
    except Exception as e:
        return {"name":station["name"],"city":station["city"],"audio_detected":False,"error":str(e)}
with concurrent.futures.ThreadPoolExecutor(max_workers=6) as pool:
    report=list(pool.map(probe,catalog))
Path("stream-probe.json").write_text(json.dumps(report,indent=2))
print(json.dumps(report,indent=2))
print(f"Audio detected: {sum(x['audio_detected'] for x in report)}/{len(report)} (network/broadcast conditions may vary)")
