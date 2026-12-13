import math
import os
import subprocess
import xml.etree.ElementTree as ET
from io import BytesIO
import cv2
import numpy as np
from PIL import Image
import resvg_py
import vtracer

BASE = r"c:\Users\phani\Desktop\MindScroll\mindscroll-splash"
PREP_DIR = os.path.join(BASE, "assets", "png_prep")
PARTS_DIR = os.path.join(BASE, "assets", "svg", "mindy", "parts")
STYLE_DIR = os.path.join(BASE, "out", "style_check")
os.makedirs(PARTS_DIR, exist_ok=True)
os.makedirs(STYLE_DIR, exist_ok=True)

C_BODY = "#F88983"
C_HIGHLIGHT = "#FA9992"
C_FOLD = "#E26C66"
C_DEEP_FOLD = "#C35652"
C_SHADOW = "#391414"
C_CHEEK = "#F0736C"
C_EYE_WHITE = "#F9E4CF"
C_EYE_SHINE = "#FFF3E5"
C_INK = "#161514"
C_SPARK = "#F2B56B"

def svg_wrap(paths: list[tuple[str, str]], size: int = 512) -> str:
    body = "\n".join(f'  <path d="{d}" fill="{fill}"/>' for d, fill in paths)
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {size} {size}" width="{size}" height="{size}">\n{body}\n</svg>\n'

def run_svgo(svg_path: str):
    cfg = os.path.join(BASE, "tools", "svgo.config.mjs")
    subprocess.run(["svgo.cmd", "--config", cfg, svg_path, "-o", svg_path], check=True, capture_output=True, text=True)

def write_part(name: str, paths: list[tuple[str, str]]):
    path = os.path.join(PARTS_DIR, f"{name}.svg")
    with open(path, "w", encoding="utf-8") as f:
        f.write(svg_wrap(paths))
    run_svgo(path)
    return path

def ellipse_path(cx: float, cy: float, rx: float, ry: float, rot_deg: float = 0.0) -> str:
    k = 0.5522847498
    rad = math.radians(rot_deg)
    ca, sa = math.cos(rad), math.sin(rad)
    def xform(x, y):
        return (cx + x * ca - y * sa, cy + x * sa + y * ca)
    pts = [
        ((0, -ry), (rx * k, -ry), (-rx * k, -ry)),
        ((rx, 0), (rx, ry * k), (rx, -ry * k)),
        ((0, ry), (-rx * k, ry), (rx * k, ry)),
        ((-rx, 0), (-rx, -ry * k), (-rx, ry * k)),
    ]
    p0 = xform(*pts[0][0])
    cmds = [f"M{p0[0]:.2f} {p0[1]:.2f}"]
    for i in range(4):
        cur = pts[i]
        nxt = pts[(i + 1) % 4]
        c1 = xform(*cur[1])
        c2 = xform(*nxt[2])
        ep = xform(*nxt[0])
        cmds.append(f"C{c1[0]:.2f} {c1[1]:.2f} {c2[0]:.2f} {c2[1]:.2f} {ep[0]:.2f} {ep[1]:.2f}")
    cmds.append("Z")
    return "".join(cmds)

