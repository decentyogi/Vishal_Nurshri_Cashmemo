#!/usr/bin/env python3
"""Generate and verify app/src/main/assets/font_catalog.json from google/fonts.

Pinned to a fixed commit SHA so every raw.githubusercontent.com URL is immutable.
Every selected font URL is downloaded and checked for:
  - HTTPS status 200
  - size <= 8 MiB per file
  - Valid SFNT header and Unicode cmap covering basic Latin glyphs
  - True Devanagari coverage check (U+0905, U+0915) when tagged Hindi-capable
  - Exact SHA-256 digest and byte size recorded in the catalog JSON
"""

from __future__ import annotations

import concurrent.futures
import hashlib
import json
import os
import re
import shutil
import struct
import subprocess
import sys
import time
import urllib.parse
import urllib.request
from pathlib import Path
from typing import Any

GOOGLE_FONTS_COMMIT = "38f49ace70adb7c6cfa5953562eba3fd59a01cb7"
MAX_FILE_BYTES = 8 * 1024 * 1024
TARGET_TOTAL = 185
MIN_TOTAL = 100
MIN_DEVANAGARI = 25

# Families already bundled under res/font/ + built-in ids
EXCLUDED_IDS = {
    "system_default",
    "custom",
    "poppins",
    "hind",
    "martel_sans",
    "vesper_libre",
    "yantramanav",
}

ALLOWED_LICENSES = {
    "OFL": "OFL-1.1",
    "APACHE2": "Apache-2.0",
    "UFL": "UFL-1.0",
}

ALLOWED_CATEGORIES = {
    "SANS_SERIF",
    "SERIF",
    "DISPLAY",
    "HANDWRITING",
    "MONOSPACE",
}

# Popular / high-quality priority families per category (plus all Devanagari families)
PRIORITY_FAMILIES = [
    # Apache / UFL classics
    "Roboto", "Arimo", "Tinos", "Cousine", "Open Sans", "Ubuntu", "Ubuntu Mono",
    "Ubuntu Sans", "Ubuntu Sans Mono", "Ubuntu Condensed", "Yellowtail", "Syncopate",
    "Walter Turncoat", "Crafty Girls", "Schoolbell", "Coming Soon", "Homemade Apple",
    # Popular Sans Serif
    "Inter", "Lato", "Montserrat", "Nunito", "Nunito Sans", "Raleway", "Work Sans",
    "Rubik", "DM Sans", "Plus Jakarta Sans", "Manrope", "Barlow", "Outfit", "Figtree",
    "Public Sans", "Noto Sans", "Source Sans 3", "IBM Plex Sans", "Karla", "Cabin",
    "Fira Sans", "PT Sans", "Quicksand", "Mulish", "Heebo", "Kanit", "Titillium Web",
    "Space Grotesk", "Urbanist", "Sora", "Lexend", "Jost", "Red Hat Display", "Asap",
    "Overpass", "Catamaran", "Signika", "Varela Round", "Archivo", "Albert Sans",
    # Popular Serif
    "Merriweather", "Playfair Display", "Lora", "PT Serif", "Libre Baskerville",
    "EB Garamond", "Bitter", "Crimson Pro", "Source Serif 4", "Noto Serif",
    "IBM Plex Serif", "Cormorant Garamond", "Spectral", "Domine", "Arvo", "Zilla Slab",
    "Roboto Slab", "Crete Round", "Bree Serif", "Vollkorn", "Alegreya", "Cardo",
    "Neuton", "Gelasio", "Fraunces", "Newsreader", "Literata", "Bodoni Moda",
    # Popular Monospace
    "JetBrains Mono", "Fira Code", "Source Code Pro", "IBM Plex Mono", "Roboto Mono",
    "Space Mono", "Inconsolata", "PT Mono", "DM Mono", "Anonymous Pro", "Share Tech Mono",
    "Victor Mono", "Courier Prime", "Cutive Mono", "Overpass Mono", "Noto Sans Mono",
    "Azeret Mono", "Red Hat Mono", "Martian Mono", "Silkscreen", "Sono",
    # Popular Display
    "Bebas Neue", "Oswald", "Anton", "Righteous", "Lobster", "Pacifico", "Fredoka",
    "Abril Fatface", "Alfa Slab One", "Russo One", "Bangers", "Staatliches",
    "Passion One", "Titan One", "Black Ops One", "Bungee", "Comfortaa", "Syne",
    "Unbounded", "Paytone One", "Patua One", "Concert One", "Cinzel", "Lilita One",
    # Popular Handwriting
    "Caveat", "Dancing Script", "Satisfy", "Great Vibes", "Kalam", "Patrick Hand",
    "Indie Flower", "Shadows Into Light", "Permanent Marker", "Amatic SC",
    "Courgette", "Sacramento", "Kaushan Script", "Yellowtail", "Cookie", "Handlee",
    "Gloria Hallelujah", "Architects Daughter", "Bad Script", "Neucha", "Merienda",
    "Allura", "Alex Brush", "Sriracha",
]

