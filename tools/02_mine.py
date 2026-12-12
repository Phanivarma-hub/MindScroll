#!/usr/bin/env python3
"""Stage 2: mine the cleaned reels for topics, interest and action coverage.

Reads <dir>/reels.jsonl from stage 1.
Writes to <dir>:
  tokens.csv      words ranked by content score (tf x idf), after cleaning
  bigrams.csv     two-word phrases, which name topics better than single words
  categories.csv  topic category totals, per user
  actions.csv     which one-tap action each reel can feed
  profile.json    per-user interest profile (what they watch, weighted by interest)
  summary.json    the headline numbers
  report.md       a short readable report

Usage:
  python tools/02_mine.py --dir analysis
"""

from __future__ import annotations

import argparse
import csv
import json
import math
import os
import sys
import time
from collections import Counter, defaultdict

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from mslib import (
    LEXICON,
    UI_BLACKLIST,
    WORD_TO_CATEGORIES,
    lexicon_hit,
    median,
    pct,
    read_jsonl,
    tokens,
    write_json,
)

PLACES = {
    "vizag", "visakhapatnam", "hyderabad", "vijayawada", "guntur", "tirupati",
    "warangal", "nellore", "kakinada", "rajahmundry", "beach", "city",
    "telangana", "andhra", "bengaluru", "bangalore", "chennai", "mumbai",
    "delhi", "goa",
}

CORPUS_STOP_SHARE = 0.25  # a word on 1 in 4 reels says nothing about a topic
MIN_DF = 2                # a word seen on one reel only is usually OCR noise


def load_learned_filler(directory: str) -> set[str]:
    """Words stage 3 decided are filler. Empty set when stage 3 has not run."""
    path = os.path.join(directory, "learned_filler.csv")
    if not os.path.exists(path):
        return set()
    learned = set()
    with open(path, encoding="utf-8", newline="") as fh:
        for row in csv.DictReader(fh):
            if row.get("decision") == "filler":
                learned.add(row["word"])
    return learned