def capsule_arc_path(points: list[tuple[float, float]], half_w: float) -> str:
    pts = np.array(points, dtype=np.float64)
    dense = []
    for i in range(len(pts) - 1):
        p0 = pts[max(0, i - 1)]
        p1 = pts[i]
        p2 = pts[i + 1]
        p3 = pts[min(len(pts) - 1, i + 2)]
        steps = 12
        for s in range(steps):
            t = s / steps
            t2, t3 = t * t, t * t * t
            pos = 0.5 * ((2 * p1) + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t2 + (-p0 + 3 * p1 - 3 * p2 + p3) * t3)
            dense.append(pos)
    dense.append(pts[-1])
    dense = np.array(dense)

    tangents = np.zeros_like(dense)
    tangents[1:-1] = dense[2:] - dense[:-2]
    tangents[0] = dense[1] - dense[0]
    tangents[-1] = dense[-1] - dense[-2]
    norms = np.linalg.norm(tangents, axis=1, keepdims=True)
    tangents = tangents / np.maximum(norms, 1e-6)
    normals = np.stack([-tangents[:, 1], tangents[:, 0]], axis=1)

    left = dense + normals * half_w
    right = (dense - normals * half_w)[::-1]

    def semicircle(center, start_vec, end_vec, n=6):
        a0 = math.atan2(start_vec[1], start_vec[0])
        a1 = math.atan2(end_vec[1], end_vec[0])
        da = (a1 - a0 + math.pi) % (2 * math.pi) - math.pi
        out = []
        for k in range(1, n):
            ang = a0 + da * (k / n)
            out.append(center + np.array([math.cos(ang), math.sin(ang)]) * half_w)
        return out

    cap_end = semicircle(dense[-1], normals[-1], -normals[-1], n=6)
    cap_start = semicircle(dense[0], -normals[0], normals[0], n=6)
    poly = np.vstack([left, cap_end, right, cap_start])

    cmds = []
    n = len(poly)
    for i in range(n):
        p_cur = poly[i]
        p_nxt = poly[(i + 1) % n]
        mid = (p_cur + p_nxt) * 0.5
        if i == 0:
            cmds = [f"M{mid[0]:.2f} {mid[1]:.2f}"]
        else:
            cmds.append(f"Q{p_cur[0]:.2f} {p_cur[1]:.2f} {mid[0]:.2f} {mid[1]:.2f}")
    p0, p1 = poly[0], poly[1]
    m0 = (p0 + p1) * 0.5
    cmds.append(f"Q{p0[0]:.2f} {p0[1]:.2f} {m0[0]:.2f} {m0[1]:.2f}Z")
    return "".join(cmds)

