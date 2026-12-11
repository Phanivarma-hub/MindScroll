# Dataset tools

Three Python scripts. Standard library only. No installs, no network.

They turn the MindScroll JSON exports into one flat table, then into numbers, then
into a learned filler filter.

## Run

Put the export files anywhere under `DATASETS/`. The label is read from the folder
name (`ENGAGED/`, `DOOMED/`). Any other folder becomes `UNLABELED`.

Order matters: clean, then learn, then mine.

```bash
export PYTHONIOENCODING=utf-8
PY=/c/Users/phani/AppData/Local/Programs/Python/Python311/python.exe
$PY tools/01_clean.py  --data DATASETS --out analysis
$PY tools/03_learn.py  --dir analysis
$PY tools/02_mine.py   --dir analysis
```

## Stage 1 — clean (`01_clean.py`)

Reads every `*.json` under `--data` that has a `reelViews` array. Writes
`reels.jsonl` (one row per reel), `sessions.csv` and `clean_stats.json`.

OCR lines are de-duplicated per reel. One reel is read at several checkpoints, so the
same line would otherwise be counted many times.

## Stage 3 — learn filler (`03_learn.py`)

Learns which words are filler from behaviour, so the word list does not grow with every
new user or language. Features per word:

| feature | meaning |
|---|---|
| spread_reels | share of reels that contain it |
| spread_users | share of users whose reels contain it |
| author_spread | distinct creators per appearance |
| stay_lift | how much more often it shows on reels the user stayed on (against that user's own normal) |
| skip_lift | how much more often it shows on reels flicked away |
| pair_pmi | best pairing strength with a partner |
| pair_repeat | how often the best partner repeats |
| partner_breadth | distinct partners per appearance |
| log_len | word length |

Labels come from the seed list in `mslib.py` (the list a human already wrote). The model
learns the *statistics* of those words, then judges words no list has seen. That is the
self-learning step: the list is written once.

Writes `learned_filler.csv` (word, score, decision) and `learn_report.json`.

`--simple` drops the two pairing features. `--labels tools/eval_labels.csv` sets the
hand-labelled check set.

## Stage 2 — mine (`02_mine.py`)

Reads `reels.jsonl` and, when present, `learned_filler.csv`. Writes `tokens.csv`,
`bigrams.csv`, `categories.csv`, `actions.csv`, `profile.json`, `summary.json` and
`report.md`.

## Cleaning rules

A word is dropped when it is the author's own name, on the UI list, filler English or
Telugu grammar, on 25% or more of reels, seen on one reel only, or learned filler.

## Adding words

`LEXICON` and `UI_BLACKLIST` live in `tools/mslib.py`. The learned model handles new
languages; the lists are only a seed.
