#!/usr/bin/env python3
"""
Build-prep script for RoadGuard KL.
Ingests all raw Kerala MVD camera datasets in raw_assets/cameras/
(CSV, JSON, GeoJSON, KML, and PDF table streams), normalizes them into the
CameraEntity schema, filters out invalid or out-of-bounds coordinates outside
Kerala, deduplicates entries within 25 meters (preferring richer metadata),
and writes app/src/main/assets/cameras.json.
"""

from __future__ import annotations

import csv
import json
import math
import re
import sys
import xml.etree.ElementTree as ET
import zlib
from collections import Counter
from pathlib import Path
from typing import Any, Dict, Iterable, List, Optional, Tuple

ROOT = Path(__file__).resolve().parent.parent
RAW_DIR = ROOT / "raw_assets" / "cameras"
OUT_PATH = ROOT / "app" / "src" / "main" / "assets" / "cameras.json"

LAT_MIN, LAT_MAX = 8.0, 13.0
LON_MIN, LON_MAX = 74.5, 77.6
DEDUP_METERS = 25.0

KERALA_DISTRICTS = {
    "thiruvananthapuram": "Thiruvananthapuram",
    "trivandrum": "Thiruvananthapuram",
    "kollam": "Kollam",
    "pathanamthitta": "Pathanamthitta",
    "alappuzha": "Alappuzha",
    "alleppey": "Alappuzha",
    "kottayam": "Kottayam",
    "idukki": "Idukki",
    "ernakulam": "Ernakulam",
    "kochi": "Ernakulam",
    "thrissur": "Thrissur",
    "trichur": "Thrissur",
    "palakkad": "Palakkad",
    "palghat": "Palakkad",
    "malappuram": "Malappuram",
    "kozhikode": "Kozhikode",
    "calicut": "Kozhikode",
    "wayanad": "Wayanad",
    "kannur": "Kannur",
    "kasaragod": "Kasaragod",
    "kasargod": "Kasaragod",
}

TYPE_RANK = {
    "AI_CAMERA": 4,
    "SPEED": 3,
    "RED_LIGHT": 2,
    "LEGACY": 1,
}


def haversine_meters(lat1: float, lon1: float, lat2: float, lon2: float) -> float:
    r = 6371000.0
    p1, p2 = math.radians(lat1), math.radians(lat2)
    dp = math.radians(lat2 - lat1)
    dl = math.radians(lon2 - lon1)
    a = math.sin(dp / 2.0) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(dl / 2.0) ** 2
    return 2.0 * r * math.asin(min(1.0, math.sqrt(a)))


def clean_text(value: Any) -> str:
    if value is None:
        return ""
    text = str(value).replace("\u00a0", " ").replace("\\", " ")
    text = re.sub(r"\s+", " ", text).strip()
    return text


def normalize_district(raw: Any) -> str:
    cleaned = clean_text(raw)
    if not cleaned:
        return "Unknown"
    return KERALA_DISTRICTS.get(cleaned.lower(), cleaned.title())


def normalize_type(raw_type: Any, raw_id: str = "") -> str:
    t = clean_text(raw_type).upper()
    rid = raw_id.upper()
    if "RLVD" in t or "RLVD" in rid or "RED" in t or "SIGNAL" in t:
        return "RED_LIGHT"
    if "SVDS" in t or "SVDS" in rid or "SPEED" in t:
        return "SPEED"
    if "AI" in t or "AICS" in t or "AICS" in rid:
        return "AI_CAMERA"
    if "PVDS" in t or "PVDS" in rid:
        return "LEGACY"
    return "LEGACY"


def parse_float(value: Any) -> Optional[float]:
    if value is None:
        return None
    s = clean_text(value)
    if not s:
        return None
    try:
        num = float(s)
    except ValueError:
        return None
    if math.isnan(num) or math.isinf(num):
        return None
    return num