def extract_body_and_folds():
    im = Image.open(os.path.join(PREP_DIR, "normal_snapped.png")).convert("RGBA")
    arr = np.array(im)

    alpha = (arr[:, :, 3] > 128).astype(np.uint8)
    mask_1024 = alpha.copy()

    # Exclude sparks, feet, hanging arms
    mask_1024[:340, :260] = 0
    mask_1024[746:, :] = 0
    mask_1024[680:, :334] = 0
    mask_1024[644:, 790:] = 0

    n_lbl, lbl_map, stats, _ = cv2.connectedComponentsWithStats(mask_1024)
    best = 1 + int(np.argmax(stats[1:, cv2.CC_STAT_AREA]))
    body_mask = (lbl_map == best).astype(np.uint8) * 255

    # Fill any internal holes completely (top-right fold notch, eye gaps, etc.)
    contours, _ = cv2.findContours(body_mask, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)
    body_mask = np.zeros_like(body_mask)
    cv2.drawContours(body_mask, contours, -1, 255, cv2.FILLED)

    # Smooth arm attachment notches cleanly
    closed = cv2.morphologyEx(body_mask, cv2.MORPH_CLOSE, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (23, 23)))
    notch_zone = np.zeros_like(body_mask, dtype=bool)
    notch_zone[620:755, 250:360] = True
    notch_zone[610:755, 760:860] = True
    body_mask[notch_zone] = np.maximum(body_mask[notch_zone], closed[notch_zone])

    body_mask = cv2.GaussianBlur(body_mask, (9, 9), 2.5)
    body_mask = (body_mask >= 128).astype(np.uint8) * 255

    body_rgba = np.zeros((1024, 1024, 4), dtype=np.uint8)
    body_rgba[body_mask > 0] = [248, 137, 131, 255]  # #F88983

    eroded = cv2.erode(body_mask, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (14, 14)))
    rim = (body_mask > 0) & (eroded == 0)
    ys_grid, _ = np.mgrid[0:1024, 0:1024]
    bottom_rim = rim & (ys_grid > 585)
    body_rgba[bottom_rim] = [195, 86, 82, 255]  # #C35652

    body_png = os.path.join(PREP_DIR, "_body_only.png")
    Image.fromarray(body_rgba, "RGBA").save(body_png)

    cfg_body = vtracer.Config(
        clustering="color-cluster", hierarchical="stacked", mode="spline",
        filter_speckle=28, color_precision=8, layer_difference=1,
        corner_threshold=65, length_threshold=8.0, max_iterations=12,
        splice_threshold=45, path_precision=1, max_colors=3,
    )
    raw_body_svg = os.path.join(PARTS_DIR, "body.svg")
    cfg_body.convert_file(body_png, raw_body_svg)

    ET.register_namespace("", "http://www.w3.org/2000/svg")
    root = ET.fromstring(open(raw_body_svg, encoding="utf-8").read())
    root.set("viewBox", "0 0 512 512")
    root.set("width", "512")
    root.set("height", "512")
    g = ET.Element("{http://www.w3.org/2000/svg}g", {"transform": "scale(0.5)"})
    paths = []
    for ch in list(root):
        root.remove(ch)
        if ch.tag.endswith("path") and len(ch.get("d", "")) > 12:
            if "stroke" in ch.attrib: del ch.attrib["stroke"]
            paths.append(ch)
    paths.sort(key=lambda el: 0 if el.get("fill", "").lower().startswith("#f8") else 1)
    for ch in paths:
        g.append(ch)
    root.append(g)
    open(raw_body_svg, "w", encoding="utf-8").write(ET.tostring(root, encoding="unicode"))
    run_svgo(raw_body_svg)

    # Extract interior brain folds cleanly, masking out ALL eye/brow/cheek/mouth halos
    rgb = arr[:, :, :3]
    is_fold = (
        (body_mask > 0) &
        (
            np.all(rgb == [226, 108, 102], axis=2) |
            np.all(rgb == [195, 86, 82], axis=2)
        )
    )
    inner_body = cv2.erode(body_mask, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (21, 21))) > 0
    is_fold &= inner_body
    # Cheeks
    is_fold[540:635, 320:425] = False
    is_fold[520:615, 720:825] = False
    # Generous central face mask covering brows + eyes + outer eye rims + mouth
    is_fold[275:615, 355:775] = False

    fold_u8 = (is_fold.astype(np.uint8)) * 255
    n_f, f_lbl, f_stats, _ = cv2.connectedComponentsWithStats(fold_u8)
    clean_fold = np.zeros_like(fold_u8)
    for i in range(1, n_f):
        if f_stats[i, cv2.CC_STAT_AREA] >= 120:
            clean_fold[f_lbl == i] = 255

    fold_rgba = np.zeros((1024, 1024, 4), dtype=np.uint8)
    fold_rgba[clean_fold > 0] = [226, 108, 102, 255]
    deep_fold = (clean_fold > 0) & np.all(rgb == [195, 86, 82], axis=2)
    fold_rgba[deep_fold] = [195, 86, 82, 255]

    folds_png = os.path.join(PREP_DIR, "_folds_only.png")
    Image.fromarray(fold_rgba, "RGBA").save(folds_png)

    cfg_folds = vtracer.Config(
        clustering="color-cluster", hierarchical="stacked", mode="spline",
        filter_speckle=18, color_precision=8, layer_difference=1,
        corner_threshold=60, length_threshold=6.5, max_iterations=10,
        splice_threshold=45, path_precision=1, max_colors=3,
    )
    folds_svg = os.path.join(PARTS_DIR, "brain_folds.svg")
    cfg_folds.convert_file(folds_png, folds_svg)

    root2 = ET.fromstring(open(folds_svg, encoding="utf-8").read())
    root2.set("viewBox", "0 0 512 512")
    root2.set("width", "512")
    root2.set("height", "512")
    g2 = ET.Element("{http://www.w3.org/2000/svg}g", {"transform": "scale(0.5)"})
    for ch in list(root2):
        root2.remove(ch)
        if ch.tag.endswith("path") and len(ch.get("d", "")) > 12:
            if "stroke" in ch.attrib: del ch.attrib["stroke"]
            g2.append(ch)
    root2.append(g2)
    open(folds_svg, "w", encoding="utf-8").write(ET.tostring(root2, encoding="unicode"))
    run_svgo(folds_svg)

