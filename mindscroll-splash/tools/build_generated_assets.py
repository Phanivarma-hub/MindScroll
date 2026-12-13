import math
import os
import subprocess
from io import BytesIO
import numpy as np
from PIL import Image, ImageDraw
import resvg_py
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen

BASE = r"c:\Users\phani\Desktop\MindScroll\mindscroll-splash"
PARTS_DIR = os.path.join(BASE, "assets", "svg", "mindy", "parts")
EXPR_DIR = os.path.join(BASE, "assets", "svg", "mindy", "expressions")
PROPS_DIR = os.path.join(BASE, "assets", "svg", "props")
STYLE_DIR = os.path.join(BASE, "out", "style_check")
PREP_DIR = os.path.join(BASE, "assets", "png_prep")
os.makedirs(EXPR_DIR, exist_ok=True)
os.makedirs(PROPS_DIR, exist_ok=True)
os.makedirs(STYLE_DIR, exist_ok=True)

# Mindy sampled palette
C_BODY = "#F88983"
C_DEEP_FOLD = "#C35652"
C_SHADOW = "#391414"
C_TONGUE = "#B64947"
C_CHEEK = "#F0736C"
C_EYE_WHITE = "#F9E4CF"
C_EYE_SHINE = "#FFF3E5"
C_INK = "#161514"

# MindScroll Material 3 dark tokens
C_BG = "#10110F"
C_SURFACE = "#191A17"
C_ELEVATED = "#24251F"
C_HIGHEST = "#30312D"
C_BORDER = "#36372F"
C_TEXT = "#F3F0E7"
C_MUTED = "#A4A398"
C_AMBER = "#F2B56B"
C_CORAL = "#F28F9B"
C_LIME = "#C6E477"

def run_svgo(svg_path: str):
    cfg = os.path.join(BASE, "tools", "svgo.config.mjs")
    subprocess.run(["svgo.cmd", "--config", cfg, svg_path, "-o", svg_path], check=True, capture_output=True, text=True)

def write_svg(out_dir: str, name: str, paths: list[tuple[str, str]], w: int = 512, h: int = 512):
    body = "\n".join(f'  <path d="{d}" fill="{fill}"/>' for d, fill in paths)
    txt = f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}" width="{w}" height="{h}">\n{body}\n</svg>\n'
    path = os.path.join(out_dir, f"{name}.svg")
    with open(path, "w", encoding="utf-8") as f:
        f.write(txt)
    run_svgo(path)
    return path

def ellipse_path(cx: float, cy: float, rx: float, ry: float, rot_deg: float = 0.0) -> str:
    k = 0.5522847498
    rad = math.radians(rot_deg)
    ca, sa = math.cos(rad), math.sin(rad)
    def xf(x, y): return (cx + x * ca - y * sa, cy + x * sa + y * ca)
    pts = [
        ((0, -ry), (rx * k, -ry), (-rx * k, -ry)),
        ((rx, 0), (rx, ry * k), (rx, -ry * k)),
        ((0, ry), (-rx * k, ry), (rx * k, ry)),
        ((-rx, 0), (-rx, -ry * k), (-rx, ry * k)),
    ]
    p0 = xf(*pts[0][0])
    cmds = [f"M{p0[0]:.2f} {p0[1]:.2f}"]
    for i in range(4):
        cur, nxt = pts[i], pts[(i + 1) % 4]
        c1, c2, ep = xf(*cur[1]), xf(*nxt[2]), xf(*nxt[0])
        cmds.append(f"C{c1[0]:.2f} {c1[1]:.2f} {c2[0]:.2f} {c2[1]:.2f} {ep[0]:.2f} {ep[1]:.2f}")
    cmds.append("Z")
    return "".join(cmds)

def round_rect_path(x: float, y: float, w: float, h: float, r: float) -> str:
    r = min(r, w / 2, h / 2)
    k = r * 0.5522847498
    return (
        f"M{x+r:.2f} {y:.2f}H{x+w-r:.2f}"
        f"C{x+w-r+k:.2f} {y:.2f} {x+w:.2f} {y+r-k:.2f} {x+w:.2f} {y+r:.2f}"
        f"V{y+h-r:.2f}"
        f"C{x+w:.2f} {y+h-r+k:.2f} {x+w-r+k:.2f} {y+h:.2f} {x+w-r:.2f} {y+h:.2f}"
        f"H{x+r:.2f}"
        f"C{x+r-k:.2f} {y+h:.2f} {x:.2f} {y+h-r+k:.2f} {x:.2f} {y+h-r:.2f}"
        f"V{y+r:.2f}"
        f"C{x:.2f} {y+r-k:.2f} {x+r-k:.2f} {y:.2f} {x+r:.2f} {y:.2f}Z"
    )

