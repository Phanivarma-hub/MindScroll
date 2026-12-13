# MindScroll Motion Redesign — Asset Manifest

All Mindy parts and expression overlays share one unified `viewBox="0 0 512 512"` coordinate system, solid flat fills only, zero filters/masks/clipPaths/embedded rasters/`<text>`/`<use>`, and are SVGO-optimized.

## Reused Baseline Assets (from `mindscroll-splash/`)

| Path | Source | Notes |
|---|---|---|
| `assets/svg/mindy/parts/body.svg` | `mindscroll-splash` (reused) | Brain silhouette `#F88983` + base shadow `#C35652` |
| `assets/svg/mindy/parts/body_highlight.svg` | `mindscroll-splash` (reused) | Upper highlight `#FA9992` |
| `assets/svg/mindy/parts/brain_folds.svg` | `mindscroll-splash` (reused) | Midtone fold lines `#E26C66` |
| `assets/svg/mindy/parts/eye_white_L.svg`, `eye_white_R.svg` | `mindscroll-splash` (reused) | Warm cream sclera `#F9E4CF` + `#161514` outline |
| `assets/svg/mindy/parts/pupil_L.svg`, `pupil_R.svg` | `mindscroll-splash` (reused) | Charcoal ink `#161514` pupils |
| `assets/svg/mindy/parts/eye_shine_L.svg`, `eye_shine_R.svg` | `mindscroll-splash` (reused) | Specular highlight `#FFF3E5` |
| `assets/svg/mindy/parts/eyelid_L.svg`, `eyelid_R.svg` | `mindscroll-splash` (reused) | Base closed lids |
| `assets/svg/mindy/parts/brow_L.svg`, `brow_R.svg` | `mindscroll-splash` (reused) | Default friendly brows `#161514` |
| `assets/svg/mindy/parts/cheek_L.svg`, `cheek_R.svg` | `mindscroll-splash` (reused) | Blush ovals `#F0736C` |
| `assets/svg/mindy/parts/mouth_smile.svg` | `mindscroll-splash` (reused) | Chill smile |
| `assets/svg/mindy/parts/arm_L.svg`, `arm_R.svg` | `mindscroll-splash` (reused) | Rest arm poses |
| `assets/svg/mindy/parts/foot_L.svg`, `foot_R.svg` | `mindscroll-splash` (reused) | Stance feet |
| `assets/svg/mindy/parts/spark_1.svg`, `spark_2.svg` | `mindscroll-splash` (reused) | Ambient amber sparks |
| `assets/svg/mindy/expressions/arm_L_stretch.svg`, `arm_R_stretch.svg`, `arm_R_stop.svg`, `arm_R_wave.svg` | `mindscroll-splash` (reused) | Stretch, stop & wave arm poses |
| `assets/svg/mindy/expressions/eyes_closed_blink.svg`, `eyes_closed_sleepy.svg`, `eyes_dizzy_spiral.svg`, `eyes_surprised.svg` | `mindscroll-splash` (reused) | Blink, sleepy, dizzy spirals, wide surprised |
| `assets/svg/mindy/expressions/mouth_happy_open.svg`, `mouth_small_o.svg`, `mouth_yawn.svg` | `mindscroll-splash` (reused) | Open smile, o-mouth, yawn |
| `assets/svg/props/amber_ring.svg`, `counter_digits.svg`, `lime_check.svg`, `moon.svg`, `reel_card_*.svg`, `spark_sm/md/lg.svg`, `sun_lime.svg`, `wordmark_mindscroll.svg`, `z_glyphs.svg` | `mindscroll-splash` (reused) | Existing prop icons & spark variants |

## Generated Assets (Flat Sampled Style)

