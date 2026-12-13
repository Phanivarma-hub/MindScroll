import glob
import os
import re
import subprocess
import xml.etree.ElementTree as ET
from io import BytesIO
import cv2
import numpy as np
from PIL import Image
import resvg_py
import vtracer

BASE = r"c:\Users\phani\Desktop\MindScroll\mindscroll-splash"
ORIG_DIR = os.path.join(BASE, "assets", "png_original")
PREP_DIR = os.path.join(BASE, "assets", "png_prep")
TRACE_DIR = os.path.join(BASE, "assets", "svg", "traced")
os.makedirs(PREP_DIR, exist_ok=True)
os.makedirs(TRACE_DIR, exist_ok=True)

CANVAS = 1024
CONTENT_MAX = 820

PALETTES = {
    "normal": [
        (248, 137, 131),  # body pink #F88983
        (226, 108, 102),  # brain fold / cheek #E26C66
        (195, 86, 82),    # deep crease #C35652
        (57, 20, 20),     # crevice shadow #391414
        (22, 21, 20),     # dark ink #161514
        (249, 228, 207),  # eye white cream #F9E4CF
        (246, 174, 93),   # amber spark #F6AE5D
    ],
    "exicited": [
        (248, 137, 131),  # body pink #F88983
        (226, 108, 102),  # fold / cheek #E26C66
        (195, 86, 82),    # deep crease #C35652
        (57, 20, 20),     # shadow #391414
        (22, 21, 20),     # dark ink #161514
        (246, 174, 93),   # amber spark #F6AE5D
    ],
    "overexicited": [
        (248, 137, 131),  # body pink #F88983
        (226, 108, 102),  # fold / cheek #E26C66
        (182, 73, 71),    # tongue / deep crease #B64947
        (57, 20, 20),     # mouth interior / shadow #391414
        (22, 21, 20),     # dark ink #161514
        (246, 174, 93),   # amber spark #F6AE5D
        (116, 96, 91),    # foot motion lines #74605B
    ],
    "sad": [
        (248, 137, 131),  # body pink #F88983
        (226, 108, 102),  # fold / cheek #E26C66
        (195, 86, 82),    # deep crease #C35652
        (57, 20, 20),     # shadow #391414
        (22, 21, 20),     # dark ink #161514
        (249, 228, 207),  # eye white cream #F9E4CF
        (214, 195, 187),  # stress swirl #D6C3BB
    ],
    "depressed": [
        (248, 137, 131),  # body pink #F88983
        (226, 108, 102),  # fold / cheek #E26C66
        (182, 73, 71),    # tongue / deep crease #B64947
        (57, 20, 20),     # mouth interior / shadow #391414
        (22, 21, 20),     # dark ink #161514
        (199, 212, 217),  # tears light #C7D4D9
        (152, 164, 176),  # tears shadow #98A4B0
    ],
}

def preprocess_png(src_path: str, out_path: str) -> Image.Image:
    im = Image.open(src_path).convert("RGBA")
    arr = np.array(im)
    alpha = arr[:, :, 3]
    ys, xs = np.where(alpha > 16)
    x0, y0, x1, y1 = int(xs.min()), int(ys.min()), int(xs.max() + 1), int(ys.max() + 1)
    cropped = arr[y0:y1, x0:x1].copy()

    rgb = cropped[:, :, :3].astype(np.float32)
    partial = (cropped[:, :, 3] > 0) & (cropped[:, :, 3] < 240)
    white_halo = partial & (rgb[:, :, 0] > 195) & (rgb[:, :, 1] > 195) & (rgb[:, :, 2] > 195)
    cropped[white_halo, 3] = 0

    h, w = cropped.shape[:2]
    scale = CONTENT_MAX / max(w, h)
    nw, nh = int(round(w * scale)), int(round(h * scale))
    up = Image.fromarray(cropped, "RGBA").resize((nw, nh), Image.Resampling.LANCZOS)

    up_arr = np.array(up)
    # Gentle edge-preserving filter that keeps eye shine highlights intact (low spatial/color sigma)
    up_arr[:, :, :3] = cv2.bilateralFilter(up_arr[:, :, :3], d=5, sigmaColor=16, sigmaSpace=5)
    up_arr[:, :, 3] = np.where(up_arr[:, :, 3] >= 128, 255, 0).astype(np.uint8)

    # Remove tiny disconnected alpha speckles (< 80 px at 1024x1024)
    n_lbl, lbl_map, stats, _ = cv2.connectedComponentsWithStats((up_arr[:, :, 3] > 0).astype(np.uint8))
    for i in range(1, n_lbl):
        if stats[i, cv2.CC_STAT_AREA] < 80:
            up_arr[lbl_map == i, 3] = 0

    canvas = Image.new("RGBA", (CANVAS, CANVAS), (0, 0, 0, 0))
    ox = (CANVAS - nw) // 2
    oy = (CANVAS - nh) // 2
    canvas.paste(Image.fromarray(up_arr, "RGBA"), (ox, oy))
    canvas.save(out_path)
    return canvas

