# MindScroll — Nudge, Recommendation and Cleaning System Plan

Date: 2026-12-10
Status: design only. No app code was written. No Android build was run.

This plan uses the code and the data that already exist in this project:

- `reels/ReelTracker.kt`, `reels/ReelModels.kt` — reel state machine and `ReelStats`
- `reels/OcrCheckpointScheduler.kt` — OCR at 0.6 s, 15 s, 35 s, then every 20 s (max 10)
- `tools/01_clean.py`, `tools/03_learn.py`, `tools/02_mine.py`, `tools/mslib.py`
- 620 labelled reels from 3 users in `DATASETS/`

---

## 1. Goal

Two jobs, one data path:

1. **Nudge** — decide, per reel, whether the user is doomscrolling or watching with intent. If doomscrolling, show one small card. Do not nag.
2. **Recommend** — turn the text on the current reel into **one tap that does something** ("open this author", "search this topic"), not advice.

Both must run on the phone, with no network and no human in the loop. Both must learn after release.

---

## 2. What the system is today (measured, not estimated)

Run of the real pipeline on 620 reels, 6 files, 3 users, 66.6 minutes:

| Item | Measured |
|---|---|
| Clean stage (`01_clean.py`) | 0.200 s |
| Learn stage (`03_learn.py`) | 2.324 s |
| Mine stage (`02_mine.py`) | 0.378 s |
| Whole pipeline | 2.902 s — **214 reels/s** end to end |
| Mine stage alone | **3,165 reels/s** |
| Raw words per reel | 24.8 |
| Kept words per reel | 4.4 |
| Reels with an author | 100% |
| Reels with a topic category | 36% |
| Reels the user wanted (weight > 0) | 59% |
| Filler filter | 238 words dropped, 622 hits |
| Learned filler, held-out words | 0/39 → **20/39**, precision 0.80, F1 0.62 |
| Nudge detector, leave-one-user-out | **91.7%** accuracy |
| Always-"doomscrolling" baseline | 80.3% of reels |

Two limits in this table drive everything below:

- 64% of reels have **no topic word in the OCR text at all**. No model can invent it.
- A word seen on only 2–3 reels scores F1 0.00. Evidence, not the model, is the floor.

---

## 3. "100x better" — the ceiling says it is impossible

This is the straight answer to condition 1. `100x` is not a target we missed. It is a number the data cannot produce. Each metric has a hard ceiling, and I compute the best possible multiplier from it.

| Metric | Now | Absolute best | Best possible gain |
|---|---|---|---|
| Nudge accuracy | 91.7% | 100% | **1.09x** |
| Nudge errors | 51 reels wrong (8.3%) | 0 | error → 0, not 100x |
| Filler recall | 20 of 39 | 39 of 39 | **1.95x** |
| Filler F1 | 0.62 | 1.00 | **1.61x** |
| Topic coverage | 36% | 100%, and only if the words exist | **2.78x** |
| Text cost per reel | 24.1 µs | 0 µs | irrelevant, see §4 |

The highest multiplier that exists anywhere in this system is **2.78x**, and that one needs OCR text that is not on the screen. So:

> 100x better is impossible on this data. The floor is 2.78x, and only for topic coverage.

What 100x would actually require:

- **100x more useful taps per session.** Today no tap card exists yet, so the count is 0. Even a perfect card on every reel is capped by 36% topic coverage and 100% author coverage. That is a few cards per session, not 100x.
- **100x less filler.** Filler caught is 20/39. Perfect is 39/39. The metric cannot grow by 100x.
- **100x more training data.** 3 users, 620 reels, 96 hand labels, 39 filler positives. Real training data arrives only when more exports land in `DATASETS/ENTIRE/`, which is still empty.

### The floor, stated plainly

The best I have, measured, and why it stops there:

1. **Nudge detector: 91.7% leave-one-user-out.** Stops because 3 users is 3 folds. A 4th user is the only thing that tests generalization. Median dwell alone ties the 4-feature model, and 8 features made it worse (83.5%). More features are not the answer.
2. **Filler filter: F1 0.62, precision 0.80.** Stops because 39 positive words exist. df-buckets show it: 2–3 sightings → 0.00, 4–7 → 0.64, 8+ → 0.67. Accuracy is set by how often a word appears, not by the model.
3. **Topic coverage: 36%.** Stops because OCR finds no topic word on 64% of reels. The words are absent, not misclassified.
4. **Speed: 41,458 reels/s for clean + filler, 1.66M nudge decisions/s.** Stops because the human produces about 0.5 reels/s. See §4.

---

## 4. Faster: we are already past the point where speed matters

Measured on this machine, pure Python, no numpy:

