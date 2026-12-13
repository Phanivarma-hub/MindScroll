# MindScroll Splash Assets Manifest

## 1. Original PNG Inventory (`assets/png_original/`)
Source: `public/images/*.png` (SHA-256 identical to `app/src/main/res/drawable/mascot_*.png`). Read-only untouched copies.

| File | Dimensions | Mode / Alpha | Opaque Coverage | Subject Bounding Box (x0,y0,x1,y1) | Pose & Notes |
|---|---|---|---|---|---|
| `normal.png` | 212 × 186 | RGBA (0–255) | 42.1% | (19, 17, 191, 171) | Neutral standing Mindy; big round cream eyes with dark pupils/highlights, small smile, rosy cheeks, stubby arms & feet (cutout gaps at right arm & ankles), 2 amber spark ticks top-left |
| `exicited.png` | 190 × 187 | RGBA (0–255) | 45.4% | (14, 10, 185, 172) | Happy `^ ^` closed-arc eyes, smile, left hand on hip, floating right arm, 2 four-point amber sparkles top-right |
| `overexicited.png` | 193 × 197 | RGBA (0–255) | 39.9% | (16, 13, 187, 177) | Joyful `> <` eyes, wide open happy mouth with tongue, both arms raised, kicking right foot + motion lines, 4 amber spark ticks |
| `sad.png` | 210 × 210 | RGBA (0–255) | 45.5% | (25, 1, 193, 205) | Droopy brows, half-lidded eyes looking down, frown mouth, dangling arms, stress swirl top-left |
| `depressed.png` | 210 × 187 | RGBA (0–255) | 46.7% | (10, 19, 202, 174) | Crying eyes with light-blue tears, open distressed mouth, arms curled hugging knees, sweat/tear drops |

## 2. Traced SVGs (`assets/svg/traced/`)
Preprocessed to 1024×1024 de-fringed transparent PNGs (`assets/png_prep/`), traced via VTracer (`color-cluster`, `spline`, curated 6–9 color palette, 4 iterations), simplified with SVGO, and normalized to `viewBox="0 0 512 512"`. Solid-fill paths only.

| File | Origin | ViewBox | Colors | Paths | Size | Visual Diff vs PNG (512px) |
|---|---|---|---|---|---|---|
| `normal.svg` | traced from `normal.png` | `0 0 512 512` | 9 | 47 | 50,767 B | MAE 2.58, 5.06% |
| `exicited.svg` | traced from `exicited.png` | `0 0 512 512` | 6 | 49 | 42,175 B | MAE 2.13, 3.79% |
| `overexicited.svg` | traced from `overexicited.png` | `0 0 512 512` | 9 | 52 | 68,664 B | MAE 2.41, 5.05% |
| `sad.svg` | traced from `sad.png` | `0 0 512 512` | 9 | 44 | 39,892 B | MAE 2.28, 3.97% |
| `depressed.svg` | traced from `depressed.png` | `0 0 512 512` | 9 | 49 | 55,441 B | MAE 2.41, 4.88% |

## 3. Rig-Ready Mindy Parts (`assets/svg/mindy/parts/`)
Split from `normal` color/region clusters; hidden regions behind arms, feet, eyes, and pupils completed as clean full shapes; all `viewBox="0 0 512 512"` solid-fill paths only.

| File | Origin | ViewBox | Size | Notes |
|---|---|---|---|---|
| `body.svg` | split + hole-completed from `normal` | `0 0 512 512` | 4,021 B | Complete brain silhouette (`#F88983`) + bottom rim shadow (`#C35652`); arms/eyes/feet filled behind |
| `brain_folds.svg` | split from `normal` color clusters | `0 0 512 512` | 4,020 B | Interior brain crease contours (`#E26C66`, `#C35652`); face/eye/cheek masks clean |
| `body_highlight.svg` | authored to match `normal` lobes | `0 0 512 512` | 279 B | Top-lobe rim highlight crescents (`#FA9992`) |
| `brow_L.svg` / `brow_R.svg` | authored from `normal` | `0 0 512 512` | 706 / 735 B | Left/right rounded eyebrows (`#161514`) |
| `eye_white_L.svg` / `eye_white_R.svg` | completed full shapes | `0 0 512 512` | 421 / 401 B | Full cream ovals (`#F9E4CF`) with dark outline (`#161514`) |
| `pupil_L.svg` / `pupil_R.svg` | extracted/authored | `0 0 512 512` | 239 / 245 B | Dark ink pupils (`#161514`) |
| `eye_shine_L.svg` / `eye_shine_R.svg` | authored from `normal` | `0 0 512 512` | 224 / 224 B | Warm upper-left specular dots (`#FFF3E5`) |
| `eyelid_L.svg` / `eyelid_R.svg` | authored for blink/sleepy | `0 0 512 512` | 1,006 / 1,007 B | Upper eyelid covers (`#F88983`) with lash line (`#161514`) |
| `cheek_L.svg` / `cheek_R.svg` | authored from `normal` | `0 0 512 512` | 251 / 234 B | Rosy cheeks (`#F0736C`) |
| `mouth_smile.svg` | authored from `normal` | `0 0 512 512` | 1,155 B | Closed solid-fill smile arc (`#161514`) |
| `arm_L.svg` / `arm_R.svg` | completed into shoulder sockets | `0 0 512 512` | 319 / 308 B | Stubby hanging arms (`#F88983` + `#C35652` edge) with zero cutout gap |
| `foot_L.svg` / `foot_R.svg` | completed into hip overlap | `0 0 512 512` | 284 / 275 B | Completed legs & boots (`#F88983` + `#C35652` sole) with zero ankle gap |
| `spark_1.svg` / `spark_2.svg` | authored from `normal` | `0 0 512 512` | 195 / 191 B | Tapered rounded top-left amber spark ticks (`#F2B56B`) |

