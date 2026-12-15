# Mindy Rigging & Prop Pivots (`viewBox 0 0 512 512`)

Canonical origin `(0, 0)` at center of parent group where noted; all coordinates in `512x512` Mindy space unless stated otherwise. Reused base coordinates match `mindscroll-splash/assets/PIVOTS.md`.

## Body Anchor & Squash/Stretch Origin
- `MindyRoot` / `BodyRoot`: `(275, 235)`
- `FootGroundPivot`: `(275, 424)` (squash & stretch scales anchored at `(275, 415)` so feet stay planted)

## Eye & Face Anchors
- `EyeL`: `(224, 234)` | `PupilL`: `(229, 236)` | `BrowL`: `(220, 158)` (`sarcasticL`: `(217, 146)`)
- `EyeR`: `(324, 231)` | `PupilR`: `(319, 234)` | `BrowR`: `(328, 155)` (`sarcasticR`: `(326, 166)`)
- `CheekL`: `(186, 293)` | `CheekR`: `(374, 284)`
- `MouthCenter`: `(274, 282)` (frown `(274, 288)`, crying `(275, 292)`, giggle `(274, 290)`)

## Limbs & Accessory Anchors
- `ArmLPivot` (Shoulder L): `(158, 304)` (attach `arm_L`, `arm_L_stretch`, `arm_L_cheer`, `arm_L_shrug`)
- `ArmRPivot` (Shoulder R): `(382, 292)` (attach `arm_R`, `arm_R_stretch`, `arm_R_wave`, `arm_R_stop`, `arm_R_cheer`, `arm_R_shrug`, `arm_R_hold`)
- `FootLPivot`: `(215, 362)` | `FootRPivot`: `(325, 362)`
- `PropHoldAnchor` (`BreakMindy` right hand cradle): `(442, 240)` — scale held props (`prop_shoe..prop_sparkle_custom`, authored at `512x512` center `(256, 256)`) by `0.38` anchored at `(256, 256)` so they sit naturally above `arm_R_hold`!
- `HeadCrownAnchor` (Wardrobe / `nightcap_worn`): `(267, 108)`
- `CuriousQuestionAnchor` (`spark_question`): `(134, 134)`
- `SweatDropAnchor` (`sweat_drop`): `(388, 158)`
- `AmbientSpark1`: `(105, 110)` | `AmbientSpark2`: `(84, 144)`

## Standalone UI Icon Artboards (`128x128` or `256x256` centered)
- `MoonStars`, `Sun`, `LockUnlock`, `CheckPop`, `SparkBurst`: pivot centered at `(W/2, H/2)`; `LockUnlock` shackle hinge pivot at `(224, 214)` in `512x512` icon space (scaled into `128x128` artboard).