def parse_int_nullable(value: Any) -> Optional[int]:
    if value is None:
        return None
    s = clean_text(value)
    if not s:
        return None
    m = re.search(r"\d+", s)
    if not m:
        return None
    val = int(m.group(0))
    return val if 10 <= val <= 160 else None


def get_ci(mapping: Dict[str, Any], *keys: str) -> Any:
    lowered = {str(k).strip().lower(): v for k, v in mapping.items()}
    for k in keys:
        if k.lower() in lowered:
            val = lowered[k.lower()]
            if val is not None and str(val).strip() != "":
                return val
    return None


def make_slug(text: str) -> str:
    slug = re.sub(r"[^a-zA-Z0-9]+", "-", text.lower()).strip("-")
    return slug[:32] or "cam"


def make_record(
    raw_id: Any,
    name: Any,
    district: Any,
    raw_type: Any,
    lat: Any,
    lon: Any,
    speed_limit: Any,
    source: str,
) -> Tuple[Optional[Dict[str, Any]], Optional[str]]:
    lat_f = parse_float(lat)
    lon_f = parse_float(lon)
    if lat_f is None or lon_f is None:
        return None, "null_or_invalid_coord"
    if not (LAT_MIN <= lat_f <= LAT_MAX and LON_MIN <= lon_f <= LON_MAX):
        return None, "out_of_bounds"

    cid = clean_text(raw_id)
    cname = clean_text(name)
    cdist = normalize_district(district)
    ctype = normalize_type(raw_type, cid)
    speed = parse_int_nullable(speed_limit)

    if not cname:
        cname = cid or f"{cdist} Camera"
    if not cid:
        cid = f"KL-GEN-{make_slug(cdist)}-{make_slug(cname)}-{round(lat_f*10000)}-{round(lon_f*10000)}"

    return (
        {
            "id": cid,
            "name": cname,
            "district": cdist,
            "type": ctype,
            "lat": round(lat_f, 7),
            "lon": round(lon_f, 7),
            "speedLimitKmh": speed,
            "isActive": True,
            "_source": source,
            "_raw_type": clean_text(raw_type),
        },
        None,
    )


def parse_csv(path: Path) -> Tuple[List[Dict[str, Any]], Counter]:
    records: List[Dict[str, Any]] = []
    stats = Counter()
    with path.open(newline="", encoding="utf-8-sig") as f:
        reader = csv.DictReader(f)
        for row in reader:
            stats["raw"] += 1
            rec, err = make_record(
                raw_id=get_ci(row, "Unique_id", "unique_id", "id", "camera_id", "code"),
                name=get_ci(row, "Location", "name", "location_name", "place", "junction"),
                district=get_ci(row, "District", "district_name", "region"),
                raw_type=get_ci(row, "Type", "camera_type", "system", "type_of_system"),
                lat=get_ci(row, "Lat", "latitude", "y"),
                lon=get_ci(row, "Long", "Lon", "lng", "longitude", "x"),
                speed_limit=get_ci(row, "speed_limit", "speedLimitKmh", "speed_limit_kmh", "limit"),
                source=f"csv:{path.name}",
            )
            if rec:
                records.append(rec)
            else:
                stats[f"dropped_{err}"] += 1
    return records, stats


