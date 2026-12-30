"""
SamFonts Variable Font Studio Engine v1.3.0 (Chaquopy / Python 3)
-----------------------------------------------------------------
1. fix_unicode_cmap(font_path):
   Automatically repairs symbol-encoded (3,0) or Mac-only fonts that lack a Unicode (3,1) cmap.
2. inspect_font(font_path):
   Inspects any .ttf / .otf font (auto-fixing symbol cmap if needed) and returns JSON metadata + axes.
3. convert_static_to_variable(input_path, output_path):
   Synthesizes a true 8-axis OpenType Variable Font:
   wght, wdth, GRAD, ital, ROND, opsz, TRCK (Letter spacing), CNTR (Stroke contrast).
4. export_customized_font / export_oneui_pair:
   Supports:
     - Recalibrated Variable Font (with independent Regular & Bold weights)
     - Baked Static Font (with zero-delta wght 100..900 lock to disable Android/Skia faux-bolding)
     - Universal post-tuning for BOTH static & native variable fonts:
       font_scale_pct (85..115%), line_height_pct (80..140%), extra_tracking (-60..+120u)
"""

from __future__ import annotations

import json
import math
import os
import re
from typing import Dict, List, Optional, Tuple

from fontTools.otlLib.builder import buildStatTable
from fontTools.pens.cu2quPen import Cu2QuPen
from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.ttLib import TTFont, newTable
from fontTools.ttLib.tables._c_m_a_p import CmapSubtable
from fontTools.ttLib.tables._f_v_a_r import Axis, NamedInstance
from fontTools.ttLib.tables._g_l_y_f import Glyph, GlyphCoordinates
from fontTools.ttLib.tables._g_v_a_r import TupleVariation
from fontTools.ttLib.tables import otTables
from fontTools.varLib import instancer


AXIS_DISPLAY_NAMES = {
    "wght": "Weight",
    "wdth": "Width",
    "GRAD": "Grade",
    "ital": "Italic",
    "slnt": "Slant",
    "ROND": "Roundness",
    "opsz": "Optical size",
    "TRCK": "Tracking",
    "CNTR": "Contrast",
    "YTUC": "Uppercase height",
    "YTLC": "Lowercase height",
}

SYNTH_AXES = [
    ("wght", "Weight", 100.0, 400.0, 900.0),
    ("wdth", "Width", 75.0, 100.0, 125.0),
    ("GRAD", "Grade", -50.0, 0.0, 150.0),
    ("ital", "Italic", 0.0, 0.0, 1.0),
    ("ROND", "Roundness", 0.0, 0.0, 100.0),
    ("opsz", "Optical size", 8.0, 18.0, 144.0),
    ("TRCK", "Tracking", -100.0, 0.0, 200.0),
    ("CNTR", "Contrast", -50.0, 0.0, 100.0),
]


def _get_name_record(font: TTFont, name_id: int, fallback: str = "") -> str:
    if "name" not in font:
        return fallback
    name_table = font["name"]
    for plat, enc, lang in ((3, 1, 0x0409), (1, 0, 0), (0, 3, 0)):
        rec = name_table.getName(name_id, plat, enc, lang)
        if rec:
            try:
                text = rec.toUnicode().strip()
                if text:
                    return text
            except Exception:
                pass
    for rec in name_table.names:
        if rec.nameID == name_id:
            try:
                text = rec.toUnicode().strip()
                if text:
                    return text
            except Exception:
                pass
    return fallback


def _fix_unicode_cmap_in_memory(tt: TTFont) -> bool:
    """
    If a font lacks a Unicode (3,1) or (0,3) cmap (e.g. old Symbol (3,0) U+F020..F0FF
    or Mac-Roman-only fonts), builds a standard (3,1) Format-4 Unicode cmap so Android
    never silently falls back to stock Roboto. Returns True if modified.
    """
    if "cmap" not in tt:
        return False
    cmap_table = tt["cmap"]
    for sub in cmap_table.tables:
        # Exclude Windows Symbol (3, 0) — fontTools treats (3,0) as isUnicode()==True,
        # but Android/Skia requires a true Unicode cmap: (3,1), (3,10), or platform 0.
        is_true_unicode = (sub.platformID == 0) or (sub.platformID == 3 and sub.platEncID in (1, 10))
        if is_true_unicode and len(sub.cmap) > 0:
            return False

    recovered: Dict[int, str] = {}
    # 1. Try Windows Symbol (3, 0): remap U+F020..U+F0FF -> U+0020..U+00FF
    sym = cmap_table.getcmap(3, 0)
    if sym and sym.cmap:
        for cp, gname in sym.cmap.items():
            if 0xF020 <= cp <= 0xF0FF:
                recovered[cp - 0xF000] = gname
            elif 0x0020 <= cp <= 0xFFFF:
                recovered[cp] = gname

    # 2. Fallback: Mac Roman (1, 0)
    if not recovered:
        mac = cmap_table.getcmap(1, 0)
        if mac and mac.cmap:
            for cp, gname in mac.cmap.items():
                if 0x20 <= cp <= 0x7E:
                    recovered[cp] = gname

    if not recovered:
        return False

    new_sub = CmapSubtable.newSubtable(4)
    new_sub.platformID = 3
    new_sub.platEncID = 1
    new_sub.language = 0
    new_sub.cmap = recovered
    cmap_table.tables.append(new_sub)
    return True