PRIORITY_INDEX = {name.lower(): idx for idx, name in enumerate(PRIORITY_FAMILIES)}


def http_get(url: str, timeout: int = 30) -> bytes:
    curl_bin = shutil.which("curl.exe") or shutil.which("curl")
    last_exc: Exception | None = None
    for attempt in range(3):
        if curl_bin:
            proc = subprocess.run(
                [
                    curl_bin,
                    "-sSfL",
                    "--max-time",
                    str(timeout),
                    "-A",
                    "VishalNurseryFontCatalogGenerator/1.0",
                    url,
                ],
                capture_output=True,
                check=False,
            )
            if proc.returncode == 0 and proc.stdout:
                return proc.stdout
            last_exc = RuntimeError(
                f"curl failed ({proc.returncode}) for {url}: "
                + proc.stderr.decode("utf-8", "replace").strip()
            )
        else:
            req = urllib.request.Request(
                url,
                headers={"User-Agent": "VishalNurseryFontCatalogGenerator/1.0"},
            )
            try:
                with urllib.request.urlopen(req, timeout=timeout) as resp:
                    if resp.status != 200:
                        raise RuntimeError(f"HTTP {resp.status} for {url}")
                    return resp.read()
            except Exception as exc:
                last_exc = exc
        time.sleep(0.5 * (attempt + 1))
    assert last_exc is not None
    raise last_exc


def fetch_urls_batch(url_list: list[str], timeout: int = 30, workers: int = 8) -> dict[str, bytes]:
    """Fetch many URLs quickly using curl --parallel HTTP/2 multiplexing when available."""
    curl_bin = shutil.which("curl.exe") or shutil.which("curl")
    results: dict[str, bytes] = {}
    if not curl_bin:
        with concurrent.futures.ThreadPoolExecutor(max_workers=workers) as ex:
            future_map = {ex.submit(http_get, u, timeout): u for u in url_list}
            for fut in concurrent.futures.as_completed(future_map):
                u = future_map[fut]
                try:
                    results[u] = fut.result()
                except Exception:
                    pass
        return results

    import tempfile

    chunk_size = 200
    with tempfile.TemporaryDirectory() as tmpdir:
        tmp_path = Path(tmpdir)
        for start in range(0, len(url_list), chunk_size):
            chunk = url_list[start : start + chunk_size]
            cfg_lines: list[str] = []
            idx_paths: list[tuple[str, Path]] = []
            for idx, u in enumerate(chunk):
                out_f = tmp_path / f"f_{start + idx}.bin"
                idx_paths.append((u, out_f))
                out_posix = str(out_f).replace("\\", "/")
                cfg_lines.append(f'url = "{u}"')
                cfg_lines.append(f'output = "{out_posix}"')
            cfg_file = tmp_path / f"cfg_{start}.txt"
            cfg_file.write_text("\n".join(cfg_lines) + "\n", encoding="utf-8")
            subprocess.run(
                [
                    curl_bin,
                    "-sSL",
                    "--parallel",
                    "--parallel-max",
                    str(workers),
                    "--retry",
                    "2",
                    "--max-time",
                    str(timeout),
                    "-A",
                    "VishalNurseryFontCatalogGenerator/1.0",
                    "-K",
                    str(cfg_file),
                ],
                capture_output=True,
                check=False,
            )
            for u, out_f in idx_paths:
                if out_f.exists() and out_f.stat().st_size > 0:
                    data = out_f.read_bytes()
                    if not data.lstrip().startswith(b"404:") and not data.lstrip().startswith(b"<html"):
                        results[u] = data
            done = min(start + chunk_size, len(url_list))
            print(f"  fetched {done}/{len(url_list)} ({len(results)} ok)...")
    return results


