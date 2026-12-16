#!/usr/bin/env python3
"""
Reproducible MindScroll dynamic-logo icon builder.

Reads the 5 master 1024x1024 transparent PNGs from `assets/logo/master/<mood>.png`
and builds:
  - Adaptive icon foregrounds + monochrome glyphs across mdpi..xxxhdpi
  - Adaptive icon radial-glow background XMLs (#10110F + mood glow)
  - Adaptive icon manifests in mipmap-anydpi-v26/ (for each mood + default CHILL)
  - 512x512 Play Store icon from CHILL (`out/logo/play_store_icon.png`)
  - 5-up 48px contact sheet (`out/logo/contact_sheet.png`)
  - In-app 512x512 WebP logos (`app/src/main/res/drawable-nodpi/logo_<mood>.webp`)
  - Static CHILL Android SplashScreen icon (`app/src/main/res/drawable-nodpi/ic_splash_mindy.png`)
"""

from __future__ import annotations

import math
from pathlib import Path
from typing import Dict, Tuple

import numpy as np
from PIL import Image, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
MASTER_DIR = ROOT / "assets" / "logo" / "master"
RES_DIR = ROOT / "app" / "src" / "main" / "res"
OUT_DIR = ROOT / "out" / "logo"

MOODS = ("chill", "aware", "wobbly", "tired", "overwhelmed")

# Adaptive icon density sizes (108dp canvas)
DENSITIES: Dict[str, int] = {
    "mdpi": 108,
    "hdpi": 162,
    "xhdpi": 216,
    "xxhdpi": 324,
    "xxxhdpi": 432,
}

# Adaptive background specs: base #10110F + soft radial glow
# Tuple: (inner_argb, mid_argb_or_None, outer_argb, rgb_for_raster, peak_alpha)
BG_SPECS: Dict[str, Tuple[str, str | None, str, Tuple[int, int, int], float]] = {
    "chill": ("#2EC6E477", None, "#00C6E477", (198, 228, 119), 0.18),
    "aware": ("#38F2B56B", None, "#00F2B56B", (242, 181, 107), 0.22),
    "wobbly": ("#40F2B56B", "#30F28F9B", "#00F28F9B", (242, 162, 131), 0.25),
    "tired": ("#1FA4A398", None, "#00A4A398", (164, 163, 152), 0.12),
    "overwhelmed": ("#47F28F9B", None, "#00F28F9B", (242, 143, 155), 0.28),
}

BASE_BG_RGB = (16, 17, 15)  # #10110F


def build_monochrome_glyph(master: Image.Image) -> Image.Image:
    """
    Derive an Android 13+ monochrome themed-icon silhouette from a 1024x1024 master.

    Takes the master alpha mask as solid white (#FFFFFF) and cuts out:
      - Dark eye pupils, brows, mouths, eye outlines, vibration lines
      - Interior brain-fold crease lines via local luminance contrast (avoids broad shadow noise)
      - Cool blue tears / sweat-drop accents so WOBBLY and OVERWHELMED read cleanly at 48px
    """
    arr = np.array(master.convert("RGBA"))
    rgb = arr[..., :3].astype(np.float32)
    alpha = arr[..., 3]

    solid = alpha > 110
    lum = 0.299 * rgb[..., 0] + 0.587 * rgb[..., 1] + 0.114 * rgb[..., 2]

    # Erode silhouette inward by 12px at 1024px so the outer contour stays solid white
    solid_img = Image.fromarray((solid.astype(np.uint8) * 255), mode="L")
    eroded_rim = np.array(solid_img.filter(ImageFilter.MinFilter(25))) > 128

    # 1. Dark strokes (pupils, brows, mouths, eye borders, vibration lines)
    dark_cut = solid & (lum < 102.0)

    # 2. Major interior brain-fold lines via local contrast, dropping small freckles/dots
    lum_img = Image.fromarray(np.clip(lum, 0, 255).astype(np.uint8), mode="L")
    local_mean = np.array(lum_img.filter(ImageFilter.BoxBlur(10)), dtype=np.float32)
    fold_raw = eroded_rim & ((local_mean - lum) > 22.0) & (lum < 148.0) & (rgb[..., 0] > rgb[..., 2])
    fold_clean = np.array(
        Image.fromarray((fold_raw.astype(np.uint8) * 255), mode="L")
        .filter(ImageFilter.MinFilter(3))
        .filter(ImageFilter.MaxFilter(5))
    ) > 128
    # Keep only elongated/major fold strokes (>= 180 px at 1024px) so 48px never looks speckled
    try:
        import cv2
        n_lbl, lbls, st, _ = cv2.connectedComponentsWithStats(fold_clean.astype(np.uint8), connectivity=8)
        keep_ids = [i for i in range(1, n_lbl) if st[i, cv2.CC_STAT_AREA] >= 180]
        fold_cut = np.isin(lbls, keep_ids)
    except ImportError:
        fold_cut = np.array(
            Image.fromarray((fold_clean.astype(np.uint8) * 255), mode="L").filter(ImageFilter.MinFilter(5))
        ) > 128

    # 3. Cool pale-blue sweat drop (WOBBLY) & tear streams (OVERWHELMED) inside body
    cool_drop_cut = eroded_rim & ((rgb[..., 2] - rgb[..., 0]) > 10.0) & (lum > 175.0)

    cuts = dark_cut | fold_cut | cool_drop_cut

    # Despeckle (MinFilter 5 removes tiny dots, MaxFilter 9 thickens strokes for 48px legibility)
    cuts_img = Image.fromarray((cuts.astype(np.uint8) * 255), mode="L")
    cuts_clean = cuts_img.filter(ImageFilter.MinFilter(5)).filter(ImageFilter.MaxFilter(9))
    cuts_mask = np.array(cuts_clean) > 128

    final_alpha = np.where(solid & (~cuts_mask), alpha, 0).astype(np.uint8)
    mono = np.zeros_like(arr)
    mono[..., :3] = 255
    mono[..., 3] = final_alpha
    return Image.fromarray(mono, mode="RGBA")


