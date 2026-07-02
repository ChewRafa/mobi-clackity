#!/usr/bin/env python3
"""Convert clackity_dice.svg to an Android VectorDrawable (108x108)."""

import xml.etree.ElementTree as ET

SVG_PATH = '/home/rafael/Code/clackity-dice/clackity_dice.svg'
OUT_PATH = '/home/rafael/Code/clackity-dice/app/src/main/res/drawable/ic_launcher_foreground.xml'

TX = 273.32812
TY = 36.130459
TARGET = 108.0
MARGIN = 0.08


def tokenize(d):
    tokens = []
    i = 0
    while i < len(d):
        c = d[i]
        if c in ' \t\n\r,':
            i += 1
            continue
        if c in 'MmLlCcZz':
            tokens.append(c)
            i += 1
        elif c == '-' or c.isdigit() or c == '.':
            start = i
            if d[i] == '-':
                i += 1
            while i < len(d) and (d[i].isdigit() or d[i] in '.eE-'):
                if d[i] in 'eE' and i + 1 < len(d) and d[i + 1] == '-':
                    i += 1
                i += 1
            tokens.append(d[start:i])
        else:
            i += 1
    return tokens


def parse_coords(tokens, start, count):
    vals = []
    i = start
    while len(vals) < count and i < len(tokens):
        try:
            vals.append(float(tokens[i]))
            i += 1
        except (ValueError, IndexError):
            break
    return vals, i


