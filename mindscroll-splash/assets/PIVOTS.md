# Mindy Rig Pivot Points (`viewBox="0 0 512 512"`)

All Mindy SVG parts and expression overlays share the unified `512 × 512` coordinate space so parts stack with zero manual offset. In Rive (`Mindy` component artboard), each riggable group is wrapped in a `<Node>` located at its pivot coordinate below, and child shape coordinates are expressed relative to that pivot (`x - pivotX`, `y - pivotY`).

| Part / Rig Group | Pivot (`x, y` in 512×512) | Anatomical Anchor | Motion Role |
|---|---|---|---|
| `CharacterRoot` (whole Mindy) | `(272.0, 428.0)` | Ground contact center between left/right soles | Whole-character squash & stretch (`scaleX`/`scaleY`), hop translation (`y`), tilt (`rotation`) |
| `BodyRoot` (torso/head) | `(272.0, 368.0)` | Body bottom-center (hip/crotch midline) | Independent head/torso squash & stretch, breathing pulse, sway, nod |
| `FaceGroup` | `(274.0, 234.0)` | Midpoint between eyes | Subtle head-look parallax (`x`, `y`), tilt during dizzy/curious beats |
| `EyeL` (white + lid) | `(224.0, 234.0)` | Left eye center | Eye pop scale (`scaleX`/`scaleY`), blink squash |
| `EyeR` (white + lid) | `(324.0, 231.0)` | Right eye center | Eye pop scale (`scaleX`/`scaleY`), blink squash |
| `PupilL` (+ `EyeShineL`) | `(224.0, 234.0)` | Left eye center (resting pupil offset `+5, +2`) | Gaze tracking, horizontal/vertical pupil jitter (`x`, `y`), dilation |
| `PupilR` (+ `EyeShineR`) | `(324.0, 231.0)` | Right eye center (resting pupil offset `-5, +3`) | Gaze tracking, horizontal/vertical pupil jitter (`x`, `y`), dilation |
| `EyelidL` | `(224.0, 180.0)` | Top of left eye arch | Blink wipe & droopy late-night lid (`scaleY` from `0.0` open → `1.0` half-droop → `1.85` closed) |
| `EyelidR` | `(324.0, 177.0)` | Top of right eye arch | Blink wipe & droopy late-night lid (`scaleY` from `0.0` open → `1.0` half-droop → `1.85` closed) |
| `BrowL` | `(220.0, 157.0)` | Left brow center | Surprised raise (`y - 10`), sleepy/worried tilt (`rotation`) |
| `BrowR` | `(329.0, 154.0)` | Right brow center | Surprised raise (`y - 10`), sleepy/worried tilt (`rotation`) |
| `MouthRoot` | `(274.0, 282.0)` | Mouth center | Lip-sync / yawn / smile swap via `Solo`, scale pop |
| `ArmL` | `(154.0, 326.0)` | Left shoulder socket (inside body overlap) | Idle swing, wave, raised stop pose, morning stretch (`rotation`, `scaleY`) |
| `ArmR` | `(405.0, 322.0)` | Right shoulder socket (inside body overlap) | Idle swing, wave, raised stop pose, morning stretch (`rotation`, `scaleY`) |
| `FootL` | `(230.0, 382.0)` | Left ankle / lower shin | Hop anticipation tuck, kick rotation (`rotation`, `y`) |
| `FootR` | `(311.0, 382.0)` | Right ankle / lower shin | Hop anticipation tuck, kick rotation (`rotation`, `y`) |
| `Spark1` (upper-left top tick) | `(116.0, 134.0)` | Inner base of upper spark (pointing toward Mindy) | Flick-on scale pop (`scaleX`/`scaleY`), sparkle pulse |
| `Spark2` (upper-left low tick) | `(102.0, 152.0)` | Inner base of lower spark (pointing toward Mindy) | Staggered flick-on scale pop (`scaleX`/`scaleY`), sparkle pulse |