def inspect_font(font_path: str) -> str:
    """Inspect a font file (auto-repairing symbol cmap if needed) and return JSON metadata."""
    try:
        tt = TTFont(font_path)
        cmap_fixed = _fix_unicode_cmap_in_memory(tt)
        if cmap_fixed:
            tt.save(font_path)

        family = _get_name_record(tt, 16) or _get_name_record(
            tt, 1, os.path.splitext(os.path.basename(font_path))[0]
        )
        subfamily = _get_name_record(tt, 17) or _get_name_record(tt, 2, "Regular")
        glyph_count = len(tt.getGlyphOrder())
        is_variable = "fvar" in tt and "gvar" in tt

        axes = []
        if is_variable:
            name_table = tt["name"]
            for axis in tt["fvar"].axes:
                tag = axis.axisTag
                label = AXIS_DISPLAY_NAMES.get(tag)
                if not label and axis.axisNameID:
                    rec = name_table.getName(axis.axisNameID, 3, 1, 0x0409)
                    if rec:
                        label = rec.toUnicode().strip()
                if not label:
                    label = tag
                axes.append({
                    "tag": tag,
                    "name": label,
                    "min": float(axis.minValue),
                    "default": float(axis.defaultValue),
                    "max": float(axis.maxValue),
                })

        tt.close()
        return json.dumps({
            "ok": True,
            "familyName": family,
            "subfamily": subfamily,
            "glyphCount": glyph_count,
            "isVariable": is_variable,
            "cmapFixed": cmap_fixed,
            "axes": axes,
        })
    except Exception as exc:
        return json.dumps({"ok": False, "error": str(exc)})


def _ensure_truetype_glyf(tt: TTFont) -> TTFont:
    if "glyf" in tt:
        return tt
    if "CFF " not in tt and "CFF2" not in tt:
        raise ValueError("Unsupported font format: neither glyf nor CFF table found.")

    glyph_order = tt.getGlyphOrder()
    glyph_set = tt.getGlyphSet()
    upm = tt["head"].unitsPerEm
    max_err = max(1.0, upm / 1000.0)

    tt["glyf"] = newTable("glyf")
    tt["glyf"].glyphs = {}
    tt["loca"] = newTable("loca")

    for gname in glyph_order:
        tt_pen = TTGlyphPen(glyph_set)
        cu2qu_pen = Cu2QuPen(tt_pen, max_err=max_err, reverse_direction=True)
        glyph_set[gname].draw(cu2qu_pen)
        tt["glyf"].glyphs[gname] = tt_pen.glyph()

    for tag in ("CFF ", "CFF2", "VORG"):
        if tag in tt:
            del tt[tag]

    tt.sfntVersion = "\x00\x01\x00\x00"
    tt["maxp"].tableVersion = 0x00010000
    tt["maxp"].numGlyphs = len(glyph_order)
    tt["maxp"].maxZones = 1
    tt["maxp"].maxTwilightPoints = 0
    tt["maxp"].maxStorage = 0
    tt["maxp"].maxFunctionDefs = 0
    tt["maxp"].maxInstructionDefs = 0
    tt["maxp"].maxStackElements = 0
    tt["maxp"].maxSizeOfInstructions = 0
    tt["maxp"].maxComponentElements = 0
    tt["maxp"].maxComponentDepth = 0
    tt["head"].indexToLocFormat = 1
    if "post" in tt and tt["post"].formatType == 3.0:
        tt["post"].formatType = 2.0
        tt["post"].extraNames = []
        tt["post"].mapping = {}

    return tt


def _contour_signed_area(pts: List[Tuple[float, float]]) -> float:
    n = len(pts)
    if n < 3:
        return 0.0
    area = 0.0
    for i in range(n):
        x1, y1 = pts[i]
        x2, y2 = pts[(i + 1) % n]
        area += (x1 * y2 - x2 * y1)
    return 0.5 * area


def _prepare_roundable_glyph(
    glyph: Glyph,
    glyf_table,
    upm: int,
) -> Tuple[List[Tuple[int, int]], List[int], List[int], List[Tuple[int, int]]]:
    coords, end_pts, flags = glyph.getCoordinates(glyf_table)
    orig_pts = [(int(round(x)), int(round(y))) for x, y in coords]
    orig_flags = [int(f) & 1 for f in flags]

    new_coords: List[Tuple[int, int]] = []
    new_flags: List[int] = []
    new_end_pts: List[int] = []
    rond_coords: List[Tuple[int, int]] = []

    max_radius = max(12.0, upm * 0.13)
    start = 0

    for end in end_pts:
        c_pts = orig_pts[start : end + 1]
        c_flg = orig_flags[start : end + 1]
        n = len(c_pts)
        start = end + 1

        if n < 3:
            for p, fl in zip(c_pts, c_flg):
                new_coords.append(p)
                new_flags.append(fl)
                rond_coords.append(p)
            new_end_pts.append(len(new_coords) - 1)
            continue

        for i in range(n):
            p = c_pts[i]
            fl = c_flg[i]
            p_prev = c_pts[(i - 1) % n]
            p_next = c_pts[(i + 1) % n]
            fl_prev = c_flg[(i - 1) % n]
            fl_next = c_flg[(i + 1) % n]

            v_in_x = p[0] - p_prev[0]
            v_in_y = p[1] - p_prev[1]
            v_out_x = p_next[0] - p[0]
            v_out_y = p_next[1] - p[1]
            len_in = math.hypot(v_in_x, v_in_y)
            len_out = math.hypot(v_out_x, v_out_y)

            is_sharp = False
            if fl == 1 and len_in >= 6.0 and len_out >= 6.0:
                dot = (v_in_x * v_out_x + v_in_y * v_out_y) / (len_in * len_out)
                dot = max(-1.0, min(1.0, dot))
                if dot < 0.88:
                    is_sharp = True

            if is_sharp:
                u_in_x, u_in_y = v_in_x / len_in, v_in_y / len_in
                u_out_x, u_out_y = v_out_x / len_out, v_out_y / len_out

                b_rad_in = 1.0 if len_in >= 10.0 else 0.0
                b_rad_out = 1.0 if len_out >= 10.0 else 0.0

                frac_in = 0.36 if fl_prev == 1 else 0.22
                frac_out = 0.36 if fl_next == 1 else 0.22
                r_target = min(max_radius, len_in * frac_in, len_out * frac_out)

                p_in_base = (int(round(p[0] - u_in_x * b_rad_in)), int(round(p[1] - u_in_y * b_rad_in)))
                p_out_base = (int(round(p[0] + u_out_x * b_rad_out)), int(round(p[1] + u_out_y * b_rad_out)))

                p_in_rond = (int(round(p[0] - u_in_x * r_target)), int(round(p[1] - u_in_y * r_target)))
                p_out_rond = (int(round(p[0] + u_out_x * r_target)), int(round(p[1] + u_out_y * r_target)))

                new_coords.extend([p_in_base, p, p_out_base])
                new_flags.extend([1, 0, 1])
                rond_coords.extend([p_in_rond, p, p_out_rond])
            else:
                new_coords.append(p)
                new_flags.append(fl)
                rond_coords.append(p)

        new_end_pts.append(len(new_coords) - 1)

    return new_coords, new_flags, new_end_pts, rond_coords