| Path | Status | Purpose |
|---|---|---|
| `assets/svg/mindy/expressions/sweat_drop.svg` | `generated` | Wobbly mood temple sweat droplet (`#C7D4D9`) |
| `assets/svg/mindy/expressions/eyelid_tired_L.svg`, `eyelid_tired_R.svg` | `generated` | Heavy half-lids matching `sad.png` reference |
| `assets/svg/mindy/expressions/brow_tired_L.svg`, `brow_tired_R.svg` | `generated` | Sorrowful tilted inner brows matching `sad.png` |
| `assets/svg/mindy/expressions/mouth_frown.svg` | `generated` | Tired/sad downward arc |
| `assets/svg/mindy/expressions/eyes_overwhelmed.svg` | `generated` | Tight squeezed chevron eyes matching `depressed.png` |
| `assets/svg/mindy/expressions/tears_stream.svg` | `generated` | Tear ribbons + flying droplets (`#C7D4D9`) |
| `assets/svg/mindy/expressions/mouth_crying.svg` | `generated` | Open crying frown mouth with tongue |
| `assets/svg/mindy/expressions/spark_question.svg` | `generated` | Amber vector `?` spark for `curious/waiting` setup state |
| `assets/svg/mindy/expressions/mouth_giggle.svg` | `generated` | Wide playful open giggle mouth |
| `assets/svg/mindy/expressions/brow_determined_L.svg`, `brow_determined_R.svg` | `generated` | Confident angled brows for tight target goal |
| `assets/svg/mindy/expressions/brow_sarcastic_L.svg`, `brow_sarcastic_R.svg` | `generated` | One raised arch + one flat brow (`sarcastic` persona) |
| `assets/svg/mindy/expressions/mouth_smirk.svg` | `generated` | Asymmetric dry smirk (`sarcastic` persona / `wobbly`) |
| `assets/svg/mindy/expressions/mouth_supportive.svg` | `generated` | Gentle supportive smile (`supportive` persona / `relaxed`) |
| `assets/svg/mindy/expressions/eyes_minimal_dots.svg` | `generated` | Solid dot eyes (`minimal` persona) |
| `assets/svg/mindy/expressions/arm_L_cheer.svg`, `arm_R_cheer.svg` | `generated` | Outward celebratory raised arms |
| `assets/svg/mindy/expressions/arm_L_shrug.svg`, `arm_R_shrug.svg` | `generated` | Open-palm shrug pose (`decline` break card) |
| `assets/svg/mindy/expressions/arm_R_hold.svg` | `generated` | Bent forearm for cradling break card prop |
| `assets/svg/mindy/expressions/nightcap_worn.svg` | `generated` | Crown-fitted sleeping cap (P6 wardrobe stretch) |
| `assets/svg/props/prop_shoe.svg` | `generated` | Break prop `0`: Walking sneaker (`#F2B56B`) |
| `assets/svg/props/prop_water_glass.svg` | `generated` | Break prop `1`: Glass of water (`#9FD3E6`) |
| `assets/svg/props/prop_book.svg` | `generated` | Break prop `2`: Open book + coral bookmark |
| `assets/svg/props/prop_headphones.svg` | `generated` | Break prop `3`: Cozy over-ear headphones (`#F28F9B`) |
| `assets/svg/props/prop_pencil.svg` | `generated` | Break prop `4`: Journaling pencil |
| `assets/svg/props/prop_chat_bubble.svg` | `generated` | Break prop `5`: Friendly message bubble |
| `assets/svg/props/prop_sparkle_custom.svg` | `generated` | Break prop `6`: Generic multi-star custom sparkle |
| `assets/svg/props/prop_nightcap.svg` | `generated` | Standalone nightcap icon |
| `assets/svg/ui/moon_stars.svg` | `generated` | Evening moon + 4-pt stars (`MoonStars`) |
| `assets/svg/ui/sun.svg` | `generated` | Sun badge (`Sun`) |
| `assets/svg/ui/lock_open.svg`, `lock_closed.svg` | `generated` | Unlocking & locked padlocks (`LockUnlock`) |
| `assets/svg/ui/check_badge.svg` | `generated` | Lime check badge (`CheckPop`) |
| `assets/svg/ui/confetti_spark_{amber,coral,lime}.svg` | `generated` | 4-point confetti sparks in M3 accents |
| `assets/svg/ui/confetti_star_{amber,coral,lime}.svg` | `generated` | 5-point confetti stars in M3 accents |
| `assets/svg/ui/confetti_dot_{amber,coral,lime}.svg` | `generated` | Circular confetti dots in M3 accents |

## Style Gate Results (`out/style_check/`)
- `moods_compare.png`: Side-by-side verification of `chill`, `aware`, `wobbly`, `tired`, `overwhelmed`, `curious`, `proud`, `sleepy`, `dizzy`, `giggle`, `determined`, `relaxed` vs `normal.png`, `sad.png`, `depressed.png`.
- `personas_poses.png`: Persona overlays (`supportive`, `sarcastic`, `minimal`), poses (`cheer`, `shrug`, `hold_prop`), and `wardrobe:nightcap`.
- `props_ui.png`: All 7 break props, UI lock/moon/sun/check badges, and confetti variants.
