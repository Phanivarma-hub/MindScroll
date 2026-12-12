#!/usr/bin/env python3
"""Stage 1: clean the MindScroll exports into one flat table.

Reads every *.json export under --data (skips files that are not exports).
Writes:
  <out>/reels.jsonl    one row per reel view, with its text and clicks attached
  <out>/sessions.csv   one row per session file
  <out>/clean_stats.json

Usage:
  python tools/01_clean.py --data DATASETS --out analysis
"""

from __future__ import annotations

import argparse
import csv
import json
import os
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from mslib import (
    label_from_path,
    load_export,
    median,
    pct,
    user_id_from_file,
    write_json,
)

INSTAGRAM_PACKAGES = {"com.instagram.android", "com.instagram.lite"}


def iter_export_paths(root: str):
    for base, _dirs, files in os.walk(root):
        for name in sorted(files):
            if name.lower().endswith(".json"):
                yield os.path.join(base, name)


def parse_json_list(raw, fallback=None):
    if not raw:
        return fallback if fallback is not None else []
    if isinstance(raw, list):
        return raw
    try:
        value = json.loads(raw)
        return value if isinstance(value, list) else (fallback or [])
    except Exception:
        return fallback if fallback is not None else []


def caption_for_time(snapshots, ts):
    """Nearest text snapshot to a timestamp, within 90 s."""
    best, best_gap = None, None
    for snap in snapshots:
        stamp = snap.get("endTime") or snap.get("timestamp") or snap.get("startTime")
        if not stamp:
            continue
        gap = abs(stamp - ts)
        if gap <= 90000 and (best_gap is None or gap < best_gap):
            best, best_gap = snap, gap
    return best