def write_background_xml(mood: str) -> None:
    """Write adaptive icon radial-glow background vector XML."""
    inner_c, mid_c, outer_c, _, _ = BG_SPECS[mood]
    stops = [
        f'                <item android:color="{inner_c}" android:offset="0.0" />',
    ]
    if mid_c is not None:
        stops.append(f'                <item android:color="{mid_c}" android:offset="0.52" />')
    stops.append(f'                <item android:color="{outer_c}" android:offset="1.0" />')
    stops_xml = "\n".join(stops)

    xml = f"""<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="#FF10110F"
        android:pathData="M0,0h108v108h-108z" />
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:centerX="54"
                android:centerY="54"
                android:gradientRadius="48"
                android:type="radial">
{stops_xml}
            </gradient>
        </aapt:attr>
    </path>
</vector>
"""
    out = RES_DIR / "drawable" / f"ic_launcher_{mood}_background.xml"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(xml, encoding="utf-8")


def write_adaptive_icon_xmls(mood: str) -> None:
    """Write mipmap-anydpi-v26 adaptive-icon XMLs (standard & round) plus default ic_launcher."""
    anydpi_dir = RES_DIR / "mipmap-anydpi-v26"
    anydpi_dir.mkdir(parents=True, exist_ok=True)
    content = f"""<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_{mood}_background" />
    <foreground android:drawable="@mipmap/ic_launcher_{mood}_foreground" />
    <monochrome android:drawable="@mipmap/ic_launcher_{mood}_monochrome" />
</adaptive-icon>
"""
    (anydpi_dir / f"ic_launcher_{mood}.xml").write_text(content, encoding="utf-8")
    (anydpi_dir / f"ic_launcher_{mood}_round.xml").write_text(content, encoding="utf-8")
    if mood == "chill":
        (anydpi_dir / "ic_launcher.xml").write_text(content, encoding="utf-8")
        (anydpi_dir / "ic_launcher_round.xml").write_text(content, encoding="utf-8")


def render_radial_bg_raster(mood: str, size: int) -> Image.Image:
    """Render matching radial-glow #10110F backdrop for Play Store & preview assets."""
    _, _, _, glow_rgb, peak_alpha = BG_SPECS[mood]
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    c = (size - 1) / 2.0
    dist = np.sqrt((xx - c) ** 2 + (yy - c) ** 2) / (0.45 * size)
    t = np.clip(1.0 - dist, 0.0, 1.0) ** 1.4

    if mood == "wobbly":
        # Inner amber blending out to coral
        amber = np.array([242, 181, 107], dtype=np.float32)
        coral = np.array([242, 143, 155], dtype=np.float32)
        blend = np.clip(dist, 0.0, 1.0)[..., None]
        glow = amber * (1.0 - blend) + coral * blend
    else:
        glow = np.array(glow_rgb, dtype=np.float32)

    base = np.array(BASE_BG_RGB, dtype=np.float32)
    a = (peak_alpha * t)[..., None]
    comp = base * (1.0 - a) + glow * a
    return Image.fromarray(np.clip(np.round(comp), 0, 255).astype(np.uint8), mode="RGB").convert("RGBA")