def slugify_id(family_name: str) -> str:
    slug = re.sub(r"[^a-z0-9]+", "_", family_name.strip().lower()).strip("_")
    return slug


def encode_raw_url(repo_path: str) -> str:
    encoded = urllib.parse.quote(repo_path.lstrip("/"), safe="/")
    return f"https://raw.githubusercontent.com/google/fonts/{GOOGLE_FONTS_COMMIT}/{encoded}"


def parse_metadata_pb(text: str) -> dict[str, Any]:
    name_m = re.search(r'^name:\s*"([^"]+)"', text, re.MULTILINE)
    lic_m = re.search(r'^license:\s*"([^"]+)"', text, re.MULTILINE)
    cat_m = re.search(r'^category:\s*"([^"]+)"', text, re.MULTILINE)
    subsets = re.findall(r'^subsets:\s*"([^"]+)"', text, re.MULTILINE)

    fonts: list[dict[str, Any]] = []
    for block in re.finditer(r'fonts\s*\{(.*?)\}', text, re.DOTALL):
        body = block.group(1)
        style_m = re.search(r'style:\s*"([^"]+)"', body)
        weight_m = re.search(r'weight:\s*(\d+)', body)
        file_m = re.search(r'filename:\s*"([^"]+)"', body)
        if style_m and weight_m and file_m:
            fonts.append(
                {
                    "style": style_m.group(1),
                    "weight": int(weight_m.group(1)),
                    "filename": file_m.group(1),
                }
            )

    axes: list[dict[str, Any]] = []
    for block in re.finditer(r'axes\s*\{(.*?)\}', text, re.DOTALL):
        body = block.group(1)
        tag_m = re.search(r'tag:\s*"([^"]+)"', body)
        min_m = re.search(r'min_value:\s*([0-9.]+)', body)
        max_m = re.search(r'max_value:\s*([0-9.]+)', body)
        if tag_m:
            axes.append(
                {
                    "tag": tag_m.group(1),
                    "min": float(min_m.group(1)) if min_m else 0.0,
                    "max": float(max_m.group(1)) if max_m else 0.0,
                }
            )

    return {
        "name": name_m.group(1) if name_m else "",
        "license": lic_m.group(1) if lic_m else "",
        "category": cat_m.group(1) if cat_m else "",
        "subsets": subsets,
        "fonts": fonts,
        "axes": axes,
    }


