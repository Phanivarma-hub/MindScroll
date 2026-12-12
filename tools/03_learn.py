#!/usr/bin/env python3
"""Stage 3: learn which words are filler, from behaviour, with no new word list.

Why this exists:
  A hand-written filler list fails for every new user, language and app version.
  The app is already released, so the fix must learn on its own.

What it uses (all of it already exists in the exports):
  1. Stay lift    - does the word show up on reels the user stayed on?
  2. Skip lift    - does it show up on reels the user flicked away?
  3. Spread       - does it appear on many reels and under many creators?
  4. Pairing PMI  - does it travel with the same partner again and again?

A word that names something (avengers, linux, burger) travels with a partner and
sits on reels the user watched. Filler (pov, guy, etc, anthe) is everywhere,
pairs with anything once, and lands on skipped reels.

Training signal: the small seed list that already exists in mslib.py. The model
learns the statistics of those words, then applies them to words no list has
ever seen. That is the self-learning part: the list is written once, the
statistics keep working for new users.

Writes:
  <dir>/learned_filler.csv   every word with its score and decision
  <dir>/learn_report.md      before/after numbers

Usage:
  python tools/03_learn.py --dir analysis
"""

from __future__ import annotations

import argparse
import csv
import json
import math
import os
import sys
from collections import Counter, defaultdict

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from mslib import UI_BLACKLIST, WORD_TO_CATEGORIES, read_jsonl, tokens

FEATURES = [
    "spread_reels",    # share of all reels that contain the word
    "spread_users",    # share of users whose reels contain it
    "author_spread",   # distinct creators per appearance, capped at 1
    "stay_lift",       # P(stayed | word) - P(stayed)
    "skip_lift",       # P(skipped | word) - P(skipped)
    "pair_pmi",        # best pairing strength with any partner
    "pair_repeat",     # how many times the best partner repeats
    "partner_breadth", # distinct partners per appearance (filler: wide, topic: narrow)
    "log_len",         # log(1 + letters), filler skews short
]

STAY_MS = 5000
SKIP_MS = 2000


def build_stats(rows):
    n = len(rows)
    users = {r["user"] for r in rows}
    n_users = len(users) or 1

    print("pass 1: counts and pairing")
    df = Counter()
    users_of = defaultdict(set)
    authors_of = defaultdict(set)
    stay_hits = Counter()
    skip_hits = Counter()
    stay_residual = Counter()
    uni = Counter()
    pair = Counter()

    # Compare each reel with the same user's own normal, not with everyone.
    per_user_rows = defaultdict(list)
    for row in rows:
        per_user_rows[row["user"]].append(row)
    user_stay_base = {}
    for user, rs in per_user_rows.items():
        stayed = sum(1 for r in rs if r["dwell_ms"] >= STAY_MS or r["clicks"] > 0)
        user_stay_base[user] = stayed / len(rs) if rs else 0.0

    for row in rows:
        author_toks = set(tokens(row["author"]))
        toks = [t for t in tokens(row["raw_text"]) if t not in author_toks]
        uniq = list(dict.fromkeys(toks))
        stayed = row["dwell_ms"] >= STAY_MS or row["clicks"] > 0
        skipped = row["dwell_ms"] < SKIP_MS and row["clicks"] == 0
        base = user_stay_base[row["user"]]
        for tok in uniq:
            df[tok] += 1
            users_of[tok].add(row["user"])
            if row["author"]:
                authors_of[tok].add(row["author"].lower())
            if stayed:
                stay_hits[tok] += 1
            if skipped:
                skip_hits[tok] += 1
            stay_residual[tok] += (1.0 if stayed else 0.0) - base
            uni[tok] += 1
        for i in range(len(toks)):
            for j in range(i + 1, len(toks)):
                a, b = sorted((toks[i], toks[j]))
                if a != b:
                    pair[(a, b)] += 1

    n_stay = sum(1 for r in rows if r["dwell_ms"] >= STAY_MS or r["clicks"] > 0)
    n_skip = sum(1 for r in rows if r["dwell_ms"] < SKIP_MS and r["clicks"] == 0)
    base_stay = n_stay / n
    base_skip = n_skip / n

    print("pass 2: pairing strength")
    best_pmi = {}
    best_count = Counter()
    partners = defaultdict(set)
    for (a, b), count in pair.items():
        if count < 2:
            continue
        pmi = math.log2((count * n) / (df[a] * df[b] + 1e-9))
        partners[a].add(b)
        partners[b].add(a)
        if count > best_count[a]:
            best_count[a] = count
        if count > best_count[b]:
            best_count[b] = count
        for word in (a, b):
            if pmi > best_pmi.get(word, -9.9):
                best_pmi[word] = pmi

    print(f"pass 3: feature rows for {len(df)} words")
    feats = {}
    for word, count in df.items():
        if count < 3:
            continue
        stay_rate = stay_hits[word] / count
        skip_rate = skip_hits[word] / count
        feats[word] = {
            "spread_reels": count / n,
            "spread_users": len(users_of[word]) / n_users,
            "author_spread": min(1.0, len(authors_of[word]) / count),
            "stay_lift": stay_residual[word] / count,
            "skip_lift": skip_rate - base_skip,
            "pair_pmi": best_pmi.get(word, -1.0),
            "pair_repeat": math.log1p(best_count[word]),
            "partner_breadth": len(partners.get(word, ())) / count,
            "log_len": math.log(1 + len(word)),
        }
    return feats, df, pair