def clean_file(path: str):
    data = load_export(path)
    if data is None:
        return None

    user = user_id_from_file(path)
    label = label_from_path(path)
    reels = sorted(data.get("reelViews") or [], key=lambda r: r.get("startEpoch") or 0)
    ocr = data.get("ocrSnapshots") or []
    snaps = data.get("textSnapshots") or []
    clicks = data.get("clickEvents") or []
    sessions = data.get("appSessions") or []

    engagement_clicks = [c for c in clicks if c.get("isEngagement")]
    clicks_by_reel: dict[int, list[str]] = {}
    for click in engagement_clicks:
        rid = click.get("reelId")
        if rid is None:
            continue
        clicks_by_reel.setdefault(rid, []).append(str(click.get("viewId") or "unknown"))

    # One reel gets read at several checkpoints. The same line comes back each time,
    # so keep each line once, in first-seen order. Without this, a single reel can
    # add the same word 20 times and drown the corpus counts.
    ocr_by_reel: dict[int, list[str]] = {}
    seen_by_reel: dict[int, set[str]] = {}
    for snap in ocr:
        rid = snap.get("reelId")
        if rid is None:
            continue
        lines = parse_json_list(snap.get("linesJson"))
        seen = seen_by_reel.setdefault(rid, set())
        bucket = ocr_by_reel.setdefault(rid, [])
        for line in lines:
            text = str(line).strip()
            key = text.lower()
            if text and key not in seen:
                seen.add(key)
                bucket.append(text)

    rows = []
    captions_linked = 0
    for idx, reel in enumerate(reels):
        rid = reel.get("reelId")
        start = reel.get("startEpoch") or 0
        snap = caption_for_time(snaps, start) if snaps else None
        caption = (snap or {}).get("caption") or ""
        hashtags = (snap or {}).get("hashtags") or ""
        if snap is not None:
            captions_linked += 1
        ocr_lines = ocr_by_reel.get(rid, [])
        author = (reel.get("author") or "").strip()
        click_ids = clicks_by_reel.get(rid, [])
        raw_text = " ".join(
            [author, caption, hashtags] + ocr_lines
        )
        rows.append(
            {
                "file": os.path.basename(path),
                "path": os.path.relpath(path, os.path.dirname(os.path.dirname(path))),
                "user": user,
                "label": label,
                "idx": idx,
                "reel_id": rid,
                "author": author,
                "dwell_ms": int(reel.get("dwellMs") or 0),
                "dwell_class": reel.get("dwellClass") or "",
                "direction": reel.get("direction") or "",
                "engaged": bool(reel.get("engaged")),
                "comments_open": bool(reel.get("commentsOpen")),
                "start": int(start),
                "end": int(reel.get("endEpoch") or 0),
                "clicks": len(click_ids),
                "click_ids": ",".join(click_ids),
                "has_caption": bool(caption),
                "has_hashtags": bool(hashtags),
                "ocr_lines": len(ocr_lines),
                "raw_text": raw_text.strip(),
            }
        )

    ig_ms = sum(
        int(s.get("durationMs") or 0)
        for s in sessions
        if (s.get("packageName") in INSTAGRAM_PACKAGES) and s.get("isWatched", True)
    )
    total_ms = sum(int(s.get("durationMs") or 0) for s in sessions)
    if not ig_ms:
        ig_ms = total_ms

    dwells = [r["dwell_ms"] for r in rows]
    n = len(rows)
    session_row = {
        "file": os.path.basename(path),
        "user": user,
        "label": label,
        "reels": n,
        "minutes": round(ig_ms / 60000.0, 2),
        "reels_per_min": round(n / (ig_ms / 60000.0), 2) if ig_ms else 0.0,
        "median_dwell_s": round(median(dwells) / 1000.0, 2),
        "pct_lt_2s": pct(sum(1 for d in dwells if d < 2000), n),
        "pct_lt_5s": pct(sum(1 for d in dwells if d < 5000), n),
        "pct_ge_5s": pct(sum(1 for d in dwells if d >= 5000), n),
        "pct_ge_15s": pct(sum(1 for d in dwells if d >= 15000), n),
        "pct_back": pct(sum(1 for r in rows if r["direction"] == "BACK"), n),
        "pct_unique_author": pct(len({r["author"] for r in rows if r["author"]}), n),
        "engagement_clicks": len(engagement_clicks),
        "clicks_per_min": round(len(engagement_clicks) / (ig_ms / 60000.0), 2) if ig_ms else 0.0,
        "comments_opened": sum(1 for r in rows if r["comments_open"]),
        "ocr_snapshots": len(ocr),
        "text_snapshots": len(snaps),
        "captions_linked": captions_linked,
        "reels_with_ocr": len(ocr_by_reel),
        "avg_chars_per_reel": round(sum(len(r["raw_text"]) for r in rows) / n, 1) if n else 0,
        "app_version": data.get("appVersion") or "",
    }
    return session_row, rows


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--data", default="DATASETS")
    parser.add_argument("--out", default="analysis")
    args = parser.parse_args()

    started = time.time()
    os.makedirs(args.out, exist_ok=True)

    sessions, all_rows = [], []
    skipped = 0
    for path in iter_export_paths(args.data):
        result = clean_file(path)
        if result is None:
            skipped += 1
            continue
        session_row, rows = result
        sessions.append(session_row)
        all_rows.extend(rows)
        print(
            f"  {session_row['label']:<10} {session_row['user']:<12} "
            f"reels={session_row['reels']:<4} min={session_row['minutes']:<6} "
            f"median={session_row['median_dwell_s']}s"
        )

    reels_path = os.path.join(args.out, "reels.jsonl")
    with open(reels_path, "w", encoding="utf-8") as fh:
        for row in all_rows:
            fh.write(json.dumps(row, ensure_ascii=False) + "\n")

    csv_path = os.path.join(args.out, "sessions.csv")
    if sessions:
        with open(csv_path, "w", encoding="utf-8", newline="") as fh:
            writer = csv.DictWriter(fh, fieldnames=list(sessions[0].keys()))
            writer.writeheader()
            writer.writerows(sessions)

    total_ms = sum(s["minutes"] for s in sessions) * 60000
    stats = {
        "data_dir": args.data,
        "files_used": len(sessions),
        "files_skipped": skipped,
        "users": sorted({s["user"] for s in sessions}),
        "reels": len(all_rows),
        "minutes": round(total_ms / 60000.0, 1),
        "reels_per_min": round(len(all_rows) / (total_ms / 60000.0), 2) if total_ms else 0,
        "seconds_taken": round(time.time() - started, 2),
        "outputs": [reels_path, csv_path],
    }
    write_json(os.path.join(args.out, "clean_stats.json"), stats)

    print()
    print(f"files used={stats['files_used']} skipped={stats['files_skipped']}")
    print(f"users={len(stats['users'])} reels={stats['reels']} minutes={stats['minutes']}")
    print(f"wrote {reels_path} and {csv_path} in {stats['seconds_taken']}s")
    if not stats["files_used"]:
        print("WARNING: no export files found. Put the JSON exports under --data.")
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
