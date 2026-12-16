# Mindy Mood-Reactive Logo — Generation Log

**Date:** 2026-12-16
**Character Reference(s):**
- Primary reference attached on every call: `public/images/normal.png` (byte-identical to `mindscroll-splash/assets/png_original/normal.png` and `app/src/main/res/drawable/mascot_normal.png`)
- Mood expression references attached where relevant: `public/images/sad.png` (`wobbly`, `tired`), `public/images/depressed.png` (`overwhelmed`)

**Tool / Model / Settings:**
- Primary generator: `image-generator` subagent (`generate_image`, model `gemini-nano-banana-3`)
- Settings: `AspectRatio: "1:1"`, `1024×1024` RGB JPEG output on flat pure-white (`#FFFFFF`) background (since `generate_image` outputs opaque JPEGs without alpha).
- Post-processing (`assets/logo/generated/` & `assets/logo/master/`): border-connected flood-fill background removal (`min(RGB) >= 248` and `max-min <= 7`) with 3px anti-aliased edge un-premultiplication / color decontamination against `#FFFFFF` (preserving all interior eye whites/sclera/highlights), followed by uniform Lanczos fitting into `1024×1024` transparent RGBA masters so every pixel stays within `<= 60%` (`0.596–0.597`) diameter of the canvas (inside the 61% Android adaptive-icon safe zone) with `alpha == 0` at all four corners.

---

## Per-Mood Generation & Selection

### 1. CHILL (`assets/logo/master/chill.png`)
- **Prompt file:** `assets/logo/prompts/chill.txt`
- **Model / Source:** `gemini-nano-banana-3` (`source: generated`)
- **Candidates (`assets/logo/generated/`):**
  - `chill_v1.png` (from `chill_v1_1797412058913.jpg`): Good composition and crisp flat sparks, slightly darker brown outer stroke than `normal.png`.
  - `chill_v2.png` (from `chill_v2_1797412149603.jpg`): **WINNER.** Exact soft rose-maroon outline and pink cel-shading matching `normal.png`, bright calm open eyes with double white highlights, gentle closed smile, crisp unblurred amber sparks top-left, and crisp lime `#C6E477` four-point sparkle upper-right.
  - `chill_v3.png` (from `chill_v3_1797412199777.jpg`): Half-closed relaxed upper eyelids read slightly sleepy at 48px, making it too close to `TIRED`.
- **QA Gate:** Pass (`fitted_dims=(519, 456)`, `max_diam_frac=0.596`, `corner_alphas=[0,0,0,0]`, zero halo on `#10110F`, distinct at 48px).

### 2. AWARE (`assets/logo/master/aware.png`)
- **Prompt file:** `assets/logo/prompts/aware.txt`
- **Model / Source:** `gemini-nano-banana-3` (`source: generated`)
- **Candidates (`assets/logo/generated/`):**
  - `aware_v1.png` (from `aware_v1_1797412250179.jpg`): Very clean rose outline, raised brow, glancing eyes, "o" mouth, hand at chin, 3 amber sparks stacked on upper-left.
  - `aware_v2.png` (from `aware_v2_1797412452447.jpg`): Curious half-smile, darker outline; slightly closer silhouette to `CHILL` at 48px.
  - `aware_v3.png` (from `aware_v3_1797412486550.jpg`): **WINNER.** Matches `chill_v2` rose line weight, bright eyes glancing upper-right, one raised brow, distinct "o" mouth, stubby hand near chin, and 3 amber sparks popping on *both* sides of the head (two top-left, one upper-right), maximizing 48px silhouette readability.
- **QA Gate:** Pass (`fitted_dims=(484, 427)`, `max_diam_frac=0.597`, `corner_alphas=[0,0,0,0]`, zero halo on `#10110F`, distinct at 48px).