def build_authored_parts():
    # 1. Body highlight
    hl_paths = [
        ("M202 126C212 108 242 104 260 112C244 114 218 118 206 130C202 133 199 130 202 126Z", C_HIGHLIGHT),
        ("M296 112C314 102 344 108 356 124C342 118 318 114 298 118C294 118 293 114 296 112Z", C_HIGHLIGHT),
        ("M142 162C150 144 170 136 184 140C170 144 155 152 146 166C143 169 140 166 142 162Z", C_HIGHLIGHT),
    ]
    write_part("body_highlight", hl_paths)

    # 2. Eyes: Left (224, 234), Right (324, 231) with crisp 3.2px dark rim matching original
    write_part("eye_white_L", [
        (ellipse_path(224, 234, 37.2, 51.2, -4), C_INK),
        (ellipse_path(224, 234, 34.0, 48.0, -4), C_EYE_WHITE),
    ])
    write_part("eye_white_R", [
        (ellipse_path(324, 231, 37.2, 51.2, 4), C_INK),
        (ellipse_path(324, 231, 34.0, 48.0, 4), C_EYE_WHITE),
    ])

    # 3. Pupils: slightly fuller for puppy-eye warmth
    write_part("pupil_L", [(ellipse_path(229, 236, 22.2, 33.2, -3), C_INK)])
    write_part("pupil_R", [(ellipse_path(319, 234, 22.2, 33.2, 3), C_INK)])

    # 4. Eye shines
    write_part("eye_shine_L", [(ellipse_path(219, 222, 7.2, 8.4, -10), C_EYE_SHINE)])
    write_part("eye_shine_R", [(ellipse_path(309, 220, 7.2, 8.4, -10), C_EYE_SHINE)])

    # 5. Eyelids: upper lid dome covers top half cleanly without exposing a dark rim sliver
    lid_L = "M181 236C178 189 197 174 224 174C251 174 270 189 267 236C245 245 203 245 181 236Z"
    lash_L = capsule_arc_path([(185, 235), (224, 244), (263, 235)], 3.8)
    write_part("eyelid_L", [(lid_L, C_BODY), (lash_L, C_INK)])

    lid_R = "M281 233C278 186 297 171 324 171C351 171 370 186 367 233C345 242 303 242 281 233Z"
    lash_R = capsule_arc_path([(285, 232), (324, 241), (363, 232)], 3.8)
    write_part("eyelid_R", [(lid_R, C_BODY), (lash_R, C_INK)])

    # 6. Eyebrows
    write_part("brow_L", [(capsule_arc_path([(202, 162), (220, 154), (239, 155)], 4.6), C_INK)])
    write_part("brow_R", [(capsule_arc_path([(310, 152), (329, 151), (347, 159)], 4.6), C_INK)])

    # 7. Cheeks
    write_part("cheek_L", [(ellipse_path(186, 293, 15.5, 9.5, -8), C_CHEEK)])
    write_part("cheek_R", [(ellipse_path(374, 284, 15.5, 9.5, -5), C_CHEEK)])

    # 8. Mouth smile
    write_part("mouth_smile", [(capsule_arc_path([(258, 278), (266, 286), (275, 287), (284, 284), (291, 276)], 4.2), C_INK)])

    # 9. Arms: compact chubby proportions matching normal.png, extending cleanly into shoulder pivot
    arm_l_body = (
        "M157 318C163 318 164 326 162 337C160 351 164 366 167 377"
        "C169 388 164 398 153 399C143 400 132 394 131 383"
        "C129 373 137 361 141 347C144 334 145 319 157 318Z"
    )
    arm_l_shadow = (
        "M147 332C145 345 139 361 136 373C134 382 137 391 143 396"
        "C135 393 130 386 131 378C133 365 140 349 142 334Z"
    )
    write_part("arm_L", [(arm_l_body, C_BODY), (arm_l_shadow, C_DEEP_FOLD)])

    arm_r_body = (
        "M401 314C408 313 412 319 413 331C414 345 421 360 423 372"
        "C425 383 419 392 409 393C399 394 389 388 388 377"
        "C387 366 394 353 396 339C397 326 395 316 401 314Z"
    )
    arm_r_shadow = (
        "M413 331C416 345 422 361 423 372C424 381 419 388 413 391"
        "C418 385 419 377 417 368C415 356 410 343 409 331Z"
    )
    write_part("arm_R", [(arm_r_body, C_BODY), (arm_r_shadow, C_DEEP_FOLD)])

    # 10. Feet: tucked cleanly into bottom body behind lobes, height matching normal.png (bottom ~428)
    foot_l_body = (
        "M218 356L242 356L242 398C242 411 241 421 232 425"
        "C216 430 183 429 180 421C177 413 195 406 213 401"
        "C218 399 218 390 218 356Z"
    )
    foot_l_sole = (
        "M181 420C186 426 212 426 230 422C237 420 241 416 242 410"
        "L242 418C242 424 236 427 228 428C210 431 183 429 181 420Z"
    )
    write_part("foot_L", [(foot_l_body, C_BODY), (foot_l_sole, C_DEEP_FOLD)])

    foot_r_body = (
        "M299 356L323 356L323 398C341 403 360 411 357 420"
        "C354 429 322 430 307 425C298 421 299 411 299 398Z"
    )
    foot_r_sole = (
        "M299 410C300 416 304 420 313 422C330 425 352 425 356 419"
        "C354 428 328 430 311 428C302 426 299 421 299 416Z"
    )
    write_part("foot_R", [(foot_r_body, C_BODY), (foot_r_sole, C_DEEP_FOLD)])

    # 11. Sparks: tapered rounded amber wedges matching Mindy's iconic top-left sparks!
    spark_1 = (
        "M94 82C101 77 109 80 113 88L124 125C126 132 122 139 116 140"
        "C111 141 106 137 102 131L88 97C84 90 88 86 94 82Z"
    )
    spark_2 = (
        "M63 133C67 126 75 126 82 131L104 144C109 147 110 153 107 157"
        "C104 161 98 161 92 159L67 150C59 147 59 139 63 133Z"
    )
    write_part("spark_1", [(spark_1, C_SPARK)])
    write_part("spark_2", [(spark_2, C_SPARK)])