def _offset_contours(
    coords: List[Tuple[int, int]],
    end_pts: List[int],
    offset_x: float,
    offset_y: float,
) -> List[Tuple[int, int]]:
    out: List[Tuple[int, int]] = []
    start = 0

    for end in end_pts:
        c_pts = coords[start : end + 1]
        n = len(c_pts)
        start = end + 1

        if n < 3:
            out.extend(c_pts)
            continue

        for i in range(n):
            p = c_pts[i]
            prev_idx = (i - 1) % n
            while prev_idx != i and c_pts[prev_idx] == p:
                prev_idx = (prev_idx - 1) % n
            next_idx = (i + 1) % n
            while next_idx != i and c_pts[next_idx] == p:
                next_idx = (next_idx + 1) % n

            p_prev = c_pts[prev_idx]
            p_next = c_pts[next_idx]

            e1x, e1y = float(p[0] - p_prev[0]), float(p[1] - p_prev[1])
            e2x, e2y = float(p_next[0] - p[0]), float(p_next[1] - p[1])
            l1 = math.hypot(e1x, e1y)
            l2 = math.hypot(e2x, e2y)

            if l1 < 1e-6 and l2 < 1e-6:
                out.append(p)
                continue

            if l1 < 1e-6:
                n1x, n1y = -e2y / l2, e2x / l2
                n2x, n2y = n1x, n1y
            elif l2 < 1e-6:
                n1x, n1y = -e1y / l1, e1x / l1
                n2x, n2y = n1x, n1y
            else:
                n1x, n1y = -e1y / l1, e1x / l1
                n2x, n2y = -e2y / l2, e2x / l2

            bx, by = n1x + n2x, n1y + n2y
            bl = math.hypot(bx, by)
            if bl < 1e-4:
                nx, ny = n1x, n1y
                miter = 1.0
            else:
                nx, ny = bx / bl, by / bl
                cos_half = max(0.5, nx * n1x + ny * n1y)
                miter = min(1.65, 1.0 / cos_half)

            dx = nx * offset_x * miter
            dy = ny * offset_y * miter
            out.append((int(round(p[0] + dx)), int(round(p[1] + dy))))

    return out


def _glyph_winding_sign(coords: List[Tuple[int, int]], end_pts: List[int]) -> float:
    max_abs = 0.0
    outer_area = -1.0
    start = 0
    for end in end_pts:
        c_pts = [(float(x), float(y)) for x, y in coords[start : end + 1]]
        start = end + 1
        a = _contour_signed_area(c_pts)
        if abs(a) > max_abs:
            max_abs = abs(a)
            outer_area = a
    return 1.0 if outer_area <= 0.0 else -1.0


def _compute_deltas(
    base_coords: List[Tuple[int, int]],
    target_coords: List[Tuple[int, int]],
    phantom_deltas: Tuple[Tuple[int, int], Tuple[int, int], Tuple[int, int], Tuple[int, int]],
) -> List[Tuple[int, int]]:
    deltas = [
        (int(t[0] - b[0]), int(t[1] - b[1]))
        for b, t in zip(base_coords, target_coords)
    ]
    deltas.extend(phantom_deltas)
    return deltas