def interest_weight(row: dict) -> float:
    """How much the user wanted this reel.

    Fast skip with no click -> 0 (they did not want it).
    Otherwise: base 1, plus dwell (log), plus 2 for each engagement click.
    """
    dwell = row["dwell_ms"]
    clicks = row["clicks"]
    if dwell < 2000 and clicks == 0:
        return 0.0
    weight = 1.0 + math.log1p(dwell / 5000.0) + 2.0 * clicks
    if row.get("comments_open"):
        weight += 1.0
    return round(weight, 3)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--dir", default="analysis")
    args = parser.parse_args()

    started = time.time()
    reels_path = os.path.join(args.dir, "reels.jsonl")
    if not os.path.exists(reels_path):
        print(f"missing {reels_path}. Run tools/01_clean.py first.")
        return 1

    rows = list(read_jsonl(reels_path))
    if not rows:
        print("no reels found")
        return 1

    # ---- pass 1: how often does each word appear across reels? ----
    df = Counter()
    raw_tokens_per_reel = []
    for row in rows:
        toks = tokens(row["raw_text"])
        raw_tokens_per_reel.append(len(toks))
        for tok in set(toks):
            df[tok] += 1

    n_reels = len(rows)
    corpus_stop = {
        tok
        for tok, count in df.items()
        if count >= CORPUS_STOP_SHARE * n_reels
        and tok not in WORD_TO_CATEGORIES
        and len(tok) < 12
    }

    # ---- pass 2: clean text, match topics, score interest ----
    learned_filler = load_learned_filler(args.dir) - set(WORD_TO_CATEGORIES)
    if learned_filler:
        print(f"learned filler filter: {len(learned_filler)} words (from stage 3)")

    kept_per_reel = []
    tok_tf = Counter()
    tok_users = defaultdict(set)
    bigram_tf = Counter()
    bigram_users = defaultdict(set)
    cat_counts = Counter()
    cat_weight = Counter()
    cat_users = defaultdict(set)
    user_rows = defaultdict(list)
    user_cats = defaultdict(Counter)
    user_cat_weight = defaultdict(Counter)
    user_tokens = defaultdict(Counter)
    user_bigrams = defaultdict(Counter)
    user_authors = defaultdict(Counter)
    user_actions = defaultdict(Counter)
    dropped = Counter()
    lexicon_words = set(WORD_TO_CATEGORIES)

    for row in rows:
        user = row["user"]
        author_toks = set(tokens(row["author"]))
        clean = []
        for tok in tokens(row["raw_text"]):
            if tok in author_toks:
                dropped["author_name"] += 1
                continue
            if tok in UI_BLACKLIST:
                dropped["ui_word"] += 1
                continue
            if tok in corpus_stop:
                dropped["corpus_stop"] += 1
                continue
            hit = lexicon_hit(tok)
            if hit and hit != tok:
                dropped["ocr_typo_fixed"] += 1
                tok = hit
            if tok not in lexicon_words and df.get(tok, 0) < MIN_DF:
                dropped["one_reel_only"] += 1
                continue
            if tok in learned_filler:
                dropped["learned_filler"] += 1
                continue
            clean.append(tok)

        kept_per_reel.append(len(clean))
        weight = interest_weight(row)
        row["weight"] = weight

        cats = Counter()
        for tok in clean:
            tok_tf[tok] += 1
            tok_users[tok].add(user)
            user_tokens[user][tok] += 1
            for cat in WORD_TO_CATEGORIES.get(tok, []):
                cats[cat] += 1

        pairs = [(clean[i], clean[i + 1]) for i in range(len(clean) - 1)]
        for pair in pairs:
            bigram_tf[pair] += 1
            bigram_users[pair].add(user)
            user_bigrams[user][pair] += 1

        row["topics"] = []
        if cats:
            top_cat = cats.most_common(1)[0][0]
            row["topics"] = sorted(cats)
            cat_counts[top_cat] += 1
            cat_weight[top_cat] += weight
            cat_users[top_cat].add(user)
            user_cats[user][top_cat] += 1
            user_cat_weight[user][top_cat] += weight

        if row["author"]:
            user_authors[user][row["author"]] += 1
        if row["author"]:
            user_actions[user]["open_author"] += 1
        if cats:
            user_actions[user]["youtube_topic_search"] += 1
        if any(t in PLACES for t in clean):
            user_actions[user]["maps_place"] += 1
        if row.get("has_hashtags") or "#" in row["raw_text"]:
            user_actions[user]["open_hashtag"] += 1
        user_actions[user]["save_local"] += 1

        user_rows[user].append(row)

    def idf(word: str) -> float:
        return math.log((n_reels + 1.0) / (df.get(word, 1) + 1.0))

    def content_score(word: str) -> float:
        return tok_tf[word] * idf(word)

    top_words = sorted(tok_tf, key=content_score, reverse=True)
    kept_bigrams = [
        (pair, count) for pair, count in bigram_tf.items() if count >= 2
    ]
    top_bigrams = sorted(kept_bigrams, key=lambda pc: pc[1] * (1 + 0.5 * len(pc[0][0])), reverse=True)

    # ---- summaries ----
    users = sorted(user_rows)
    with_topic = sum(1 for r in rows if r["topics"])
    with_author = sum(1 for r in rows if r["author"])
    interest_reels = [r for r in rows if r["weight"] > 0]
    labeled = sorted({r["label"] for r in rows})
    elapsed = time.time() - started

    summary = {
        "reels": n_reels,
        "users": len(users),
        "files": len({r["file"] for r in rows}),
        "labels": labeled,
        "reels_per_second_clean": round(n_reels / elapsed, 1) if elapsed else 0,
        "tokens_raw_per_reel": round(sum(raw_tokens_per_reel) / n_reels, 1),
        "tokens_clean_per_reel": round(sum(kept_per_reel) / n_reels, 1),
        "distinct_tokens": len(tok_tf),
        "distinct_bigrams": len(kept_bigrams),
        "corpus_stopwords": len(corpus_stop),
        "pct_reels_with_author": pct(with_author, n_reels),
        "pct_reels_with_topic": pct(with_topic, n_reels),
        "interest_reels": len(interest_reels),
        "pct_interest_reels": pct(len(interest_reels), n_reels),
        "dropped": dict(dropped.most_common()),
        "seconds_taken": round(elapsed, 3),
        "top_bigrams": [f"{a} {b}" for (a, b), _ in top_bigrams[:15]],
        "categories": {
            cat: {
                "reels": cat_counts.get(cat, 0),
                "weight": round(cat_weight.get(cat, 0.0), 1),
                "users": len(cat_users.get(cat, set())),
            }
            for cat in LEXICON
        },
    }

    profile = {}
    for user in users:
        rs = user_rows[user]
        words = sorted(user_tokens[user], key=lambda w: user_tokens[user][w] * idf(w), reverse=True)
        pairs = sorted(user_bigrams[user].items(), key=lambda pc: pc[1], reverse=True)
        repeats = sum(1 for r in rs if user_authors[user].get(r["author"], 0) > 1)
        total_weight = sum(user_cat_weight[user].values()) or 1.0
        top3_weight = sum(w for _, w in user_cat_weight[user].most_common(3))
        profile[user] = {
            "reels": len(rs),
            "median_dwell_s": round(median([r["dwell_ms"] for r in rs]) / 1000.0, 2),
            "interest_reels": sum(1 for r in rs if r["weight"] > 0),
            "top_categories_by_weight": [
                {"category": c, "weight": round(w, 1)}
                for c, w in user_cat_weight[user].most_common(5)
            ],
            "top_authors": [a for a, _ in user_authors[user].most_common(5)],
            "top_words": words[:15],
            "top_bigrams": [f"{a} {b}" for (a, b), _ in pairs[:10]],
            "repeat_author_share": pct(repeats, len(rs)),
            "top3_category_weight_share": pct(int(round(top3_weight)), int(round(total_weight or 1))),
            "action_coverage": {
                action: pct(count, len(rs))
                for action, count in sorted(user_actions[user].items())
            },
        }

    # ---- write csvs ----
    with open(os.path.join(args.dir, "tokens.csv"), "w", encoding="utf-8", newline="") as fh:
        writer = csv.writer(fh)
        writer.writerow(["rank", "word", "tf", "df", "users", "content_score", "category"])
        for rank, word in enumerate(top_words[:400], 1):
            cats = WORD_TO_CATEGORIES.get(word, [])
            writer.writerow([rank, word, tok_tf[word], df.get(word, 0),
                             len(tok_users[word]), round(content_score(word), 1), "|".join(cats)])

    with open(os.path.join(args.dir, "bigrams.csv"), "w", encoding="utf-8", newline="") as fh:
        writer = csv.writer(fh)
        writer.writerow(["rank", "phrase", "count", "users", "categories"])
        for rank, (pair, count) in enumerate(top_bigrams[:300], 1):
            cats = sorted({c for w in pair for c in WORD_TO_CATEGORIES.get(w, [])})
            writer.writerow([rank, " ".join(pair), count, len(bigram_users[pair]), "|".join(cats)])

    with open(os.path.join(args.dir, "categories.csv"), "w", encoding="utf-8", newline="") as fh:
        writer = csv.writer(fh)
        writer.writerow(["category", "reels", "weight", "users", *users])
        for cat in LEXICON:
            writer.writerow(
                [cat, cat_counts.get(cat, 0), round(cat_weight.get(cat, 0.0), 1),
                 len(cat_users.get(cat, set())), *[user_cats[u].get(cat, 0) for u in users]]
            )

    actions = sorted({a for u in user_actions for a in user_actions[u]})
    with open(os.path.join(args.dir, "actions.csv"), "w", encoding="utf-8", newline="") as fh:
        writer = csv.writer(fh)
        writer.writerow(["user", "reels", *actions])
        for user in users:
            total = len(user_rows[user])
            writer.writerow([user, total,
                             *[pct(user_actions[user].get(a, 0), total) for a in actions]])

    write_json(os.path.join(args.dir, "summary.json"), summary)
    write_json(os.path.join(args.dir, "profile.json"), profile)

    # ---- report ----
    lines = []
    add = lines.append
    add("# MindScroll dataset report")
    add("")
    add(f"Generated by `tools/02_mine.py` in {summary['seconds_taken']}s "
        f"({summary['reels_per_second_clean']} reels/s).")
    add("")
    add("## Corpus")
    add("")
    add(f"- files: {summary['files']}, users: {summary['users']}, reels: {summary['reels']}")
    add(f"- labels present: {', '.join(labeled)}")
    add(f"- words per reel: {summary['tokens_raw_per_reel']} raw -> {summary['tokens_clean_per_reel']} kept")
    add(f"- distinct kept words: {summary['distinct_tokens']}, kept two-word phrases: {summary['distinct_bigrams']}")
    add(f"- reels with an author: {summary['pct_reels_with_author']}%")
    add(f"- reels with a topic category: {summary['pct_reels_with_topic']}%")
    add(f"- reels the user seemed to want: {summary['pct_interest_reels']}% ({summary['interest_reels']})")
    add("")
    add("## What cleaning removed")
    add("")
    for key, value in summary["dropped"].items():
        add(f"- {key}: {value}")
    add("")
    add("## Top two-word phrases")
    add("")
    for phrase in summary["top_bigrams"]:
        add(f"- {phrase}")
    add("")
    add("## Categories over the whole corpus")
    add("")
    add("| category | reels | users | interest weight |")
    add("|---|---|---|---|")
    for cat, data in sorted(summary["categories"].items(), key=lambda kv: -kv[1]["reels"]):
        if data["reels"]:
            add(f"| {cat} | {data['reels']} | {data['users']} | {data['weight']} |")
    add("")
    add("## Per user")
    add("")
    for user in users:
        p = profile[user]
        top_cats = ", ".join(
            "{} ({})".format(c["category"], c["weight"]) for c in p["top_categories_by_weight"]
        )
        add(f"### {user}")
        add("")
        add(f"- reels: {p['reels']}, median dwell: {p['median_dwell_s']}s, wanted: {p['interest_reels']}")
        add("- top categories: " + (top_cats or "none"))
        add(f"- top authors: {', '.join(p['top_authors']) or 'none'}")
        add(f"- reels whose author appears again: {p['repeat_author_share']}%")
        add(f"- interest weight inside the top 3 categories: {p['top3_category_weight_share']}%")
        add(f"- top phrases: {', '.join(p['top_bigrams'][:8]) or 'none'}")
        add(f"- top words: {', '.join(p['top_words'][:12]) or 'none'}")
        add(f"- action coverage: {json.dumps(p['action_coverage'])}")
        add("")
    add("## Files")
    add("")
    add("`tokens.csv`, `bigrams.csv`, `categories.csv`, `actions.csv`, `profile.json`, `summary.json`")

    with open(os.path.join(args.dir, "report.md"), "w", encoding="utf-8") as fh:
        fh.write("\n".join(lines) + "\n")

    print("\n".join(lines[:34]))
    print(f"...\nreport: {os.path.join(args.dir, 'report.md')}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