### 3. WOBBLY (`assets/logo/master/wobbly.png`)
- **Prompt file:** `assets/logo/prompts/wobbly.txt`
- **Model / Source:** `gemini-nano-banana-3` for `_v1`, `_v2` (`source: generated`); `svg-fallback` from `assets/svg/mindy/` for `_v3` after Nano Banana returned `HTTP 429 ResourceExhausted` (4h51m quota reset) on the `wobbly_v3` call.
- **Candidates (`assets/logo/generated/`):**
  - `wobbly_v1.png` (from `wobbly_v1_1797412295295.jpg`): Worried brows, wavy mouth, sweat drop, cream wobble arcs, 1 flickering spark; upper eyelids slant slightly down which reduces separation from `TIRED` at 48px.
  - `wobbly_v2.png` (from `wobbly_v2_1797412535962.jpg`): **WINNER.** Wide anxious eyes (no drooping lids), worried inner brows, wavy corner-open mouth, pale-blue sweat drop on right forehead, coral-tinted cheeks, raised unsure arms, off-balance lifted foot, and crisp cream-beige wobble arcs on both sides that remain clearly visible against `#10110F`.
  - `wobbly_v3.png` (`source: svg-fallback`): Composed from `assets/svg/mindy/` parts + `sweat_drop.svg` + `mouth_smirk.svg`; flatter proportions than Nano Banana series.
- **QA Gate:** Pass (`fitted_dims=(536, 435)`, `max_diam_frac=0.597`, `corner_alphas=[0,0,0,0]`, zero halo on `#10110F`, distinct at 48px).

### 4. TIRED (`assets/logo/master/tired.png`)
- **Prompt file:** `assets/logo/prompts/tired.txt`
- **Model / Source:** `gemini-nano-banana-3` (`source: generated`) for `_v1`; `svg-fallback` from `assets/svg/mindy/` for `_v2`, `_v3` due to `HTTP 429 ResourceExhausted` quota limit reached prior to additional generations.
- **Candidates (`assets/logo/generated/`):**
  - `tired_v1.png` (from `tired_v1_1797412408671.jpg`): **WINNER** (normalized/fitted into 59.7% safe zone in `assets/logo/master/tired.png`). Raw output spanned ~75% width without feet, so safe-zone fitting scaled it proportionally into the central 59.7% diameter. Heavy drooping pink upper lids with thin dark lash line, low pupils, subtle under-eye shadows, open yawn mouth, slumped tilted posture, limp hanging arms, muted warm-grey `z` at upper-right, and dimmed amber sparks—matching the exact line weight and shading of `chill`/`aware`/`wobbly`/`overwhelmed`.
  - `tired_v2.png` (`source: svg-fallback`): Half-lidded SVG composition with `eyelid_tired` + `mouth_yawn` + `z_glyphs`; inspected side-by-side in `qa_dark_preview.png`, `z_glyphs` overlaps upper folds and black outlines match less cleanly with the other 4 masters.
  - `tired_v3.png` (`source: svg-fallback`): Closed sleepy eyes variant + `mouth_yawn` + `z_glyphs`.
- **QA Gate:** Pass (`fitted_dims=(485, 479)`, `max_diam_frac=0.597`, `corner_alphas=[0,0,0,0]`, zero halo on `#10110F`, single `z` sleep mark readable at 48px).

### 5. OVERWHELMED (`assets/logo/master/overwhelmed.png`)
- **Prompt file:** `assets/logo/prompts/overwhelmed.txt`
- **Model / Source:** `gemini-nano-banana-3` (`source: generated`) for `_v1`; `svg-fallback` from `assets/svg/mindy/` for `_v2`, `_v3` due to `HTTP 429 ResourceExhausted` quota limit.
- **Candidates (`assets/logo/generated/`):**
  - `overwhelmed_v1.png` (from `overwhelmed_v1_1797412361260.jpg`): **WINNER.** Cute, sympathetic crying expression (never scary/distressing), extra large glossy watery eyes with bright highlights, upward inner brows, pale blue-white tear streams down cheeks, wobbly frown, rosy coral blush, both hands raised to cheeks, tiny feet together, subtle side vibration lines, and faint amber sparks top-left.
  - `overwhelmed_v2.png` (`source: svg-fallback`): Squeezed chevron eyes (`eyes_overwhelmed.svg`) + `tears_stream.svg` + `mouth_crying.svg`.
  - `overwhelmed_v3.png` (`source: svg-fallback`): Open watery eyes + `tears_stream.svg` + `mouth_frown.svg`.
- **QA Gate:** Pass (`fitted_dims=(512, 443)`, `max_diam_frac=0.597`, `corner_alphas=[0,0,0,0]`, zero halo on `#10110F`, distinct tear streams & pose at 48px).