def capsule_polyline_path(points: list[tuple[float, float]], half_w: float, smooth: bool = True) -> str:
    pts = np.array(points, dtype=np.float64)
    if smooth and len(pts) >= 3:
        dense = []
        for i in range(len(pts) - 1):
            p0, p1 = pts[max(0, i - 1)], pts[i]
            p2, p3 = pts[i + 1], pts[min(len(pts) - 1, i + 2)]
            for s in range(10):
                t = s / 10
                t2, t3 = t * t, t * t * t
                pos = 0.5 * ((2 * p1) + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t2 + (-p0 + 3 * p1 - 3 * p2 + p3) * t3)
                dense.append(pos)
        dense.append(pts[-1])
        dense = np.array(dense)
    else:
        dense = []
        for i in range(len(pts) - 1):
            for s in range(6):
                t = s / 6
                dense.append(pts[i] * (1 - t) + pts[i + 1] * t)
        dense.append(pts[-1])
        dense = np.array(dense)

    tangents = np.zeros_like(dense)
    tangents[1:-1] = dense[2:] - dense[:-2]
    tangents[0] = dense[1] - dense[0]
    tangents[-1] = dense[-1] - dense[-2]
    tangents = tangents / np.maximum(np.linalg.norm(tangents, axis=1, keepdims=True), 1e-6)
    normals = np.stack([-tangents[:, 1], tangents[:, 0]], axis=1)

    left = dense + normals * half_w
    right = (dense - normals * half_w)[::-1]

    def semicircle(center, start_vec, end_vec, n=6):
        a0 = math.atan2(start_vec[1], start_vec[0])
        a1 = math.atan2(end_vec[1], end_vec[0])
        da = (a1 - a0 + math.pi) % (2 * math.pi) - math.pi
        return [center + np.array([math.cos(a0 + da * k / n), math.sin(a0 + da * k / n)]) * half_w for k in range(1, n)]

    poly = np.vstack([left, semicircle(dense[-1], normals[-1], -normals[-1]), right, semicircle(dense[0], -normals[0], normals[0])])
    n = len(poly)
    m0 = (poly[0] + poly[1]) * 0.5
    cmds = [f"M{m0[0]:.2f} {m0[1]:.2f}"]
    for i in range(1, n):
        mid = (poly[i] + poly[(i + 1) % n]) * 0.5
        cmds.append(f"Q{poly[i,0]:.2f} {poly[i,1]:.2f} {mid[0]:.2f} {mid[1]:.2f}")
    cmds.append(f"Q{poly[0,0]:.2f} {poly[0,1]:.2f} {m0[0]:.2f} {m0[1]:.2f}Z")
    return "".join(cmds)

def spiral_path(cx: float, cy: float, max_r: float = 23.0, turns: float = 2.15, half_w: float = 3.2) -> str:
    n_pts = 44
    pts = []
    for i in range(n_pts):
        t = i / (n_pts - 1)
        ang = t * turns * 2 * math.pi + 0.4
        r = 2.0 + t * (max_r - 2.0)
        pts.append((cx + r * math.cos(ang), cy + r * math.sin(ang)))
    return capsule_polyline_path(pts, half_w=half_w, smooth=True)