def convert_static_to_variable(input_path: str, output_path: str) -> str:
    """
    Synthesizes an 8-axis OpenType Variable Font
    (wght, wdth, GRAD, ital, ROND, opsz, TRCK, CNTR) from any static .ttf or .otf file.
    """
    try:
        tt = TTFont(input_path)
        cmap_fixed = _fix_unicode_cmap_in_memory(tt)
        tt = _ensure_truetype_glyf(tt)

        if "fvar" in tt and "gvar" in tt:
            tt.save(output_path)
            tt.close()
            return json.dumps({
                "ok": True,
                "synthesized": False,
                "message": "Font is already a Variable Font.",
                "outputPath": output_path,
            })

        upm = int(tt["head"].unitsPerEm)
        glyf = tt["glyf"]
        hmtx = tt["hmtx"]
        glyph_order = tt.getGlyphOrder()

        pivot_y = upm * 0.26
        if "OS/2" in tt and getattr(tt["OS/2"], "sxHeight", 0) > 0:
            pivot_y = tt["OS/2"].sxHeight * 0.5
        shear_k = math.tan(math.radians(12.0))

        wght_thin_x, wght_thin_y = -upm * 0.018, -upm * 0.014
        wght_bold_x, wght_bold_y = upm * 0.042, upm * 0.032

        grad_neg_x, grad_neg_y = -upm * 0.011, -upm * 0.008
        grad_pos_x, grad_pos_y = upm * 0.024, upm * 0.018

        opsz_small_x, opsz_small_y = upm * 0.009, upm * 0.007
        opsz_large_x, opsz_large_y = -upm * 0.006, -upm * 0.010

        # Tracking (TRCK): -100 tightens by -0.06*UPM; +200 opens by +0.14*UPM
        trck_neg_dw = int(round(-upm * 0.06))
        trck_pos_dw = int(round(upm * 0.14))

        # Stroke Contrast (CNTR):
        #   +100 = higher editorial contrast (thicker vertical stems, thinner horizontal bars)
        #   -50  = thicker horizontal hairlines (crisper on AMOLED)
        cntr_pos_x, cntr_pos_y = upm * 0.016, -upm * 0.014
        cntr_neg_x, cntr_neg_y = -upm * 0.006, upm * 0.014

        gvar_variations: Dict[str, List[TupleVariation]] = {}

        for gname in glyph_order:
            glyph = glyf[gname]
            adv_width, _lsb = hmtx[gname]

            if glyph.isComposite():
                n_comp = len(glyph.components)
                zero_pts = [(0, 0)] * n_comp
                wdth_narrow_pts = []
                wdth_wide_pts = []
                ital_pts = []
                trck_neg_pts = [(trck_neg_dw // 2, 0)] * n_comp
                trck_pos_pts = [(trck_pos_dw // 2, 0)] * n_comp
                for comp in glyph.components:
                    cx = float(getattr(comp, "x", 0))
                    cy = float(getattr(comp, "y", 0))
                    wdth_narrow_pts.append((int(round(cx * -0.22)), 0))
                    wdth_wide_pts.append((int(round(cx * 0.22)), 0))
                    ital_pts.append((int(round((cy - pivot_y) * shear_k)), 0))

                dw_thin = int(round(-adv_width * 0.04))
                dw_bold = int(round(adv_width * 0.07))
                dw_narrow = int(round(-adv_width * 0.22))
                dw_wide = int(round(adv_width * 0.22))
                dw_opsz_s = int(round(upm * 0.03))
                dw_opsz_l = int(round(-upm * 0.025))

                gvar_variations[gname] = [
                    TupleVariation({"wght": (-1.0, -1.0, 0.0)}, zero_pts + [(0, 0), (dw_thin, 0), (0, 0), (0, 0)]),
                    TupleVariation({"wght": (0.0, 1.0, 1.0)}, zero_pts + [(0, 0), (dw_bold, 0), (0, 0), (0, 0)]),
                    TupleVariation({"wdth": (-1.0, -1.0, 0.0)}, wdth_narrow_pts + [(0, 0), (dw_narrow, 0), (0, 0), (0, 0)]),
                    TupleVariation({"wdth": (0.0, 1.0, 1.0)}, wdth_wide_pts + [(0, 0), (dw_wide, 0), (0, 0), (0, 0)]),
                    TupleVariation({"ital": (0.0, 1.0, 1.0)}, ital_pts + [(0, 0), (0, 0), (0, 0), (0, 0)]),
                    TupleVariation({"opsz": (-1.0, -1.0, 0.0)}, zero_pts + [(0, 0), (dw_opsz_s, 0), (0, 0), (0, 0)]),
                    TupleVariation({"opsz": (0.0, 1.0, 1.0)}, zero_pts + [(0, 0), (dw_opsz_l, 0), (0, 0), (0, 0)]),
                    TupleVariation({"TRCK": (-1.0, -1.0, 0.0)}, trck_neg_pts + [(0, 0), (trck_neg_dw, 0), (0, 0), (0, 0)]),
                    TupleVariation({"TRCK": (0.0, 1.0, 1.0)}, trck_pos_pts + [(0, 0), (trck_pos_dw, 0), (0, 0), (0, 0)]),
                ]
                continue

            if glyph.numberOfContours <= 0:
                dw_thin = int(round(-adv_width * 0.04))
                dw_bold = int(round(adv_width * 0.06))
                dw_narrow = int(round(-adv_width * 0.22))
                dw_wide = int(round(adv_width * 0.22))
                dw_opsz_s = int(round(upm * 0.025))
                dw_opsz_l = int(round(-upm * 0.02))
                gvar_variations[gname] = [
                    TupleVariation({"wght": (-1.0, -1.0, 0.0)}, [(0, 0), (dw_thin, 0), (0, 0), (0, 0)]),
                    TupleVariation({"wght": (0.0, 1.0, 1.0)}, [(0, 0), (dw_bold, 0), (0, 0), (0, 0)]),
                    TupleVariation({"wdth": (-1.0, -1.0, 0.0)}, [(0, 0), (dw_narrow, 0), (0, 0), (0, 0)]),
                    TupleVariation({"wdth": (0.0, 1.0, 1.0)}, [(0, 0), (dw_wide, 0), (0, 0), (0, 0)]),
                    TupleVariation({"opsz": (-1.0, -1.0, 0.0)}, [(0, 0), (dw_opsz_s, 0), (0, 0), (0, 0)]),
                    TupleVariation({"opsz": (0.0, 1.0, 1.0)}, [(0, 0), (dw_opsz_l, 0), (0, 0), (0, 0)]),
                    TupleVariation({"TRCK": (-1.0, -1.0, 0.0)}, [(0, 0), (trck_neg_dw // 2, 0), (0, 0), (0, 0)]),
                    TupleVariation({"TRCK": (0.0, 1.0, 1.0)}, [(0, 0), (trck_pos_dw // 2, 0), (0, 0), (0, 0)]),
                ]
                continue

            base_coords, base_flags, end_pts, rond_coords = _prepare_roundable_glyph(glyph, glyf, upm)

            glyph.coordinates = GlyphCoordinates(base_coords)
            glyph.flags = bytearray(base_flags)
            glyph.endPtsOfContours = end_pts
            glyph.numberOfContours = len(end_pts)
            if hasattr(glyph, "program") and glyph.program is not None:
                glyph.program.fromBytecode(b"")
            glyph.recalcBounds(glyf)

            w_sign = _glyph_winding_sign(base_coords, end_pts)
            bw = max(1, glyph.xMax - glyph.xMin)
            bh = max(1, glyph.yMax - glyph.yMin)
            safe_thin_cap = min(bw, bh) * 0.14
            safe_bold_cap = min(bw, bh) * 0.28

            def clamped_offset(ox: float, oy: float) -> List[Tuple[int, int]]:
                cap_x = safe_thin_cap if ox < 0 else safe_bold_cap
                cap_y = safe_thin_cap if oy < 0 else safe_bold_cap
                cx = max(-cap_x, min(cap_x, ox)) * w_sign
                cy = max(-cap_y, min(cap_y, oy)) * w_sign
                return _offset_contours(base_coords, end_pts, cx, cy)

            thin_coords = clamped_offset(wght_thin_x, wght_thin_y)
            bold_coords = clamped_offset(wght_bold_x, wght_bold_y)
            bold_shift_x = int(round(max(0.0, wght_bold_x * 0.45)))
            bold_coords = [(x + bold_shift_x, y) for x, y in bold_coords]
            dw_thin = int(round(-adv_width * 0.04))
            dw_bold = int(round(max(adv_width * 0.07, bold_shift_x * 2)))

            narrow_scale = 0.78
            wide_scale = 1.22
            narrow_coords = [(int(round(x * narrow_scale)), y) for x, y in base_coords]
            wide_coords = [(int(round(x * wide_scale)), y) for x, y in base_coords]
            dw_narrow = int(round(adv_width * (narrow_scale - 1.0)))
            dw_wide = int(round(adv_width * (wide_scale - 1.0)))

            grad_neg_coords = clamped_offset(grad_neg_x, grad_neg_y)
            grad_pos_coords = clamped_offset(grad_pos_x, grad_pos_y)

            ital_coords = [
                (int(round(x + (y - pivot_y) * shear_k)), y)
                for x, y in base_coords
            ]

            opsz_s_shift = int(round(upm * 0.015))
            opsz_s_coords = [(x + opsz_s_shift, y) for x, y in clamped_offset(opsz_small_x, opsz_small_y)]
            opsz_l_shift = int(round(-upm * 0.012))
            opsz_l_coords = [(x + opsz_l_shift, y) for x, y in clamped_offset(opsz_large_x, opsz_large_y)]
            dw_opsz_s = opsz_s_shift * 2
            dw_opsz_l = opsz_l_shift * 2

            trck_neg_coords = [(x + trck_neg_dw // 2, y) for x, y in base_coords]
            trck_pos_coords = [(x + trck_pos_dw // 2, y) for x, y in base_coords]

            cntr_neg_coords = clamped_offset(cntr_neg_x, cntr_neg_y)
            cntr_pos_coords = clamped_offset(cntr_pos_x, cntr_pos_y)

            zero_ph = ((0, 0), (0, 0), (0, 0), (0, 0))
            gvar_variations[gname] = [
                TupleVariation({"wght": (-1.0, -1.0, 0.0)}, _compute_deltas(base_coords, thin_coords, ((0, 0), (dw_thin, 0), (0, 0), (0, 0)))),
                TupleVariation({"wght": (0.0, 1.0, 1.0)}, _compute_deltas(base_coords, bold_coords, ((0, 0), (dw_bold, 0), (0, 0), (0, 0)))),
                TupleVariation({"wdth": (-1.0, -1.0, 0.0)}, _compute_deltas(base_coords, narrow_coords, ((0, 0), (dw_narrow, 0), (0, 0), (0, 0)))),
                TupleVariation({"wdth": (0.0, 1.0, 1.0)}, _compute_deltas(base_coords, wide_coords, ((0, 0), (dw_wide, 0), (0, 0), (0, 0)))),
                TupleVariation({"GRAD": (-1.0, -1.0, 0.0)}, _compute_deltas(base_coords, grad_neg_coords, zero_ph)),
                TupleVariation({"GRAD": (0.0, 1.0, 1.0)}, _compute_deltas(base_coords, grad_pos_coords, zero_ph)),
                TupleVariation({"ital": (0.0, 1.0, 1.0)}, _compute_deltas(base_coords, ital_coords, zero_ph)),
                TupleVariation({"ROND": (0.0, 1.0, 1.0)}, _compute_deltas(base_coords, rond_coords, zero_ph)),
                TupleVariation({"opsz": (-1.0, -1.0, 0.0)}, _compute_deltas(base_coords, opsz_s_coords, ((0, 0), (dw_opsz_s, 0), (0, 0), (0, 0)))),
                TupleVariation({"opsz": (0.0, 1.0, 1.0)}, _compute_deltas(base_coords, opsz_l_coords, ((0, 0), (dw_opsz_l, 0), (0, 0), (0, 0)))),
                TupleVariation({"TRCK": (-1.0, -1.0, 0.0)}, _compute_deltas(base_coords, trck_neg_coords, ((0, 0), (trck_neg_dw, 0), (0, 0), (0, 0)))),
                TupleVariation({"TRCK": (0.0, 1.0, 1.0)}, _compute_deltas(base_coords, trck_pos_coords, ((0, 0), (trck_pos_dw, 0), (0, 0), (0, 0)))),
                TupleVariation({"CNTR": (-1.0, -1.0, 0.0)}, _compute_deltas(base_coords, cntr_neg_coords, zero_ph)),
                TupleVariation({"CNTR": (0.0, 1.0, 1.0)}, _compute_deltas(base_coords, cntr_pos_coords, zero_ph)),
            ]

        for hint_tag in ("fpgm", "prep", "cvt ", "hdmx", "LTSH", "VDMX"):
            if hint_tag in tt:
                del tt[hint_tag]

        fvar = newTable("fvar")
        name_table = tt["name"]
        for tag, label, vmin, vdef, vmax in SYNTH_AXES:
            axis = Axis()
            axis.axisTag = tag
            axis.minValue = vmin
            axis.defaultValue = vdef
            axis.maxValue = vmax
            axis.flags = 0
            axis.axisNameID = name_table.addName(label)
            fvar.axes.append(axis)

        for inst_name, inst_wght in (
            ("Thin", 100.0),
            ("Light", 300.0),
            ("Regular", 400.0),
            ("Medium", 500.0),
            ("SemiBold", 600.0),
            ("Bold", 700.0),
            ("Black", 900.0),
        ):
            inst = NamedInstance()
            inst.subfamilyNameID = name_table.addName(inst_name)
            inst.coordinates = {
                "wght": inst_wght,
                "wdth": 100.0,
                "GRAD": 0.0,
                "ital": 0.0,
                "ROND": 0.0,
                "opsz": 18.0,
                "TRCK": 0.0,
                "CNTR": 0.0,
            }
            fvar.instances.append(inst)

        tt["fvar"] = fvar

        gvar = newTable("gvar")
        gvar.version = 1
        gvar.reserved = 0
        gvar.variations = gvar_variations
        tt["gvar"] = gvar

        stat_axes = [
            {
                "tag": "wght",
                "name": "Weight",
                "values": [
                    {"name": "Thin", "value": 100},
                    {"name": "Light", "value": 300},
                    {"name": "Regular", "value": 400, "flags": 0x2},
                    {"name": "Medium", "value": 500},
                    {"name": "SemiBold", "value": 600},
                    {"name": "Bold", "value": 700},
                    {"name": "Black", "value": 900},
                ],
            },
            {
                "tag": "wdth",
                "name": "Width",
                "values": [
                    {"name": "Condensed", "value": 75},
                    {"name": "Normal", "value": 100, "flags": 0x2},
                    {"name": "Expanded", "value": 125},
                ],
            },
            {"tag": "GRAD", "name": "Grade", "values": [{"name": "Regular", "value": 0, "flags": 0x2}]},
            {
                "tag": "ital",
                "name": "Italic",
                "values": [
                    {"name": "Roman", "value": 0, "flags": 0x2},
                    {"name": "Italic", "value": 1},
                ],
            },
            {"tag": "ROND", "name": "Roundness", "values": [{"name": "Sharp", "value": 0, "flags": 0x2}]},
            {"tag": "opsz", "name": "Optical size", "values": [{"name": "Text", "value": 18, "flags": 0x2}]},
            {"tag": "TRCK", "name": "Tracking", "values": [{"name": "Normal", "value": 0, "flags": 0x2}]},
            {"tag": "CNTR", "name": "Contrast", "values": [{"name": "Normal", "value": 0, "flags": 0x2}]},
        ]
        buildStatTable(tt, stat_axes)

        if "OS/2" in tt:
            tt["OS/2"].usWeightClass = 400
            tt["OS/2"].usWidthClass = 5

        tt.save(output_path)
        tt.close()

        return json.dumps({
            "ok": True,
            "synthesized": True,
            "cmapFixed": cmap_fixed,
            "outputPath": output_path,
            "glyphCount": len(glyph_order),
            "axes": [
                {"tag": tag, "name": label, "min": vmin, "default": vdef, "max": vmax}
                for tag, label, vmin, vdef, vmax in SYNTH_AXES
            ],
        })
    except Exception as exc:
        return json.dumps({"ok": False, "error": str(exc)})


def _apply_universal_tuning(
    tt: TTFont,
    font_scale_pct: float = 100.0,
    line_height_pct: float = 100.0,
    extra_tracking: float = 0.0,
) -> None:
    """
    Applies Global Font Scale (85..115%), Line Height (80..140%), and Extra Tracking (-60..+120u)
    cleanly to any exported TrueType font (works on both native VFs and synthesized fonts).
    """
    scale = max(0.75, min(1.30, float(font_scale_pct) / 100.0))
    lh = max(0.75, min(1.50, float(line_height_pct) / 100.0))
    trck_u = int(round(max(-120.0, min(200.0, float(extra_tracking)))))

    # 1. Scale glyphs + hmtx + gvar deltas if font_scale_pct != 100%
    if abs(scale - 1.0) > 0.004 and "glyf" in tt:
        glyf = tt["glyf"]
        hmtx = tt["hmtx"]
        for gname in tt.getGlyphOrder():
            g = glyf[gname]
            adv, lsb = hmtx[gname]
            hmtx[gname] = (max(0, int(round(adv * scale))), int(round(lsb * scale)))
            if g.isComposite():
                for comp in g.components:
                    if hasattr(comp, "x"):
                        comp.x = int(round(comp.x * scale))
                    if hasattr(comp, "y"):
                        comp.y = int(round(comp.y * scale))
            elif g.numberOfContours > 0:
                coords, end_pts, flags = g.getCoordinates(glyf)
                g.coordinates = GlyphCoordinates(
                    [(int(round(x * scale)), int(round(y * scale))) for x, y in coords]
                )
                g.recalcBounds(glyf)

        if "gvar" in tt:
            for gname, tv_list in tt["gvar"].variations.items():
                for tv in tv_list:
                    tv.coordinates = [
                        None if pt is None else (int(round(pt[0] * scale)), int(round(pt[1] * scale)))
                        for pt in tv.coordinates
                    ]

    # 2. Extra Tracking (shifts glyph horizontally by trck_u/2 and widens advance by trck_u)
    if trck_u != 0 and "glyf" in tt:
        half = trck_u // 2
        glyf = tt["glyf"]
        hmtx = tt["hmtx"]
        for gname in tt.getGlyphOrder():
            g = glyf[gname]
            adv, lsb = hmtx[gname]
            if g.numberOfContours > 0:
                coords, _e, _f = g.getCoordinates(glyf)
                g.coordinates = GlyphCoordinates([(x + half, y) for x, y in coords])
                g.recalcBounds(glyf)
                hmtx[gname] = (max(0, adv + trck_u), lsb + half)
            elif g.isComposite():
                for comp in g.components:
                    if hasattr(comp, "x"):
                        comp.x = int(comp.x + half)
                hmtx[gname] = (max(0, adv + trck_u), lsb + half)
            else:
                hmtx[gname] = (max(0, adv + half), lsb)

    # 3. Line Height (vertical metrics scaling around baseline)
    if abs(lh - 1.0) > 0.004:
        if "hhea" in tt:
            tt["hhea"].ascent = int(round(tt["hhea"].ascent * lh))
            tt["hhea"].descent = int(round(tt["hhea"].descent * lh))
        if "OS/2" in tt:
            os2 = tt["OS/2"]
            os2.sTypoAscender = int(round(os2.sTypoAscender * lh))
            os2.sTypoDescender = int(round(os2.sTypoDescender * lh))
            os2.usWinAscent = max(0, int(round(os2.usWinAscent * lh)))
            os2.usWinDescent = max(0, int(round(os2.usWinDescent * lh)))


def _rewrite_font_names(tt: TTFont, font_name: str, subfamily: str = "Regular") -> None:
    clean_family = font_name.strip() or "SamFonts Custom"
    ps_base = re.sub(r"[^A-Za-z0-9\-]", "", clean_family.replace(" ", ""))[:34] or "SamFontsCustom"
    ps_name = f"{ps_base}-{subfamily}" if subfamily != "Regular" else ps_base
    full_name = clean_family if subfamily == "Regular" else f"{clean_family} {subfamily}"
    name_table = tt["name"]
    records = {
        1: clean_family,
        2: subfamily,
        3: f"SamFonts:{ps_name}",
        4: full_name,
        6: ps_name,
        16: clean_family,
        17: subfamily,
    }
    for name_id, value in records.items():
        name_table.setName(value, name_id, 3, 1, 0x0409)
        name_table.setName(value, name_id, 1, 0, 0)


def _attach_zero_delta_wght_lock(tt: TTFont) -> None:
    """
    Attaches a minimal zero-delta wght (100..900, default 400) fvar + gvar + STAT table
    to a baked static font so Android / One UI 9 Minikin & Skia recognize all weights 100..900
    natively and NEVER apply synthetic faux-bolding to SemiBold (600) or Bold (700) text.
    """
    fvar = newTable("fvar")
    axis = Axis()
    axis.axisTag = "wght"
    axis.minValue = 100.0
    axis.defaultValue = 400.0
    axis.maxValue = 900.0
    axis.flags = 0
    axis.axisNameID = tt["name"].addName("Weight")
    fvar.axes.append(axis)
    for inst_name, inst_val in (
        ("Thin", 100.0),
        ("Light", 300.0),
        ("Regular", 400.0),
        ("Medium", 500.0),
        ("SemiBold", 600.0),
        ("Bold", 700.0),
        ("Black", 900.0),
    ):
        ni = NamedInstance()
        ni.subfamilyNameID = tt["name"].addName(inst_name)
        ni.coordinates = {"wght": inst_val}
        fvar.instances.append(ni)
    tt["fvar"] = fvar

    gvar = newTable("gvar")
    gvar.version = 1
    gvar.reserved = 0
    gvar.variations = {gname: [] for gname in tt.getGlyphOrder()}
    tt["gvar"] = gvar

    buildStatTable(tt, [{
        "tag": "wght",
        "name": "Weight",
        "values": [
            {"name": "Regular", "value": 400, "flags": 0x2},
            {"name": "Bold", "value": 700},
        ],
    }])


def _prepare_gpos(tt: TTFont) -> None:
    """
    Wraps PairPos (LookupType 2) lookups in ExtensionPos (LookupType 9) so large kerning tables
    compile in a single pass without offset overflow retries (matching SamFonts 4.3.4 font_baker).
    """
    if "GPOS" not in tt:
        return
    try:
        gpos_table = tt["GPOS"].table
        if not gpos_table or not gpos_table.LookupList:
            return
        for lookup in gpos_table.LookupList.Lookup:
            if lookup.LookupType != 2 or not lookup.SubTable:
                continue
            ext_subtables = []
            for st in lookup.SubTable:
                ext = otTables.ExtensionPos()
                ext.Format = 1
                ext.ExtensionLookupType = 2
                ext.ExtSubTable = st
                ext_subtables.append(ext)
            lookup.LookupType = 9
            lookup.SubTable = ext_subtables
            lookup.SubTableCount = len(ext_subtables)
    except Exception:
        pass


def _export_single(
    tt: TTFont,
    output_path: str,
    axis_values: Dict[str, float],
    mode: str,
    font_name: str,
    subfamily: str = "Regular",
    font_scale_pct: float = 100.0,
    line_height_pct: float = 100.0,
    extra_tracking: float = 0.0,
) -> None:
    if "fvar" not in tt:
        _apply_universal_tuning(tt, font_scale_pct, line_height_pct, extra_tracking)
        _rewrite_font_names(tt, font_name, subfamily)
        tt.save(output_path)
        return

    fvar_axes = {a.axisTag: a for a in tt["fvar"].axes}
    axis_limits = {}

    for tag, axis in fvar_axes.items():
        val = float(axis_values.get(tag, axis.defaultValue))
        val = max(float(axis.minValue), min(float(axis.maxValue), val))

        if mode == "variable" and tag == "wght":
            vmin = float(axis.minValue)
            vmax = float(axis.maxValue)
            if val <= vmin:
                axis_limits[tag] = (vmin, vmin, vmax)
            elif val >= vmax:
                axis_limits[tag] = (vmin, vmax, vmax)
            else:
                axis_limits[tag] = (vmin, val, vmax)
        else:
            axis_limits[tag] = val

    result_tt = instancer.instantiateVariableFont(
        tt,
        axis_limits,
        inplace=False,
        optimize=True,
        updateFontNames=False,
    )

    _apply_universal_tuning(result_tt, font_scale_pct, line_height_pct, extra_tracking)

    # Always advertise standard 400 (Regular) / 700 (Bold) in OS/2
    if "OS/2" in result_tt:
        result_tt["OS/2"].usWeightClass = 700 if subfamily == "Bold" else 400
        if subfamily == "Bold":
            result_tt["OS/2"].fsSelection = (result_tt["OS/2"].fsSelection & ~0x0040) | 0x0020
        else:
            result_tt["OS/2"].fsSelection = (result_tt["OS/2"].fsSelection & ~0x0020) | 0x0040
    if "head" in result_tt:
        if subfamily == "Bold":
            result_tt["head"].macStyle |= 0x01
        else:
            result_tt["head"].macStyle &= ~0x01

    if mode == "static" and "glyf" in result_tt:
        _attach_zero_delta_wght_lock(result_tt)

    _prepare_gpos(result_tt)
    _rewrite_font_names(result_tt, font_name, subfamily)
    result_tt.save(output_path)
    result_tt.close()


def export_customized_font(
    vf_path: str,
    output_path: str,
    axis_values_json: str,
    mode: str = "variable",
    font_name: str = "SamFonts Custom",
    font_scale_pct: float = 100.0,
    line_height_pct: float = 100.0,
    extra_tracking: float = 0.0,
) -> str:
    try:
        axis_values: Dict[str, float] = json.loads(axis_values_json)
        tt = TTFont(vf_path)
        _export_single(
            tt, output_path, axis_values, mode, font_name, "Regular",
            font_scale_pct, line_height_pct, extra_tracking,
        )
        tt.close()
        return json.dumps({"ok": True, "mode": mode, "outputPath": output_path, "fontName": font_name})
    except Exception as exc:
        return json.dumps({"ok": False, "error": str(exc)})


def export_oneui_pair(
    vf_path: str,
    regular_out: str,
    bold_out: str,
    axis_values_json: str,
    mode: str = "variable",
    font_name: str = "SamFonts Custom",
    bold_weight: float = -1.0,
    font_scale_pct: float = 100.0,
    line_height_pct: float = 100.0,
    extra_tracking: float = 0.0,
) -> str:
    """
    Exports both DroidSans.ttf (Regular) and DroidSans-Bold.ttf (Bold) with optional
    independent Bold weight (in variable mode) plus global scale, line height, and tracking.
    """
    try:
        axis_values: Dict[str, float] = json.loads(axis_values_json)
        tt = TTFont(vf_path)

        _export_single(
            tt, regular_out, axis_values, mode, font_name, "Regular",
            font_scale_pct, line_height_pct, extra_tracking,
        )

        bold_values = dict(axis_values)
        bold_mode = mode
        if "fvar" in tt:
            wght_axis = next((a for a in tt["fvar"].axes if a.axisTag == "wght"), None)
            if wght_axis is not None:
                if bold_weight > 0:
                    bold_w = max(float(wght_axis.minValue), min(float(wght_axis.maxValue), float(bold_weight)))
                    bold_values["wght"] = bold_w
                    # Always lock DroidSans-Bold.ttf at exact bold_w with zero-delta wght lock
                    # so Android/Skia renders Bold (700) at the exact chosen weight without overriding.
                    bold_mode = "static"
                elif mode == "variable":
                    base_w = float(axis_values.get("wght", wght_axis.defaultValue))
                    bold_values["wght"] = min(float(wght_axis.maxValue), max(550.0, base_w + 260.0))
                    bold_mode = "static"

        _export_single(
            tt, bold_out, bold_values, bold_mode, font_name, "Bold",
            font_scale_pct, line_height_pct, extra_tracking,
        )

        tt.close()
        return json.dumps({
            "ok": True,
            "regularPath": regular_out,
            "boldPath": bold_out,
            "fontName": font_name,
        })
    except Exception as exc:
        return json.dumps({"ok": False, "error": str(exc)})


def analyze_coverage(font_path: str) -> str:
    """
    Analyzes Unicode script, currency, digit, and OpenType tabular numeral (tnum)
    coverage for a font file so Studio can display quick compatibility badges.
    """
    try:
        tt = TTFont(font_path, lazy=False)
        _fix_unicode_cmap_in_memory(tt)
        cmap = tt.getBestCmap() or {}
        cps = set(cmap.keys())

        basic_latin_required = set(range(0x41, 0x5B)) | set(range(0x61, 0x7B))
        digits_required = set(range(0x30, 0x3A))
        ascii_printable = set(range(0x20, 0x7F))
        missing_ascii = len(ascii_printable - cps)

        has_basic_latin = basic_latin_required.issubset(cps)
        has_digits = digits_required.issubset(cps)
        has_ext_latin = any(0x00C0 <= cp <= 0x00FF for cp in cps)
        has_rupee = 0x20B9 in cps
        has_currency = all(cp in cps for cp in (0x0024, 0x20AC, 0x00A3))
        has_devanagari = sum(1 for cp in range(0x0905, 0x093A) if cp in cps) >= 20
        has_tamil = sum(1 for cp in range(0x0B85, 0x0BBA) if cp in cps) >= 15
        has_telugu = sum(1 for cp in range(0x0C05, 0x0C3A) if cp in cps) >= 20

        has_tnum = False
        if "GSUB" in tt and getattr(tt["GSUB"].table, "FeatureList", None):
            for rec in tt["GSUB"].table.FeatureList.FeatureRecord:
                if rec.FeatureTag == "tnum":
                    has_tnum = True
                    break

        tt.close()
        return json.dumps({
            "ok": True,
            "hasBasicLatin": has_basic_latin,
            "hasExtendedLatin": has_ext_latin,
            "hasDigits": has_digits,
            "hasRupee": has_rupee,
            "hasCurrency": has_currency,
            "hasDevanagari": has_devanagari,
            "hasTamil": has_tamil,
            "hasTelugu": has_telugu,
            "hasTabularNums": has_tnum,
            "missingAsciiCount": missing_ascii,
        })
    except Exception as exc:
        return json.dumps({"ok": False, "error": str(exc)})