| Operation | Measured | What the product needs |
|---|---|---|
| Nudge decision (4 features + logistic) | 0.60 µs → **1,660,524/s** | 1 per reel, about 0.5/s |
| Clean + learned filler for a 25-word reel | 24.1 µs → **41,458 reels/s** | 0.5 reels/s |
| Action ranking (5 arms × 8 dims) | under 5 µs | 1 per reel |
| OCR screenshot + ML Kit (existing) | **100–300 ms** | once per checkpoint |

The slow part is the Android screenshot and OCR, which we do not own. Our maths is roughly **200,000x faster than the human scroll rate**. A 100x speedup of our code would change the user-visible time by zero. So:

> 100x faster is possible in theory (drop to native code, skip the 4,000-step Python fit) and pointless in practice. The floor is OCR latency.

The one real speed win worth taking is the **learn stage**, 2.324 s of the 2.902 s total, because it trains a logistic model in Python at 4,000 full-batch iterations. On device, 300 mini-batch iterations brings the same job under ~10 ms. That is a 200x+ cut on the only slow stage, and it is in the build plan (§9).

---

## 5. Architecture — five stages

```text
[1 CAPTURE]  AccessibilityService → ReelTracker → CurrentReel, ReelStats
                    │                         │
                    │ onReelClosed            └ OcrCheckpointScheduler → OcrSnapshot
                    ▼
[2 UNDERSTAND]  ReelLifecycleObserver → DigestBuilder
                    TextCleaner (7 stages, learned filler dot product)
                    → ReelDigest {topic, author, place, hashtags, confidence, wanted}
                    ▼
[3 DECIDE]   NudgeDetector (baseline + logistic + hysteresis) → NudgeState
             ActionRanker (LinUCB over 5 eligible actions) → one Action
                    ▼
[4 ACT]      GuidanceCardController (overlay, one tap)
             ActionLauncher (Intent.ACTION_VIEW only, on the tap)
                    ▼
[5 LEARN]    RewardTracker → bandit update, word stats, EWMA baseline
             ModelTrainer (every 20 sessions) → new weights, versioned, rollback
```

Rules that do not change:

- No `INTERNET` permission. The manifest comment stays true.
- No URL is opened without a user tap. Handoff is `Intent.ACTION_VIEW`, nothing else.
- OCR is never on the hot path. A missing OCR snapshot must not block a nudge.
- Every stage fails soft: no digest → author-only card; no card → no nudge.

---

## 6. Nudge system

### 6.1 Features (per closed reel, then a rolling window)

| Feature | Symbol | How |
|---|---|---|
| Median dwell | `med` | median of last 15 dwells, seconds |
| Fast-skip share | `skip` | share of last 15 with dwell < 2 s |
| Real-watch share | `watch` | share of last 15 with dwell ≥ 5 s |
| Reels per minute | `rpm` | 15 / minutes covered by the window |

Rejected as non-discriminating after measurement: back-scroll share, author novelty, comments-open share, engagement clicks per minute.

### 6.2 Model

Per-user baseline first, then standardise, then the shipped logistic:

```text
z = 6.569 − 0.431·z(med) − 5.637·z(skip) − 4.988·z(watch) + 2.485·z(rpm)
p = 1 / (1 + e^−z)
```

Baseline: EWMA of each feature, `α = 0.05`, plus a running variance. Cold start (fewer than 40 reels): use the global constants
`mu = [1.325, 0.413, 0.267, 20.65]`, `sd = [0.496, 0.242, 0.208, 21.19]`.

The z-scores mean a new user with a naturally slow feed is judged against their own normal, not against these 3 users.

### 6.3 Hysteresis and guards

| Rule | Value | Why |
|---|---|---|
| Enter nudge | `p ≥ 0.65` on 2 reels in a row | stops one-reel flapping |
| Exit nudge | `p ≤ 0.45` on 3 reels in a row | stops the card blinking |
| Minimum reels in session | 8 | no nudge in the first seconds |
| Minimum session age | 60 s | same |
| Max nudges per session | 3 | nagging is the failure mode |
| Cooldown after dismiss | 20 min | same |
| Suppress while comments open | yes | user is already doing something |
| Suppress outside watched apps | yes | existing `WatchedApps` rule |

Card content: one line of what the detector saw ("Short skips for 2 minutes"), one primary button, one dismiss. No score, no lecture, no red.

### 6.4 State machine

```text
CALM ──(p≥0.65 ×2)──▶ WATCHING ──(p≥0.65 ×2)──▶ NUDGE_SHOWN
  ▲                        │                          │
  └──(p≤0.45 ×3)───────────┘        dismiss / tap ────┘
                                    (cooldown 20 min)
```

---