def convert():
    tree = ET.parse(SVG_PATH)
    root = tree.getroot()
    ns = {'svg': 'http://www.w3.org/2000/svg'}
    path_elem = root.find('.//svg:path', ns)
    raw_d = path_elem.get('d')

    tokens = tokenize(raw_d)

    # First pass: process all commands in TRANSFORMED space (no TX/TY),
    # building a list of absolute coordinates. Then at the end, apply the
    # inverse transform (add TX,TY) to everything uniformly.
    abs_coords = []
    cx, cy = 0.0, 0.0
    first_point = None
    idx = 0

    while idx < len(tokens):
        cmd = tokens[idx]
        idx += 1

        if cmd == 'm':
            vals, idx = parse_coords(tokens, idx, 2)
            if first_point is None:
                cx, cy = vals[0], vals[1]
            else:
                cx += vals[0]
                cy += vals[1]
            first_point = (cx, cy)
            abs_coords.append((cx, cy))
            while True:
                vals, next_idx = parse_coords(tokens, idx, 2)
                if len(vals) < 2:
                    break
                cx += vals[0]
                cy += vals[1]
                abs_coords.append((cx, cy))
                idx = next_idx

        elif cmd == 'M':
            vals, idx = parse_coords(tokens, idx, 2)
            cx, cy = vals[0], vals[1]
            first_point = (cx, cy)
            abs_coords.append((cx, cy))
            while True:
                vals, next_idx = parse_coords(tokens, idx, 2)
                if len(vals) < 2:
                    break
                cx, cy = vals[0], vals[1]
                abs_coords.append((cx, cy))
                idx = next_idx

        elif cmd == 'l':
            vals, idx = parse_coords(tokens, idx, 2)
            while len(vals) >= 2:
                cx += vals[0]
                cy += vals[1]
                abs_coords.append((cx, cy))
                vals, idx = parse_coords(tokens, idx, 2)

        elif cmd == 'L':
            vals, idx = parse_coords(tokens, idx, 2)
            while len(vals) >= 2:
                cx, cy = vals[0], vals[1]
                abs_coords.append((cx, cy))
                vals, idx = parse_coords(tokens, idx, 2)

        elif cmd == 'c':
            while True:
                vals, next_idx = parse_coords(tokens, idx, 6)
                if len(vals) < 6:
                    break
                cp1x, cp1y = cx + vals[0], cy + vals[1]
                cp2x, cp2y = cx + vals[2], cy + vals[3]
                cx += vals[4]
                cy += vals[5]
                abs_coords.extend([(cp1x, cp1y), (cp2x, cp2y), (cx, cy)])
                idx = next_idx

        elif cmd == 'C':
            while True:
                vals, next_idx = parse_coords(tokens, idx, 6)
                if len(vals) < 6:
                    break
                cp1x, cp1y = vals[0], vals[1]
                cp2x, cp2y = vals[2], vals[3]
                cx, cy = vals[4], vals[5]
                abs_coords.extend([(cp1x, cp1y), (cp2x, cp2y), (cx, cy)])
                idx = next_idx

        elif cmd in ('z', 'Z'):
            if first_point:
                cx, cy = first_point
                abs_coords.append(first_point)

    # Apply inverse transform to all coords
    abs_coords = [(x + TX, y + TY) for x, y in abs_coords]

    # Find bounding box
    xs = [p[0] for p in abs_coords]
    ys = [p[1] for p in abs_coords]
    min_x, max_x = min(xs), max(xs)
    min_y, max_y = min(ys), max(ys)
    orig_w = max_x - min_x
    orig_h = max_y - min_y

    print(f"Bounding box: ({min_x:.1f}, {min_y:.1f}) to ({max_x:.1f}, {max_y:.1f})")
    print(f"Original size: {orig_w:.1f} x {orig_h:.1f}")

    usable = TARGET * (1 - 2 * MARGIN)
    scale = usable / max(orig_w, orig_h)
    scaled_w = orig_w * scale
    scaled_h = orig_h * scale
    offset_x = (TARGET - scaled_w) / 2
    offset_y = (TARGET - scaled_h) / 2

    print(f"Scale: {scale:.6f}")
    print(f"Offset: ({offset_x:.2f}, {offset_y:.2f})")

    # Second pass: rebuild path data with inverse transform baked in and
    # shifted to origin (subtract min_x, min_y).
    parts = []
    cx, cy = 0.0, 0.0
    first_point = None
    idx = 0
    precision = 2
    pending_m = False

    def fmt(v):
        return f"{v:.{precision}f}".rstrip('0').rstrip('.')

    while idx < len(tokens):
        cmd = tokens[idx]
        idx += 1

        if cmd == 'm':
            vals, idx = parse_coords(tokens, idx, 2)
            if first_point is None:
                cx = vals[0] + TX - min_x
                cy = vals[1] + TY - min_y
            else:
                cx += vals[0]
                cy += vals[1]
            first_point = (cx, cy)
            parts.append(f'M {fmt(cx)},{fmt(cy)}')
            pending_m = False
            while True:
                vals, next_idx = parse_coords(tokens, idx, 2)
                if len(vals) < 2:
                    break
                cx += vals[0]
                cy += vals[1]
                parts.append(f'L {fmt(cx)},{fmt(cy)}')
                idx = next_idx

        elif cmd == 'M':
            vals, idx = parse_coords(tokens, idx, 2)
            cx = vals[0] + TX - min_x
            cy = vals[1] + TY - min_y
            first_point = (cx, cy)
            parts.append(f'M {fmt(cx)},{fmt(cy)}')
            while True:
                vals, next_idx = parse_coords(tokens, idx, 2)
                if len(vals) < 2:
                    break
                cx = vals[0] + TX - min_x
                cy = vals[1] + TY - min_y
                parts.append(f'L {fmt(cx)},{fmt(cy)}')
                idx = next_idx

        elif cmd == 'l':
            vals, idx = parse_coords(tokens, idx, 2)
            while len(vals) >= 2:
                cx += vals[0]
                cy += vals[1]
                parts.append(f'L {fmt(cx)},{fmt(cy)}')
                vals, idx = parse_coords(tokens, idx, 2)

        elif cmd == 'L':
            vals, idx = parse_coords(tokens, idx, 2)
            while len(vals) >= 2:
                cx = vals[0] + TX - min_x
                cy = vals[1] + TY - min_y
                parts.append(f'L {fmt(cx)},{fmt(cy)}')
                vals, idx = parse_coords(tokens, idx, 2)

        elif cmd == 'c':
            while True:
                vals, next_idx = parse_coords(tokens, idx, 6)
                if len(vals) < 6:
                    break
                cp1x = cx + vals[0]
                cp1y = cy + vals[1]
                cp2x = cx + vals[2]
                cp2y = cy + vals[3]
                cx += vals[4]
                cy += vals[5]
                parts.append(f'C {fmt(cp1x)},{fmt(cp1y)} {fmt(cp2x)},{fmt(cp2y)} {fmt(cx)},{fmt(cy)}')
                idx = next_idx

        elif cmd == 'C':
            while True:
                vals, next_idx = parse_coords(tokens, idx, 6)
                if len(vals) < 6:
                    break
                cp1x = vals[0] + TX - min_x
                cp1y = vals[1] + TY - min_y
                cp2x = vals[2] + TX - min_x
                cp2y = vals[3] + TY - min_y
                cx = vals[4] + TX - min_x
                cy = vals[5] + TY - min_y
                parts.append(f'C {fmt(cp1x)},{fmt(cp1y)} {fmt(cp2x)},{fmt(cp2y)} {fmt(cx)},{fmt(cy)}')
                idx = next_idx

        elif cmd in ('z', 'Z'):
            parts.append('Z')
            if first_point:
                cx, cy = first_point

    path_data = ' '.join(parts)

    lines = []
    lines.append('<?xml version="1.0" encoding="utf-8"?>')
    lines.append('<vector xmlns:android="http://schemas.android.com/apk/res/android"')
    lines.append(f'    android:width="{TARGET:.0f}dp"')
    lines.append(f'    android:height="{TARGET:.0f}dp"')
    lines.append(f'    android:viewportWidth="{TARGET:.0f}"')
    lines.append(f'    android:viewportHeight="{TARGET:.0f}">')
    lines.append('')
    lines.append('    <group')
    lines.append(f'        android:translateX="{offset_x:.2f}"')
    lines.append(f'        android:translateY="{offset_y:.2f}"')
    lines.append(f'        android:scaleX="{scale:.6f}"')
    lines.append(f'        android:scaleY="{scale:.6f}">')
    lines.append('')
    lines.append('        <path')
    lines.append('            android:fillColor="#FFFFFF"')
    lines.append(f'            android:pathData="{path_data}" />')
    lines.append('')
    lines.append('    </group>')
    lines.append('</vector>')

    out = '\n'.join(lines)
    with open(OUT_PATH, 'w') as f:
        f.write(out)

    ET.fromstring(out)
    print(f"\nWritten to {OUT_PATH}")
    print(f"Path data length: {len(path_data)} chars")
    print("XML is well-formed ✓")


if __name__ == '__main__':
    convert()