def composite_check():
    order_open = [
        "spark_1", "spark_2",
        "foot_L", "foot_R", "arm_L", "arm_R",
        "body", "body_highlight", "brain_folds",
        "cheek_L", "cheek_R",
        "eye_white_L", "eye_white_R",
        "pupil_L", "pupil_R",
        "eye_shine_L", "eye_shine_R",
        "brow_L", "brow_R",
        "mouth_smile",
    ]
    def render_stack(names):
        canvas = Image.new("RGBA", (512, 512), (16, 17, 15, 255))
        for n in names:
            svg_txt = open(os.path.join(PARTS_DIR, f"{n}.svg"), encoding="utf-8").read()
            layer = Image.open(BytesIO(resvg_py.svg_to_bytes(svg_string=svg_txt, width=512, height=512))).convert("RGBA")
            canvas.paste(layer, (0, 0), layer)
        return canvas

    open_im = render_stack(order_open)
    blink_im = render_stack(order_open[:-3] + ["eyelid_L", "eyelid_R"] + order_open[-3:])

    ref_im = Image.open(os.path.join(PREP_DIR, "normal.png")).resize((512, 512), Image.Resampling.LANCZOS)
    ref_bg = Image.new("RGBA", (512, 512), (16, 17, 15, 255))
    ref_bg.paste(ref_im, (0, 0), ref_im)

    panel = Image.new("RGBA", (512 * 3, 512), (16, 17, 15, 255))
    panel.paste(ref_bg, (0, 0))
    panel.paste(open_im, (512, 0))
    panel.paste(blink_im, (1024, 0))
    out_path = os.path.join(STYLE_DIR, "parts_assembly_check.png")
    panel.save(out_path)
    print("Wrote", out_path)

if __name__ == "__main__":
    extract_body_and_folds()
    build_authored_parts()
    composite_check()
    for fn in sorted(os.listdir(PARTS_DIR)):
        if fn.endswith(".svg"):
            p = os.path.join(PARTS_DIR, fn)
            print(f"  {fn:20s} {os.path.getsize(p):5d} bytes")