def build_in_app_webp(master: Image.Image, out_path: Path, size: int = 512) -> None:
    """Build tightly framed 512x512 RGBA WebP for Compose MindyLogo."""
    arr = np.array(master)
    ys, xs = np.where(arr[..., 3] > 8)
    x0, x1 = int(xs.min()), int(xs.max()) + 1
    y0, y1 = int(ys.min()), int(ys.max()) + 1
    crop = master.crop((x0, y0, x1, y1))
    cw, ch = crop.size
    target = int(round(size * 0.88))
    scale = target / max(cw, ch)
    nw, nh = max(1, int(round(cw * scale))), max(1, int(round(ch * scale)))
    resized = crop.resize((nw, nh), Image.Resampling.LANCZOS)
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    canvas.paste(resized, ((size - nw) // 2, (size - nh) // 2), resized)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    canvas.save(out_path, format="WEBP", lossless=True, quality=100)


def verify_safe_zone(master: Image.Image, mood: str) -> None:
    """Assert 1024+ square size, zero corner alpha, and central 61% containment."""
    w, h = master.size
    if w < 1024 or h < 1024 or w != h:
        raise ValueError(f"{mood}: expected square >=1024, got {master.size}")
    for cx, cy in ((0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)):
        if master.getpixel((cx, cy))[3] != 0:
            raise ValueError(f"{mood}: non-zero corner alpha at {(cx, cy)}")
    arr = np.array(master)
    ys, xs = np.where(arr[..., 3] > 16)
    r_max = float(np.sqrt((xs - w / 2.0) ** 2 + (ys - h / 2.0) ** 2).max())
    diam_frac = (2.0 * r_max) / w
    if diam_frac > 0.61:
        raise ValueError(f"{mood}: exceeds 61% safe zone (diameter={diam_frac:.3f})")


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    nodpi_dir = RES_DIR / "drawable-nodpi"
    nodpi_dir.mkdir(parents=True, exist_ok=True)

    masters: Dict[str, Image.Image] = {}
    for mood in MOODS:
        master_path = MASTER_DIR / f"{mood}.png"
        master = Image.open(master_path).convert("RGBA")
        verify_safe_zone(master, mood)
        masters[mood] = master

        mono = build_monochrome_glyph(master)

        for density, px in DENSITIES.items():
            mdir = RES_DIR / f"mipmap-{density}"
            mdir.mkdir(parents=True, exist_ok=True)
            fg_resized = master.resize((px, px), Image.Resampling.LANCZOS)
            fg_resized.save(mdir / f"ic_launcher_{mood}_foreground.png", format="PNG")

            mono_resized = mono.resize((px, px), Image.Resampling.LANCZOS)
            mono_resized.save(mdir / f"ic_launcher_{mood}_monochrome.png", format="PNG")

        write_background_xml(mood)
        write_adaptive_icon_xmls(mood)
        build_in_app_webp(master, nodpi_dir / f"logo_{mood}.webp", size=512)
        print(f"Built adaptive + in-app assets for {mood}")

    # Static CHILL Play Store icon (512x512)
    chill_master = masters["chill"]
    # Crop central 66% (launcher viewport) and composite over #10110F + 18% lime glow
    c0 = int(round(1024 * (1.0 - 72.0 / 108.0) / 2.0))
    c1 = 1024 - c0
    chill_fg_512 = chill_master.crop((c0, c0, c1, c1)).resize((512, 512), Image.Resampling.LANCZOS)
    play_bg = render_radial_bg_raster("chill", 512)
    play_bg.paste(chill_fg_512, (0, 0), chill_fg_512)
    play_bg.convert("RGB").save(OUT_DIR / "play_store_icon.png", format="PNG")

    # Static CHILL Android SplashScreen icon (288x288 transparent PNG)
    splash_288 = chill_master.resize((288, 288), Image.Resampling.LANCZOS)
    splash_288.save(nodpi_dir / "ic_splash_mindy.png", format="PNG")

    # 5-up 48px contact sheet on #10110F
    tile, gap, pad = 48, 8, 12
    cs_w = pad * 2 + tile * len(MOODS) + gap * (len(MOODS) - 1)
    cs_h = pad * 2 + tile
    cs = Image.new("RGBA", (cs_w, cs_h), (*BASE_BG_RGB, 255))
    for i, mood in enumerate(MOODS):
        cropped = masters[mood].crop((c0, c0, c1, c1)).resize((tile, tile), Image.Resampling.LANCZOS)
        cs.paste(cropped, (pad + i * (tile + gap), pad), cropped)
    cs.save(OUT_DIR / "contact_sheet.png", format="PNG")

    print("Built play_store_icon.png, ic_splash_mindy.png, and contact_sheet.png")


if __name__ == "__main__":
    main()