def inspect_sfnt(data: bytes) -> dict[str, Any]:
    """Validate SFNT font header and inspect cmap/fvar tables."""
    if len(data) < 12 or len(data) > MAX_FILE_BYTES:
        raise ValueError("Invalid size")
    tag = data[:4]
    if tag not in (b"\x00\x01\x00\x00", b"OTTO", b"true", b"typ1"):
        raise ValueError(f"Invalid SFNT magic {tag!r}")
    num_tables = struct.unpack(">H", data[4:6])[0]
    if num_tables <= 0 or num_tables > 200:
        raise ValueError(f"Suspicious numTables={num_tables}")
    if len(data) < 12 + num_tables * 16:
        raise ValueError("Truncated SFNT table directory")

    tables: dict[str, tuple[int, int]] = {}
    for i in range(num_tables):
        base = 12 + i * 16
        t_name = data[base : base + 4].decode("latin1")
        offset, length = struct.unpack(">II", data[base + 8 : base + 16])
        if offset + length <= len(data):
            tables[t_name] = (offset, length)

    if "cmap" not in tables:
        raise ValueError("Missing cmap table")
    if "head" not in tables:
        raise ValueError("Missing head table")

    cmap_off, cmap_len = tables["cmap"]
    if cmap_off + 4 > len(data):
        raise ValueError("Invalid cmap header")
    num_sub = struct.unpack(">H", data[cmap_off + 2 : cmap_off + 4])[0]
    unicode_sub_offsets: list[int] = []
    for i in range(num_sub):
        rec = cmap_off + 4 + i * 8
        if rec + 8 > cmap_off + cmap_len:
            break
        plat, enc, sub_off = struct.unpack(">HHI", data[rec : rec + 8])
        if plat == 0 or (plat == 3 and enc in (1, 10)):
            abs_off = cmap_off + sub_off
            if abs_off + 4 <= len(data):
                unicode_sub_offsets.append(abs_off)

    if not unicode_sub_offsets:
        raise ValueError("No Unicode cmap subtable")

    def has_cp(cp: int) -> bool:
        for off in unicode_sub_offsets:
            fmt = struct.unpack(">H", data[off : off + 2])[0]
            if fmt == 4:
                if off + 14 > len(data):
                    continue
                seg_count = struct.unpack(">H", data[off + 6 : off + 8])[0] // 2
                end_base = off + 14
                start_base = end_base + seg_count * 2 + 2
                if start_base + seg_count * 2 > len(data):
                    continue
                for s in range(seg_count):
                    end_c = struct.unpack(">H", data[end_base + s * 2 : end_base + s * 2 + 2])[0]
                    start_c = struct.unpack(">H", data[start_base + s * 2 : start_base + s * 2 + 2])[0]
                    if end_c == 0xFFFF and start_c == 0xFFFF:
                        break
                    if start_c <= cp <= end_c:
                        return True
            elif fmt == 12:
                if off + 16 > len(data):
                    continue
                num_groups = struct.unpack(">I", data[off + 12 : off + 16])[0]
                grp_base = off + 16
                for g in range(min(num_groups, 65536)):
                    rec_off = grp_base + g * 12
                    if rec_off + 12 > len(data):
                        break
                    sc, ec, _ = struct.unpack(">III", data[rec_off : rec_off + 12])
                    if sc <= cp <= ec:
                        return True
        return False

    has_latin = all(has_cp(cp) for cp in (0x41, 0x61, 0x30, 0x39))  # A, a, 0, 9
    if not has_latin:
        raise ValueError("Missing basic Latin glyphs")

    has_devanagari = has_cp(0x0905) and has_cp(0x0915)  # अ, क
    is_variable = "fvar" in tables

    return {
        "hasDevanagariCmap": has_devanagari,
        "isVariable": is_variable,
    }


def collect_repo_tree() -> tuple[dict[str, set[str]], list[str]]:
    root_url = f"https://api.github.com/repos/google/fonts/git/trees/{GOOGLE_FONTS_COMMIT}"
    root = json.loads(http_get(root_url).decode("utf-8"))
    family_files: dict[str, set[str]] = {}
    meta_paths: list[str] = []

    for node in root.get("tree", []):
        bucket = node.get("path")
        if bucket not in ("ofl", "apache", "ufl"):
            continue
        sub = json.loads(http_get(node["url"] + "?recursive=1").decode("utf-8"))
        if sub.get("truncated"):
            raise RuntimeError(f"Tree {bucket} unexpectedly truncated")
        for item in sub.get("tree", []):
            p = item.get("path", "")
            parts = p.split("/")
            if len(parts) < 2:
                continue
            fam_dir = f"{bucket}/{parts[0]}"
            rel_file = "/".join(parts[1:])
            family_files.setdefault(fam_dir, set()).add(rel_file)
            if rel_file == "METADATA.pb":
                meta_paths.append(f"{fam_dir}/METADATA.pb")

    return family_files, meta_paths