def donut_arc_path(cx: float, cy: float, r_outer: float, r_inner: float, start_deg: float, end_deg: float) -> str:
    """Closed solid-fill circular arc sector (rounded caps if end-start < 359)."""
    full = abs(end_deg - start_deg) >= 359.5
    if full:
        # Even-odd or clockwise + counter-clockwise outer/inner rings
        o = ellipse_path(cx, cy, r_outer, r_outer, 0)
        # Inner hole wound counter-clockwise
        k = 0.5522847498 * r_inner
        i_hole = (
            f"M{cx:.2f} {cy-r_inner:.2f}"
            f"C{cx-k:.2f} {cy-r_inner:.2f} {cx-r_inner:.2f} {cy-k:.2f} {cx-r_inner:.2f} {cy:.2f}"
            f"C{cx-r_inner:.2f} {cy+k:.2f} {cx-k:.2f} {cy+r_inner:.2f} {cx:.2f} {cy+r_inner:.2f}"
            f"C{cx+k:.2f} {cy+r_inner:.2f} {cx+r_inner:.2f} {cy+k:.2f} {cx+r_inner:.2f} {cy:.2f}"
            f"C{cx+r_inner:.2f} {cy-k:.2f} {cx+k:.2f} {cy-r_inner:.2f} {cx:.2f} {cy-r_inner:.2f}Z"
        )
        return o + i_hole
    r_mid = (r_outer + r_inner) * 0.5
    hw = (r_outer - r_inner) * 0.5
    steps = max(16, int(abs(end_deg - start_deg) / 6))
    pts = []
    for i in range(steps + 1):
        a = math.radians(start_deg + (end_deg - start_deg) * (i / steps))
        pts.append((cx + r_mid * math.cos(a), cy + r_mid * math.sin(a)))
    return capsule_polyline_path(pts, half_w=hw, smooth=True)

def four_point_spark_path(cx: float, cy: float, r_outer: float, r_inner: float) -> str:
    """Mindy's 4-point rounded sparkle matching exicited.png."""
    # Quadratic pulls inward for crisp concave sparkle with slightly rounded tips
    pts = [(cx, cy - r_outer), (cx + r_inner, cy - r_inner),
           (cx + r_outer, cy), (cx + r_inner, cy + r_inner),
           (cx, cy + r_outer), (cx - r_inner, cy + r_inner),
           (cx - r_outer, cy), (cx - r_inner, cy - r_inner)]
    return (
        f"M{pts[0][0]:.2f} {pts[0][1]:.2f}"
        f"Q{cx+r_inner*0.6:.2f} {cy-r_inner*0.6:.2f} {pts[2][0]:.2f} {pts[2][1]:.2f}"
        f"Q{cx+r_inner*0.6:.2f} {cy+r_inner*0.6:.2f} {pts[4][0]:.2f} {pts[4][1]:.2f}"
        f"Q{cx-r_inner*0.6:.2f} {cy+r_inner*0.6:.2f} {pts[6][0]:.2f} {pts[6][1]:.2f}"
        f"Q{cx-r_inner*0.6:.2f} {cy-r_inner*0.6:.2f} {pts[0][0]:.2f} {pts[0][1]:.2f}Z"
    )