def snap_to_palette(im: Image.Image, palette_rgb: list[tuple[int, int, int]]) -> Image.Image:
    arr = np.array(im)
    alpha = arr[:, :, 3]
    mask = alpha > 128

    pal_arr = np.array(palette_rgb, dtype=np.uint8).reshape(1, -1, 3)
    pal_lab = cv2.cvtColor(pal_arr, cv2.COLOR_RGB2LAB).reshape(-1, 3).astype(np.float32)

    img_lab = cv2.cvtColor(arr[:, :, :3], cv2.COLOR_RGB2LAB).astype(np.float32)
    pts = img_lab[mask]
    dists = np.linalg.norm(pts[:, None, :] - pal_lab[None, :, :], axis=2)
    idx = np.argmin(dists, axis=1)

    pal_u8 = np.array(palette_rgb, dtype=np.uint8)
    snapped_rgb = np.zeros_like(arr[:, :, :3])
    snapped_rgb[mask] = pal_u8[idx]

    # Protect bright eye-white/eye-shine pixels from 3x3 median erosion
    bright_idx = [i for i, c in enumerate(palette_rgb) if c == (249, 228, 207)]
    label_img = np.full(alpha.shape, 255, dtype=np.uint8)
    label_img[mask] = idx.astype(np.uint8)
    label_smooth = cv2.medianBlur(label_img, 3)
    if bright_idx:
        bi = bright_idx[0]
        preserve = (label_img == bi)
        label_smooth[preserve] = bi
    valid = (label_smooth < len(palette_rgb)) & mask
    snapped_rgb[valid] = pal_u8[label_smooth[valid]]

    out = np.zeros_like(arr)
    out[:, :, :3] = snapped_rgb
    out[:, :, 3] = np.where(mask, 255, 0).astype(np.uint8)
    return Image.fromarray(out, "RGBA")

def rescale_svg_to_512(svg_str: str) -> str:
    ET.register_namespace("", "http://www.w3.org/2000/svg")
    root = ET.fromstring(svg_str)
    root.set("viewBox", "0 0 512 512")
    root.set("width", "512")
    root.set("height", "512")
    g = ET.Element("{http://www.w3.org/2000/svg}g", {"transform": "scale(0.5)"})
    children = list(root)
    for ch in children:
        root.remove(ch)
        d = ch.get("d", "")
        if ch.tag.endswith("path") and len(d) > 8:
            if "stroke" in ch.attrib:
                del ch.attrib["stroke"]
            g.append(ch)
    root.append(g)
    return ET.tostring(root, encoding="unicode")

def run_svgo(svg_path: str):
    cfg = os.path.join(BASE, "tools", "svgo.config.mjs")
    subprocess.run(["svgo.cmd", "--config", cfg, svg_path, "-o", svg_path], check=True, capture_output=True, text=True)

def compare_images(ref_im: Image.Image, svg_path: str, out_compare_path: str) -> dict:
    with open(svg_path, "r", encoding="utf-8") as f:
        svg_text = f.read()
    png_bytes = resvg_py.svg_to_bytes(svg_string=svg_text, width=512, height=512)
    ren = Image.open(BytesIO(png_bytes)).convert("RGBA")
    ref512 = ref_im.resize((512, 512), Image.Resampling.LANCZOS)

    bg = np.array([16, 17, 15], dtype=np.float32)
    def comp(im_rgba):
        a = np.array(im_rgba, dtype=np.float32)
        al = a[:, :, 3:4] / 255.0
        return a[:, :, :3] * al + bg * (1.0 - al)

    c_ref = comp(ref512)
    c_ren = comp(ren)
    diff = np.abs(c_ref - c_ren)
    mae = float(diff.mean())
    pct_diff = float((diff.max(axis=2) > 18).mean() * 100.0)

    panel = Image.new("RGB", (512 * 3, 512), (16, 17, 15))
    panel.paste(Image.fromarray(c_ref.astype(np.uint8)), (0, 0))
    panel.paste(Image.fromarray(c_ren.astype(np.uint8)), (512, 0))
    amp = np.clip(diff * 3.0, 0, 255).astype(np.uint8)
    panel.paste(Image.fromarray(amp), (1024, 0))
    panel.save(out_compare_path)
    return {"mae": round(mae, 2), "pct_diff": round(pct_diff, 2)}

def trace_all():
    results = []
    for p in sorted(glob.glob(os.path.join(ORIG_DIR, "*.png"))):
        stem = os.path.splitext(os.path.basename(p))[0]
        prep_path = os.path.join(PREP_DIR, f"{stem}.png")
        prep_im = preprocess_png(p, prep_path)

        pal = PALETTES[stem]
        q_im = snap_to_palette(prep_im, pal)
        q_path = os.path.join(PREP_DIR, f"{stem}_snapped.png")
        q_im.save(q_path)

        cfg = vtracer.Config(
            clustering="color-cluster",
            hierarchical="stacked",
            mode="spline",
            filter_speckle=18,
            color_precision=8,
            layer_difference=1,
            corner_threshold=60,
            length_threshold=6.5,
            max_iterations=12,
            splice_threshold=45,
            path_precision=1,
            max_colors=len(pal) + 2,
        )
        out_svg = os.path.join(TRACE_DIR, f"{stem}.svg")
        cfg.convert_file(q_path, out_svg)

        with open(out_svg, "r", encoding="utf-8") as f:
            svg_txt = f.read()
        norm_svg = rescale_svg_to_512(svg_txt)
        with open(out_svg, "w", encoding="utf-8") as f:
            f.write(norm_svg)
        run_svgo(out_svg)

        with open(out_svg, "r", encoding="utf-8") as f:
            final_svg = f.read()
        n_paths = final_svg.count("<path")
        fills = sorted(set(re.findall(r'fill="(#[0-9A-Fa-f]+)"', final_svg)))
        metrics = compare_images(prep_im, out_svg, os.path.join(TRACE_DIR, f"compare_{stem}.png"))
        results.append({
            "stem": stem,
            "paths": n_paths,
            "colors": len(fills),
            "palette": fills,
            "svg_bytes": os.path.getsize(out_svg),
            **metrics,
        })
    return results

if __name__ == "__main__":
    for r in trace_all():
        print(r)