def build_candidate(
    fam_dir: str, files: set[str], meta_text: str
) -> dict[str, Any] | None:
    meta = parse_metadata_pb(meta_text)
    family = meta["name"].strip()
    if not family:
        return None
    font_id = slugify_id(family)
    if not font_id or font_id in EXCLUDED_IDS:
        return None

    lic = ALLOWED_LICENSES.get(meta["license"])
    cat = meta["category"]
    if not lic or cat not in ALLOWED_CATEGORIES:
        return None

    subsets = set(meta["subsets"])
    if "latin" not in subsets:
        return None

    fonts = meta["fonts"]
    normal_fonts = [f for f in fonts if f["style"] == "normal"]
    if not normal_fonts:
        return None

    # Ignore multi-variant subfamilies like Noto Color Emoji / Material Icons
    if any(tok in family.lower() for tok in ("emoji", "icons", "symbols", "barcode", "libre barcode")):
        return None

    # Prefer static Regular (400) + static Bold (700) first
    static_reg = next(
        (f for f in normal_fonts if f["weight"] == 400 and "[" not in f["filename"]),
        None,
    )
    static_bold = next(
        (f for f in normal_fonts if f["weight"] == 700 and "[" not in f["filename"]),
        None,
    )
    var_reg = next(
        (f for f in normal_fonts if "[" in f["filename"]),
        None,
    )
    has_wght_axis = any(a["tag"] == "wght" for a in meta["axes"])

    reg_file: str | None = None
    bold_file: str | None = None
    prefer_score = 0

    if static_reg and static_bold and static_reg["filename"] in files and static_bold["filename"] in files:
        reg_file = static_reg["filename"]
        bold_file = static_bold["filename"]
        prefer_score = 3
    elif var_reg and has_wght_axis and var_reg["filename"] in files:
        reg_file = var_reg["filename"]
        bold_file = None
        prefer_score = 2
    elif static_reg and static_reg["filename"] in files:
        reg_file = static_reg["filename"]
        bold_file = None
        prefer_score = 1
    else:
        return None

    is_devanagari = "devanagari" in subsets
    # Prefer smaller/normal Noto families over giant specialized ones if ties occur
    priority_rank = PRIORITY_INDEX.get(family.lower(), 10000)

    return {
        "id": font_id,
        "family": family,
        "category": cat,
        "hasDevanagari": is_devanagari,
        "license": lic,
        "fam_dir": fam_dir,
        "reg_file": reg_file,
        "bold_file": bold_file,
        "regularUrl": encode_raw_url(f"{fam_dir}/{reg_file}"),
        "boldUrl": encode_raw_url(f"{fam_dir}/{bold_file}") if bold_file else None,
        "prefer_score": prefer_score,
        "priority_rank": priority_rank,
    }


def select_candidates(candidates: list[dict[str, Any]]) -> list[dict[str, Any]]:
    # Deduplicate by id (preferring higher prefer_score then alphabetical path)
    by_id: dict[str, dict[str, Any]] = {}
    for c in candidates:
        existing = by_id.get(c["id"])
        if existing is None or c["prefer_score"] > existing["prefer_score"]:
            by_id[c["id"]] = c
    pool = list(by_id.values())

    selected: dict[str, dict[str, Any]] = {}

    # 1. Include all Devanagari-tagged families first (sorted by preference/priority)
    dev_pool = [c for c in pool if c["hasDevanagari"]]
    dev_pool.sort(key=lambda c: (c["priority_rank"] >= 10000, c["priority_rank"], -c["prefer_score"], c["family"]))
    for c in dev_pool[:65]:
        selected[c["id"]] = c

    # 2. Ensure strong representation in every category across priority + static/variable families
    quotas = {
        "SANS_SERIF": 52,
        "SERIF": 42,
        "DISPLAY": 34,
        "HANDWRITING": 32,
        "MONOSPACE": 25,
    }
    for cat, quota in quotas.items():
        cat_pool = [c for c in pool if c["category"] == cat and c["id"] not in selected]
        cat_pool.sort(key=lambda c: (c["priority_rank"] >= 10000, c["priority_rank"], -c["prefer_score"], c["family"]))
        current_in_cat = sum(1 for s in selected.values() if s["category"] == cat)
        for c in cat_pool:
            if len(selected) >= TARGET_TOTAL + 15:  # buffer in case a URL fails verification
                break
            if current_in_cat >= quota:
                break
            selected[c["id"]] = c
            current_in_cat += 1

    return list(selected.values())


