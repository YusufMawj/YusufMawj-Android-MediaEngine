#!/usr/bin/env python3
"""Policy gate. Reads artifacts.json from audit.py. Writes sbom.json and report.md.
Fails (exit 1) on: HIGH/CRITICAL OSV findings, or copyleft licenses (GPL/AGPL/LGPL) without an exception.
Usage: check.py RAW_DIR OUT_DIR EXCEPTIONS_FILE"""
import json, sys, os, re
raw, out, exc_file = sys.argv[1:4]
os.makedirs(out, exist_ok=True)
d = json.load(open(os.path.join(raw, "artifacts.json")))
exc = set()
if os.path.exists(exc_file):
    for l in open(exc_file):
        l = l.split("#")[0].strip()
        if l: exc.add(l.split()[0])
bad, warn = [], []
comps = []
for a in d["artifacts"]:
    g, n = a["id"].split(":", 1)
    lic = [l["name"] for l in a.get("licenses", [])]
    comps.append({"type": "library", "group": g, "name": n, "version": a["version"],
                  "purl": f"pkg:maven/{g}/{n}@{a['version']}",
                  "licenses": [{"license": {"name": x}} for x in lic]})
    ltxt = " ".join(lic)
    if re.search(r"\b(A|L)?GPL\b|General Public", ltxt) and "classpath" not in ltxt.lower():
        if a["id"] not in exc: bad.append(f"license {ltxt}: {a['id']}:{a['version']}")
    if not lic: warn.append(f"no license in POM: {a['id']}:{a['version']}")
    for o in a.get("osv", []):
        sev = str(d.get("vulns", {}).get(o, {}).get("database_specific", "")).upper()
        line = f"{o} ({sev or 'UNKNOWN'}): {a['id']}:{a['version']}"
        if sev in ("HIGH", "CRITICAL") and o not in exc and a["id"] not in exc: bad.append(line)
        else: warn.append(line)
json.dump({"bomFormat": "CycloneDX", "specVersion": "1.5", "version": 1, "components": comps},
          open(os.path.join(out, "sbom.json"), "w"), indent=1)
rep = [f"# Supply chain check\n\nComponents: {len(comps)}\n", "## Blocking\n" + ("\n".join("- " + b for b in bad) or "none"),
       "\n## Warnings\n" + ("\n".join("- " + w for w in warn) or "none")]
open(os.path.join(out, "report.md"), "w").write("\n".join(rep) + "\n")
print("\n".join(rep))
sys.exit(1 if bad else 0)