## 4. Missing Expressions (`assets/svg/mindy/expressions/`) — all `generated`
Hand-authored in Mindy's flat solid-fill vector style on shared `viewBox="0 0 512 512"`.

| File | Status | ViewBox | Size | Usage |
|---|---|---|---|---|
| `eyes_closed_sleepy.svg` | `generated` | `0 0 512 512` | 1,246 B | `Splash` 0.0s sleeping pose & late-night (`hour` 21–4) |
| `eyes_closed_blink.svg` | `generated` | `0 0 512 512` | 1,250 B | Happy `^ ^` closed blink & celebration |
| `eyes_surprised.svg` | `generated` | `0 0 512 512` | 1,148 B | Alert wide surprised eyes (`ScrollStopper`, pop reaction) |
| `eyes_dizzy_spiral.svg` | `generated` | `0 0 512 512` | 3,900 B | Spiral dizzy eyes (`DizzyCounter` around 8–9) |
| `mouth_yawn.svg` | `generated` | `0 0 512 512` | 380 B | Open yawn mouth (`Splash` late-night mood) |
| `mouth_happy_open.svg` | `generated` | `0 0 512 512` | 396 B | Big joyful open smile (`Splash` celebration, morning) |
| `mouth_small_o.svg` | `generated` | `0 0 512 512` | 240 B | Small "o" mouth (`Surprised` / `Dizzy`) |
| `arm_R_stop.svg` | `generated` | `0 0 512 512` | 645 B | Raised open palm "STOP" hand (`ScrollStopper`) |
| `arm_L_stretch.svg` | `generated` | `0 0 512 512` | 485 B | Left arm morning overhead stretch (`Splash` morning) |
| `arm_R_stretch.svg` | `generated` | `0 0 512 512` | 495 B | Right arm morning overhead stretch (`Splash` morning) |
| `arm_R_wave.svg` | `generated` | `0 0 512 512` | 369 B | Cheerful right-hand wave (`PeekABoo`, friendly idle) |

## 5. Props & Wordmark (`assets/svg/props/`) — all `generated`
Solid-fill paths only using exact MindScroll Material 3 dark theme tokens.

| File | Status | ViewBox | Usage |
|---|---|---|---|
| `z_glyphs.svg` | `generated` | `0 0 128 128` | Staggered sleepy "z" glyphs (`#A4A398`, `#F3F0E7`) |
| `moon.svg` | `generated` | `0 0 128 128` | Crescent moon (`#F2B56B`) + 4-pt star (`#F9E4CF`) for `hour` 21–4 |
| `sun_lime.svg` | `generated` | `0 0 128 128` | Morning lime sun (`#C6E477`) with 8 rounded rays for `hour` 5–11 |
| `reel_card_amber.svg` | `generated` | `0 0 240 320` | Elevated reel card (`#24251F` / `#36372F`) with Amber `#F2B56B` media blobs |
| `reel_card_coral.svg` | `generated` | `0 0 240 320` | Elevated reel card (`#24251F` / `#36372F`) with Coral `#F28F9B` media blobs |
| `reel_card_lime.svg` | `generated` | `0 0 240 320` | Elevated reel card (`#24251F` / `#36372F`) with Lime `#C6E477` media blobs |
| `reel_card_amber_alt.svg` | `generated` | `0 0 240 320` | Elevated reel card (`#24251F` / `#36372F`) with Amber caption/blob variant |
| `amber_ring.svg` | `generated` | `0 0 256 256` | Amber `#F2B56B` progress ring on `#30312D` track |
| `lime_check.svg` | `generated` | `0 0 128 128` | Lime `#C6E477` success check badge (`DizzyCounter` break card) |
| `spark_sm.svg` / `spark_md.svg` / `spark_lg.svg` | `generated` | `64`/`96`/`128` | Three sizes of Mindy's 4-point Amber `#F2B56B` sparkle |
| `wordmark_mindscroll.svg` | `generated` | `0 0 360 72` | "MindScroll" outlined from Inter ExtraBold (`wght=800`) to pure paths (`#F3F0E7`) |
| `counter_digits.svg` | `generated` | `-120 -40 240 80` | Outlined Inter ExtraBold (`wght=800`) numerals `1`–`10` + `"Break time"` label for `DizzyCounter` |