def verify_and_measure_from_map(
    cand: dict[str, Any], blobs: dict[str, bytes]
) -> dict[str, Any] | None:
    try:
        reg_bytes = blobs.get(cand["regularUrl"])
        if not reg_bytes:
            raise ValueError("Missing regular font download")
        reg_info = inspect_sfnt(reg_bytes)
        reg_sha = hashlib.sha256(reg_bytes).hexdigest()
        total_size = len(reg_bytes)

        bold_sha: str | None = None
        if cand["boldUrl"]:
            bold_bytes = blobs.get(cand["boldUrl"])
            if not bold_bytes:
                raise ValueError("Missing bold font download")
            inspect_sfnt(bold_bytes)
            bold_sha = hashlib.sha256(bold_bytes).hexdigest()
            total_size += len(bold_bytes)

        has_devanagari = cand["hasDevanagari"] and reg_info["hasDevanagariCmap"]
        entry = {
            "id": cand["id"],
            "family": cand["family"],
            "category": cand["category"],
            "hasDevanagari": has_devanagari,
            "license": cand["license"],
            "regularUrl": cand["regularUrl"],
            "boldUrl": cand["boldUrl"],
            "sizeBytes": total_size,
            "sha256": reg_sha,
            "boldSha256": bold_sha,
            "isVariable": bool(reg_info["isVariable"] and cand["boldUrl"] is None),
        }
        return entry
    except Exception as exc:
        print(f"DROP {cand['id']} ({cand['family']}): {exc}", file=sys.stderr)
        return None


def main() -> int:
    print(f"Scanning google/fonts @ {GOOGLE_FONTS_COMMIT} ...")
    family_files, meta_paths = collect_repo_tree()
    print(f"Found {len(meta_paths)} family METADATA.pb files across ofl/apache/ufl.")

    meta_url_to_dir = {encode_raw_url(mp): mp.rsplit("/", 1)[0] for mp in meta_paths}
    meta_blobs = fetch_urls_batch(list(meta_url_to_dir.keys()), timeout=25, workers=12)

    candidates: list[dict[str, Any]] = []
    for url, fam_dir in meta_url_to_dir.items():
        raw = meta_blobs.get(url)
        if not raw:
            continue
        cand = build_candidate(fam_dir, family_files[fam_dir], raw.decode("utf-8", "replace"))
        if cand is not None:
            candidates.append(cand)

    print(f"Parsed {len(candidates)} eligible Latin-supporting candidates.")
    selected = select_candidates(candidates)
    print(f"Selected {len(selected)} candidates for live download + SFNT/SHA verification ...")

    font_urls: list[str] = []
    for cand in selected:
        font_urls.append(cand["regularUrl"])
        if cand["boldUrl"]:
            font_urls.append(cand["boldUrl"])
    font_blobs = fetch_urls_batch(font_urls, timeout=35, workers=8)

    verified: list[dict[str, Any]] = []
    for cand in selected:
        item = verify_and_measure_from_map(cand, font_blobs)
        if item is not None:
            verified.append(item)

    # Trim gently if buffer kept more than TARGET_TOTAL while preserving Devanagari and category diversity
    verified.sort(key=lambda e: (not e["hasDevanagari"], PRIORITY_INDEX.get(e["family"].lower(), 10000), e["family"]))
    if len(verified) > TARGET_TOTAL:
        verified = verified[:TARGET_TOTAL]

    verified.sort(key=lambda e: e["family"].lower())

    dev_count = sum(1 for e in verified if e["hasDevanagari"])
    cat_counts: dict[str, int] = {}
    lic_counts: dict[str, int] = {}
    for e in verified:
        cat_counts[e["category"]] = cat_counts.get(e["category"], 0) + 1
        lic_counts[e["license"]] = lic_counts.get(e["license"], 0) + 1

    print(f"Verified catalog size: {len(verified)} (Devanagari: {dev_count})")
    print(f"Categories: {cat_counts}")
    print(f"Licenses: {lic_counts}")

    if len(verified) < MIN_TOTAL:
        raise RuntimeError(f"Verified catalog too small: {len(verified)} < {MIN_TOTAL}")
    if dev_count < MIN_DEVANAGARI:
        raise RuntimeError(f"Insufficient Devanagari fonts: {dev_count} < {MIN_DEVANAGARI}")

    repo_root = Path(__file__).resolve().parent.parent
    out_path = repo_root / "app" / "src" / "main" / "assets" / "font_catalog.json"
    out_path.parent.mkdir(parents=True, exist_ok=True)
    payload = {
        "schemaVersion": 1,
        "commitSha": GOOGLE_FONTS_COMMIT,
        "fonts": verified,
    }
    out_path.write_text(json.dumps(payload, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"Wrote {out_path}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
