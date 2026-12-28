#!/usr/bin/env python3
"""
Erzeugt das komplette Resource Pack unter ../resourcepack/ (Texturen + JSON).

Alle Grafiken werden prozedural als Pixel-Art erzeugt (eigener Stil).
Eigene PNGs koennen nach dem Generieren einfach ueberschrieben werden.

Aufruf:  python3 tools/build_pack.py
Benoetigt: Pillow  (pip install pillow)

WICHTIG: Die Zeichen-Codes (U+E000 ...) muessen zu de.dungeoncrawler.hud.Glyphs passen.
"""
import json
import math
import os
import random
import shutil

from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "resourcepack"))
NS = "dungeon"

# Ressourcen-Pack-Format von Minecraft 26.3 = 97.1. Der Bereich erlaubt kommende Versionen ohne Warnung.
PACK_MIN_FORMAT = 97
PACK_MAX_FORMAT = 140


# ---------------------------------------------------------------- Hilfen
def path(*parts):
    p = os.path.join(ROOT, *parts)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    return p


def write_json(obj, *parts):
    with open(path(*parts), "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)


def save(img, *parts):
    img.save(path(*parts))


def hexc(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c[:3]) + (c[3],)


def new(w=16, h=16):
    return Image.new("RGBA", (w, h), (0, 0, 0, 0))


def outline(img, color=hexc("#1b1420")):
    """Fuegt eine 1px-Kontur um alle undurchsichtigen Pixel hinzu."""
    w, h = img.size
    src = img.load()
    out = img.copy()
    dst = out.load()
    for y in range(h):
        for x in range(w):
            if src[x, y][3] == 0:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < w and 0 <= ny < h and src[nx, ny][3] > 0:
                        dst[x, y] = color
                        break
    return out


def px(img, x, y, c):
    if 0 <= x < img.size[0] and 0 <= y < img.size[1]:
        img.putpixel((x, y), c)


# ---------------------------------------------------------------- Waffen (diagonal: Griff unten links, Spitze oben rechts)
# Koordinaten: s = x + y  (quer zur Klinge),  d = x - y  (entlang der Klinge)
def diag(img, dmin, dmax, smin, smax, colfn):
    for y in range(16):
        for x in range(16):
            s, d = x + y, x - y
            if dmin <= d <= dmax and smin <= s <= smax:
                c = colfn(s, d)
                if c:
                    px(img, x, y, c)


def handle(img, dmin, dmax, wood, wrap=None):
    def col(s, d):
        if wrap and d % 3 == 0:
            return wrap
        return wood if s == 15 else shade(wood, 0.75)
    diag(img, dmin, dmax, 15, 16, col)


def sword(blade, guard, grip, length=13, width=3, glow=None):
    img = new()
    tip = -3 + length
    lo, hi = (14, 16) if width == 3 else (15, 16)

    def bc(s, d):
        if d >= tip - 1 and s != 15:
            return None
        if s == lo:
            return shade(blade, 1.25)
        if s == hi:
            return shade(blade, 0.7)
        return blade
    diag(img, -3, tip, lo, hi, bc)
    if glow:
        diag(img, 0, tip - 3, 15, 15, lambda s, d: glow if d % 2 == 0 else None)
    diag(img, -5, -4, 11, 20, lambda s, d: guard if d == -4 else shade(guard, 0.7))
    handle(img, -11, -6, grip, wrap=shade(grip, 1.3))
    diag(img, -13, -12, 14, 17, lambda s, d: guard)
    return outline(img)


def axe(head, edge, wood, big=False):
    img = new()
    handle(img, -12, 12, wood)
    cx, cy = (10, 4)
    r = 5 if big else 4
    for y in range(16):
        for x in range(16):
            dx, dy = x - cx, y - cy
            # Halbmond links oben vom Stiel
            if dx * dx + dy * dy <= r * r and (x + y) <= 14 and (x + y) >= 8:
                c = head
                if (x + y) <= 9:
                    c = edge
                elif dx * dx + dy * dy >= (r - 1) * (r - 1):
                    c = shade(head, 0.75)
                px(img, x, y, c)
    if big:  # Doppelblatt
        for y in range(16):
            for x in range(16):
                dx, dy = x - cx, y - cy
                if dx * dx + dy * dy <= r * r and (x + y) >= 17 and (x + y) <= 22:
                    px(img, x, y, edge if (x + y) >= 21 else head)
    return outline(img)


def hammer(head, band, wood):
    img = new()
    handle(img, -12, 7, wood, wrap=shade(wood, 1.3))
    # Block quer zum Stiel
    def hc(s, d):
        if d in (9, 10) and s in (11, 19):
            return band
        if s <= 11:
            return shade(head, 1.25)
        if s >= 19:
            return shade(head, 0.65)
        return head
    diag(img, 7, 12, 10, 20, hc)
    return outline(img)


def scythe(blade, edge, wood):
    img = new()
    handle(img, -12, 10, wood, wrap=shade(wood, 0.6))
    # gebogene Klinge von der Spitze nach links unten
    pts = [(12, 2), (11, 2), (10, 2), (9, 2), (8, 3), (7, 3), (6, 4), (5, 5), (4, 6), (3, 8)]
    for i, (x, y) in enumerate(pts):
        px(img, x, y, edge)
        px(img, x, y + 1, blade)
        if i < 6:
            px(img, x, y + 2, shade(blade, 0.7))
    px(img, 13, 2, blade)
    px(img, 13, 3, blade)
    return outline(img)


def spear(tip, shaft, accent):
    img = new()
    diag(img, -13, 7, 15, 16, lambda s, d: shaft if s == 15 else shade(shaft, 0.7))
    diag(img, 6, 7, 13, 18, lambda s, d: accent)
    # Blattspitze
    def tc(s, d):
        w = 2 if d < 11 else 1
        if abs(s - 15.5) <= w:
            return shade(tip, 1.25) if s < 15 else (tip if s < 17 else shade(tip, 0.7))
        return None
    diag(img, 8, 14, 12, 19, tc)
    return outline(img)


def club(head, wood, studs):
    """Keule: duenner Griff unten links, dicker werdender Kopf oben rechts mit Nieten."""
    img = new()
    handle(img, -12, -2, wood, wrap=shade(wood, 1.3))

    def cc(s, d):
        w = 1 + (d + 2) // 4           # waechst zur Spitze
        if abs(s - 15.5) > w + 0.5:
            return None
        if (d + s) % 5 == 0 and abs(s - 15.5) <= w - 0.5:
            return studs
        return shade(head, 1.2) if s < 15 else (head if s < 17 else shade(head, 0.7))
    diag(img, -2, 11, 11, 20, cc)
    return outline(img)


def rapier(blade, guard, grip):
    """Duenne, lange Klinge mit Korbgefaess."""
    img = new()
    diag(img, -3, 11, 15, 15, lambda s, d: shade(blade, 1.2) if d % 4 else blade)
    diag(img, -3, 9, 16, 16, lambda s, d: shade(blade, 0.7))
    # Korb: kleiner Ring um den Griff
    for (x, y) in [(3, 9), (4, 9), (5, 9), (6, 10), (6, 11), (6, 12), (2, 10), (2, 11)]:
        px(img, x, y, guard)
    handle(img, -11, -6, grip, wrap=shade(grip, 1.4))
    diag(img, -13, -12, 14, 17, lambda s, d: guard)
    return outline(img)


def bow(wood, string, accent, pull=0):
    """Bogen von unten links (2,13) nach oben rechts (13,2), Woelbung nach oben links."""
    img = new()
    arc = set()
    for a in range(0, 181, 2):
        t = a / 180.0
        bulge = math.sin(math.radians(a)) * 4.5
        arc.add((int(round(2 + t * 11 - bulge)), int(round(13 - t * 11 - bulge))))
    for (x, y) in sorted(arc):
        px(img, x + 1, y + 1, shade(wood, 0.7))
    for (x, y) in arc:
        px(img, x, y, wood)
    px(img, 4, 4, accent)
    px(img, 5, 3, accent)
    # Sehne: Mitte wird beim Ziehen nach unten rechts gezogen
    off = (0, 1, 2, 3)[pull]
    for i in range(12):
        k = min(i, 11 - i)          # 0 an den Enden, gross in der Mitte
        o = min(off, k)
        x, y = 2 + i + o, 13 - i + o
        if (x, y) not in arc:
            px(img, x, y, string)
    if pull > 0:  # aufgelegter Pfeil zeigt nach oben links
        sx, sy = 7 + off, 8 + off
        for i in range(0, 6 + off):
            px(img, sx - i, sy - i, hexc("#7b5a3a"))
        tx, ty = sx - (6 + off), sy - (6 + off)
        px(img, tx, ty, hexc("#dfe6ee"))
        px(img, tx + 1, ty, hexc("#dfe6ee"))
        px(img, tx, ty + 1, hexc("#dfe6ee"))
    return outline(img)


def crossbow(wood, metal, string, pull=0, loaded=False):
    img = new()
    # Schaft diagonal
    diag(img, -12, 8, 15, 16, lambda s, d: wood if s == 15 else shade(wood, 0.7))
    # Querbogen
    diag(img, 2, 4, 6, 24, lambda s, d: metal if d == 3 else shade(metal, 0.7))
    # Sehne
    back = [0, 1, 2, 3][pull] if not loaded else 3
    for s in range(7, 24):
        d = -1 - back
        x = (s + d) // 2
        y = (s - d) // 2
        if (s + d) % 2 == 0:
            px(img, x, y, string)
    if loaded:
        diag(img, -4, 9, 15, 15, lambda s, d: hexc("#cfd6e0") if d > 6 else hexc("#7b5a3a"))
    # Gezeichnet zeigt die Spitze nach oben rechts. Minecraft erwartet sie wie beim Bogen
    # oben links (Kolben unten rechts), sonst schiesst die Armbrust in der Hand scheinbar zur Seite.
    return outline(img.transpose(Image.Transpose.FLIP_LEFT_RIGHT))


def chestplate(main, trim, dark=None):
    img = new()
    dark = dark or shade(main, 0.65)
    rows = [
        "..XXX....XXX....",
        ".XMMMX..XMMMX...",
        "XMMMMMXXMMMMMX..",
        "XMMTMMMMMMTMMX..",
        "XMMMTTMMMTTMMX..",
        ".XXMMMMMMMMXX...",
        "...XMMMTMMMX....",
        "...XMMMTMMMX....",
        "...XMMMTMMMX....",
        "...XMMMMMMMX....",
        "...XDDDDDDDX....",
        "...XMMMMMMMX....",
        "...XXXXXXXXX....",
    ]
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            c = {"M": main, "T": trim, "D": dark, "X": None}.get(ch)
            if c:
                px(img, x + 1, y + 2, c)
    # Glanz
    px(img, 3, 5, shade(main, 1.35))
    px(img, 4, 9, shade(main, 1.2))
    return outline(img)


def armor_piece_icon(rows, main, trim):
    """Symbol fuer Helm, Beinschutz und Stiefel in den Farben des Sets."""
    dark = shade(main, 0.65)
    return sprite(rows, {"M": main, "T": trim, "D": dark, "L": shade(main, 1.3)}, dx=2, dy=3)


HELMET_ROWS = [
    "...MMMMMM...",
    "..MLLMMMMM..",
    ".MLMMMMMMMM.",
    ".MLMMTTMMMM.",
    ".TTTTTTTTTT.",
    ".MMD....DMM.",
    ".MMD....DMM.",
    ".MMD....DMM.",
    "..DD....DD..",
]
LEGS_ROWS = [
    "..TTTTTTTT..",
    "..MLMMMMMD..",
    "..MLMMMMMD..",
    "..MLMDDMMD..",
    "..MLM..MMD..",
    "..TTT..TTT..",
    "..MLM..MMD..",
    "..MLM..MMD..",
    "..MMM..MMD..",
    "..DDD..DDD..",
]
BOOTS_ROWS = [
    "",
    ".TTT....TTT.",
    ".MLM....MLM.",
    ".MLM....MLM.",
    ".MLM....MLM.",
    ".MMM....MMM.",
    "MMMMM..MMMMM",
    "DDDDD..DDDDD",
]


# ---------------------------------------------------------------- Artefakte / Verbrauchsitems
def disc_icon(base, sym_fn):
    img = new()
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            r = math.hypot(dx, dy)
            if r <= 7.2:
                c = base if r < 6.0 else shade(base, 0.6)
                if r < 6 and dx + dy < -4:
                    c = shade(base, 1.2)
                px(img, x, y, c)
    sym_fn(img)
    return outline(img)


def heal_circle(img):
    g = hexc("#ffffff")
    for i in range(4, 12):
        px(img, i, 7, g)
        px(img, i, 8, g)
        px(img, 7, i, g)
        px(img, 8, i, g)
    for (x, y) in [(3, 3), (12, 3), (3, 12), (12, 12)]:
        px(img, x, y, hexc("#b8ffb0"))


def flame(img):
    c1, c2, c3 = hexc("#ffe27a"), hexc("#ff9a2e"), hexc("#d4361c")
    shape = [
        "......X.........",
        ".....XX.........",
        ".....XXX..X.....",
        "....XXXX.XX.....",
        "....XXYXXXX.....",
        "...XXYYYXXXX....",
        "...XYYZYYXXX....",
        "..XXYZZZYYXX....",
        "..XYYZZZZYXX....",
        "..XYZZZZZYXX....",
        "...XYZZZYYX.....",
        "....XYYYYX......",
        ".....XXXX.......",
    ]
    for y, row in enumerate(shape):
        for x, ch in enumerate(row):
            c = {"X": c3, "Y": c2, "Z": c1}.get(ch)
            if c:
                px(img, x + 2, y + 2, c)


def bolt(img):
    c = hexc("#fff59a")
    pts = [(9, 2), (8, 3), (8, 4), (7, 5), (7, 6), (6, 7), (7, 7), (8, 7), (9, 7), (8, 8), (8, 9), (7, 10), (7, 11), (6, 12), (6, 13)]
    for (x, y) in pts:
        px(img, x, y, c)
        px(img, x + 1, y, hexc("#ffd23a"))


def arrows(img):
    for k, ox in enumerate((-3, 0, 3)):
        for i in range(8):
            px(img, 4 + i + ox // 2, 12 - i + ox, hexc("#e6d3b0"))
        px(img, 12 + ox // 2, 4 + ox, hexc("#ffffff"))
        px(img, 11 + ox // 2, 4 + ox, hexc("#ffffff"))
        px(img, 12 + ox // 2, 5 + ox, hexc("#ffffff"))


def boot(img):
    c = hexc("#e8f6ff")
    rows = ["..XXXX....", "..XXXX....", "..XXXX....", "..XXXX....", "..XXXXX...", "..XXXXXXX.", "..XXXXXXXX", "..XXXXXXXX"]
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == "X":
                px(img, x + 2, y + 4, c)
    for i in range(3):
        px(img, 1, 6 + i * 2, hexc("#9fd8ff"))
        px(img, 2, 6 + i * 2, hexc("#9fd8ff"))


def paw(img):
    c = hexc("#f2e6d0")
    for (x, y) in [(5, 4), (10, 4), (3, 7), (12, 7)]:
        for dx in (0, 1):
            for dy in (0, 1):
                px(img, x + dx, y + dy, c)
    for y in range(8, 13):
        for x in range(5, 11):
            if not ((y == 12 and x in (5, 10)) or (y == 8 and x in (5, 10))):
                px(img, x, y, c)


def skull_cloud(img):
    g = hexc("#b6ff6a")
    for (x, y, r) in [(5, 9, 3), (10, 9, 3), (8, 6, 3)]:
        for yy in range(16):
            for xx in range(16):
                if (xx - x) ** 2 + (yy - y) ** 2 <= r * r:
                    px(img, xx, yy, g)
    d = hexc("#2e5a10")
    px(img, 6, 8, d)
    px(img, 10, 8, d)
    px(img, 8, 10, d)


def quake(img):
    c = hexc("#f3c98b")
    for x in range(2, 14):
        px(img, x, 11, c)
        px(img, x, 12, shade(c, 0.7))
    for (x, y) in [(7, 10), (8, 9), (7, 8), (8, 7), (9, 6), (5, 9), (11, 9), (4, 8), (12, 8)]:
        px(img, x, y, hexc("#ffffff"))


def frost_ring(img):
    c, d = hexc("#e8fbff"), hexc("#9fe3ff")
    for a in range(0, 360, 15):
        x = 7.5 + math.cos(math.radians(a)) * 5
        y = 7.5 + math.sin(math.radians(a)) * 5
        px(img, int(round(x)), int(round(y)), d)
    for i in range(5, 11):
        px(img, i, 7, c)
        px(img, 7, i, c)
    for (x, y) in [(5, 5), (9, 5), (5, 9), (9, 9), (6, 6), (8, 6), (6, 8), (8, 8)]:
        px(img, x, y, c)


def lantern(img):
    m, g, f = hexc("#3b3f46"), hexc("#ffe9a8"), hexc("#7dfcff")
    rows = ["...MMM...", "....M....", "..MMMMM..", "..MGFGM..", "..MFFFM..", "..MGFGM..", "..MFFFM..", "..MMMMM.."]
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            c = {"M": m, "G": g, "F": f}.get(ch)
            if c:
                px(img, x + 3, y + 3, c)
    for (x, y) in [(3, 4), (12, 6), (2, 10)]:
        px(img, x, y, f)


def bell(img):
    b, h, k = hexc("#f2c84b"), hexc("#fff0a8"), hexc("#8a6a1c")
    rows = ["....KK....", "...BBBB...", "..BHBBBB..", "..BHBBBB..", ".BHBBBBBB.", ".BBBBBBBB.", "BBBBBBBBBB", "....KK...."]
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            c = {"B": b, "H": h, "K": k}.get(ch)
            if c:
                px(img, x + 3, y + 3, c)


def whirl_blades(img):
    """Kreisbogen mit Pfeilspitze (Drehung) um eine kleine Klinge in der Mitte."""
    c, d, g = hexc("#e6edf5"), hexc("#9aa6b4"), hexc("#ffd36a")
    for a in range(40, 340, 8):
        x = 7.5 + math.cos(math.radians(a)) * 5.2
        y = 7.5 + math.sin(math.radians(a)) * 5.2
        px(img, int(round(x)), int(round(y)), c)
    for (x, y) in [(12, 3), (13, 4), (11, 4), (12, 5)]:
        px(img, x, y, c)
    for i in range(5):
        px(img, 5 + i, 10 - i, d if i < 1 else c)
    px(img, 5, 9, g)
    px(img, 6, 10, g)


def anchor(img):
    c, s = hexc("#d8def0"), hexc("#fff59a")
    for y in range(4, 12):
        px(img, 7, y, c)
        px(img, 8, y, c)
    for x in range(5, 11):
        px(img, x, 5, c)
    for (x, y) in [(3, 9), (4, 10), (5, 11), (6, 12), (12, 9), (11, 10), (10, 11), (9, 12), (7, 12), (8, 12)]:
        px(img, x, y, c)
    for (x, y) in [(7, 2), (6, 3), (8, 3), (7, 3)]:
        px(img, x, y, s)


# ---------------------------------------------------------------- Artefakte (1.3.0)
def hourglass(img):
    g, s_, gl = hexc("#f2c84b"), hexc("#ffe08a"), hexc("#d6ecf2")
    rows = ["GGGGGGG", ".LSSSL.", "..LSL..", "...S...", "..L.L..", ".LSSSL.", "GGGGGGG"]
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            c = {"G": g, "S": s_, "L": gl}.get(ch)
            if c:
                px(img, x + 4, y * 1 + 4, c)
                if ch != "G" and y in (1, 5):
                    px(img, x + 4, y + 4, c)
    for y in range(4, 11):
        px(img, 3, y, shade(g, 0.7))
        px(img, 11, y, shade(g, 0.7))


def meteor(img):
    core, glow, tail = hexc("#ffd36a"), hexc("#ff7a2a"), hexc("#ffb36a")
    for i in range(5):
        px(img, 3 + i, 3 + i, tail if i % 2 else glow)
        px(img, 4 + i, 3 + i, shade(tail, 0.8))
    for (x, y, r) in [(9, 9, 3)]:
        for yy in range(16):
            for xx in range(16):
                d = (xx - x) ** 2 + (yy - y) ** 2
                if d <= r * r:
                    px(img, xx, yy, core if d <= 2 else glow)
    px(img, 8, 8, hexc("#ffffff"))


def vines(img):
    g, d, t = hexc("#7ad45a"), hexc("#3f8f2c"), hexc("#e8dcc0")
    for y in range(3, 13):
        x = 5 + int(round(math.sin(y / 1.6) * 1.5))
        px(img, x, y, g)
        px(img, x + 5, 15 - y, d)
    for (x, y) in [(7, 4), (4, 7), (7, 10), (9, 5), (12, 8), (9, 11)]:
        px(img, x, y, t)


def shadow_step(img):
    s_, a = hexc("#1a1424"), hexc("#b48cff")
    rows = ["..S..", ".SSS.", "..S..", ".SSS.", "S.S.S", "..S..", ".S.S.", ".S.S."]
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == "S":
                px(img, x + 3, y + 4, s_)
                px(img, x + 8, y + 4, a)


def totem_face(img):
    """Geschnitzte Steinsaeule mit Fluegeln und leuchtenden Augen (eigenes Design)."""
    st, dk, ey, wg = hexc("#c9b48a"), hexc("#7a6440"), hexc("#7dfcff"), hexc("#ffe08a")
    rows = [
        "....SSSS....",
        "...SSSSSS...",
        "...SEDDES...",
        "...SSSSSS...",
        "W..SDSSDS..W",
        "WW.SSDDSS.WW",
        ".WWSSSSSSWW.",
        "...SDSSDS...",
        "...SSSSSS...",
        "...DDDDDD...",
    ]
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            c = {"S": st, "D": dk, "E": ey, "W": wg}.get(ch)
            if c:
                px(img, x + 2, y + 3, c)


def gift(paper, ribbon, dots=None):
    """Geschenkpaket: Schachtel mit Band und Schleife, optional Muster auf dem Papier."""
    img = new()
    for y in range(6, 15):
        for x in range(2, 14):
            c = paper if y > 7 else shade(paper, 1.2)
            if dots and (x * 3 + y * 5) % 7 == 0 and y > 7:
                c = dots
            if x in (7, 8) or y == 7:
                c = ribbon if y != 7 or x in (7, 8) else shade(ribbon, 0.8)
            if x == 13 or y == 14:
                c = shade(c, 0.7)
            px(img, x, y, c)
    for (x, y) in [(4, 3), (5, 4), (6, 5), (5, 3), (4, 4), (11, 3), (10, 4), (9, 5), (10, 3), (11, 4), (7, 5), (8, 5)]:
        px(img, x, y, ribbon)
    return outline(img)


def potion():
    img = new()
    glass = hexc("#cfe8f0")
    liquid = hexc("#e2304a")
    rows = [
        "......CCCC......",
        "......WWWW......",
        ".......GG.......",
        ".......GG.......",
        ".....GGGGGG.....",
        "....GLLLLLLG....",
        "...GLLHLLLLLG...",
        "...GLHLLLLLLG...",
        "...GLLLLLLLLG...",
        "...GLLLLLLLLG...",
        "...GDLLLLLLDG...",
        "....GDDDDDDG....",
        ".....GGGGGG.....",
    ]
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            c = {"C": hexc("#8a5a34"), "W": hexc("#c49a6c"), "G": glass, "L": liquid,
                 "H": hexc("#ff9fb0"), "D": shade(liquid, 0.7)}.get(ch)
            if c:
                px(img, x, y + 2, c)
    return outline(img)


def sprite(rows, pal, dx=0, dy=0, contour=True):
    """Zeichnet Pixel-Art aus Textzeilen; jedes Zeichen ist ein Schluessel in pal ('.' = leer)."""
    img = new()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            c = pal.get(ch)
            if c:
                px(img, x + dx, y + dy, c)
    return outline(img) if contour else img


# ---------------------------------------------------------------- Traenke des Trank-Haendlers (eigene Flaschenformen)
GLASS = hexc("#d6ecf2")
GLASS_DARK = hexc("#9fbfcc")
CORK = hexc("#8a5a34")
CORK_LIGHT = hexc("#c49a6c")


def tonic_glutsud():
    """Bauchige, gedrungene Flasche mit Glut-Stopfen und aufsteigenden Funken."""
    liquid = hexc("#ff6a2a")
    return sprite([
        ".......E........",
        "......EYE.......",
        "......RRR.......",
        "......GGG.......",
        ".....GGGGG......",
        "...GGLLLLLGG....",
        "..GLLHLLSLLLG...",
        "..GLHLLLLLLLG...",
        "..GLLLSLLLSLG...",
        "..GLLLLLLLLLG...",
        "..GDLLLSLLLDG...",
        "...GDDDDDDDG....",
        "....GGGGGGG.....",
    ], {"E": hexc("#ff3d1f"), "Y": hexc("#ffd34a"), "R": hexc("#5a2a1a"), "G": GLASS, "L": liquid,
        "H": hexc("#ffc39a"), "S": hexc("#fff0a0"), "D": shade(liquid, 0.65)}, dx=1, dy=2)


def tonic_windtinktur():
    """Schlanke, hohe Phiole mit Wirbelmuster und gebogenem Federstopfen."""
    liquid = hexc("#8fe3ff")
    return sprite([
        "..........F.....",
        ".........FF.....",
        "......CCF.......",
        "......WW........",
        "......GG........",
        ".....GLLG.......",
        ".....GHLG.......",
        ".....GLSG.......",
        ".....GSLG.......",
        ".....GLLG.......",
        ".....GLSG.......",
        ".....GSLG.......",
        ".....GDDG.......",
        "......GG........",
    ], {"F": hexc("#f4fbff"), "C": CORK, "W": CORK_LIGHT, "G": GLASS, "L": liquid,
        "H": hexc("#e6fbff"), "S": hexc("#3fa8d8"), "D": shade(liquid, 0.65)}, dx=1, dy=1)


def tonic_steinhaut():
    """Kantige, eckige Flasche mit Eisenbeschlaegen und steinfarbenem Inhalt."""
    liquid = hexc("#a89a7c")
    return sprite([
        "......MMMM......",
        "......CCCC......",
        ".......GG.......",
        "....MMMMMMMM....",
        "....GLLLLLLG....",
        "....GHLLKLLG....",
        "....GLLLLLLG....",
        "....MMMMMMMM....",
        "....GLKLLLLG....",
        "....GLLLLKLG....",
        "....GDDDDDDG....",
        "....MMMMMMMM....",
    ], {"M": hexc("#6e747c"), "C": hexc("#4a4f56"), "G": GLASS_DARK, "L": liquid,
        "H": hexc("#e2d6bc"), "K": shade(liquid, 0.55), "D": shade(liquid, 0.7)}, dy=2)


def tonic_moostrunk():
    """Kuerbisfoermige Kalebasse mit Blatt am Korken und Moosflecken."""
    liquid = hexc("#5fbf4a")
    return sprite([
        ".........AA.....",
        "........AAB.....",
        "......CCB.......",
        "......WW........",
        ".....GLLG.......",
        "....GLHLLG......",
        ".....GLLG.......",
        "...GGLLLLGG.....",
        "..GLHLLMLLLG....",
        "..GLLLLLLMLG....",
        "..GLMLLLLLLG....",
        "..GDLLLMLLDG....",
        "...GDDDDDDG.....",
        "....GGGGGG......",
    ], {"A": hexc("#3f8f2c"), "B": hexc("#7ad45a"), "C": CORK, "W": CORK_LIGHT, "G": GLASS, "L": liquid,
        "H": hexc("#c8f5b0"), "M": hexc("#2f6e24"), "D": shade(liquid, 0.65)}, dx=2, dy=1)


def tonic_uhrwerkphiole():
    """Sechseckige Phiole mit goldenem Zahnrad-Ziffernblatt in der Mitte."""
    liquid = hexc("#f2c84b")
    return sprite([
        "......NNNN......",
        ".......NN.......",
        ".......GG.......",
        ".....GGGGGG.....",
        "....GLLLLLLG....",
        "...GLHLZZLLLG...",
        "...GLLZQQZLLG...",
        "...GLZQXQQZLG...",
        "...GLZQQXQZLG...",
        "...GLLZQQZLLG...",
        "...GDLLZZLLDG...",
        "....GDDDDDDG....",
        ".....GGGGGG.....",
    ], {"N": hexc("#b8862a"), "G": GLASS, "L": liquid, "H": hexc("#fff3c0"),
        "Z": hexc("#8a5a1a"), "Q": hexc("#fff8e0"), "X": hexc("#3a2a10"), "D": shade(liquid, 0.65)}, dy=2)


def tonic_bernsteintonikum():
    """Breite Flasche mit Bernstein-Inhalt und eingeschlossenem Schild-Symbol."""
    liquid = hexc("#ffa630")
    return sprite([
        "......NNNN......",
        "......CCCC......",
        ".......GG.......",
        "....GGGGGGGG....",
        "...GLLLLLLLLG...",
        "...GLHLSSLLLG...",
        "...GLLSWWSLLG...",
        "...GLLSWWSLLG...",
        "...GLLLSSLLLG...",
        "...GDLLLLLLDG...",
        "....GDDDDDDG....",
        ".....GGGGGG.....",
    ], {"N": hexc("#6a4020"), "C": CORK, "G": GLASS, "L": liquid, "H": hexc("#ffe0a8"),
        "S": hexc("#8a4a10"), "W": hexc("#fff3c0"), "D": shade(liquid, 0.65)}, dy=2)


def tonic_blutbeerensaft():
    """Tropfenfoermige Flasche, dunkelrot, mit Beeren am Korken."""
    liquid = hexc("#c4183c")
    return sprite([
        "........BB......",
        ".......BBA......",
        "......CC........",
        "......WW........",
        "......GG........",
        ".....GLLG.......",
        "....GLHLLG......",
        "...GLLLLLLG.....",
        "...GLHLLLLG.....",
        "...GLLLLLLG.....",
        "...GDLLLLDG.....",
        "....GDDDDG......",
        ".....GGGG.......",
    ], {"B": hexc("#7a0a2a"), "A": hexc("#3f8f2c"), "C": CORK, "W": CORK_LIGHT, "G": GLASS, "L": liquid,
        "H": hexc("#ff8aa0"), "D": shade(liquid, 0.6)}, dx=2, dy=1)


def tonic_nebeltrunk():
    """Hohe Flasche mit wirbelndem grauviolettem Nebel und Rauch ueber dem Korken."""
    liquid = hexc("#a8a3c8")
    return sprite([
        ".....M..M.......",
        "......MM........",
        "......CC........",
        "......GG........",
        ".....GLLG.......",
        "....GLSLLG......",
        "....GLLSLG......",
        "....GSLLLG......",
        "....GLLSLG......",
        "....GLSLLG......",
        "....GDLLDG......",
        ".....GDDG.......",
        "......GG........",
    ], {"M": hexc("#d8d4ee"), "C": hexc("#4a4060"), "G": GLASS, "L": liquid,
        "S": hexc("#ffffff"), "D": shade(liquid, 0.6)}, dx=2, dy=1)


def tonic_dornensaft():
    """Kantige gruene Flasche, um die sich eine Dornenranke windet."""
    liquid = hexc("#7cb83a")
    return sprite([
        "......CCCC......",
        ".......GG.......",
        ".....GGGGGG.....",
        "....GLLLLLTG....",
        "....GLHLLTLG....",
        "....GLLLTLLG....",
        "....GLLTLLLG....",
        "....GLTLLLLG....",
        "....GTLLLLLG....",
        "....GDDDDDDG....",
        ".....GGGGGG.....",
    ], {"C": hexc("#3d5a26"), "G": GLASS, "L": liquid, "H": hexc("#d8f5b0"),
        "T": hexc("#5a3a1a"), "D": shade(liquid, 0.65)}, dy=2)


TONICS = {
    "trank_glutsud": tonic_glutsud,
    "trank_windtinktur": tonic_windtinktur,
    "trank_steinhaut": tonic_steinhaut,
    "trank_moostrunk": tonic_moostrunk,
    "trank_uhrwerkphiole": tonic_uhrwerkphiole,
    "trank_bernsteintonikum": tonic_bernsteintonikum,
    "trank_blutbeerensaft": tonic_blutbeerensaft,
    "trank_nebeltrunk": tonic_nebeltrunk,
    "trank_dornensaft": tonic_dornensaft,
}


def crystal(main=hexc("#3fe0c5")):
    img = new()
    rows = [
        ".......X........",
        "......XHX.......",
        ".....XHMMX......",
        "....XHMMMMX.....",
        "...XHMMMMMDX....",
        "...XHMMMMMDX....",
        "...XHMMMMMDX....",
        "....XMMMMDX.....",
        ".....XMMDX......",
        "......XDX.......",
        ".......X........",
    ]
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            c = {"X": shade(main, 0.45), "H": shade(main, 1.4), "M": main, "D": shade(main, 0.7)}.get(ch)
            if c:
                px(img, x + 1, y + 3, c)
    return img


def mystery_box():
    img = new()
    for y in range(4, 14):
        for x in range(2, 14):
            c = hexc("#7a4b2a")
            if y in (4, 8) or x in (2, 13):
                c = hexc("#c9a24a")
            px(img, x, y, c)
    for (x, y) in [(6, 2), (7, 1), (8, 1), (9, 2), (9, 3), (8, 4)]:
        px(img, x, y, hexc("#fff3a0"))
    return outline(img)


# ---------------------------------------------------------------- Item-Katalog (IDs = items.yml im Plugin)
# Rüstungen: Farben für Item-Symbol und getragene Rüstung (Helm, Brust, Hose, Stiefel).
# Stil: leather (weich, Nähte), chain (Ringgeflecht), plate (Platten mit Nieten), robe (Stoff mit Kapuze), crystal (facettiert)
ARMORS = {
    "wanderjacke": (hexc("#8a5a34"), hexc("#d4b483"), "leather"),
    "waechterhemd": (hexc("#9aa3ad"), hexc("#d9a93a"), "chain"),
    "bastionspanzer": (hexc("#cfd6de"), hexc("#3a6ad9"), "plate"),
    "schattenmantel": (hexc("#3a2f4f"), hexc("#a98bff"), "robe"),
    "pilgerkutte": (hexc("#b8a27a"), hexc("#6a4a2a"), "robe"),
    "moosmantel": (hexc("#4f7a3a"), hexc("#a8d86a"), "leather"),
    "zahnradharnisch": (hexc("#d8784a"), hexc("#6fd0c0"), "plate"),
    "sternenwacht": (hexc("#f2c84b"), hexc("#3a3aa0"), "plate"),
    "kristallweste": (hexc("#6fe8e0"), hexc("#ffffff"), "crystal"),
}


WOOD = hexc("#7b5233")
DARKWOOD = hexc("#4a3021")
IRON = hexc("#b9c3cc")
GOLD = hexc("#d9a93a")
ITEMS = {
    # Nahkampf
    "wandererklinge": ("handheld", sword(IRON, GOLD, hexc("#5a3a8a"))),
    "zwillingsdolche": ("handheld", sword(hexc("#d7dde4"), hexc("#3a3f8f"), DARKWOOD, length=9, width=2)),
    "glutspeer": ("handheld", spear(hexc("#ff8a3a"), DARKWOOD, hexc("#ffd36a"))),
    "holzfaelleraxt": ("handheld", axe(IRON, hexc("#eef2f6"), WOOD)),
    "felsbrecher": ("handheld", hammer(hexc("#8d8f99"), GOLD, WOOD)),
    "nachtsense": ("handheld", scythe(hexc("#4b3d6e"), hexc("#b9a7ff"), hexc("#2a2233"))),
    "sturmaxt": ("handheld", axe(hexc("#5fb4e8"), hexc("#e6fbff"), DARKWOOD, big=True)),
    "frostklinge": ("handheld", sword(hexc("#9fe3ff"), hexc("#e8f8ff"), hexc("#2c4f7a"), glow=hexc("#ffffff"))),
    # Nahkampf (1.2.0)
    "knochenkeule": ("handheld", club(hexc("#e8dcc0"), hexc("#6b4a2e"), hexc("#8a7a60"))),
    "dornenlanze": ("handheld", spear(hexc("#7fd35a"), hexc("#3d5a26"), hexc("#c43a6a"))),
    "glockenschlaeger": ("handheld", hammer(hexc("#c98a3a"), hexc("#ffe08a"), DARKWOOD)),
    "mondsichel": ("handheld", scythe(hexc("#c8d0ff"), hexc("#ffffff"), hexc("#3a2a5a"))),
    "funkenrapier": ("handheld", rapier(hexc("#ffb36a"), hexc("#ffd36a"), hexc("#6a1a1a"))),
    # Nahkampf (1.3.0)
    "nebelklinge": ("handheld", sword(hexc("#cfd2e6"), hexc("#8a86b0"), hexc("#3a3550"), length=12)),
    "zahnradhammer": ("handheld", hammer(hexc("#d8784a"), hexc("#6fd0c0"), DARKWOOD)),
    "wurzelstab": ("handheld", club(hexc("#6b4a2e"), hexc("#4a3021"), hexc("#7ad45a"))),
    "richtbeil": ("handheld", axe(hexc("#5a5f6a"), hexc("#ff5a5a"), hexc("#2a1a1a"), big=True)),
    "bebenstab": ("handheld", club(hexc("#8d8f99"), DARKWOOD, hexc("#ffd36a"))),
    # Neu in 1.5.0: Beute-Waffen
    "ambosshammer": ("handheld", hammer(hexc("#3a3a42"), hexc("#ff8a2a"), DARKWOOD)),
    "schlackenspalter": ("handheld", axe(hexc("#4a3f3a"), hexc("#ff6a2a"), hexc("#2a1a14"))),
    "boeenklinge": ("handheld", sword(hexc("#dff4ff"), hexc("#7fc8ff"), hexc("#e8e8f0"), length=12, glow=hexc("#ffffff"))),
    "gezeitendreizack": ("handheld", spear(hexc("#5fe0d0"), hexc("#2a6a7a"), hexc("#f2e6c8"))),
    "sonnenzepter": ("handheld", club(hexc("#f2c84b"), hexc("#a8742a"), hexc("#ff7a2a"))),
    "splitterdolche": ("handheld", sword(hexc("#c58cff"), hexc("#f0d8ff"), hexc("#3a2a5a"), length=9, width=2)),
    "geistersaebel": ("handheld", rapier(hexc("#7ff0e0"), hexc("#d9a93a"), hexc("#1a2a2a"))),
    # Ruestung (Icons)
    # Artefakte
    "heilkreis": ("generated", disc_icon(hexc("#3fa34d"), heal_circle)),
    "flammenwelle": ("generated", disc_icon(hexc("#6b2a1a"), flame)),
    "donnerruf": ("generated", disc_icon(hexc("#2e3a7a"), bolt)),
    "pfeilhagel": ("generated", disc_icon(hexc("#6b4a2a"), arrows)),
    "windschritt": ("generated", disc_icon(hexc("#2f7fa8"), boot)),
    "wolfsruf": ("generated", disc_icon(hexc("#5a5f66"), paw)),
    "giftnebel": ("generated", disc_icon(hexc("#2f4a1c"), skull_cloud)),
    "erdstoss": ("generated", disc_icon(hexc("#7a5a32"), quake)),
    # Artefakte (1.2.0)
    "raureifring": ("generated", disc_icon(hexc("#2a5a7a"), frost_ring)),
    "irrlichtlaterne": ("generated", disc_icon(hexc("#1f3a3f"), lantern)),
    "bollwerkglocke": ("generated", disc_icon(hexc("#5a4420"), bell)),
    "klingenwirbel": ("generated", disc_icon(hexc("#3a3f4a"), whirl_blades)),
    "sternenanker": ("generated", disc_icon(hexc("#24204a"), anchor)),
    # Artefakte (1.3.0)
    "zeitsanduhr": ("generated", disc_icon(hexc("#4a3a6a"), hourglass)),
    "glutmeteor": ("generated", disc_icon(hexc("#3a1a14"), meteor)),
    "dornenranke": ("generated", disc_icon(hexc("#2a3a1a"), vines)),
    "schattensprung": ("generated", disc_icon(hexc("#5a4a7a"), shadow_step)),
    "totem_der_wiederkehr": ("generated", disc_icon(hexc("#8a5a1a"), totem_face)),
    # Sonstiges
    "heiltrank": ("generated", potion()),
    "kristall": ("generated", outline(crystal())),
    "glueckskiste": ("generated", mystery_box()),
    # Geschenkpapiere des Geschenkladens (Modell dungeon:geschenk_<papier>)
    "geschenk_rosenrot": ("generated", gift(hexc("#c8324a"), hexc("#f2c84b"))),
    "geschenk_tannengruen": ("generated", gift(hexc("#2f7a44"), hexc("#e6edf5"), dots=hexc("#4fa864"))),
    "geschenk_nachtblau": ("generated", gift(hexc("#24306a"), hexc("#b48cff"), dots=hexc("#fff59a"))),
    "geschenk_sonnengelb": ("generated", gift(hexc("#f2c84b"), hexc("#ff8a2a"), dots=hexc("#fff6c8"))),
    "geschenk_flieder": ("generated", gift(hexc("#a87ad8"), hexc("#ffd36a"))),
    "geschenk_schneeweiss": ("generated", gift(hexc("#eef2f8"), hexc("#d42a3a"), dots=hexc("#c8d4e6"))),
    "geschenk_kupferfolie": ("generated", gift(hexc("#c8703a"), hexc("#4fd0c0"), dots=hexc("#e8a070"))),
    "geschenk_sternenstaub": ("generated", gift(hexc("#1a1a2a"), hexc("#c8ccd8"), dots=hexc("#9fe8ff"))),
}
# Traenke des Trank-Haendlers (Modell dungeon:trank_<id>, IDs = tonics in shops.yml)
ITEMS.update({iid: ("generated", fn()) for iid, fn in TONICS.items()})
ITEMS.update({aid: ("generated", chestplate(m, t)) for aid, (m, t, _st) in ARMORS.items()})
# Helm, Beinschutz und Stiefel der Sets haben eigene Modelle (dungeon:<id>_helm usw., siehe Gear.armorPiece)
for _aid, (_m, _t, _st) in ARMORS.items():
    ITEMS[_aid + "_helm"] = ("generated", armor_piece_icon(HELMET_ROWS, _m, _t))
    ITEMS[_aid + "_beinschutz"] = ("generated", armor_piece_icon(LEGS_ROWS, _m, _t))
    ITEMS[_aid + "_stiefel"] = ("generated", armor_piece_icon(BOOTS_ROWS, _m, _t))

BOWS = {
    "jaegerbogen": (WOOD, hexc("#e8e2d4"), GOLD),
    "sturmbogen": (hexc("#3a6a8a"), hexc("#bff0ff"), hexc("#ffffff")),
    "sirenenbogen": (hexc("#1f7a7a"), hexc("#e8c8ff"), hexc("#ff8fd0")),
    "dornenbogen": (hexc("#4f6a2a"), hexc("#e8e2d4"), hexc("#c43a6a")),
    "echobogen": (hexc("#5a4a8a"), hexc("#bff0ff"), hexc("#7dfcff")),
    "greifenschwinge": (hexc("#e8e8f0"), hexc("#d9a93a"), hexc("#7fc8ff")),
    "skarabaeusbogen": (hexc("#a8742a"), hexc("#e8e2d4"), hexc("#2fa87a")),
    "prismabogen": (hexc("#8a5ad8"), hexc("#ffd8ff"), hexc("#7dfcff")),
}
CROSSBOWS = {
    "schwere_armbrust": (DARKWOOD, hexc("#8d96a0"), hexc("#e8e2d4")),
    "raureifarmbrust": (hexc("#3a4a5a"), hexc("#bfefff"), hexc("#ffffff")),
    "funkenarmbrust": (hexc("#5a2a1a"), hexc("#ffb36a"), hexc("#ffe08a")),
    "muschelarmbrust": (hexc("#2a6a7a"), hexc("#f2b8c8"), hexc("#e8e2d4")),
    "kanonenarmbrust": (hexc("#2a2a30"), hexc("#7ff0e0"), hexc("#d9a93a")),
}


# ---------------------------------------------------------------- Getragene Rüstung (Equipment-Texturen 64x32)
def cuboid(img, u, v, w, h, d, fn):
    """Malt die sechs Flächen eines Quaders im Vanilla-UV-Layout. fn(face, x, y, fw, fh) -> Farbe oder None."""
    faces = {
        "top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d),
        "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
        "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h),
    }
    for face, (fx, fy, fw, fh) in faces.items():
        for y in range(fh):
            for x in range(fw):
                c = fn(face, x, y, fw, fh)
                if c:
                    px(img, fx + x, fy + y, c)


def armor_layers(aid, main, trim, style):
    """Erzeugt (humanoid, humanoid_leggings) für ein Rüstungsset im eigenen Stil."""
    rng = random.Random(aid)
    dark = shade(main, 0.62)
    light = shade(main, 1.25)

    def tex(x, y, face):
        """Grundmuster je Stil."""
        if style == "chain":
            return shade(main, 0.75) if (x + y) % 2 else main
        if style == "plate":
            c = light if y % 4 == 0 else main
            return shade(c, 0.85) if face in ("left", "right", "back") else c
        if style == "crystal":
            return light if (x * 3 + y * 2) % 7 == 0 else (shade(main, 0.85) if (x + 2 * y) % 5 == 0 else main)
        if style == "robe":
            return shade(main, 0.9) if x % 3 == 0 else main
        # leather
        return shade(main, rng.choice((0.92, 1.0, 1.0, 1.06)))

    hum = new(64, 32)
    leg = new(64, 32)

    # Helm (Kopf 8x8x8)
    def helm(face, x, y, fw, fh):
        if face == "bottom":
            return None
        if face == "front":
            if style in ("leather", "robe"):
                if 1 <= x <= 6 and 2 <= y <= 7:
                    return None  # offenes Gesicht / Kapuze
                return trim if (y == 1 or x in (0, 7)) and style == "robe" else tex(x, y, face)
            if style == "chain":
                if 1 <= x <= 6 and 3 <= y <= 7:
                    return None
                return trim if y == 2 else tex(x, y, face)
            # plate / crystal: geschlossenes Visier mit Sehschlitz
            if y in (3, 4) and 1 <= x <= 6:
                return hexc("#15121a") if y == 3 else shade(hexc("#15121a"), 1.6)
            if x in (3, 4) and y >= 5:
                return trim
            return tex(x, y, face)
        if face == "top":
            return trim if x in (3, 4) else tex(x, y, face)
        if y == fh - 1:
            return trim
        if style == "robe" and face == "back" and y >= 5:
            return dark
        return tex(x, y, face)
    cuboid(hum, 0, 0, 8, 8, 8, helm)

    # Brust (Körper 8x12x4)
    def chest(face, x, y, fw, fh):
        if face in ("top", "bottom"):
            return tex(x, y, face) if face == "top" else None
        if y == 0:
            return trim
        if y == 10:
            return dark
        if face == "front":
            if style == "plate" and x in (1, 6) and y in (2, 8):
                return shade(trim, 1.2)  # Nieten
            if style == "crystal" and abs(x - 3.5) + abs(y - 4) <= 2:
                return trim if abs(x - 3.5) + abs(y - 4) <= 1 else light
            if x in (3, 4) and style in ("leather", "robe", "chain"):
                return trim if style != "leather" or y % 2 else dark
            if style == "plate" and 2 <= x <= 5 and 3 <= y <= 6:
                return shade(trim, 0.9) if (x in (2, 5) or y in (3, 6)) else tex(x, y, face)
        if style == "robe" and y >= 11:
            return trim
        return tex(x, y, face)
    cuboid(hum, 16, 16, 8, 12, 4, chest)

    # Arme (4x12x4): Schulterstück, Ärmel, Handschuh
    def arm(face, x, y, fw, fh):
        if face == "bottom":
            return None
        if face == "top":
            return trim if style in ("plate", "crystal") else tex(x, y, face)
        if y <= 2 and style in ("plate", "crystal", "chain"):
            return trim if y == 2 else light
        if y == 3 and style in ("leather", "robe"):
            return trim
        if y == 8:
            return trim
        if y >= 9:
            return dark
        return tex(x, y, face)
    cuboid(hum, 40, 16, 4, 12, 4, arm)

    # Stiefel (unterer Teil der Beine, 4x12x4)
    def boots(face, x, y, fw, fh):
        if face == "top":
            return None
        if face == "bottom":
            return dark
        if y < 7:
            return None
        if y == 7:
            return trim
        if y == fh - 1:
            return shade(dark, 0.8)
        if style == "plate" and face == "front" and y == 9:
            return light
        return dark if style in ("leather", "robe") and y >= 10 else tex(x, y, face)
    cuboid(hum, 0, 16, 4, 12, 4, boots)

    # Hose: Gürtel am Körper, Beine bis zu den Stiefeln
    def belt(face, x, y, fw, fh):
        if face in ("top", "bottom"):
            return None
        if y < 8:
            return None
        if y == 8:
            return dark
        if y == 9 and face == "front" and x in (3, 4):
            return shade(trim, 1.2)  # Schnalle
        return tex(x, y, face)
    cuboid(leg, 16, 16, 8, 12, 4, belt)

    def legs(face, x, y, fw, fh):
        if face in ("top", "bottom"):
            return None
        if y > 8:
            return None
        if face in ("right", "left") and x == fw // 2 and style != "chain":
            return trim  # Seitenstreifen
        if style == "plate" and face == "front" and y in (4, 5):
            return light if y == 4 else trim  # Kniekachel
        return tex(x, y, face)
    cuboid(leg, 0, 16, 4, 12, 4, legs)
    return hum, leg


def build_equipment():
    for aid, (main, trim, style) in ARMORS.items():
        hum, leg = armor_layers(aid, main, trim, style)
        save(hum, "assets", NS, "textures", "entity", "equipment", "humanoid", aid + ".png")
        save(leg, "assets", NS, "textures", "entity", "equipment", "humanoid_leggings", aid + ".png")
        write_json({"layers": {"humanoid": [{"texture": f"{NS}:{aid}"}],
                               "humanoid_leggings": [{"texture": f"{NS}:{aid}"}]}},
                   "assets", NS, "equipment", aid + ".json")


def item_def(model_ref):
    return {"model": {"type": "minecraft:model", "model": model_ref}}


def build_items():
    for iid, (parent, img) in ITEMS.items():
        save(img, "assets", NS, "textures", "item", iid + ".png")
        write_json({"parent": "minecraft:item/" + parent, "textures": {"layer0": f"{NS}:item/{iid}"}},
                   "assets", NS, "models", "item", iid + ".json")
        write_json(item_def(f"{NS}:item/{iid}"), "assets", NS, "items", iid + ".json")

    for iid, (w, s, a) in BOWS.items():
        for i, name in enumerate(["", "_pulling_0", "_pulling_1", "_pulling_2"]):
            save(bow(w, s, a, pull=i), "assets", NS, "textures", "item", iid + name + ".png")
            write_json({"parent": "minecraft:item/bow", "textures": {"layer0": f"{NS}:item/{iid}{name}"}},
                       "assets", NS, "models", "item", iid + name + ".json")
        m = lambda n: {"type": "minecraft:model", "model": f"{NS}:item/{iid}{n}"}
        write_json({"model": {
            "type": "minecraft:condition", "property": "minecraft:using_item",
            "on_false": m(""),
            "on_true": {"type": "minecraft:range_dispatch", "property": "minecraft:use_duration", "scale": 0.05,
                        "entries": [{"threshold": 0.65, "model": m("_pulling_1")},
                                    {"threshold": 0.9, "model": m("_pulling_2")}],
                        "fallback": m("_pulling_0")}}}, "assets", NS, "items", iid + ".json")

    for iid, (w, mt, s) in CROSSBOWS.items():
        variants = {"": crossbow(w, mt, s), "_pulling_0": crossbow(w, mt, s, 1), "_pulling_1": crossbow(w, mt, s, 2),
                    "_pulling_2": crossbow(w, mt, s, 3), "_arrow": crossbow(w, mt, s, loaded=True)}
        for name, img in variants.items():
            save(img, "assets", NS, "textures", "item", iid + name + ".png")
            write_json({"parent": "minecraft:item/crossbow", "textures": {"layer0": f"{NS}:item/{iid}{name}"}},
                       "assets", NS, "models", "item", iid + name + ".json")
        m = lambda n: {"type": "minecraft:model", "model": f"{NS}:item/{iid}{n}"}
        write_json({"model": {
            "type": "minecraft:select", "property": "minecraft:charge_type",
            "cases": [{"when": "arrow", "model": m("_arrow")}, {"when": "rocket", "model": m("_arrow")}],
            "fallback": {"type": "minecraft:condition", "property": "minecraft:using_item",
                         "on_false": m(""),
                         "on_true": {"type": "minecraft:range_dispatch", "property": "minecraft:crossbow/pull",
                                     "entries": [{"threshold": 0.58, "model": m("_pulling_1")},
                                                 {"threshold": 1.0, "model": m("_pulling_2")}],
                                     "fallback": m("_pulling_0")}}}}, "assets", NS, "items", iid + ".json")
    return list(ITEMS) + list(BOWS) + list(CROSSBOWS)


# ---------------------------------------------------------------- HUD: Vanilla-Anzeigen ausblenden
HIDE_9 = ["air", "air_bursting", "air_empty", "armor_empty", "armor_full", "armor_half",
          "food_empty", "food_empty_hunger", "food_full", "food_full_hunger", "food_half", "food_half_hunger"]
HEART_VARIANTS = ["container", "container_blinking", "container_hardcore", "container_hardcore_blinking",
                  "vehicle_container", "vehicle_full", "vehicle_half"]
for kind in ["", "absorbing_", "frozen_", "poisoned_", "withered_"]:
    for hc in ["", "hardcore_"]:
        for fh in ["full", "half"]:
            for bl in ["", "_blinking"]:
                HEART_VARIANTS.append(f"{kind}{hc}{fh}{bl}")


def build_hud_hide():
    empty9 = new(9, 9)
    for n in HIDE_9:
        save(empty9, "assets", "minecraft", "textures", "gui", "sprites", "hud", n + ".png")
    for n in HEART_VARIANTS:
        save(empty9, "assets", "minecraft", "textures", "gui", "sprites", "hud", "heart", n + ".png")
    for n in ["experience_bar_background", "experience_bar_progress"]:
        save(new(182, 5), "assets", "minecraft", "textures", "gui", "sprites", "hud", n + ".png")


# ---------------------------------------------------------------- HUD: Lebenskugel, Ziffern, Icons
ORB = 40
ORB_STAGES = 21  # 0 % ... 100 % in 5-%-Schritten


def orb_frame(fill):
    img = new(ORB, ORB)
    c = (ORB - 1) / 2.0
    r_out, r_ring, r_in = 19.5, 17.0, 15.0
    level = (c + r_in) - fill * (2 * r_in)  # y-Grenze der Fluessigkeit
    rng = random.Random(7)
    for y in range(ORB):
        for x in range(ORB):
            d = math.hypot(x - c, y - c)
            if d > r_out:
                continue
            if d > r_out - 1.2:
                col = hexc("#120c0c")
            elif d > r_ring:
                # Metallring mit Licht oben links
                t = ((x - c) + (y - c)) / (2 * r_out)
                col = shade(hexc("#b88a3c"), 1.25 - t * 0.9)
                if int((math.atan2(y - c, x - c) + math.pi) / (2 * math.pi) * 16) % 4 == 0:
                    col = shade(col, 0.8)
            elif d > r_in:
                col = hexc("#2a1414")
            else:
                if y >= level:
                    depth = (y - level) / max(1.0, 2 * r_in)
                    col = shade(hexc("#e0283c"), 1.15 - depth * 0.55)
                    if abs(y - level) < 1.0:
                        col = hexc("#ff7a86")
                    elif rng.random() < 0.04:
                        col = shade(col, 1.25)
                else:
                    col = hexc("#1d1016", 235)
                # Glasreflex
                gx, gy = x - (c - 6), y - (c - 7)
                if gx * gx / 20.0 + gy * gy / 9.0 < 1.0:
                    col = tuple(min(255, v + 70) for v in col[:3]) + (col[3],)
            px(img, x, y, col)
    fix_width(img, ORB - 1, 0)
    return img


DIGITS = {
    "0": ["01110", "10001", "10011", "10101", "11001", "10001", "01110"],
    "1": ["00100", "01100", "00100", "00100", "00100", "00100", "01110"],
    "2": ["01110", "10001", "00001", "00110", "01000", "10000", "11111"],
    "3": ["11110", "00001", "00001", "01110", "00001", "00001", "11110"],
    "4": ["00010", "00110", "01010", "10010", "11111", "00010", "00010"],
    "5": ["11111", "10000", "11110", "00001", "00001", "10001", "01110"],
    "6": ["00110", "01000", "10000", "11110", "10001", "10001", "01110"],
    "7": ["11111", "00001", "00010", "00100", "01000", "01000", "01000"],
    "8": ["01110", "10001", "10001", "01110", "10001", "10001", "01110"],
    "9": ["01110", "10001", "10001", "01111", "00001", "00010", "01100"],
}


def digit_strip(color):
    """10 Ziffern, je 6x7 Pixel (5 Pixel Zeichen + Kontur rechts)."""
    img = new(10 * 6, 7)
    dark = hexc("#1a0f0f")
    for i in range(10):
        g = DIGITS[str(i)]
        for y, row in enumerate(g):
            for x, ch in enumerate(row):
                if ch == "1":
                    px(img, i * 6 + x, y, color)
        # einfache Schattenkante rechts/unten
        for y in range(7):
            for x in range(5):
                if g[y][x] == "1":
                    if x + 1 >= 5 or g[y][x + 1] == "0":
                        if img.getpixel((i * 6 + x + 1, y))[3] == 0:
                            px(img, i * 6 + x + 1, y, dark)
        fix_width(img, i * 6 + 5, 6)
    return img


def fix_width(img, x, y):
    """Minecraft misst die Zeichenbreite am letzten sichtbaren Pixel. Ein fast unsichtbarer
    Pixel in der letzten Spalte sorgt fuer feste Breiten (wichtig fuer die HUD-Ausrichtung)."""
    if img.getpixel((x, y))[3] == 0:
        img.putpixel((x, y), (0, 0, 0, 1))


def star_icon():
    img = new(9, 9)
    rows = ["....X....", "...XYX...", "XXXYYYXXX", ".XYYYYYX.", "..XYYYX..", "..XYXYX..", ".XYX.XYX.",
            ".XX...XX.", "........."]
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            c = {"X": hexc("#7a5410"), "Y": hexc("#ffd34a")}.get(ch)
            if c:
                px(img, x, y, c)
    fix_width(img, 8, 8)
    return img


def small_crystal():
    big = crystal()
    img = big.crop((3, 2, 12, 15)).resize((9, 9), Image.NEAREST)
    fix_width(img, 8, 8)
    return img


# ---------------------------------------------------------------- GUI-Hintergruende (6-Reihen-Truhe, 176x222)
GUI_THEMES = {
    "shop": ("#4a3424", "#c9a24a"),
    "artifacts": ("#3a2850", "#b48cff"),
    "enchant": ("#1f3150", "#7fc8ff"),
    "missions": ("#24402a", "#8fdc7a"),
    "gear": ("#33363c", "#c8ccd4"),
    "gifts": ("#4a2433", "#ff9ab8"),
}


def gui_bg(base_hex, accent_hex):
    W, H = 176, 222
    img = Image.new("RGBA", (W, H), hexc(base_hex))
    d = ImageDraw.Draw(img)
    base, acc = hexc(base_hex), hexc(accent_hex)
    rng = random.Random(base_hex)
    # Struktur
    for _ in range(900):
        x, y = rng.randrange(W), rng.randrange(H)
        img.putpixel((x, y), shade(base, rng.choice([0.85, 0.92, 1.08])))
    # Rahmen
    d.rectangle([0, 0, W - 1, H - 1], outline=hexc("#0e0a08"))
    d.rectangle([1, 1, W - 2, H - 2], outline=shade(acc, 0.8))
    d.rectangle([2, 2, W - 3, H - 3], outline=shade(base, 0.6))
    # Titelband
    d.rectangle([3, 3, W - 4, 15], fill=shade(base, 0.7))
    d.line([3, 15, W - 4, 15], fill=shade(acc, 0.7))
    for x in (5, W - 7):
        d.rectangle([x, 6, x + 2, 12], fill=acc)

    def slot(x, y):
        d.rectangle([x, y, x + 17, y + 17], fill=shade(base, 0.45))
        d.line([x, y, x + 16, y], fill=shade(base, 0.3))
        d.line([x, y, x, y + 16], fill=shade(base, 0.3))
        d.line([x + 1, y + 17, x + 17, y + 17], fill=shade(acc, 0.65))
        d.line([x + 17, y + 1, x + 17, y + 17], fill=shade(acc, 0.65))

    for r in range(6):
        for c in range(9):
            slot(7 + 18 * c, 17 + 18 * r)
    d.line([7, 130, W - 8, 130], fill=shade(acc, 0.6))
    for r in range(3):
        for c in range(9):
            slot(7 + 18 * c, 139 + 18 * r)
    for c in range(9):
        slot(7 + 18 * c, 197)
    return img


# ---------------------------------------------------------------- Font
# ---------------------------------------------------------------- Lebensleisten ueber Mobs/Spielern (eigene Schrift dungeon:bar)
BAR_W, BAR_H, BAR_STAGES = 42, 6, 21
BAR_COLORS = {  # erstes Zeichen jeder Farbe: 0xE300 + 0x20 * index
    "mob": ("#e0383e", "#ff8a8a"),
    "player": ("#3fc85a", "#a8ffb0"),
    "elite": ("#f0902a", "#ffd08a"),
}


def bar_frame(fill, main_hex, light_hex):
    img = new(BAR_W, BAR_H)
    main, light = hexc(main_hex), hexc(light_hex)
    border, empty = hexc("#120c10"), hexc("#3a2228")
    inner = BAR_W - 2
    filled = int(round(inner * fill))
    for y in range(BAR_H):
        for x in range(BAR_W):
            if x in (0, BAR_W - 1) or y in (0, BAR_H - 1):
                c = border
            elif x - 1 < filled:
                c = light if y == 1 else (shade(main, 0.75) if y == BAR_H - 2 else main)
            else:
                c = empty
            img.putpixel((x, y), c)
    return img


def build_bar_font():
    providers = []
    for k, (name, (m, l)) in enumerate(BAR_COLORS.items()):
        strip = new(BAR_W * BAR_STAGES, BAR_H)
        for i in range(BAR_STAGES):
            strip.paste(bar_frame(i / (BAR_STAGES - 1), m, l), (i * BAR_W, 0))
        save(strip, "assets", NS, "textures", "font", "bar_" + name + ".png")
        providers.append({"type": "bitmap", "file": f"{NS}:font/bar_{name}.png", "height": BAR_H, "ascent": BAR_H - 1,
                          "chars": ["".join(chr(0xE300 + 0x20 * k + i) for i in range(BAR_STAGES))]})
    write_json({"providers": providers}, "assets", NS, "font", "bar.json")


def build_font():
    tex = lambda n: f"{NS}:font/{n}.png"
    providers = []
    # Leerzeichen-Verschiebungen
    adv = {}
    for i in range(9):
        adv[chr(0xF801 + i)] = -(1 << i)
        adv[chr(0xF811 + i)] = (1 << i)
    providers.append({"type": "space", "advances": adv})

    # Lebenskugel: 21 Stufen in einer Zeile
    strip = new(ORB * ORB_STAGES, ORB)
    for i in range(ORB_STAGES):
        strip.paste(orb_frame(i / (ORB_STAGES - 1)), (i * ORB, 0))
    save(strip, "assets", NS, "textures", "font", "orb.png")
    providers.append({"type": "bitmap", "file": tex("orb"), "height": ORB, "ascent": -24,
                      "chars": ["".join(chr(0xE000 + i) for i in range(ORB_STAGES))]})

    # Icons
    save(small_crystal(), "assets", NS, "textures", "font", "crystal.png")
    save(star_icon(), "assets", NS, "textures", "font", "star.png")
    providers.append({"type": "bitmap", "file": tex("crystal"), "height": 9, "ascent": -54, "chars": [chr(0xE020)]})
    providers.append({"type": "bitmap", "file": tex("star"), "height": 9, "ascent": -43, "chars": [chr(0xE021)]})

    # Ziffern an drei Positionen (Kugelmitte / untere Zeile / obere Zeile)
    save(digit_strip(hexc("#ffffff")), "assets", NS, "textures", "font", "digits_white.png")
    save(digit_strip(hexc("#7ff0dc")), "assets", NS, "textures", "font", "digits_crystal.png")
    save(digit_strip(hexc("#ffe08a")), "assets", NS, "textures", "font", "digits_gold.png")
    providers.append({"type": "bitmap", "file": tex("digits_white"), "height": 7, "ascent": -41,
                      "chars": ["".join(chr(0xE100 + i) for i in range(10))]})
    providers.append({"type": "bitmap", "file": tex("digits_crystal"), "height": 7, "ascent": -55,
                      "chars": ["".join(chr(0xE110 + i) for i in range(10))]})
    providers.append({"type": "bitmap", "file": tex("digits_gold"), "height": 7, "ascent": -44,
                      "chars": ["".join(chr(0xE120 + i) for i in range(10))]})

    # GUI-Hintergruende
    for i, (name, (b, a)) in enumerate(GUI_THEMES.items()):
        save(gui_bg(b, a), "assets", NS, "textures", "font", "gui_" + name + ".png")
        providers.append({"type": "bitmap", "file": tex("gui_" + name), "height": 222, "ascent": 13,
                          "chars": [chr(0xE200 + i)]})

    write_json({"providers": providers}, "assets", NS, "font", "hud.json")


# ---------------------------------------------------------------- pack.mcmeta + pack.png
def build_meta():
    write_json({"pack": {
        "description": {"text": "Dungeon Crawler", "color": "gold", "extra": [
            {"text": "\nLebenskugel, Shops & Artefakte", "color": "gray"}]},
        "min_format": PACK_MIN_FORMAT,
        "max_format": PACK_MAX_FORMAT,
    }}, "pack.mcmeta")
    icon = Image.new("RGBA", (128, 128), hexc("#1a1210"))
    orb = orb_frame(0.7).resize((96, 96), Image.NEAREST)
    icon.paste(orb, (16, 16), orb)
    s1 = ITEMS["wandererklinge"][1].resize((64, 64), Image.NEAREST)
    icon.paste(s1, (60, 4), s1)
    save(icon, "pack.png")


def main():
    if os.path.isdir(ROOT):
        shutil.rmtree(ROOT)
    os.makedirs(ROOT)
    build_meta()
    build_hud_hide()
    ids = build_items()
    build_equipment()
    build_font()
    build_bar_font()
    print(f"Resource Pack erzeugt: {ROOT}  ({len(ids)} Items)")


if __name__ == "__main__":
    main()