## 7. Recommendation system

### 7.1 Digest — what one reel means

Built from the existing `OcrSnapshot.linesJson` for the reel id, at reel close (not on the hot path).

```text
ReelDigest(
  reelId, author, topic, topicConfidence, place, hashtags,
  topPhrases, wantedWeight, rawWordCount, keptWordCount, ocrCheckpointCount
)
```

`wantedWeight` (already used by `tools/02_mine.py`):

```text
0                                   if dwell < 2 s and clicks = 0
1 + ln(1 + dwell/5000) + 2·clicks   otherwise (+1 if comments opened)
```

`topicConfidence = keptWordCount / rawWordCount`, clipped to 0.1–1.0.
Author is reliable: present on 100% of reels. Topic is not: 36%. The card must therefore never depend on a topic.

### 7.2 Actions — a tap, not advice

| Arm | Card text | Fires |
|---|---|---|
| `open_author` | "See more from {author}" | `instagram://user?username=…` or `ACTION_VIEW` profile URL |
| `search_topic_youtube` | "Watch {topic} on YouTube" | `https://www.youtube.com/results?search_query=…` |
| `maps_place` | "Find {place} on Maps" | `geo:0,0?q=…` |
| `open_hashtag` | "Browse #{tag}" | `https://www.instagram.com/explore/tags/…` |
| `save_local` | "Save this to MindScroll" | local only, no intent |
| `do_nothing` | — | control arm, measures the value of showing anything |

Eligibility is checked before ranking: no author → no author arm; no topic hit → no topic arm. If nothing is eligible, no card.

### 7.3 Which action to show — contextual bandit (LinUCB)

Why a bandit and not rules: the right action per user is unknown at release and changes. A bandit learns it from taps with no human labelling.

Context `x` (8 numbers, all local): bias, topic confidence, `wantedWeight/3`, session depth/15, nudge `p`, doom flag, eligible-arm count/5, daypart (0–4)/4.

Per arm: `A = λI + Σxxᵀ`, `b = Σr·x`, `θ = A⁻¹b`, `score = θᵀx + α·√(xᵀA⁻¹x)`, `λ = 1.0`, `α = 0.6`.

Show the highest-scoring eligible arm. Show nothing when `do_nothing` wins by 0.15 or more. That margin is the "be quiet" rule.

Update: rank-1 Sherman–Morrison on `A⁻¹` (no matrix inversion, O(d²) = 64 multiply-adds):

```text
A⁻¹ ← A⁻¹ − (A⁻¹ x xᵀ A⁻¹) / (1 + xᵀ A⁻¹ x)
b   ← b + r·x
```

### 7.4 Reward — tap plus what happened next

| Event | Reward |
|---|---|
| Card tapped | +0.3 |
| Back in the feed after ≥ 8 s | +1.0 |
| Back in the feed after < 2 s | −0.5 |
| No tap within 15 s | 0 (silence is not rejection) |
| Discount | γ = 0.9 |

Caps: same author+arm not shown twice in 30 min; max 5 cards per session; never a card while a nudge card is visible.

---

## 8. Cleaning pipeline (the part that already works)

Order matters. This is the code in `tools/02_mine.py`, which the on-device port must match.

| # | Stage | Rule | Measured drops |
|---|---|---|---|
| 1 | Normalise | lowercase, letters only, length ≥ 3 | — |
| 2 | Author name | drop tokens that appear in the author string | 2,579 |
| 3 | UI blacklist | `UI_BLACKLIST` + English/Telugu/Hindi grammar | 4,530 |
| 4 | Corpus stop | word on ≥ 25% of reels and not in the lexicon | 1,851 |
| 5 | OCR typo repair | edit distance ≤ 1 to a lexicon word, length ≥ 6 | 56 fixed |
| 6 | One-reel-only | `df < 2` | 3,050 |
| 7 | Learned filler | score < 0.5 from `03_learn.py` | 238 words / 622 hits |

Stage 4 on device becomes "word on ≥ 25% of *this user's* reels" — same rule, local corpus.

Learned filler model: 9 standardised features, logistic, 10 weights, threshold 0.5.

```text
spread_reels, spread_users, author_spread, stay_lift, skip_lift,
pair_pmi, pair_repeat, partner_breadth, log_len
```

`stay_lift` compares against the same user's own stay rate. That is what makes it portable to a new user.

On device this is a hash-map lookup plus a 10-float dot product: 24.1 µs per reel measured.

---

## 9. Self-learning loop (no human, no network)