def build_expressions():
    # 1. Closed eyes (sleepy downward arcs ◡ ◡)
    write_svg(EXPR_DIR, "eyes_closed_sleepy", [
        (capsule_polyline_path([(192, 232), (208, 246), (225, 250), (242, 246), (256, 232)], 5.2), C_INK),
        (capsule_polyline_path([(292, 229), (308, 243), (325, 247), (342, 243), (356, 229)], 5.2), C_INK),
    ])

    # 2. Closed eyes (happy blink / smile arcs ◠ ◠ matching exicited.png!)
    write_svg(EXPR_DIR, "eyes_closed_blink", [
        (capsule_polyline_path([(191, 244), (207, 222), (226, 217), (244, 222), (257, 242)], 5.8), C_INK),
        (capsule_polyline_path([(291, 239), (307, 217), (326, 212), (344, 217), (357, 237)], 5.8), C_INK),
    ])

    # 3. Surprised wide eyes (big alert eyes + small constricted pupils + bright shines)
    write_svg(EXPR_DIR, "eyes_surprised", [
        (ellipse_path(222, 232, 41.0, 52.0, -3), C_INK),
        (ellipse_path(222, 232, 37.5, 48.5, -3), C_EYE_WHITE),
        (ellipse_path(326, 229, 41.0, 52.0, 3), C_INK),
        (ellipse_path(326, 229, 37.5, 48.5, 3), C_EYE_WHITE),
        (ellipse_path(224, 234, 13.0, 16.5, 0), C_INK),
        (ellipse_path(324, 231, 13.0, 16.5, 0), C_INK),
        (ellipse_path(217, 224, 5.2, 6.0, -10), C_EYE_SHINE),
        (ellipse_path(317, 221, 5.2, 6.0, -10), C_EYE_SHINE),
    ])

    # 4. Spiral dizzy eyes (warm cream sclera + dark spiral coils + subtle coral dizzy tint rings)
    write_svg(EXPR_DIR, "eyes_dizzy_spiral", [
        (ellipse_path(224, 234, 37.5, 47.0, -4), C_INK),
        (ellipse_path(224, 234, 34.0, 43.5, -4), C_EYE_WHITE),
        (ellipse_path(324, 231, 37.5, 47.0, 4), C_INK),
        (ellipse_path(324, 231, 34.0, 43.5, 4), C_EYE_WHITE),
        (spiral_path(224, 234, max_r=25.0, turns=2.1, half_w=3.2), C_INK),
        (spiral_path(324, 231, max_r=25.0, turns=2.1, half_w=3.2), C_INK),
    ])

    # 5. Open yawn mouth
    write_svg(EXPR_DIR, "mouth_yawn", [
        (ellipse_path(274, 294, 18.5, 24.0, 0), C_INK),
        (ellipse_path(274, 294, 14.5, 20.0, 0), C_SHADOW),
        (ellipse_path(274, 304, 10.5, 8.0, 0), C_TONGUE),
    ])

    # 6. Big happy open smile (neatly centered between cheeks)
    m_out = "M248 274C249 269 258 270 274 270C290 270 299 269 300 274C301 296 290 315 274 315C258 315 247 296 248 274Z"
    m_in = "M253 276C254 273 263 274 274 274C285 274 294 273 295 276C295 294 286 310 274 310C262 310 253 294 253 276Z"
    m_tongue = "M258 297C262 288 286 288 290 297C287 306 281 310 274 310C267 310 261 306 258 297Z"
    write_svg(EXPR_DIR, "mouth_happy_open", [
        (m_out, C_INK),
        (m_in, C_SHADOW),
        (m_tongue, C_TONGUE),
    ])

    # 7. Small "o" mouth
    write_svg(EXPR_DIR, "mouth_small_o", [
        (ellipse_path(274, 289, 12.0, 14.0, 0), C_INK),
        (ellipse_path(274, 289, 8.0, 10.0, 0), C_SHADOW),
    ])

    # 8. Raised "stop" hand (extends boldly outward past brain right lobe x=456 with clear open palm + 4 fingers + thumb, 8px safe margin from 512 edge)
    arm_stop = (
        "M396 322C393 311 402 302 414 306C431 311 449 292 455 266"
        "C457 253 449 240 447 230C445 221 452 215 458 218C463 220 465 228 465 234"
        "C467 217 471 203 478 204C485 205 485 219 482 232"
        "C487 215 493 206 498 210C503 214 499 229 493 243"
        "C499 233 504 228 504 236C504 246 498 264 490 277"
        "C478 296 452 328 422 334C407 337 399 332 396 322Z"
    )
    arm_stop_shade = (
        "M410 331C440 332 473 302 490 275C495 267 498 258 500 249"
        "C496 261 490 271 484 279C466 300 441 326 417 332Z"
    )
    arm_stop_crease = capsule_polyline_path([(456, 252), (466, 262), (479, 262)], 2.2)
    write_svg(EXPR_DIR, "arm_R_stop", [(arm_stop, C_BODY), (arm_stop_shade, C_DEEP_FOLD), (arm_stop_crease, C_SHADOW)])

    # 9. Morning stretch arms (sweep boldly out past widest lobes with safe margin)
    arm_l_str = (
        "M158 326C163 316 154 304 138 292C112 273 96 245 86 212"
        "C81 196 76 178 63 176C50 174 36 186 38 202"
        "C41 222 65 258 92 288C112 310 132 330 148 332C154 333 157 330 158 326Z"
    )
    arm_l_str_s = (
        "M148 332C132 330 112 310 92 288C66 260 44 226 39 205"
        "C44 222 68 256 96 284C116 304 134 322 148 328Z"
    )
    arm_l_mitt = capsule_polyline_path([(56, 198), (64, 206), (72, 201)], 2.3)
    write_svg(EXPR_DIR, "arm_L_stretch", [(arm_l_str, C_BODY), (arm_l_str_s, C_DEEP_FOLD), (arm_l_mitt, C_DEEP_FOLD)])

    arm_r_str = (
        "M398 324C393 314 402 302 418 290C442 271 456 243 465 210"
        "C470 194 475 178 487 176C499 174 505 188 502 204"
        "C498 223 478 256 453 286C436 307 419 326 406 329C401 330 399 328 398 324Z"
    )
    arm_r_str_s = (
        "M406 329C419 326 436 307 453 286C476 258 495 227 501 206"
        "C496 223 476 254 449 282C432 300 417 318 406 325Z"
    )
    arm_r_mitt = capsule_polyline_path([(477, 200), (485, 205), (493, 197)], 2.3)
    write_svg(EXPR_DIR, "arm_R_stretch", [(arm_r_str, C_BODY), (arm_r_str_s, C_DEEP_FOLD), (arm_r_mitt, C_DEEP_FOLD)])

    # 10. Cheerful wave arm (sweeps cleanly outside right lobe with safe margin)
    arm_r_wave = (
        "M398 320C395 312 403 302 418 296C443 285 462 262 473 237"
        "C479 222 492 218 499 227C505 236 500 255 488 272"
        "C471 297 444 321 416 327C406 329 400 326 398 320Z"
    )
    arm_r_wave_s = (
        "M416 327C444 321 471 297 488 272C496 261 500 249 501 239"
        "C497 251 491 262 484 271C467 293 441 316 416 323Z"
    )
    write_svg(EXPR_DIR, "arm_R_wave", [(arm_r_wave, C_BODY), (arm_r_wave_s, C_DEEP_FOLD)])