def parse_json_or_geojson(path: Path) -> Tuple[List[Dict[str, Any]], Counter]:
    records: List[Dict[str, Any]] = []
    stats = Counter()
    with path.open(encoding="utf-8-sig") as f:
        payload = json.load(f)

    if isinstance(payload, dict) and payload.get("type") == "FeatureCollection":
        items = payload.get("features", [])
        for feat in items:
            stats["raw"] += 1
            props = feat.get("properties") or {}
            geom = feat.get("geometry") or {}
            coords = geom.get("coordinates") if geom.get("type") == "Point" else None
            lon = coords[0] if coords and len(coords) >= 2 else get_ci(props, "Long", "lon", "lng", "longitude")
            lat = coords[1] if coords and len(coords) >= 2 else get_ci(props, "Lat", "lat", "latitude")
            rec, err = make_record(
                raw_id=get_ci(props, "Unique_id", "id", "camera_id", "code"),
                name=get_ci(props, "Location", "name", "description", "place"),
                district=get_ci(props, "District", "district_name"),
                raw_type=get_ci(props, "Type", "camera_type", "system"),
                lat=lat,
                lon=lon,
                speed_limit=get_ci(props, "speed_limit", "speedLimitKmh", "speed_limit_kmh"),
                source=f"geojson:{path.name}",
            )
            if rec:
                records.append(rec)
            else:
                stats[f"dropped_{err}"] += 1
        return records, stats

    items = payload if isinstance(payload, list) else payload.get("cameras", [])
    for row in items:
        if not isinstance(row, dict):
            continue
        stats["raw"] += 1
        rec, err = make_record(
            raw_id=get_ci(row, "Unique_id", "unique_id", "id", "camera_id"),
            name=get_ci(row, "Location", "name", "location_name", "place"),
            district=get_ci(row, "District", "district_name"),
            raw_type=get_ci(row, "Type", "camera_type", "system"),
            lat=get_ci(row, "Lat", "lat", "latitude"),
            lon=get_ci(row, "Long", "Lon", "lon", "lng", "longitude"),
            speed_limit=get_ci(row, "speed_limit", "speedLimitKmh", "speed_limit_kmh"),
            source=f"json:{path.name}",
        )
        if rec:
            records.append(rec)
        else:
            stats[f"dropped_{err}"] += 1
    return records, stats


def parse_kml(path: Path) -> Tuple[List[Dict[str, Any]], Counter]:
    records: List[Dict[str, Any]] = []
    stats = Counter()
    tree = ET.parse(path)
    root = tree.getroot()
    ns = {"kml": "http://www.opengis.net/kml/2.2"}
    placemarks = root.findall(".//kml:Placemark", ns) or root.findall(".//Placemark")
    for pm in placemarks:
        stats["raw"] += 1
        name_el = pm.find("kml:name", ns)
        if name_el is None:
            name_el = pm.find("name")
        desc_el = pm.find("kml:description", ns)
        if desc_el is None:
            desc_el = pm.find("description")
        coord_el = pm.find(".//kml:coordinates", ns)
        if coord_el is None:
            coord_el = pm.find(".//coordinates")
        if coord_el is None or not coord_el.text:
            stats["dropped_null_or_invalid_coord"] += 1
            continue
        parts = coord_el.text.strip().split(",")
        if len(parts) < 2:
            stats["dropped_null_or_invalid_coord"] += 1
            continue
        rec, err = make_record(
            raw_id=None,
            name=name_el.text if name_el is not None else "",
            district="",
            raw_type=desc_el.text if desc_el is not None else "",
            lat=parts[1],
            lon=parts[0],
            speed_limit=None,
            source=f"kml:{path.name}",
        )
        if rec:
            records.append(rec)
        else:
            stats[f"dropped_{err}"] += 1
    return records, stats