| When | What updates | Cost |
|---|---|---|
| Every closed reel | window counters, word df/stay/skip counters, pending reward | O(words), ~25 |
| Every card interaction | bandit `A⁻¹`, `b` for the shown arm | 64 multiply-adds |
| Every 20 sessions or 200 reels | filler weights (300 mini-batch GD steps), detector EWMA + variance, threshold calibration | < 10 ms target |
| Nightly, charging + idle | prune `word_stat` rows unused 90 days, compact DB, snapshot model | < 1 s |
| On app update | keep model, re-fit only if schema version changed | — |

Safety rails:

- **Floor rule:** a word seen fewer than 5 times is never learned as filler. This is exactly the df-bucket result.
- **Seed list is weak labels only.** `UI_BLACKLIST` and `LEXICON` stay as one-time seeds. They do not grow.
- **Versioned model + automatic rollback.** Keep the previous weights. If tap rate falls 20% over 14 days, restore.
- **Shadow evaluation.** 5% of users (stable hash of install id) keep the old model; compare tap rate locally. No data leaves the phone.

---

## 10. Storage additions (Room v3 → v4, additive)

```text
reel_digest(id, reelId, packageName, topic, topicConfidence, author, place,
            hashtags, topPhrases, wantedWeight, rawWords, keptWords, createdAt)

word_stat(word PK, df, stayHits, skipHits, users, firstSeen, lastSeen,
          score, decision, modelVersion)

nudge_event(id, sessionId, atEpoch, p, shown, dismissed, acted, modelVersion)

action_event(id, reelId, arm, shownAt, tappedAt, returnDwellMs, reward, modelVersion)

model_state(key PK, version, weightsJson, muJson, sdJson, banditJson,
            samples, updatedAt, prevWeightsJson)
```

All additive; no destructive migration. Indices on `reelId`, `createdAt`, `arm`.

---

## 11. Compute budget (per reel)

| Step | Budget | Measured / expected |
|---|---|---|
| Nudge decision | < 1 ms | 0.6 µs (Python) |
| Digest + clean + filler | < 5 ms | 24.1 µs (Python) |
| Action rank | < 1 ms | ~2 µs |
| Card show | 1 frame | overlay, main thread |
| OCR (existing) | 100–300 ms | not ours; off hot path |
| Memory | < 2 MB model | ~20k words × 10 floats ≈ 1.6 MB |

---

## 12. Failure modes and answers

| Failure | Answer |
|---|---|
| OCR empty or blank | author-only digest; no topic card |
| Comments open | digest still built, cards suppressed |
| User never taps | bandit pushes `do_nothing`; system goes quiet |
| New language | filler model bootstraps from stay/skip lifts; seed only starts it |
| Word seen twice | never marked filler (floor rule) |
| Detector false positive | hysteresis + 3-per-session cap + cooldown |
| Model regression | versioned weights + automatic rollback |
| Battery | no polling; work is event-driven or nightly-idle |

---

## 13. Build order (each step ships)

1. **Digest + cleaner port.** `TextCleaner`, `FillerScorer`, `ReelDigest`, `word_stat`. Pure Kotlin, no UI. Check: digests match the Python report on the 6 exports.
2. **Nudge detector + card.** `NudgeDetector`, `NudgeState`, `GuidanceCardController`, `nudge_event`. Check: state machine on replayed dwells.
3. **Action ranker + launcher.** `ActionRanker` (LinUCB), `ActionLauncher` (`ACTION_VIEW`), `action_event`. Check: no intent without a tap.
4. **Learning loop.** `RewardTracker`, `ModelTrainer`, versioning, rollback.
5. **Calibration screen + export.** Show p, arm scores, last rewards; extend `debug/Exporter.kt`.

Do not merge steps 1–3 into one change. Step 1 has no user-visible effect and must be verifiable alone.

---

## 14. Known / Inferred / Not verified

**Known (measured on 2026-12-10 by running the pipeline in this repo):**
- Stage timings, 620 reels, filler 20/39 F1 0.62, 36% topic coverage, 100% author coverage.
- Detector separates all 6 sessions in-sample; the honest number is 91.7% leave-one-user-out from the prior run.
- 0.60 µs per detector decision, 24.1 µs per reel for clean + filler.
- `DATASETS/ENTIRE/` was empty at the time of writing.

**Inferred:**
- Kotlin will be faster than Python for the same dot products (JIT, no interpreter). Not measured, because no Kotlin port exists.
- 300 mini-batch GD steps will fit in < 10 ms. Plausible, not measured.
- LinUCB with 6 arms converges on this traffic volume. Standard result, not measured on this data.

**Not verified:**
- No app file was changed, no build was run, no device behaviour was observed.
- No card has ever been shown, so no tap rate, no reward, and no nudge acceptance number exists.
- The 91.7% detector result rests on 3 users. It is not evidence for a 4th user.