def build_props():
    # 1. Tiny "z" glyphs (3 staggered cozy rounded Zs in muted/light text, viewBox 128x128)
    z1 = capsule_polyline_path([(22, 86), (44, 86), (22, 108), (44, 108)], 3.8, smooth=False)
    z2 = capsule_polyline_path([(52, 52), (80, 52), (52, 80), (80, 80)], 4.8, smooth=False)
    z3 = capsule_polyline_path([(78, 16), (112, 16), (78, 50), (112, 50)], 5.6, smooth=False)
    write_svg(PROPS_DIR, "z_glyphs", [(z1, C_MUTED), (z2, C_MUTED), (z3, C_TEXT)], w=128, h=128)

    # 2. Moon (rounded crescent in Amber + warm highlight, viewBox 128x128)
    moon_main = (
        "M74 18C44 22 22 48 24 78C26 105 49 124 76 122C93 121 107 112 114 99"
        "C98 103 80 96 71 81C61 65 65 43 80 30C84 26 80 17 74 18Z"
    )
    moon_star = four_point_spark_path(102, 34, 12, 4.2)
    write_svg(PROPS_DIR, "moon", [(moon_main, C_AMBER), (moon_star, C_EYE_WHITE)], w=128, h=128)

    # 3. Lime sun (morning sun: rounded circle + 8 rounded wedge rays in #C6E477, viewBox 128x128)
    sun_paths = [(ellipse_path(64, 64, 26, 26), C_LIME)]
    for k in range(8):
        ang = math.radians(k * 45)
        ca, sa = math.cos(ang), math.sin(ang)
        px, py = 64 + 41 * ca, 64 + 41 * sa
        qx, qy = 64 + 54 * ca, 64 + 54 * sa
        sun_paths.append((capsule_polyline_path([(px, py), (qx, qy)], 5.8, smooth=False), C_LIME))
    write_svg(PROPS_DIR, "sun_lime", sun_paths, w=128, h=128)

    # 4. Reel cards (4 distinct stylized cards: #24251F elevated, #36372F border, #30312D skeleton + distinct Amber/Coral/Lime blobs)
    # Card 1: Amber organic wave + sun-dot blob
    write_svg(PROPS_DIR, "reel_card_amber", [
        (round_rect_path(8, 8, 224, 304, 28), C_BORDER),
        (round_rect_path(12, 12, 216, 296, 24), C_ELEVATED),
        (round_rect_path(24, 24, 192, 186, 18), C_HIGHEST),
        (ellipse_path(96, 118, 44, 44), C_AMBER),
        (ellipse_path(152, 92, 26, 26), C_AMBER),
        (round_rect_path(96, 100, 48, 34, 14), C_ELEVATED),
        (round_rect_path(26, 226, 146, 14, 7), C_MUTED),
        (round_rect_path(26, 250, 96, 12, 6), C_HIGHEST),
        (round_rect_path(26, 276, 68, 8, 4), C_BORDER),
        (round_rect_path(104, 276, 40, 8, 4), C_BORDER),
    ], w=240, h=320)

    # Card 2: Coral tilted pill + dot duo
    write_svg(PROPS_DIR, "reel_card_coral", [
        (round_rect_path(8, 8, 224, 304, 28), C_BORDER),
        (round_rect_path(12, 12, 216, 296, 24), C_ELEVATED),
        (round_rect_path(24, 24, 192, 186, 18), C_HIGHEST),
        (ellipse_path(126, 116, 56, 36, -18), C_CORAL),
        (ellipse_path(72, 74, 18, 18), C_CORAL),
        (round_rect_path(104, 104, 34, 24, 12), C_ELEVATED),
        (round_rect_path(26, 226, 162, 14, 7), C_MUTED),
        (round_rect_path(26, 250, 118, 12, 6), C_HIGHEST),
        (round_rect_path(26, 276, 50, 8, 4), C_BORDER),
        (round_rect_path(86, 276, 54, 8, 4), C_BORDER),
    ], w=240, h=320)

    # Card 3: Lime twin vertical blobs
    write_svg(PROPS_DIR, "reel_card_lime", [
        (round_rect_path(8, 8, 224, 304, 28), C_BORDER),
        (round_rect_path(12, 12, 216, 296, 24), C_ELEVATED),
        (round_rect_path(24, 24, 192, 186, 18), C_HIGHEST),
        (ellipse_path(92, 114, 32, 50, 8), C_LIME),
        (ellipse_path(150, 124, 34, 42, -10), C_LIME),
        (ellipse_path(120, 116, 16, 16), C_ELEVATED),
        (round_rect_path(26, 226, 126, 14, 7), C_MUTED),
        (round_rect_path(26, 250, 148, 12, 6), C_HIGHEST),
        (round_rect_path(26, 276, 82, 8, 4), C_BORDER),
    ], w=240, h=320)

    # Card 4: Amber stacked bars + corner accent blob
    write_svg(PROPS_DIR, "reel_card_amber_alt", [
        (round_rect_path(8, 8, 224, 304, 28), C_BORDER),
        (round_rect_path(12, 12, 216, 296, 24), C_ELEVATED),
        (round_rect_path(24, 24, 192, 186, 18), C_HIGHEST),
        (ellipse_path(132, 112, 46, 46), C_AMBER),
        (ellipse_path(78, 150, 22, 22), C_AMBER),
        (round_rect_path(112, 98, 40, 28, 14), C_ELEVATED),
        (round_rect_path(26, 226, 152, 14, 7), C_AMBER),
        (round_rect_path(26, 250, 102, 12, 6), C_HIGHEST),
        (round_rect_path(26, 276, 62, 8, 4), C_BORDER),
        (round_rect_path(98, 276, 36, 8, 4), C_BORDER),
    ], w=240, h=320)

    # 5. Amber progress ring (as a solid-fill path, viewBox 256x256)
    write_svg(PROPS_DIR, "amber_ring", [
        (donut_arc_path(128, 128, 114, 96, 0, 360), C_HIGHEST),
        (donut_arc_path(128, 128, 114, 96, -90, 180), C_AMBER),
    ], w=256, h=256)

    # 6. Lime check badge (viewBox 128x128)
    write_svg(PROPS_DIR, "lime_check", [
        (ellipse_path(64, 64, 54, 54), C_LIME),
        (capsule_polyline_path([(38, 66), (56, 84), (92, 46)], 7.5, smooth=False), C_BG),
    ], w=128, h=128)

    # 7. Spark variants (3 sizes of 4-point Mindy sparkle in Amber #F2B56B)
    write_svg(PROPS_DIR, "spark_sm", [(four_point_spark_path(32, 32, 18, 6.2), C_AMBER)], w=64, h=64)
    write_svg(PROPS_DIR, "spark_md", [(four_point_spark_path(48, 48, 32, 11.0), C_AMBER)], w=96, h=96)
    write_svg(PROPS_DIR, "spark_lg", [(four_point_spark_path(64, 64, 48, 16.5), C_AMBER)], w=128, h=128)

    # 8. Wordmark "MindScroll" outlined to SVG <path> with Inter ExtraBold (wght=800) in #F3F0E7
    build_wordmark()

