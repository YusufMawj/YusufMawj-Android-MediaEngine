#!/usr/bin/env python3
"""Read-only dependency audit helper. Parses Gradle `dependencies` output, looks up POM licenses,
queries OSV.dev for known vulnerabilities, and lists APK contents. Writes JSON/text to audit/raw/."""
import json, re, sys, os, glob, urllib.request, urllib.error, subprocess, zipfile
RAW = sys.argv[1]
REPOS = ["https://dl.google.com/dl/android/maven2", "https://repo.maven.apache.org/maven2", "https://jitpack.io"]

def parse(path):
    direct, allc = {}, {}
    for line in open(path, encoding="utf-8", errors="replace"):
        m = re.match(r"^([| ]*)(\+---|\\---) (.+)$", line.rstrip("\n"))
        if not m: continue
        depth = len(m.group(1)) // 5 + 1
        body = m.group(3)
        if body.endswith(" (c)") or body.endswith(" (n)"): continue
        body = re.sub(r" \((\*)\)$", "", body)
        if body.startswith("project "): continue
        if " -> " in body:
            left, right = body.split(" -> ", 1)
            g_a = left.split(":")[:2]
            ver = right.split(":")[-1] if ":" in right else right
            if ":" in right and len(right.split(":")) >= 3: g_a = right.split(":")[:2]
        else:
            p = body.split(":")
            if len(p) < 3: continue
            g_a, ver = p[:2], p[2]
        ver = ver.strip().split(" ")[0]
        key = ":".join(g_a)
        allc[key] = ver
        if depth == 1: direct[key] = ver
    return direct, allc

def get(url, data=None, headers=None, timeout=25):
    req = urllib.request.Request(url, data=data, headers=headers or {"User-Agent": "ybme-audit"})
    with urllib.request.urlopen(req, timeout=timeout) as r:
        return r.read()

def pom(g, a, v):
    for repo in REPOS:
        url = f"{repo}/{g.replace('.', '/')}/{a}/{v}/{a}-{v}.pom"
        try:
            return url, get(url).decode("utf-8", "replace")
        except Exception:
            continue
    return None, None

def tag(x, name):
    m = re.search(rf"<{name}>(.*?)</{name}>", x, re.S)
    return re.sub(r"\s+", " ", m.group(1)).strip() if m else None

def licenses(x):
    out = []
    for blk in re.findall(r"<license>(.*?)</license>", x, re.S):
        out.append({"name": tag(blk, "name"), "url": tag(blk, "url")})
    return out

variants = {}
for f in sorted(glob.glob(os.path.join(RAW, "deps-*.txt"))):
    variants[os.path.basename(f)[5:-4]] = parse(f)
union = {}
direct_any = set()
for vname, (d, a) in variants.items():
    for k, v in a.items():
        union.setdefault(k, set()).add(v)
    direct_any |= set(d)
rows = []
for k in sorted(union):
    g, a = k.split(":")
    v = sorted(union[k])[-1]
    purl, x = pom(g, a, v)
    row = {"id": k, "version": v, "versions_seen": sorted(union[k]),
           "direct": k in direct_any, "variants": [n for n, (d, al) in variants.items() if k in al],
           "pom": purl}
    if x:
        row.update({"name": tag(x, "name"), "description": tag(x, "description"), "url": tag(x, "url"),
                    "licenses": licenses(x)})
        scm = re.search(r"<scm>.*?<url>(.*?)</url>", x, re.S)
        row["scm"] = scm.group(1).strip() if scm else None
        par = re.search(r"<parent>(.*?)</parent>", x, re.S)
        if par and not row["licenses"]:
            row["parent"] = ":".join([tag(par.group(1), t) or "" for t in ("groupId", "artifactId", "version")])
    rows.append(row)
# resolve licenses from parent POM when missing
for row in rows:
    if row.get("parent") and not row.get("licenses"):
        pg, pa, pv = row["parent"].split(":")
        _, px = pom(pg, pa, pv)
        if px: row["licenses"] = licenses(px); row["license_from_parent"] = row["parent"]
# OSV
try:
    q = {"queries": [{"package": {"ecosystem": "Maven", "name": r["id"]}, "version": r["version"]} for r in rows]}
    res = json.loads(get("https://api.osv.dev/v1/querybatch", json.dumps(q).encode(), {"Content-Type": "application/json", "User-Agent": "ybme-audit"}, 60))
    for r, item in zip(rows, res.get("results", [])):
        r["osv"] = [v["id"] for v in item.get("vulns", [])]
    osv_ok = True
except Exception as e:
    osv_ok = False; print("OSV failed", e)
details = {}
for r in rows:
    for vid in r.get("osv", []):
        if vid in details: continue
        try:
            j = json.loads(get(f"https://api.osv.dev/v1/vulns/{vid}"))
            sev = ""
            for s in j.get("severity", []): sev = s.get("score", "")
            details[vid] = {"summary": j.get("summary"), "aliases": j.get("aliases", []), "severity": sev,
                            "database_specific": j.get("database_specific", {}).get("severity"),
                            "fixed": [e.get("fixed") for a in j.get("affected", []) for rg in a.get("ranges", []) for e in rg.get("events", []) if e.get("fixed")][:4]}
        except Exception as e:
            details[vid] = {"error": str(e)}
json.dump({"osv_queried": osv_ok, "artifacts": rows, "vulns": details,
           "direct_by_variant": {n: d for n, (d, a) in variants.items()}}, open(os.path.join(RAW, "artifacts.json"), "w"), indent=1)
# APK inspection
with open(os.path.join(RAW, "apk-contents.txt"), "w") as out:
    for apk in sorted(glob.glob("app-src/app/build/outputs/apk/*/release/*.apk")):
        out.write(f"## {apk} {os.path.getsize(apk)} bytes\n")
        z = zipfile.ZipFile(apk)
        names = z.infolist()
        out.write("native libs:\n")
        for i in names:
            if i.filename.startswith("lib/"): out.write(f"  {i.filename} {i.file_size}\n")
        out.write("dex files:\n")
        for i in names:
            if i.filename.endswith(".dex"): out.write(f"  {i.filename} {i.file_size}\n")
        out.write("resources/assets top-level counts:\n")
        from collections import Counter
        c = Counter(i.filename.split("/")[0] for i in names)
        for k, v in c.most_common(): out.write(f"  {k}: {v}\n")
        out.write("META-INF license/notice files:\n")
        for i in names:
            if i.filename.startswith("META-INF/") and re.search(r"(LICENSE|NOTICE|\.version)", i.filename): out.write(f"  {i.filename}\n")
print("rows", len(rows), "vuln ids", len(details))