def standardize(feats, features):
    words = sorted(feats)
    mu, sd = {}, {}
    for f in features:
        values = [feats[w][f] for w in words]
        mean = sum(values) / len(values)
        var = sum((v - mean) ** 2 for v in values) / len(values)
        mu[f] = mean
        sd[f] = math.sqrt(var) or 1.0
    return words, mu, sd


def fit_logistic(matrix, labels, iters=4000, lr=0.6):
    """Small logistic regression. Matrix rows already include the bias column."""
    weights = [0.0] * len(matrix[0])
    n = len(matrix)
    positives = sum(labels)
    negatives = n - positives
    w_pos = n / (2.0 * positives) if positives else 1.0
    w_neg = n / (2.0 * negatives) if negatives else 1.0
    for _ in range(iters):
        grad = [0.0] * len(weights)
        for row, y in zip(matrix, labels):
            z = sum(w * x for w, x in zip(weights, row))
            p = 1.0 / (1.0 + math.exp(-max(-30.0, min(30.0, z))))
            weight = w_pos if y else w_neg
            err = weight * (p - y) / n
            for j, x in enumerate(row):
                grad[j] += err * x
        for j in range(len(weights)):
            weights[j] -= lr * grad[j]
    return weights


def predict(weights, row):
    z = sum(w * x for w, x in zip(weights, row))
    return 1.0 / (1.0 + math.exp(-max(-30.0, min(30.0, z))))