def build_wordmark():
    var_font = TTFont(r"C:\Users\phani\AppData\Local\Microsoft\Windows\Fonts\Inter-VariableFont_opsz,wght.ttf")
    static_font = instantiateVariableFont(var_font, {"wght": 800, "opsz": 32})
    cmap = static_font.getBestCmap()
    hmtx = static_font["hmtx"].metrics
    glyph_set = static_font.getGlyphSet()
    upem = static_font["head"].unitsPerEm

    text = "MindScroll"
    target_px = 46.0
    scale = target_px / upem
    # Keep crisp Inter ExtraBold optical metrics with tiny +0.005em breathing room
    tracking = 0.004 * target_px

    # Compute positions
    x_cursor = 0.0
    glyph_paths = []
    min_x, min_y, max_x, max_y = 1e9, 1e9, -1e9, -1e9

    for ch in text:
        gname = cmap[ord(ch)]
        adv_w, _ = hmtx[gname]
        pen = SVGPathPen(glyph_set)
        # Flip Y since font Y goes up and SVG Y goes down
        tpen = TransformPen(pen, (scale, 0, 0, -scale, x_cursor, 0))
        glyph_set[gname].draw(tpen)
        d = pen.getCommands()
        if d:
            glyph_paths.append(d)
        x_cursor += adv_w * scale + tracking

    # Measure actual rendered bounds via resvg at wide canvas, then center neatly in 360x72
    raw_svg = f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="-10 -55 380 75" width="380" height="75">' + "".join(f'<path d="{d}" fill="{C_TEXT}"/>' for d in glyph_paths) + '</svg>'
    im = Image.open(BytesIO(resvg_py.svg_to_bytes(svg_string=raw_svg, width=760, height=150))).convert("RGBA")
    arr = np.array(im)
    ys, xs = np.where(arr[:, :, 3] > 10)
    # Map pixel bounds back to viewBox units (760px = 380vb -> 2px/vb)
    bx0 = xs.min() / 2.0 - 10.0
    bx1 = xs.max() / 2.0 - 10.0
    by0 = ys.min() / 2.0 - 55.0
    by1 = ys.max() / 2.0 - 55.0
    bw, bh = bx1 - bx0, by1 - by0

    # Target viewBox 360x72, centered with crisp margins
    W, H = 360, 72
    dx = (W - bw) / 2.0 - bx0
    dy = (H - bh) / 2.0 - by0

    # Re-emit transformed paths directly into 0 0 360 72
    x_cursor = dx
    final_paths = []
    for ch in text:
        gname = cmap[ord(ch)]
        adv_w, _ = hmtx[gname]
        pen = SVGPathPen(glyph_set)
        tpen = TransformPen(pen, (scale, 0, 0, -scale, x_cursor, dy))
        glyph_set[gname].draw(tpen)
        d = pen.getCommands()
        if d:
            final_paths.append((d, C_TEXT))
        x_cursor += adv_w * scale + tracking

    write_svg(PROPS_DIR, "wordmark_mindscroll", final_paths, w=W, h=H)