def parse_pdf(path: Path) -> Tuple[List[Dict[str, Any]], Counter]:
    """
    Extracts structured Kerala MVD camera rows from FlateDecode PDF content
    streams containing KL-KEL-KMVD identifiers.
    """
    records: List[Dict[str, Any]] = []
    stats = Counter()
    data = path.read_bytes()
    streams = re.findall(rb"stream\r?\n(.*?)\r?\nendstream", data, re.S)

    district_names = sorted(
        {
            "Thiruvananthapuram",
            "Kollam",
            "Pathanamthitta",
            "Alappuzha",
            "Kottayam",
            "Idukki",
            "Ernakulam",
            "Thrissur",
            "Palakkad",
            "Malappuram",
            "Kozhikode",
            "Wayanad",
            "Kannur",
            "Kasaragod",
        },
        key=len,
        reverse=True,
    )
    district_re = re.compile(r"^(" + "|".join(district_names) + r")\s*(.*)$", re.I)

    full_chunks: List[str] = []
    for s in streams:
        try:
            dec = zlib.decompress(s)
        except Exception:
            continue
        chunk = b"".join(re.findall(rb"\(([^()]*)\)", dec)).decode("latin1", errors="ignore")
        if "KL-KEL-KMVD-" in chunk:
            full_chunks.append(chunk)

    joined = " ".join(full_chunks)
    # Match rows up to the next Sl No + KL-KEL-KMVD token or end of stream.
    row_pattern = re.compile(
        r"(KL-KEL-KMVD-\d+-[A-Z]+-\d+-\d+)(.*?)(?=(?:\d+\s*KL-KEL-KMVD-\d+-)|$)"
    )
    coord_pattern = re.compile(r"((?:8|9|10|11|12)\.\d+)\s*(7[4-7]\.\d+)")
    type_pattern = re.compile(r"(AI\s*Camera|PVDS|SVDS|RLVD)", re.I)

    for match in row_pattern.finditer(joined):
        stats["raw"] += 1
        cid = match.group(1)
        body = match.group(2)

        t_matches = list(type_pattern.finditer(body))
        t_match = t_matches[-1] if t_matches else None
        raw_type = clean_text(t_match.group(1)) if t_match else ""
        before_type = body[: t_match.start()] if t_match else body

        c_match = coord_pattern.search(before_type)
        if not c_match:
            stats["dropped_null_or_invalid_coord"] += 1
            continue
        lat_str, lon_str = c_match.group(1), c_match.group(2)
        dist_and_loc = clean_text(before_type[: c_match.start()])

        d_match = district_re.match(dist_and_loc)
        if d_match:
            district = d_match.group(1)
            location = d_match.group(2)
        else:
            district = ""
            location = dist_and_loc

        rec, err = make_record(
            raw_id=cid,
            name=location,
            district=district,
            raw_type=raw_type,
            lat=lat_str,
            lon=lon_str,
            speed_limit=None,
            source=f"pdf:{path.name}",
        )
        if rec:
            records.append(rec)
        else:
            stats[f"dropped_{err}"] += 1

    return records, stats


def metadata_score(rec: Dict[str, Any]) -> Tuple[int, int, int, int, int]:
    """Higher tuple wins when deduplicating records within 25 meters."""
    src = rec["_source"]
    # Prefer structured CSV/JSON over PDF text extraction on exact ties.
    src_score = 3 if src.startswith("csv:") else (2 if src.startswith(("json:", "geojson:")) else 1)
    type_score = TYPE_RANK.get(rec["type"], 0)
    dist_score = 1 if rec["district"] != "Unknown" else 0
    speed_score = 1 if rec["speedLimitKmh"] is not None else 0
    name_score = len(rec["name"])
    return (type_score, speed_score, dist_score, src_score, name_score)


def deduplicate(records: List[Dict[str, Any]]) -> Tuple[List[Dict[str, Any]], int]:
    """
    Deduplicate cameras within DEDUP_METERS (25 m).
    Records are sorted best-metadata-first so the richest entry is kept.
    """
    ordered = sorted(records, key=metadata_score, reverse=True)
    kept: List[Dict[str, Any]] = []
    merged_count = 0

    for candidate in ordered:
        duplicate_of: Optional[Dict[str, Any]] = None
        for existing in kept:
            if abs(existing["lat"] - candidate["lat"]) > 0.0005:
                continue
            if abs(existing["lon"] - candidate["lon"]) > 0.0005:
                continue
            if haversine_meters(existing["lat"], existing["lon"], candidate["lat"], candidate["lon"]) <= DEDUP_METERS:
                duplicate_of = existing
                break

        if duplicate_of is not None:
            merged_count += 1
            # Backfill missing district/speed if candidate has it.
            if duplicate_of["district"] == "Unknown" and candidate["district"] != "Unknown":
                duplicate_of["district"] = candidate["district"]
            if duplicate_of["speedLimitKmh"] is None and candidate["speedLimitKmh"] is not None:
                duplicate_of["speedLimitKmh"] = candidate["speedLimitKmh"]
        else:
            kept.append(candidate)

    return kept, merged_count