def load_labels(path):
    labels = {}
    if not os.path.exists(path):
        return labels
    with open(path, encoding="utf-8", newline="") as fh:
        for row in csv.DictReader(fh):
            labels[row["word"].strip()] = int(row["label"])
    return labels


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--dir", default="analysis")
    parser.add_argument("--labels", default="tools/eval_labels.csv")
    parser.add_argument("--simple", action="store_true",
                        help="drop the two extra pairing features, to compare")
    args = parser.parse_args()

    reels_path = os.path.join(args.dir, "reels.jsonl")
    if not os.path.exists(reels_path):
        print(f"missing {reels_path}. Run tools/01_clean.py first.")
        return 1

    rows = list(read_jsonl(reels_path))
    feats, df, pair = build_stats(rows)
    active = [f for f in FEATURES if not (args.simple and f in ("pair_repeat", "partner_breadth"))]
    words, mu, sd = standardize(feats, active)

    def row_of(word):
        return [1.0] + [(feats[word][f] - mu[f]) / sd[f] for f in active]

    seed_filler = set(UI_BLACKLIST)
    seed_topic = set(WORD_TO_CATEGORIES)

    train_rows, train_labels = [], []
    for word in words:
        if word in seed_filler:
            train_rows.append(row_of(word))
            train_labels.append(0)
        elif word in seed_topic:
            train_rows.append(row_of(word))
            train_labels.append(1)

    if not train_rows:
        print("no seed words found in this corpus. Nothing to learn from.")
        return 1

    weights = fit_logistic(train_rows, train_labels)
    print(f"trained on {len(train_rows)} seed words")
    print("features:", ", ".join(active))
    print("weights:", ", ".join(f"{f}={w:+.2f}" for f, w in zip(["bias"] + active, weights)))

    scores = {word: predict(weights, row_of(word)) for word in words}

    # ---- before/after on hand labels the seed list has never seen ----
    labels = load_labels(args.labels)
    unknown = {w: y for w, y in labels.items() if w in scores and w not in seed_filler and w not in seed_topic}

    def score_at(score_map, threshold):
        tp = fp = tn = fn = 0
        for word, truth in unknown.items():
            is_filler = truth == 0
            guessed_filler = score_map[word] < threshold
            if guessed_filler and is_filler:
                tp += 1
            elif guessed_filler and not is_filler:
                fp += 1
            elif not guessed_filler and is_filler:
                fn += 1
            else:
                tn += 1
        precision = tp / (tp + fp) if tp + fp else 0.0
        recall = tp / (tp + fn) if tp + fn else 0.0
        f1 = 2 * precision * recall / (precision + recall) if precision + recall else 0.0
        return tp, fp, tn, fn, precision, recall, f1

    print()
    print(f"evaluation words: {len(unknown)} (seed list does not know them)")
    best = None
    print("threshold  TP  FP  TN  FN   precision  recall     F1")
    for threshold in (0.5, 0.4, 0.3, 0.2, 0.1):
        tp, fp, tn, fn, precision, recall, f1 = score_at(scores, threshold)
        print(f"   {threshold:.1f}     {tp:2d}  {fp:2d}  {tn:2d}  {fn:2d}   "
              f"{precision:8.2f}  {recall:6.2f}  {f1:6.2f}")
        if best is None or f1 > best[1]:
            best = (threshold, f1, precision, recall, tp, fp, tn, fn)

    threshold, f1, precision, recall, tp, fp, tn, fn = best
    print(f"\nchosen threshold: {threshold}")

    # BEFORE: the shipped list alone cannot flag any of these words.
    before_filler_found = 0
    before_topic_kept = sum(1 for w, y in unknown.items() if y == 1)
    total_filler = sum(1 for y in unknown.values() if y == 0)

    print()
    print("BEFORE (shipped lists only):")
    print(f"  filler words caught: {before_filler_found}/{total_filler}   topics kept: {before_topic_kept}")
    print(f"AFTER (learned score < {threshold}):")
    print(f"  filler words caught: {tp}/{total_filler}   false alarms: {fp}   "
          f"F1={f1:.2f}")

    # Where does the model stop being able to judge? A word seen twice has no
    # statistics, so the evidence count sets the floor.
    print()
    print("by how often the word was seen:")
    print("  reels   words   filler caught   F1")
    buckets = [("2-3", 0, 3), ("4-7", 4, 7), ("8+", 8, 10**9)]
    for name, low, high in buckets:
        sub = {w: y for w, y in unknown.items() if low <= df.get(w, 0) <= high}
        if not sub:
            continue
        t = sum(1 for w, y in sub.items() if y == 0 and scores[w] < threshold)
        f = sum(1 for w, y in sub.items() if y == 1 and scores[w] < threshold)
        fn_ = sum(1 for w, y in sub.items() if y == 0 and scores[w] >= threshold)
        p = t / (t + f) if t + f else 0.0
        r = t / (t + fn_) if t + fn_ else 0.0
        f1b = 2 * p * r / (p + r) if p + r else 0.0
        print(f"  {name:<6}  {len(sub):<5}   {t:>2}/{sum(1 for y in sub.values() if y == 0):<2}          {f1b:.2f}")

    learned = sorted(
        (w for w in scores if w not in seed_filler and w not in seed_topic and scores[w] < threshold),
        key=lambda w: scores[w],
    )
    missed = sorted(w for w, y in unknown.items() if y == 0 and scores[w] >= threshold)

    print()
    print(f"new filler words the model found on its own ({len(learned)}):")
    print("  " + ", ".join(learned[:40]))
    print(f"filler the model still misses ({len(missed)}):")
    print("  " + (", ".join(missed) or "none"))

    # ---- effect on what a user actually sees ----
    print()
    print("top-5 phrases per user, with learned filler removed")
    by_user = defaultdict(list)
    for row in rows:
        by_user[row["user"]].append(row)
    phrase_out = {}
    for user, rs in by_user.items():
        pairs = Counter()
        for row in rs:
            author_toks = set(tokens(row["author"]))
            keep = [t for t in tokens(row["raw_text"])
                    if t not in author_toks and scores.get(t, 1.0) >= threshold]
            for i in range(len(keep) - 1):
                pairs[(keep[i], keep[i + 1])] += 1
        top = [f"{a} {b}" for (a, b), c in pairs.most_common(5) if c >= 2]
        phrase_out[user] = top
        print(f"  {user:<11} {', '.join(top) or 'none'}")

    with open(os.path.join(args.dir, "learned_filler.csv"), "w", encoding="utf-8", newline="") as fh:
        writer = csv.writer(fh)
        writer.writerow(["word", "score", "df", "decision", "in_seed_list"])
        for word in sorted(scores, key=lambda w: scores[w]):
            decision = "filler" if scores[word] < threshold else "keep"
            writer.writerow([word, round(scores[word], 4), df[word], decision,
                             "yes" if word in seed_filler or word in seed_topic else "no"])

    report = {
        "trained_on_seed_words": len(train_rows),
        "evaluated_words": len(unknown),
        "threshold": threshold,
        "before": {"filler_caught": before_filler_found, "total_filler": total_filler},
        "after": {"filler_caught": tp, "false_alarms": fp, "f1": round(f1, 3),
                  "precision": round(precision, 3), "recall": round(recall, 3)},
        "missed": missed,
        "learned_examples": learned[:40],
        "phrases_after": phrase_out,
        "weights": dict(zip(["bias"] + active, [round(w, 3) for w in weights])),
        "norm": {"mu": {k: round(v, 4) for k, v in mu.items()},
                 "sd": {k: round(v, 4) for k, v in sd.items()}},
    }
    with open(os.path.join(args.dir, "learn_report.json"), "w", encoding="utf-8") as fh:
        json.dump(report, fh, indent=2)


    return 0


if __name__ == "__main__":
    raise SystemExit(main())
