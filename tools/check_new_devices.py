#!/usr/bin/env python3
"""Lists OnePlus models that Daniel Springer's catalog has but devices/oneplus.json does not.

Only reports; it never edits the list (the market name and region need a person).
Usage: check_new_devices.py [--input saved_catalog.json]   (default: fetch the live API)
Exit code 0 always; the report goes to stdout, empty = nothing new.
"""
import json, re, sys, urllib.request
from pathlib import Path

API = "https://roms.danielspringer.at/api/ota.php"
LIST = Path(__file__).resolve().parent.parent / "devices" / "oneplus.json"
SKIP_REGIONS = {"NA"}                      # North America is not supported by the app
IGNORE_MODELS = {"CCPH2645", "PPKX110"}    # typos in Daniel's data (real: CPH2645, PKX110)


def load_rows(path):
    if path:
        data = json.loads(Path(path).read_text(encoding="utf-8"))
    else:
        req = urllib.request.Request(API, headers={"User-Agent": "OnePlus_Updater-device-check"})
        data = json.load(urllib.request.urlopen(req, timeout=60))
    return data["releases"]


def main():
    path = sys.argv[sys.argv.index("--input") + 1] if "--input" in sys.argv else None
    have = {v["productModel"] for d in json.loads(LIST.read_text(encoding="utf-8")) for v in d["variants"]}
    found = {}
    for r in load_rows(path):
        if not str(r.get("device", "")).startswith("OP "):
            continue
        model = str(r.get("version", "")).split("_")[0]
        if not re.match(r"^[A-Z]+\d+", model) or model in have or model in IGNORE_MODELS:
            continue
        if r.get("region") in SKIP_REGIONS:
            continue
        found.setdefault(model, []).append(r)
    for model in sorted(found):
        rows = found[model]
        newest = max(rows, key=lambda r: str(r.get("built_at") or r.get("version")))
        regions = sorted({str(r.get("region")) for r in rows})
        print(f"- {model} | Daniel name: {rows[0].get('device')} | region: {', '.join(regions)} | latest: {newest.get('version')}")


if __name__ == "__main__":
    main()