def ensure_unique_ids(records: List[Dict[str, Any]]) -> int:
    seen: Dict[str, int] = {}
    renamed = 0
    for rec in records:
        base_id = rec["id"]
        if base_id not in seen:
            seen[base_id] = 1
            continue
        # Collision between distinct coordinates (>25m apart) sharing a raw Unique_id.
        renamed += 1
        suffix = f"{make_slug(rec['district'])}-{make_slug(rec['name'])}"
        candidate = f"{base_id}-{suffix}"
        n = 2
        while candidate in seen:
            candidate = f"{base_id}-{suffix}-{n}"
            n += 1
        rec["id"] = candidate
        seen[candidate] = 1
    return renamed


def main() -> int:
    if not RAW_DIR.exists():
        print(f"ERROR: Raw camera directory not found: {RAW_DIR}", file=sys.stderr)
        return 1

    all_records: List[Dict[str, Any]] = []
    files = sorted(p for p in RAW_DIR.iterdir() if p.is_file())
    if not files:
        print(f"ERROR: No raw camera files found in {RAW_DIR}", file=sys.stderr)
        return 1

    print("=== Source Ingestion Summary ===")
    for path in files:
        ext = path.suffix.lower()
        if ext == ".csv":
            recs, stats = parse_csv(path)
        elif ext in (".json", ".geojson"):
            recs, stats = parse_json_or_geojson(path)
        elif ext == ".kml":
            recs, stats = parse_kml(path)
        elif ext == ".pdf":
            recs, stats = parse_pdf(path)
        else:
            print(f"  SKIP {path.name} (unsupported extension)")
            continue
        print(f"  {path.name}: parsed={len(recs)} stats={dict(stats)}")
        all_records.extend(recs)

    deduped, merged = deduplicate(all_records)
    # Sort deterministically by district, id, name before resolving any ID collisions
    # (preferring the original CSV/official ID order).
    deduped.sort(key=lambda r: (0 if r["_source"].startswith("csv:") else 1, r["lat"], r["lon"], r["id"]))
    renamed_ids = ensure_unique_ids(deduped)

    # Final deterministic order: district, name, id
    final_records = [
        {
            "id": r["id"],
            "name": r["name"],
            "district": r["district"],
            "type": r["type"],
            "lat": r["lat"],
            "lon": r["lon"],
            "speedLimitKmh": r["speedLimitKmh"],
            "isActive": True,
        }
        for r in sorted(deduped, key=lambda x: (x["district"], x["name"].lower(), x["id"]))
    ]

    OUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    with OUT_PATH.open("w", encoding="utf-8") as f:
        json.dump(final_records, f, indent=2, ensure_ascii=False)
        f.write("\n")

    print("\n=== Final Dataset Summary ===")
    print(f"  Total valid raw records : {len(all_records)}")
    print(f"  Deduplicated (<= 25 m)  : {merged}")
    print(f"  Duplicate IDs disambig. : {renamed_ids}")
    print(f"  Final camera count      : {len(final_records)}")
    print(f"  Output written to       : {OUT_PATH.relative_to(ROOT)}")

    print("\n=== Type Breakdown ===")
    for t, count in Counter(r["type"] for r in final_records).most_common():
        print(f"  {t:12s}: {count}")

    print("\n=== District Breakdown ===")
    for d, count in sorted(Counter(r["district"] for r in final_records).items()):
        print(f"  {d:20s}: {count}")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