def render_style_gate():
    """Render all generated expressions on Mindy + props + wordmark next to original Mindy into out/style_check/."""
    def load_svg_rgba(path, w=256, h=256):
        txt = open(path, encoding="utf-8").read()
        return Image.open(BytesIO(resvg_py.svg_to_bytes(svg_string=txt, width=w, height=h))).convert("RGBA")

    def render_mindy_variant(eye_expr=None, mouth_expr="mouth_smile", arm_l="arm_L", arm_r="arm_R", show_brows=True, show_sparks=True):
        canvas = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
        stack = []
        if show_sparks:
            stack += [os.path.join(PARTS_DIR, "spark_1.svg"), os.path.join(PARTS_DIR, "spark_2.svg")]
        stack += [
            os.path.join(PARTS_DIR, "foot_L.svg"),
            os.path.join(PARTS_DIR, "foot_R.svg"),
            os.path.join(EXPR_DIR if arm_l != "arm_L" else PARTS_DIR, f"{arm_l}.svg"),
            os.path.join(EXPR_DIR if arm_r != "arm_R" else PARTS_DIR, f"{arm_r}.svg"),
            os.path.join(PARTS_DIR, "body.svg"),
            os.path.join(PARTS_DIR, "body_highlight.svg"),
            os.path.join(PARTS_DIR, "brain_folds.svg"),
            os.path.join(PARTS_DIR, "cheek_L.svg"),
            os.path.join(PARTS_DIR, "cheek_R.svg"),
        ]
        if eye_expr:
            stack.append(os.path.join(EXPR_DIR, f"{eye_expr}.svg"))
        else:
            stack += [
                os.path.join(PARTS_DIR, "eye_white_L.svg"), os.path.join(PARTS_DIR, "eye_white_R.svg"),
                os.path.join(PARTS_DIR, "pupil_L.svg"), os.path.join(PARTS_DIR, "pupil_R.svg"),
                os.path.join(PARTS_DIR, "eye_shine_L.svg"), os.path.join(PARTS_DIR, "eye_shine_R.svg"),
            ]
        if show_brows:
            stack += [os.path.join(PARTS_DIR, "brow_L.svg"), os.path.join(PARTS_DIR, "brow_R.svg")]
        stack.append(os.path.join(EXPR_DIR if mouth_expr != "mouth_smile" else PARTS_DIR, f"{mouth_expr}.svg"))
        for p in stack:
            lyr = load_svg_rgba(p, 512, 512)
            canvas.paste(lyr, (0, 0), lyr)
        return canvas.resize((256, 256), Image.Resampling.LANCZOS)

    # Build 2x4 grid for Mindy expressions + Original reference
    tiles = [
        ("Original normal.png", Image.open(os.path.join(PREP_DIR, "normal.png")).resize((256, 256), Image.Resampling.LANCZOS)),
        ("Sleepy + Yawn", render_mindy_variant("eyes_closed_sleepy", "mouth_yawn")),
        ("Happy Blink + Open", render_mindy_variant("eyes_closed_blink", "mouth_happy_open", "arm_L_stretch", "arm_R_stretch")),
        ("Surprised + Small O", render_mindy_variant("eyes_surprised", "mouth_small_o")),
        ("Dizzy Spiral", render_mindy_variant("eyes_dizzy_spiral", "mouth_small_o")),
        ("Stop Hand", render_mindy_variant(None, "mouth_smile", "arm_L", "arm_R_stop")),
        ("Wave Pose", render_mindy_variant("eyes_closed_blink", "mouth_smile", "arm_L", "arm_R_wave")),
        ("Original overexicited", Image.open(os.path.join(PREP_DIR, "overexicited.png")).resize((256, 256), Image.Resampling.LANCZOS)),
    ]
    sheet1 = Image.new("RGBA", (256 * 4, 286 * 2), (16, 17, 15, 255))
    d1 = ImageDraw.Draw(sheet1)
    for idx, (label, im) in enumerate(tiles):
        col, row = idx % 4, idx // 4
        x, y = col * 256, row * 286
        sheet1.paste(im, (x, y), im)
        d1.text((x + 12, y + 258), label, fill=(243, 240, 231, 255))
    sheet1.save(os.path.join(STYLE_DIR, "expressions_style_check.png"))

    # Build props + wordmark sheet alongside Mindy at matching scale
    sheet2 = Image.new("RGBA", (1024, 580), (16, 17, 15, 255))
    d2 = ImageDraw.Draw(sheet2)
    ref_mindy = render_mindy_variant(None, "mouth_smile")
    sheet2.paste(ref_mindy, (20, 20), ref_mindy)
    d2.text((90, 280), "Mindy (ref)", fill=(164, 163, 152, 255))

    prop_slots = [
        ("z_glyphs", 300, 30, 110, 110),
        ("moon", 430, 30, 110, 110),
        ("sun_lime", 560, 30, 110, 110),
        ("amber_ring", 690, 20, 130, 130),
        ("lime_check", 845, 30, 110, 110),
        ("spark_sm", 310, 185, 56, 56),
        ("spark_md", 385, 175, 76, 76),
        ("spark_lg", 480, 165, 96, 96),
        ("reel_card_amber", 300, 310, 120, 160),
        ("reel_card_coral", 440, 310, 120, 160),
        ("reel_card_lime", 580, 310, 120, 160),
        ("reel_card_amber_alt", 720, 310, 120, 160),
        ("wordmark_mindscroll", 610, 195, 360, 72),
    ]
    for pname, x, y, w, h in prop_slots:
        im = load_svg_rgba(os.path.join(PROPS_DIR, f"{pname}.svg"), w, h)
        sheet2.paste(im, (x, y), im)
        d2.text((x, y + h + 6), pname, fill=(164, 163, 152, 255))
    sheet2.save(os.path.join(STYLE_DIR, "props_style_check.png"))

if __name__ == "__main__":
    build_expressions()
    build_props()
    render_style_gate()
    print("Generated expressions:", sorted(os.listdir(EXPR_DIR)))
    print("Generated props:", sorted(os.listdir(PROPS_DIR)))
